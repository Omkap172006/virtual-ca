package com.virtualca.banking;

import com.virtualca.dto.accounting.JournalEntryLineRequest;
import com.virtualca.dto.accounting.JournalEntryRequest;
import com.virtualca.dto.accounting.JournalEntryResponse;
import com.virtualca.dto.accounting.banking.*;
import com.virtualca.exception.ResourceNotFoundException;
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

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Stage 10G — Comprehensive Banking Concurrency, Security & PostgreSQL 17 Hardening Integration Test.
 */
class V22BankingStage10GHardeningPostgresIntegrationTest {

    @Test
    void stage10g_concurrentAccountsMatchingVsReversalIdempotencyAndCrossTenantIsolation_verifiedOnRealPostgres() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL Stage 10G test");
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
            JournalEntryRepository jeRepo = ctx.getBean(JournalEntryRepository.class);
            AuditLogRepository auditRepo = ctx.getBean(AuditLogRepository.class);
            DoubleEntryAccountingEngine engine = ctx.getBean(DoubleEntryAccountingEngine.class);
            BankAccountService bankService = ctx.getBean(BankAccountService.class);
            BankStatementService stmtService = ctx.getBean(BankStatementService.class);
            BankTransactionMatchingService matchingService = ctx.getBean(BankTransactionMatchingService.class);
            BankTransactionMatchRepository matchRepo = ctx.getBean(BankTransactionMatchRepository.class);
            BankAdjustmentService adjService = ctx.getBean(BankAdjustmentService.class);

            Organization orgA = createOrg(orgRepo, "10G Org A " + UUID.randomUUID().toString().substring(0, 6));
            Organization orgB = createOrg(orgRepo, "10G Org B " + UUID.randomUUID().toString().substring(0, 6));
            UUID orgAId = orgA.getId();
            UUID orgBId = orgB.getId();

            ChartOfAccount bankCoa = new ChartOfAccount();
            bankCoa.setOrganizationId(orgAId);
            bankCoa.setAccountCode("1090-" + UUID.randomUUID().toString().substring(0, 4));
            bankCoa.setAccountName("10G Bank");
            bankCoa.setAccountType(AccountType.ASSET);
            bankCoa.setAccountSubtype("BANK");
            bankCoa.setNormalBalance(NormalBalance.DEBIT);
            bankCoa.setOpeningBalance(new BigDecimal("1000.0000"));
            bankCoa.setCurrentBalance(new BigDecimal("1000.0000"));
            bankCoa.setActive(true);
            bankCoa = coaRepo.saveAndFlush(bankCoa);
            final UUID bankCoaId = bankCoa.getId();

            ChartOfAccount salesCoa = new ChartOfAccount();
            salesCoa.setOrganizationId(orgAId);
            salesCoa.setAccountCode("4090-" + UUID.randomUUID().toString().substring(0, 4));
            salesCoa.setAccountName("10G Sales");
            salesCoa.setAccountType(AccountType.REVENUE);
            salesCoa.setNormalBalance(NormalBalance.CREDIT);
            salesCoa.setActive(true);
            salesCoa = coaRepo.saveAndFlush(salesCoa);

            ChartOfAccount feeCoa = new ChartOfAccount();
            feeCoa.setOrganizationId(orgAId);
            feeCoa.setAccountCode("5090-" + UUID.randomUUID().toString().substring(0, 4));
            feeCoa.setAccountName("10G Charges");
            feeCoa.setAccountType(AccountType.EXPENSE);
            feeCoa.setNormalBalance(NormalBalance.DEBIT);
            feeCoa.setActive(true);
            feeCoa = coaRepo.saveAndFlush(feeCoa);

            // 1. Concurrent duplicate bank account creation for the same COA ledger -> only 1 succeeds!
            ExecutorService pool = Executors.newFixedThreadPool(3);
            CountDownLatch ready1 = new CountDownLatch(3);
            CountDownLatch start1 = new CountDownLatch(1);
            AtomicInteger createdAccCount = new AtomicInteger(0);
            List<Future<?>> f1 = new java.util.ArrayList<>();
            for (int i = 0; i < 3; i++) {
                final int idx = i;
                f1.add(pool.submit(() -> {
                    ready1.countDown();
                    try {
                        start1.await();
                        BankAccountCreateRequest req = new BankAccountCreateRequest();
                        req.setLedgerAccountId(bankCoaId);
                        req.setAccountHolderName("10G Holder");
                        req.setBankName("HDFC Bank " + idx);
                        req.setAccountNumber("11223344556" + idx);
                        req.setIfscCode("HDFC0001234");
                        req.setDefault(true);
                        bankService.createBankAccount(orgAId, req, null, "10g@test.in");
                        createdAccCount.incrementAndGet();
                    } catch (Exception ignored) {
                    }
                }));
            }
            ready1.await(5, TimeUnit.SECONDS);
            start1.countDown();
            for (Future<?> f : f1) f.get(10, TimeUnit.SECONDS);
            assertEquals(1, createdAccCount.get(), "Only 1 concurrent bank account for same COA ledger may succeed");

            BankAccountResponse accountA = bankService.listBankAccounts(orgAId, true).get(0);

            // 2. Concurrent matching vs journal entry reversal race!
            JournalEntryResponse raceJe = postBankDebit(engine, orgAId, bankCoaId, salesCoa.getId(),
                    LocalDate.of(2026, 4, 15), "RACE-1", "500.0000");
            UUID raceLineId = jelRepo.findByJournalEntryIdOrderByLineNumberAsc(raceJe.getId()).stream()
                    .filter(l -> l.getDebitAmount().compareTo(BigDecimal.ZERO) > 0).findFirst().orElseThrow().getId();

            String csv = """
                    Date,Description,Debit,Credit,Reference
                    2026-04-15,Race Receipt,,500.00,RACE-1
                    2026-04-16,Idem Fee,75.00,,IDEM-1
                    """;
            stmtService.commitImport(orgAId, accountA.id(),
                    new org.springframework.mock.web.MockMultipartFile("file", "10g.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)),
                    null, null, "10g@test.in");
            List<BankStatementTransactionResponse> txs = stmtService.listTransactions(
                    orgAId, accountA.id(), null, null, null, null, null, null, 0, 10).getContent();
            BankStatementTransactionResponse raceTx = txs.stream().filter(t -> t.direction() == BankTransactionDirection.CREDIT).findFirst().orElseThrow();
            BankStatementTransactionResponse idemTx = txs.stream().filter(t -> t.direction() == BankTransactionDirection.DEBIT).findFirst().orElseThrow();

            CountDownLatch ready2 = new CountDownLatch(2);
            CountDownLatch start2 = new CountDownLatch(1);
            AtomicInteger matchWon = new AtomicInteger(0);
            AtomicInteger revWon = new AtomicInteger(0);
            Future<?> mf = pool.submit(() -> {
                ready2.countDown();
                try {
                    start2.await();
                    matchingService.createMatches(orgAId, raceTx.id(), new BankMatchCreateRequest(List.of(
                            new BankMatchLineRequest(raceLineId, new BigDecimal("500.0000"), BankMatchSource.MANUAL, "Race")
                    )), null, "10g@test.in");
                    matchWon.incrementAndGet();
                } catch (Exception ignored) {
                }
            });
            Future<?> rf = pool.submit(() -> {
                ready2.countDown();
                try {
                    start2.await();
                    engine.reverseJournalEntry(orgAId, raceJe.getId(), "Race reverse", null, "10g@test.in");
                    revWon.incrementAndGet();
                } catch (Exception ignored) {
                }
            });
            ready2.await(5, TimeUnit.SECONDS);
            start2.countDown();
            mf.get(10, TimeUnit.SECONDS);
            rf.get(10, TimeUnit.SECONDS);
            pool.shutdown();

            // Exactly one of matching or reversal must win — never both!
            assertEquals(1, matchWon.get() + revWon.get(), "Matching and reversal must serialize; never both succeed");
            if (matchWon.get() == 1) {
                assertEquals(JournalEntryStatus.POSTED, jeRepo.findById(raceJe.getId()).orElseThrow().getStatus());
                assertTrue(matchRepo.existsByOrganizationIdAndJournalEntryIdAndStatus(orgAId, raceJe.getId(), BankMatchStatus.ACTIVE));
            } else {
                assertEquals(JournalEntryStatus.REVERSED, jeRepo.findById(raceJe.getId()).orElseThrow().getStatus());
                assertFalse(matchRepo.existsByOrganizationIdAndJournalEntryIdAndStatus(orgAId, raceJe.getId(), BankMatchStatus.ACTIVE));
            }

            // 3. Idempotency under retries for bank adjustment
            String idemKey = "idem-10g-" + UUID.randomUUID();
            BankAdjustmentCreateRequest idemReq = new BankAdjustmentCreateRequest();
            idemReq.setCategory(BankAdjustmentCategory.BANK_CHARGE);
            idemReq.setCounterpartAccountId(feeCoa.getId());
            idemReq.setAmount(new BigDecimal("75.00"));
            idemReq.setNarration("Idempotent charge");
            idemReq.setIdempotencyKey(idemKey);
            BankAdjustmentResponse adj1 = adjService.postAdjustmentFromTransaction(orgAId, accountA.id(), idemTx.id(), idemReq, null, "10g@test.in");
            BankAdjustmentResponse adj2 = adjService.postAdjustmentFromTransaction(orgAId, accountA.id(), idemTx.id(), idemReq, null, "10g@test.in");
            assertEquals(adj1.getId(), adj2.getId(), "Idempotent retry must return the same adjustment");
            assertEquals(adj1.getVoucherId(), adj2.getVoucherId());

            // 4. Cross-tenant isolation across all major Stage 10 services
            assertThrows(ResourceNotFoundException.class, () -> bankService.getBankAccount(orgBId, accountA.id()));
            assertThrows(ResourceNotFoundException.class, () -> stmtService.getTransaction(orgBId, raceTx.id()));
            assertThrows(ResourceNotFoundException.class, () -> matchingService.listMatchesForTransaction(orgBId, raceTx.id()));
            assertThrows(ResourceNotFoundException.class, () -> adjService.getAdjustment(orgBId, adj1.getId()));

            // 5. Audit events recorded
            assertTrue(auditRepo.findAll().stream().anyMatch(a -> "BANK_ACCOUNT_CREATED".equals(a.getEventType())));
            assertTrue(auditRepo.findAll().stream().anyMatch(a -> "BANK_ADJUSTMENT_POSTED".equals(a.getEventType())));
        }
    }

    private JournalEntryResponse postBankDebit(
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
        return engine.createJournalEntry(orgId, req, null, "10g@test.in");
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
}
