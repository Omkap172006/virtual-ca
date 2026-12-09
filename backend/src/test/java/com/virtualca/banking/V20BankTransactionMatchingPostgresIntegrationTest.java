package com.virtualca.banking;

import com.virtualca.dto.accounting.JournalEntryLineRequest;
import com.virtualca.dto.accounting.JournalEntryRequest;
import com.virtualca.dto.accounting.JournalEntryResponse;
import com.virtualca.dto.accounting.banking.*;
import com.virtualca.model.Organization;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.AuditLogRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.accounting.*;
import com.virtualca.service.accounting.*;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Disposable PostgreSQL 17 integration test for Stage 10C Bank Transaction Matching Engine (V20).
 */
class V20BankTransactionMatchingPostgresIntegrationTest {

    @Test
    void v20MatchingOneToOneOneToManyManyToOneConcurrencyAndReversalGuard_verifiedOnRealPostgres() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL Stage 10C test");
        String dbUser = System.getenv("TEST_POSTGRES_USER") != null ? System.getenv("TEST_POSTGRES_USER") : "postgres";
        String dbPass = System.getenv("TEST_POSTGRES_PASSWORD") != null ? System.getenv("TEST_POSTGRES_PASSWORD") : "postgres";

        Flyway.configure().dataSource(jdbcUrl, dbUser, dbPass).locations("classpath:db/migration").load().migrate();

        try (ConfigurableApplicationContext ctx = SpringApplication.run(
                com.virtualca.VirtualCaApplication.class,
                "--server.port=0",
                "--spring.datasource.url=" + jdbcUrl,
                "--spring.datasource.username=" + dbUser,
                "--spring.datasource.password=" + dbPass,
                "--spring.jpa.hibernate.ddl-auto=validate")) {

            OrganizationRepository orgRepo = ctx.getBean(OrganizationRepository.class);
            ChartOfAccountRepository coaRepo = ctx.getBean(ChartOfAccountRepository.class);
            JournalEntryLineRepository jelRepo = ctx.getBean(JournalEntryLineRepository.class);
            AccountingVoucherRepository voucherRepo = ctx.getBean(AccountingVoucherRepository.class);
            AuditLogRepository auditRepo = ctx.getBean(AuditLogRepository.class);
            DoubleEntryAccountingEngine accountingEngine = ctx.getBean(DoubleEntryAccountingEngine.class);
            BankAccountService bankService = ctx.getBean(BankAccountService.class);
            BankStatementService stmtService = ctx.getBean(BankStatementService.class);
            BankTransactionMatchingService matchingService = ctx.getBean(BankTransactionMatchingService.class);
            BankTransactionMatchRepository matchRepo = ctx.getBean(BankTransactionMatchRepository.class);
            AccountingPeriodRepository periodRepo = ctx.getBean(AccountingPeriodRepository.class);

            Organization orgA = createOrg(orgRepo, "Match Org A " + UUID.randomUUID().toString().substring(0, 6));
            final UUID orgAId = orgA.getId();

            Organization orgB = createOrg(orgRepo, "Match Org B " + UUID.randomUUID().toString().substring(0, 6));
            final UUID orgBId = orgB.getId();

            ChartOfAccount bankCoaA = new ChartOfAccount();
            bankCoaA.setOrganizationId(orgAId);
            bankCoaA.setAccountCode("1020-" + UUID.randomUUID().toString().substring(0, 4));
            bankCoaA.setAccountName("HDFC Current");
            bankCoaA.setAccountType(AccountType.ASSET);
            bankCoaA.setAccountSubtype("BANK");
            bankCoaA.setNormalBalance(NormalBalance.DEBIT);
            bankCoaA.setActive(true);
            bankCoaA = coaRepo.save(bankCoaA);

            ChartOfAccount salesCoaA = new ChartOfAccount();
            salesCoaA.setOrganizationId(orgAId);
            salesCoaA.setAccountCode("4010-" + UUID.randomUUID().toString().substring(0, 4));
            salesCoaA.setAccountName("Sales Revenue");
            salesCoaA.setAccountType(AccountType.REVENUE);
            salesCoaA.setNormalBalance(NormalBalance.CREDIT);
            salesCoaA.setActive(true);
            salesCoaA = coaRepo.save(salesCoaA);

            BankAccountCreateRequest baReq = new BankAccountCreateRequest();
            baReq.setLedgerAccountId(bankCoaA.getId());
            baReq.setAccountHolderName("Match Org A Pvt Ltd");
            baReq.setBankName("HDFC Bank");
            baReq.setAccountNumber("998877665544");
            baReq.setIfscCode("HDFC0001234");
            baReq.setAccountType(BankAccountType.CURRENT);
            baReq.setOpeningBalance(BigDecimal.ZERO);
            BankAccountResponse accountA = bankService.createBankAccount(orgAId, baReq, null, "ca@match.in");

            // Post 3 journal entries: JE1 (1000 Dr Bank), JE2 (600 Dr Bank), JE3 (400 Dr Bank)
            JournalEntryResponse je1 = postBankDebitEntry(accountingEngine, orgAId, bankCoaA.getId(), salesCoaA.getId(),
                    LocalDate.of(2026, 4, 10), "UTR-1000", "1000.0000");
            JournalEntryResponse je2 = postBankDebitEntry(accountingEngine, orgAId, bankCoaA.getId(), salesCoaA.getId(),
                    LocalDate.of(2026, 4, 11), "UTR-600", "600.0000");
            JournalEntryResponse je3 = postBankDebitEntry(accountingEngine, orgAId, bankCoaA.getId(), salesCoaA.getId(),
                    LocalDate.of(2026, 4, 12), "UTR-400", "400.0000");

            UUID line1Id = jelRepo.findByJournalEntryIdOrderByLineNumberAsc(je1.getId()).stream()
                    .filter(l -> l.getDebitAmount().compareTo(BigDecimal.ZERO) > 0).findFirst().orElseThrow().getId();
            UUID line2Id = jelRepo.findByJournalEntryIdOrderByLineNumberAsc(je2.getId()).stream()
                    .filter(l -> l.getDebitAmount().compareTo(BigDecimal.ZERO) > 0).findFirst().orElseThrow().getId();
            UUID line3Id = jelRepo.findByJournalEntryIdOrderByLineNumberAsc(je3.getId()).stream()
                    .filter(l -> l.getDebitAmount().compareTo(BigDecimal.ZERO) > 0).findFirst().orElseThrow().getId();

            // Import 3 bank statement CREDIT transactions: TX1 (1000), TX2 (500), TX3 (500)
            String csv = """
                    Date,Description,Debit,Credit,Reference
                    2026-04-10,NEFT Receipt 1000,,1000.00,UTR-1000
                    2026-04-11,NEFT Split A,,500.00,UTR-SPLIT-1
                    2026-04-12,NEFT Split B,,500.00,UTR-SPLIT-2
                    """;
            MockMultipartFile csvFile = new MockMultipartFile("file", "stmt.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
            stmtService.commitImport(orgAId, accountA.id(), csvFile, null, null, "ca@match.in");
            List<BankStatementTransactionResponse> txs = stmtService.listTransactions(
                    orgAId, accountA.id(), null, null, null, null, null, null, 0, 20).getContent();
            BankStatementTransactionResponse tx1000 = txs.stream().filter(t -> t.amount().compareTo(new BigDecimal("1000.0000")) == 0).findFirst().orElseThrow();
            List<BankStatementTransactionResponse> splitTxs = txs.stream().filter(t -> t.amount().compareTo(new BigDecimal("500.0000")) == 0).toList();
            BankStatementTransactionResponse tx500A = splitTxs.get(0);
            BankStatementTransactionResponse tx500B = splitTxs.get(1);

            // 1. Tenant-safe FK prevents cross-org match insert at DB level
            BankTransactionMatch crossOrg = new BankTransactionMatch();
            crossOrg.setOrganizationId(orgBId);
            crossOrg.setBankAccountId(accountA.id());
            crossOrg.setBankStatementTransactionId(tx1000.id());
            crossOrg.setJournalEntryId(je1.getId());
            crossOrg.setJournalEntryLineId(line1Id);
            crossOrg.setMatchedAmount(new BigDecimal("100.0000"));
            assertThrows(DataIntegrityViolationException.class, () -> matchRepo.saveAndFlush(crossOrg));

            // 2. Concurrent over-allocation test on TX1000 (5 threads each try to match 400 -> at most 2 succeed)
            ExecutorService pool = Executors.newFixedThreadPool(5);
            CountDownLatch ready = new CountDownLatch(5);
            CountDownLatch start = new CountDownLatch(1);
            AtomicInteger succeeded = new AtomicInteger(0);
            List<Future<?>> futures = new java.util.ArrayList<>();
            for (int i = 0; i < 5; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        matchingService.createMatches(orgAId, tx1000.id(), new BankMatchCreateRequest(List.of(
                                new BankMatchLineRequest(line1Id, new BigDecimal("400.0000"), BankMatchSource.MANUAL, "conc")
                        )), null, "conc@match.in");
                        succeeded.incrementAndGet();
                    } catch (Exception ignored) {
                    }
                }));
            }
            ready.await(5, TimeUnit.SECONDS);
            start.countDown();
            for (Future<?> f : futures) f.get(10, TimeUnit.SECONDS);
            pool.shutdown();

            assertEquals(2, succeeded.get(), "Only 2x400=800 can succeed against 1000 without over-allocating");
            assertEquals(0, new BigDecimal("800.0000").compareTo(
                    matchRepo.sumActiveMatchedForTransaction(orgAId, tx1000.id())));

            // 3. Reversal of JE1 is blocked while active match exists
            assertThrows(IllegalStateException.class, () ->
                    accountingEngine.reverseJournalEntry(orgAId, je1.getId(), "Try reverse", null, "ca@match.in"));

            // 4. Reverse both active matches on TX1000, verify history retained and JE1 reversal now succeeds
            List<BankTransactionMatchResponse> tx1Matches = matchingService.listMatchesForTransaction(orgAId, tx1000.id());
            assertEquals(2, tx1Matches.size());
            for (BankTransactionMatchResponse m : tx1Matches) {
                matchingService.reverseMatch(orgAId, m.getId(), new BankMatchReverseRequest("Reset"), null, "ca@match.in");
            }
            assertEquals(0, BigDecimal.ZERO.compareTo(matchRepo.sumActiveMatchedForTransaction(orgAId, tx1000.id())));
            assertEquals(2, matchingService.listMatchesForTransaction(orgAId, tx1000.id()).size(), "Reversed matches stay in history");
            assertNotNull(accountingEngine.reverseJournalEntry(orgAId, je1.getId(), "Now allowed", null, "ca@match.in"));

            // 5. Failed multi-line allocation rolls back completely (line2 valid 300, line3 exceeds 400 -> 500)
            assertThrows(IllegalArgumentException.class, () ->
                    matchingService.createMatches(orgAId, tx500A.id(), new BankMatchCreateRequest(List.of(
                            new BankMatchLineRequest(line2Id, new BigDecimal("200.0000"), BankMatchSource.MANUAL, "ok"),
                            new BankMatchLineRequest(line3Id, new BigDecimal("500.0000"), BankMatchSource.MANUAL, "too much")
                    )), null, "ca@match.in"));
            assertEquals(0, BigDecimal.ZERO.compareTo(matchRepo.sumActiveMatchedForJournalLine(orgAId, line2Id)));

            // 6. 1:N & N:1 matching: tx500A matches line2 (300) + line3 (200); tx500B matches line2 (300) + line3 (200)
            BigDecimal glBalanceBeforeMatching = coaRepo.findById(bankCoaA.getId()).orElseThrow().getCurrentBalance();
            matchingService.createMatches(orgAId, tx500A.id(), new BankMatchCreateRequest(List.of(
                    new BankMatchLineRequest(line2Id, new BigDecimal("300.0000"), BankMatchSource.MANUAL, "N:1 A"),
                    new BankMatchLineRequest(line3Id, new BigDecimal("200.0000"), BankMatchSource.MANUAL, "N:1 A")
            )), null, "ca@match.in");
            matchingService.createMatches(orgAId, tx500B.id(), new BankMatchCreateRequest(List.of(
                    new BankMatchLineRequest(line2Id, new BigDecimal("300.0000"), BankMatchSource.MANUAL, "N:1 B"),
                    new BankMatchLineRequest(line3Id, new BigDecimal("200.0000"), BankMatchSource.MANUAL, "N:1 B")
            )), null, "ca@match.in");

            assertEquals(0, new BigDecimal("600.0000").compareTo(matchRepo.sumActiveMatchedForJournalLine(orgAId, line2Id)));
            assertEquals(0, new BigDecimal("400.0000").compareTo(matchRepo.sumActiveMatchedForJournalLine(orgAId, line3Id)));

            // 7. Audit events created and no GL balance side effects from matching
            assertTrue(auditRepo.findAll().stream().anyMatch(a -> "BANK_TRANSACTION_MATCHED".equals(a.getEventType())));
            assertTrue(auditRepo.findAll().stream().anyMatch(a -> "BANK_TRANSACTION_UNMATCHED".equals(a.getEventType())));
            assertEquals(0, glBalanceBeforeMatching.compareTo(coaRepo.findById(bankCoaA.getId()).orElseThrow().getCurrentBalance()));
        }
    }

    private static Organization createOrg(OrganizationRepository repo, String name) {
        Organization o = new Organization();
        o.setBusinessName(name);
        o.setBusinessCategory("Retail");
        o.setCountry("India");
        o.setInterfaceLanguage("en");
        o.setCurrency("INR");
        return repo.saveAndFlush(o);
    }

    private JournalEntryResponse postBankDebitEntry(
            DoubleEntryAccountingEngine engine,
            UUID orgId,
            UUID bankAccountId,
            UUID salesAccountId,
            LocalDate date,
            String ref,
            String amountStr) {
        BigDecimal amt = new BigDecimal(amountStr);
        JournalEntryRequest req = new JournalEntryRequest();
        req.setEntryDate(date);
        req.setReferenceNumber(ref);
        req.setDescription("Receipt " + ref);
        req.setAutoPost(true);
        req.setLines(List.of(
                new JournalEntryLineRequest(bankAccountId, amt, BigDecimal.ZERO, "Bank debit " + ref),
                new JournalEntryLineRequest(salesAccountId, BigDecimal.ZERO, amt, "Sales credit " + ref)
        ));
        return engine.createJournalEntry(orgId, req, null, "ca@match.in");
    }
}
