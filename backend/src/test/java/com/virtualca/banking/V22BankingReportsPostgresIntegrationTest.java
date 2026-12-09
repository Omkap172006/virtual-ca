package com.virtualca.banking;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.JournalEntryLineRequest;
import com.virtualca.dto.accounting.JournalEntryRequest;
import com.virtualca.dto.accounting.JournalEntryResponse;
import com.virtualca.dto.accounting.banking.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.Organization;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.accounting.*;
import com.virtualca.service.accounting.*;
import com.virtualca.service.accounting.AccountingExportService.ExportFormat;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Disposable PostgreSQL 17 integration test for Stage 10F Banking Reports & Exports.
 */
class V22BankingReportsPostgresIntegrationTest {

    @Test
    void bankingReportsAndExports_verifiedOnRealPostgres() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL Stage 10F test");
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
            DoubleEntryAccountingEngine engine = ctx.getBean(DoubleEntryAccountingEngine.class);
            BankAccountService bankService = ctx.getBean(BankAccountService.class);
            BankStatementService stmtService = ctx.getBean(BankStatementService.class);
            BankTransactionMatchingService matchingService = ctx.getBean(BankTransactionMatchingService.class);
            BankReconciliationService brsService = ctx.getBean(BankReconciliationService.class);
            BankAdjustmentService adjService = ctx.getBean(BankAdjustmentService.class);
            BankingReportService reportService = ctx.getBean(BankingReportService.class);
            BankingExportService exportService = ctx.getBean(BankingExportService.class);

            Organization orgA = createOrg(orgRepo, "Rep Org A " + UUID.randomUUID().toString().substring(0, 6));
            Organization orgB = createOrg(orgRepo, "Rep Org B " + UUID.randomUUID().toString().substring(0, 6));
            UUID orgAId = orgA.getId();
            UUID orgBId = orgB.getId();

            ChartOfAccount bankCoa = new ChartOfAccount();
            bankCoa.setOrganizationId(orgAId);
            bankCoa.setAccountCode("1050-" + UUID.randomUUID().toString().substring(0, 4));
            bankCoa.setAccountName("Kotak Bank");
            bankCoa.setAccountType(AccountType.ASSET);
            bankCoa.setAccountSubtype("BANK");
            bankCoa.setNormalBalance(NormalBalance.DEBIT);
            bankCoa.setOpeningBalance(new BigDecimal("1000.0000"));
            bankCoa.setCurrentBalance(new BigDecimal("1000.0000"));
            bankCoa.setActive(true);
            bankCoa = coaRepo.saveAndFlush(bankCoa);

            ChartOfAccount salesCoa = new ChartOfAccount();
            salesCoa.setOrganizationId(orgAId);
            salesCoa.setAccountCode("4050-" + UUID.randomUUID().toString().substring(0, 4));
            salesCoa.setAccountName("Sales");
            salesCoa.setAccountType(AccountType.REVENUE);
            salesCoa.setNormalBalance(NormalBalance.CREDIT);
            salesCoa.setActive(true);
            salesCoa = coaRepo.saveAndFlush(salesCoa);

            ChartOfAccount feeCoa = new ChartOfAccount();
            feeCoa.setOrganizationId(orgAId);
            feeCoa.setAccountCode("5050-" + UUID.randomUUID().toString().substring(0, 4));
            feeCoa.setAccountName("Charges");
            feeCoa.setAccountType(AccountType.EXPENSE);
            feeCoa.setNormalBalance(NormalBalance.DEBIT);
            feeCoa.setActive(true);
            feeCoa = coaRepo.saveAndFlush(feeCoa);

            BankAccountCreateRequest baReq = new BankAccountCreateRequest();
            baReq.setLedgerAccountId(bankCoa.getId());
            baReq.setAccountHolderName("Rep Holder");
            baReq.setBankName("Kotak Bank");
            baReq.setAccountNumber("665544332211");
            baReq.setIfscCode("KKBK0001234");
            baReq.setOpeningBalance(new BigDecimal("1000.0000"));
            BankAccountResponse accountA = bankService.createBankAccount(orgAId, baReq, null, "ca@rep.in");

            // March JE (+500) -> Opening balance for April = 1500
            postBankDebit(engine, orgAId, bankCoa.getId(), salesCoa.getId(), LocalDate.of(2026, 3, 20), "MAR-500", "500.0000");
            // April JE (+700)
            JournalEntryResponse aprJe = postBankDebit(engine, orgAId, bankCoa.getId(), salesCoa.getId(),
                    LocalDate.of(2026, 4, 10), "APR-700", "700.0000");
            UUID aprLineId = jelRepo.findByJournalEntryIdOrderByLineNumberAsc(aprJe.getId()).stream()
                    .filter(l -> l.getDebitAmount().compareTo(BigDecimal.ZERO) > 0).findFirst().orElseThrow().getId();

            // Import April statement: +700 (CREDIT) and -50 (DEBIT)
            String csv = """
                    Date,Description,Debit,Credit,Reference,Balance
                    2026-04-10,Receipt 700,,700.00,APR-700,2200.00
                    2026-04-15,Bank Fee,50.00,,FEE-50,2150.00
                    """;
            stmtService.commitImport(orgAId, accountA.id(),
                    new MockMultipartFile("file", "rep.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)),
                    null, null, "ca@rep.in");
            List<BankStatementTransactionResponse> txs = stmtService.listTransactions(
                    orgAId, accountA.id(), null, null, null, null, null, null, 0, 10).getContent();
            BankStatementTransactionResponse tx700 = txs.stream().filter(t -> t.direction() == BankTransactionDirection.CREDIT).findFirst().orElseThrow();
            BankStatementTransactionResponse txFee = txs.stream().filter(t -> t.direction() == BankTransactionDirection.DEBIT).findFirst().orElseThrow();

            // Match tx700
            List<BankTransactionMatchResponse> matches = matchingService.createMatches(orgAId, tx700.id(),
                    new BankMatchCreateRequest(List.of(
                            new BankMatchLineRequest(aprLineId, new BigDecimal("700.0000"), BankMatchSource.MANUAL, "Match")
                    )), null, "ca@rep.in");

            // Post fee adjustment (-50) & another manual adjustment (-20) then reverse the manual one
            BankAdjustmentCreateRequest feeReq = new BankAdjustmentCreateRequest();
            feeReq.setCategory(BankAdjustmentCategory.BANK_CHARGE);
            feeReq.setCounterpartAccountId(feeCoa.getId());
            feeReq.setAmount(new BigDecimal("50.00"));
            feeReq.setNarration("Fee 50");
            adjService.postAdjustmentFromTransaction(orgAId, accountA.id(), txFee.id(), feeReq, null, "ca@rep.in");

            BankAdjustmentCreateRequest manReq = new BankAdjustmentCreateRequest();
            manReq.setCategory(BankAdjustmentCategory.BANK_CHARGE);
            manReq.setCounterpartAccountId(feeCoa.getId());
            manReq.setTransactionDate(LocalDate.of(2026, 4, 16));
            manReq.setAmount(new BigDecimal("20.00"));
            manReq.setNarration("Manual fee 20");
            BankAdjustmentResponse manAdj = adjService.postManualAdjustment(orgAId, accountA.id(), manReq, null, "ca@rep.in");
            adjService.reverseAdjustment(orgAId, manAdj.getId(), new BankAdjustmentReverseRequest("Mistake"), null, "ca@rep.in");

            // 1. Verify Activity Report for April: Opening=1500, BookDr=700, BookCr=70 (50+20? Wait: reversal happened on LocalDate.now()!)
            BankAccountActivityReportResponse act = reportService.getBankAccountActivity(
                    orgAId, accountA.id(), LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30));
            assertEquals(0, new BigDecimal("1500.0000").compareTo(act.getOpeningBookBalance()));
            assertEquals(0, new BigDecimal("700.0000").compareTo(act.getBookDebits()));
            assertEquals(0, new BigDecimal("70.0000").compareTo(act.getBookCredits()));
            assertEquals(0, new BigDecimal("2130.0000").compareTo(act.getClosingBookBalance()));
            assertEquals(2L, act.getStatementTransactionCount());
            assertEquals(0, new BigDecimal("700.0000").compareTo(act.getMatchedStatementAmount()));

            // 2. Finalize BRS, then reverse match -> BRS report still displays stored snapshot!
            BankReconciliationCreateRequest brsReq = new BankReconciliationCreateRequest();
            brsReq.setAsOfDate(LocalDate.of(2026, 4, 30));
            brsReq.setStatementClosingBalance(new BigDecimal("2150.00"));
            BankReconciliationResponse draft = brsService.createDraft(orgAId, accountA.id(), brsReq, null, "ca@rep.in");
            BankReconciliationResponse finalized = brsService.finalizeReconciliation(
                    orgAId, draft.getId(), new BankReconciliationFinalizeRequest("Confirmed test diff", true), null, "ca@rep.in");
            matchingService.reverseMatch(orgAId, matches.get(0).getId(), new BankMatchReverseRequest("Later"), null, "ca@rep.in");
            BankReconciliationResponse brsReport = reportService.getReconciliationDetailReport(orgAId, finalized.getId());
            assertEquals(0, new BigDecimal("700.0000").compareTo(brsReport.getMatchedAmountTotal()));

            // 3. Adjustment report distinguishes POSTED vs REVERSED
            PaginatedResponse<BankAdjustmentResponse> postedOnly = reportService.getAdjustmentHistoryReport(
                    orgAId, accountA.id(), BankAdjustmentStatus.POSTED, null, null, null, 0, 10);
            assertEquals(1, postedOnly.getTotalElements());
            PaginatedResponse<BankAdjustmentResponse> reversedOnly = reportService.getAdjustmentHistoryReport(
                    orgAId, accountA.id(), BankAdjustmentStatus.REVERSED, null, null, null, 0, 10);
            assertEquals(1, reversedOnly.getTotalElements());

            // 4. Cross-tenant report rejected
            assertThrows(ResourceNotFoundException.class, () ->
                    reportService.getBankAccountActivity(orgBId, accountA.id(), LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30)));

            // 5. CSV, XLSX, PDF exports succeed
            byte[] csvBytes = exportService.exportActivityReport(orgAId, accountA.id(), LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30), ExportFormat.CSV);
            assertTrue(new String(csvBytes, StandardCharsets.UTF_8).contains("Kotak Bank"));
            byte[] xlsxBytes = exportService.exportAdjustmentHistory(orgAId, accountA.id(), BankAdjustmentStatus.POSTED, null, null, null, ExportFormat.XLSX);
            try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsxBytes))) {
                assertTrue(wb.getSheetAt(0).getLastRowNum() >= 4);
            }
            byte[] pdfBytes = exportService.exportReconciliationDetail(orgAId, finalized.getId(), ExportFormat.PDF);
            assertTrue(new String(pdfBytes, 0, 4, StandardCharsets.US_ASCII).startsWith("%PDF"));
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
        return engine.createJournalEntry(orgId, req, null, "ca@rep.in");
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
