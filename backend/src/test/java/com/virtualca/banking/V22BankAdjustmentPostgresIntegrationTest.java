package com.virtualca.banking;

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
 * Disposable PostgreSQL 17 integration test for Stage 10E Bank-Originated Accounting Adjustments (V22).
 */
class V22BankAdjustmentPostgresIntegrationTest {

    @Test
    void v22AdjustmentsPostingConcurrencyClosedPeriodReversalAndBrsStability_verifiedOnRealPostgres() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL Stage 10E test");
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
            FinancialYearRepository fyRepo = ctx.getBean(FinancialYearRepository.class);
            AccountingPeriodRepository periodRepo = ctx.getBean(AccountingPeriodRepository.class);
            JournalEntryLineRepository jelRepo = ctx.getBean(JournalEntryLineRepository.class);
            AuditLogRepository auditRepo = ctx.getBean(AuditLogRepository.class);
            BankAccountService bankService = ctx.getBean(BankAccountService.class);
            BankStatementService stmtService = ctx.getBean(BankStatementService.class);
            BankTransactionMatchingService matchingService = ctx.getBean(BankTransactionMatchingService.class);
            BankReconciliationService brsService = ctx.getBean(BankReconciliationService.class);
            BankAdjustmentService adjService = ctx.getBean(BankAdjustmentService.class);
            BankAdjustmentRepository adjRepo = ctx.getBean(BankAdjustmentRepository.class);

            Organization orgA = createOrg(orgRepo, "Adj Org A " + UUID.randomUUID().toString().substring(0, 6));
            Organization orgB = createOrg(orgRepo, "Adj Org B " + UUID.randomUUID().toString().substring(0, 6));
            UUID orgAId = orgA.getId();
            UUID orgBId = orgB.getId();

            // Closed period for March 2026
            FinancialYear fyClosed = new FinancialYear();
            fyClosed.setOrganizationId(orgAId);
            fyClosed.setName("FY 2025-26");
            fyClosed.setStartDate(LocalDate.of(2025, 4, 1));
            fyClosed.setEndDate(LocalDate.of(2026, 3, 31));
            fyClosed = fyRepo.saveAndFlush(fyClosed);

            AccountingPeriod closedPeriod = new AccountingPeriod();
            closedPeriod.setOrganizationId(orgAId);
            closedPeriod.setFinancialYearId(fyClosed.getId());
            closedPeriod.setPeriodNumber(12);
            closedPeriod.setPeriodName("Mar 2026");
            closedPeriod.setStartDate(LocalDate.of(2026, 3, 1));
            closedPeriod.setEndDate(LocalDate.of(2026, 3, 31));
            closedPeriod.setClosed(true);
            periodRepo.saveAndFlush(closedPeriod);

            ChartOfAccount bankCoa = new ChartOfAccount();
            bankCoa.setOrganizationId(orgAId);
            bankCoa.setAccountCode("1040-" + UUID.randomUUID().toString().substring(0, 4));
            bankCoa.setAccountName("Axis Bank");
            bankCoa.setAccountType(AccountType.ASSET);
            bankCoa.setAccountSubtype("BANK");
            bankCoa.setNormalBalance(NormalBalance.DEBIT);
            bankCoa.setOpeningBalance(new BigDecimal("1000.0000"));
            bankCoa.setCurrentBalance(new BigDecimal("1000.0000"));
            bankCoa.setActive(true);
            bankCoa = coaRepo.saveAndFlush(bankCoa);
            final UUID bankCoaId = bankCoa.getId();

            ChartOfAccount feeCoa = new ChartOfAccount();
            feeCoa.setOrganizationId(orgAId);
            feeCoa.setAccountCode("5040-" + UUID.randomUUID().toString().substring(0, 4));
            feeCoa.setAccountName("Bank Charges");
            feeCoa.setAccountType(AccountType.EXPENSE);
            feeCoa.setNormalBalance(NormalBalance.DEBIT);
            feeCoa.setActive(true);
            feeCoa = coaRepo.saveAndFlush(feeCoa);
            final UUID feeCoaId = feeCoa.getId();

            ChartOfAccount intCoa = new ChartOfAccount();
            intCoa.setOrganizationId(orgAId);
            intCoa.setAccountCode("4040-" + UUID.randomUUID().toString().substring(0, 4));
            intCoa.setAccountName("Bank Interest");
            intCoa.setAccountType(AccountType.REVENUE);
            intCoa.setNormalBalance(NormalBalance.CREDIT);
            intCoa.setActive(true);
            intCoa = coaRepo.saveAndFlush(intCoa);

            BankAccountCreateRequest baReq = new BankAccountCreateRequest();
            baReq.setLedgerAccountId(bankCoa.getId());
            baReq.setAccountHolderName("Adj Holder");
            baReq.setBankName("Axis Bank");
            baReq.setAccountNumber("776655443322");
            baReq.setIfscCode("UTIB0001234");
            baReq.setOpeningBalance(new BigDecimal("1000.0000"));
            BankAccountResponse accountA = bankService.createBankAccount(orgAId, baReq, null, "ca@adj.in");

            // Import 2 statement items: Fee 50.00 (DEBIT), Interest 25.00 (CREDIT)
            String csv = """
                    Date,Description,Debit,Credit,Reference,Balance
                    2026-04-20,Bank Charges,50.00,,CHG-1,950.00
                    2026-04-21,Quarterly Interest,,25.00,INT-1,975.00
                    """;
            stmtService.commitImport(orgAId, accountA.id(),
                    new MockMultipartFile("file", "adj.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)),
                    null, null, "ca@adj.in");

            List<BankStatementTransactionResponse> txs = stmtService.listTransactions(
                    orgAId, accountA.id(), null, null, null, null, null, null, 0, 10).getContent();
            BankStatementTransactionResponse feeTx = txs.stream().filter(t -> t.direction() == BankTransactionDirection.DEBIT).findFirst().orElseThrow();
            BankStatementTransactionResponse intTx = txs.stream().filter(t -> t.direction() == BankTransactionDirection.CREDIT).findFirst().orElseThrow();

            // 1. Closed period rejection
            BankAdjustmentCreateRequest closedReq = new BankAdjustmentCreateRequest();
            closedReq.setCategory(BankAdjustmentCategory.BANK_CHARGE);
            closedReq.setCounterpartAccountId(feeCoa.getId());
            closedReq.setTransactionDate(LocalDate.of(2026, 3, 15));
            closedReq.setAmount(new BigDecimal("50.00"));
            closedReq.setNarration("Closed period fee");
            assertThrows(IllegalStateException.class, () ->
                    adjService.postAdjustmentFromTransaction(orgAId, accountA.id(), feeTx.id(), closedReq, null, "ca@adj.in"));

            // 2. Concurrent posting attempts for the same feeTx (3 threads try to post 50 -> only 1 succeeds!)
            ExecutorService pool = Executors.newFixedThreadPool(3);
            CountDownLatch ready = new CountDownLatch(3);
            CountDownLatch start = new CountDownLatch(1);
            AtomicInteger postedCount = new AtomicInteger(0);
            List<Future<?>> futures = new java.util.ArrayList<>();
            for (int i = 0; i < 3; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        BankAdjustmentCreateRequest req = new BankAdjustmentCreateRequest();
                        req.setCategory(BankAdjustmentCategory.BANK_CHARGE);
                        req.setCounterpartAccountId(feeCoaId);
                        req.setAmount(new BigDecimal("50.00"));
                        req.setNarration("Bank fee");
                        adjService.postAdjustmentFromTransaction(orgAId, accountA.id(), feeTx.id(), req, null, "conc@adj.in");
                        postedCount.incrementAndGet();
                    } catch (Exception ignored) {
                    }
                }));
            }
            ready.await(5, TimeUnit.SECONDS);
            start.countDown();
            for (Future<?> f : futures) f.get(10, TimeUnit.SECONDS);
            pool.shutdown();
            assertEquals(1, postedCount.get(), "Exactly 1 concurrent adjustment post must succeed");

            // 3. Partial adjustment on intTx (10 out of 25, then remaining 15)
            BankAdjustmentCreateRequest intPart1 = new BankAdjustmentCreateRequest();
            intPart1.setCategory(BankAdjustmentCategory.BANK_INTEREST);
            intPart1.setCounterpartAccountId(intCoa.getId());
            intPart1.setAmount(new BigDecimal("10.00"));
            intPart1.setNarration("Interest part 1");
            BankAdjustmentResponse intAdj1 = adjService.postAdjustmentFromTransaction(
                    orgAId, accountA.id(), intTx.id(), intPart1, null, "ca@adj.in");

            // Cannot exceed remaining 15
            BankAdjustmentCreateRequest intOver = new BankAdjustmentCreateRequest();
            intOver.setCategory(BankAdjustmentCategory.BANK_INTEREST);
            intOver.setCounterpartAccountId(intCoa.getId());
            intOver.setAmount(new BigDecimal("20.00"));
            assertThrows(IllegalArgumentException.class, () ->
                    adjService.postAdjustmentFromTransaction(orgAId, accountA.id(), intTx.id(), intOver, null, "ca@adj.in"));

            BankAdjustmentCreateRequest intPart2 = new BankAdjustmentCreateRequest();
            intPart2.setCategory(BankAdjustmentCategory.BANK_INTEREST);
            intPart2.setCounterpartAccountId(intCoa.getId());
            intPart2.setAmount(new BigDecimal("15.00"));
            intPart2.setNarration("Interest part 2");
            adjService.postAdjustmentFromTransaction(orgAId, accountA.id(), intTx.id(), intPart2, null, "ca@adj.in");

            // Verify bank ledger balance = 1000 - 50 + 25 = 975.0000
            assertEquals(0, new BigDecimal("975.0000").compareTo(coaRepo.findById(bankCoa.getId()).orElseThrow().getCurrentBalance()));

            // 4. Tenant-safe FK prevents cross-org adjustment insert
            BankAdjustment crossOrg = new BankAdjustment();
            crossOrg.setOrganizationId(orgBId);
            crossOrg.setBankAccountId(accountA.id());
            crossOrg.setVoucherId(intAdj1.getVoucherId());
            crossOrg.setJournalEntryId(intAdj1.getJournalEntryId());
            crossOrg.setCategory(BankAdjustmentCategory.BANK_INTEREST);
            crossOrg.setDirection(BankTransactionDirection.CREDIT);
            crossOrg.setCounterpartAccountId(intCoa.getId());
            crossOrg.setTransactionDate(LocalDate.of(2026, 4, 21));
            crossOrg.setAmount(new BigDecimal("10.00"));
            crossOrg.setNarration("Cross org");
            assertThrows(DataIntegrityViolationException.class, () -> adjRepo.saveAndFlush(crossOrg));
            assertThrows(ResourceNotFoundException.class, () -> adjService.getAdjustment(orgBId, intAdj1.getId()));

            // 5. Finalize a BRS snapshot, then match & test reversal guard on adjustment
            BankReconciliationCreateRequest brsReq = new BankReconciliationCreateRequest();
            brsReq.setAsOfDate(LocalDate.of(2026, 4, 30));
            brsReq.setStatementClosingBalance(new BigDecimal("975.00"));
            BankReconciliationResponse draft = brsService.createDraft(orgAId, accountA.id(), brsReq, null, "ca@adj.in");
            BankReconciliationResponse finalized = brsService.finalizeReconciliation(orgAId, draft.getId(), null, null, "ca@adj.in");
            assertEquals(BankReconciliationStatus.FINALIZED, finalized.getStatus());

            // Match intAdj1's journal line -> reversal of intAdj1 must be blocked until unmatched!
            UUID intLineId = jelRepo.findByJournalEntryIdOrderByLineNumberAsc(intAdj1.getJournalEntryId()).stream()
                    .filter(l -> bankCoaId.equals(l.getAccountId())).findFirst().orElseThrow().getId();
            List<BankTransactionMatchResponse> matches = matchingService.createMatches(orgAId, intTx.id(),
                    new BankMatchCreateRequest(List.of(
                            new BankMatchLineRequest(intLineId, new BigDecimal("10.0000"), BankMatchSource.MANUAL, "Match adj")
                    )), null, "ca@adj.in");
            assertThrows(IllegalStateException.class, () ->
                    adjService.reverseAdjustment(orgAId, intAdj1.getId(), new BankAdjustmentReverseRequest("Blocked"), null, "ca@adj.in"));

            // Unmatch -> reversal now succeeds and finalized BRS snapshot stays intact!
            matchingService.reverseMatch(orgAId, matches.get(0).getId(), new BankMatchReverseRequest("Unmatch"), null, "ca@adj.in");
            BankAdjustmentResponse reversed = adjService.reverseAdjustment(
                    orgAId, intAdj1.getId(), new BankAdjustmentReverseRequest("Corrected"), null, "ca@adj.in");
            assertEquals(BankAdjustmentStatus.REVERSED, reversed.getStatus());
            assertEquals(BankReconciliationStatus.FINALIZED, brsService.getReconciliation(orgAId, finalized.getId()).getStatus());

            // 6. Audit logs
            assertTrue(auditRepo.findAll().stream().anyMatch(a -> "BANK_ADJUSTMENT_POSTED".equals(a.getEventType())));
            assertTrue(auditRepo.findAll().stream().anyMatch(a -> "BANK_ADJUSTMENT_REVERSED".equals(a.getEventType())));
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
}
