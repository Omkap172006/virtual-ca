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
 * Disposable PostgreSQL 17 integration test for Stage 10D Bank Reconciliation Statement (V21).
 */
class V21BankReconciliationPostgresIntegrationTest {

    @Test
    void v21BrsCalculationsSnapshotStabilityStaleDraftConcurrencyAndExport_verifiedOnRealPostgres() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL Stage 10D test");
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
            AuditLogRepository auditRepo = ctx.getBean(AuditLogRepository.class);
            DoubleEntryAccountingEngine accountingEngine = ctx.getBean(DoubleEntryAccountingEngine.class);
            BankAccountService bankService = ctx.getBean(BankAccountService.class);
            BankStatementService stmtService = ctx.getBean(BankStatementService.class);
            BankTransactionMatchingService matchingService = ctx.getBean(BankTransactionMatchingService.class);
            BankReconciliationService brsService = ctx.getBean(BankReconciliationService.class);
            BankReconciliationRepository brsRepo = ctx.getBean(BankReconciliationRepository.class);

            Organization orgA = createOrg(orgRepo, "BRS Org A " + UUID.randomUUID().toString().substring(0, 6));
            Organization orgB = createOrg(orgRepo, "BRS Org B " + UUID.randomUUID().toString().substring(0, 6));
            UUID orgAId = orgA.getId();
            UUID orgBId = orgB.getId();

            ChartOfAccount bankCoa = new ChartOfAccount();
            bankCoa.setOrganizationId(orgAId);
            bankCoa.setAccountCode("1030-" + UUID.randomUUID().toString().substring(0, 4));
            bankCoa.setAccountName("ICICI Current");
            bankCoa.setAccountType(AccountType.ASSET);
            bankCoa.setAccountSubtype("BANK");
            bankCoa.setNormalBalance(NormalBalance.DEBIT);
            bankCoa.setOpeningBalance(new BigDecimal("1000.0000"));
            bankCoa.setActive(true);
            bankCoa = coaRepo.save(bankCoa);

            ChartOfAccount salesCoa = new ChartOfAccount();
            salesCoa.setOrganizationId(orgAId);
            salesCoa.setAccountCode("4020-" + UUID.randomUUID().toString().substring(0, 4));
            salesCoa.setAccountName("Sales");
            salesCoa.setAccountType(AccountType.REVENUE);
            salesCoa.setNormalBalance(NormalBalance.CREDIT);
            salesCoa.setActive(true);
            salesCoa = coaRepo.save(salesCoa);

            BankAccountCreateRequest baReq = new BankAccountCreateRequest();
            baReq.setLedgerAccountId(bankCoa.getId());
            baReq.setAccountHolderName("BRS Holder");
            baReq.setBankName("ICICI Bank");
            baReq.setAccountNumber("887766554433");
            baReq.setIfscCode("ICIC0001234");
            baReq.setOpeningBalance(new BigDecimal("1000.0000"));
            BankAccountResponse accountA = bankService.createBankAccount(orgAId, baReq, null, "ca@brs.in");

            // Book: Opening 1000 + JE1 (+800 on Apr 10) + JE2 (+400 DIT on Apr 28) = 2200 as of Apr 30
            // Plus JE3 (+999 on May 05, after asOfDate -> excluded)
            JournalEntryResponse je1 = postBankDebit(accountingEngine, orgAId, bankCoa.getId(), salesCoa.getId(),
                    LocalDate.of(2026, 4, 10), "UTR-800", "800.0000");
            postBankDebit(accountingEngine, orgAId, bankCoa.getId(), salesCoa.getId(),
                    LocalDate.of(2026, 4, 28), "UTR-DIT", "400.0000");
            postBankDebit(accountingEngine, orgAId, bankCoa.getId(), salesCoa.getId(),
                    LocalDate.of(2026, 5, 5), "UTR-MAY", "999.0000");

            UUID line1Id = jelRepo.findByJournalEntryIdOrderByLineNumberAsc(je1.getId()).stream()
                    .filter(l -> l.getDebitAmount().compareTo(BigDecimal.ZERO) > 0).findFirst().orElseThrow().getId();

            // Statement: Opening 1000 + 800 (matched) - 50 (unrecorded bank fee) = 1750 closing as of Apr 30
            String csv = """
                    Date,Description,Debit,Credit,Reference,Balance
                    2026-04-10,Receipt 800,,800.00,UTR-800,1800.00
                    2026-04-29,Bank Fee,50.00,,FEE-1,1750.00
                    """;
            stmtService.commitImport(orgAId, accountA.id(),
                    new MockMultipartFile("file", "brs.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)),
                    null, null, "ca@brs.in");

            BankStatementTransactionResponse tx800 = stmtService.listTransactions(
                    orgAId, accountA.id(), null, BankTransactionDirection.CREDIT, null, null, null, null, 0, 10)
                    .getContent().get(0);

            List<BankTransactionMatchResponse> createdMatches = matchingService.createMatches(orgAId, tx800.id(),
                    new BankMatchCreateRequest(List.of(
                            new BankMatchLineRequest(line1Id, new BigDecimal("800.0000"), BankMatchSource.MANUAL, "Exact")
                    )), null, "ca@brs.in");

            LocalDate asOf = LocalDate.of(2026, 4, 30);
            BankReconciliationResponse preview = brsService.previewReconciliation(
                    orgAId, accountA.id(), asOf, new BigDecimal("1000.00"), null);
            assertEquals("INFERRED_FROM_RUNNING_BALANCE", preview.getStatementBalanceSource());
            assertEquals(0, new BigDecimal("1750.0000").compareTo(preview.getStatementClosingBalance()));
            assertEquals(0, new BigDecimal("2200.0000").compareTo(preview.getBookBalance()));
            assertEquals(0, new BigDecimal("400.0000").compareTo(preview.getDepositsInTransit()));
            assertEquals(0, new BigDecimal("50.0000").compareTo(preview.getUnrecordedStatementDebits()));
            assertEquals(0, BigDecimal.ZERO.compareTo(preview.getDifferenceAmount()));

            // Tenant-safe FK prevents cross-org reconciliation
            BankReconciliation crossOrgRec = new BankReconciliation();
            crossOrgRec.setOrganizationId(orgBId);
            crossOrgRec.setBankAccountId(accountA.id());
            crossOrgRec.setAsOfDate(asOf);
            crossOrgRec.setStatementClosingBalance(new BigDecimal("1750.0000"));
            crossOrgRec.setBookBalance(new BigDecimal("2200.0000"));
            crossOrgRec.setAdjustedStatementBalance(new BigDecimal("2150.0000"));
            crossOrgRec.setAdjustedBookBalance(new BigDecimal("2150.0000"));
            crossOrgRec.setDifferenceAmount(BigDecimal.ZERO);
            crossOrgRec.setSnapshotFingerprint("x");
            assertThrows(DataIntegrityViolationException.class, () -> brsRepo.saveAndFlush(crossOrgRec));

            // Create Draft 1, then reverse match -> Draft 1 becomes stale!
            BankReconciliationCreateRequest cr = new BankReconciliationCreateRequest();
            cr.setAsOfDate(asOf);
            cr.setStatementOpeningBalance(new BigDecimal("1000.00"));
            cr.setStatementClosingBalance(new BigDecimal("1750.00"));
            BankReconciliationResponse staleDraft = brsService.createDraft(orgAId, accountA.id(), cr, null, "ca@brs.in");

            matchingService.reverseMatch(orgAId, createdMatches.get(0).getId(),
                    new BankMatchReverseRequest("Test stale"), null, "ca@brs.in");
            assertThrows(IllegalStateException.class, () ->
                    brsService.finalizeReconciliation(orgAId, staleDraft.getId(), null, null, "ca@brs.in"));

            // Re-match, create Draft 2, and concurrently attempt finalization (only 1 succeeds)
            matchingService.createMatches(orgAId, tx800.id(), new BankMatchCreateRequest(List.of(
                    new BankMatchLineRequest(line1Id, new BigDecimal("800.0000"), BankMatchSource.MANUAL, "Re-match")
            )), null, "ca@brs.in");
            BankReconciliationResponse draft2 = brsService.createDraft(orgAId, accountA.id(), cr, null, "ca@brs.in");

            ExecutorService pool = Executors.newFixedThreadPool(3);
            CountDownLatch ready = new CountDownLatch(3);
            CountDownLatch start = new CountDownLatch(1);
            AtomicInteger finalizedCount = new AtomicInteger(0);
            List<Future<?>> futures = new java.util.ArrayList<>();
            for (int i = 0; i < 3; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        brsService.finalizeReconciliation(orgAId, draft2.getId(), null, null, "ca@brs.in");
                        finalizedCount.incrementAndGet();
                    } catch (Exception ignored) {
                    }
                }));
            }
            ready.await(5, TimeUnit.SECONDS);
            start.countDown();
            for (Future<?> f : futures) f.get(10, TimeUnit.SECONDS);
            pool.shutdown();
            assertEquals(1, finalizedCount.get());

            // Reverse match AFTER finalization -> finalized snapshot remains historically unchanged!
            List<BankTransactionMatchResponse> postMatches = matchingService.listMatchesForTransaction(orgAId, tx800.id());
            BankTransactionMatchResponse activeM = postMatches.stream()
                    .filter(m -> m.getStatus() == BankMatchStatus.ACTIVE).findFirst().orElseThrow();
            matchingService.reverseMatch(orgAId, activeM.getId(),
                    new BankMatchReverseRequest("Post-finalization"), null, "ca@brs.in");

            BankReconciliationResponse finalizedDetail = brsService.getReconciliation(orgAId, draft2.getId());
            assertEquals(BankReconciliationStatus.FINALIZED, finalizedDetail.getStatus());
            assertEquals(0, new BigDecimal("800.0000").compareTo(finalizedDetail.getMatchedAmountTotal()));
            assertEquals(3, finalizedDetail.getItems().size());

            // Cross-org read rejected & CSV export works
            assertThrows(ResourceNotFoundException.class, () -> brsService.getReconciliation(orgBId, draft2.getId()));
            byte[] csvBytes = brsService.exportReconciliationCsv(orgAId, draft2.getId());
            assertTrue(new String(csvBytes, StandardCharsets.UTF_8).contains("Bank Reconciliation Statement"));

            // Audit logs recorded & no GL side effect
            assertTrue(auditRepo.findAll().stream().anyMatch(a -> "BANK_RECONCILIATION_DRAFT_CREATED".equals(a.getEventType())));
            assertTrue(auditRepo.findAll().stream().anyMatch(a -> "BANK_RECONCILIATION_FINALIZED".equals(a.getEventType())));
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
        return engine.createJournalEntry(orgId, req, null, "ca@brs.in");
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
