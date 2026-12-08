package com.virtualca.settlement;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.SupplierRequest;
import com.virtualca.dto.accounting.SupplierResponse;
import com.virtualca.dto.accounting.arap.*;
import com.virtualca.model.Organization;
import com.virtualca.model.accounting.*;
import com.virtualca.model.gst.*;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.accounting.*;
import com.virtualca.repository.gst.GstDocumentRepository;
import com.virtualca.service.accounting.AccountingExportService.ExportFormat;
import com.virtualca.service.accounting.ArApExportService;
import com.virtualca.service.accounting.ArApReportService;
import com.virtualca.service.accounting.ArApSettlementService;
import com.virtualca.service.accounting.CustomerSupplierService;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Disposable PostgreSQL 17 integration test for Stage 9C AR/AP Aging, Outstanding Reports & MSME Tracking.
 */
class ArApReportPostgresIntegrationTest {

    @Test
    void agingBucketsBoundariesAsOfDateRcmMsmeAndIsolation_verifiedOnRealPostgres() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL Stage 9C test");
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
            FinancialYearRepository fyRepo = ctx.getBean(FinancialYearRepository.class);
            AccountingPeriodRepository periodRepo = ctx.getBean(AccountingPeriodRepository.class);
            CustomerRepository custRepo = ctx.getBean(CustomerRepository.class);
            SupplierRepository suppRepo = ctx.getBean(SupplierRepository.class);
            AccountingVoucherRepository voucherRepo = ctx.getBean(AccountingVoucherRepository.class);
            GstDocumentRepository docRepo = ctx.getBean(GstDocumentRepository.class);
            ArApSettlementService settlementService = ctx.getBean(ArApSettlementService.class);
            ArApReportService reportService = ctx.getBean(ArApReportService.class);
            ArApExportService exportService = ctx.getBean(ArApExportService.class);

            LocalDate asOf = LocalDate.of(2026, 6, 30);

            Organization orgA = createOrg(orgRepo, "9C Org A");
            Organization orgB = createOrg(orgRepo, "9C Org B");
            setupOpenPeriod(fyRepo, periodRepo, orgA.getId(), LocalDate.of(2026, 4, 1), LocalDate.of(2027, 3, 31));
            setupOpenPeriod(fyRepo, periodRepo, orgB.getId(), LocalDate.of(2026, 4, 1), LocalDate.of(2027, 3, 31));

            Customer custA = custRepo.saveAndFlush(Customer.builder()
                    .organizationId(orgA.getId()).customerCode("C-A").name("Alpha Traders").build());
            Customer custB = custRepo.saveAndFlush(Customer.builder()
                    .organizationId(orgB.getId()).customerCode("C-B").name("Beta OrgB").build());

            Supplier msmeSupp = Supplier.builder()
                    .organizationId(orgA.getId()).supplierCode("S-MSME").name("Micro Parts").build();
            msmeSupp.setMsme(true);
            msmeSupp.setMsmeUdyamNumber("UDYAM-MH-01-9999999");
            msmeSupp = suppRepo.saveAndFlush(msmeSupp);

            Supplier nonMsmeSupp = Supplier.builder()
                    .organizationId(orgA.getId()).supplierCode("S-STD").name("Standard Steel").build();
            nonMsmeSupp.setMsme(false);
            nonMsmeSupp = suppRepo.saveAndFlush(nonMsmeSupp);

            // Customer A Invoices covering all 5 buckets + boundary conditions + null dueDate fallback + partial/full/reversed
            // 1. Due today (asOf) -> CURRENT (1000.0000)
            GstDocument invDueToday = savePostedDoc(docRepo, orgA.getId(), GstDocumentType.SALES_INVOICE, "INV-CURR",
                    LocalDate.of(2026, 6, 1), asOf, GstPartyType.CUSTOMER, custA.getId(), custA.getName(),
                    false, "1000.0000", "1000.0000");

            // 2. Null dueDate, docDate = asOf - 15 -> 15 days overdue (1-30 bucket), partially settled by 300 on 2026-06-20 -> 700.0000
            GstDocument inv1To30 = savePostedDoc(docRepo, orgA.getId(), GstDocumentType.SALES_INVOICE, "INV-1-30",
                    asOf.minusDays(15), null, GstPartyType.CUSTOMER, custA.getId(), custA.getName(),
                    false, "1000.0000", "1000.0000");

            // 3. Sales Debit Note, dueDate = asOf - 45 -> 31-60 bucket (500.0000)
            savePostedDoc(docRepo, orgA.getId(), GstDocumentType.SALES_DEBIT_NOTE, "SDN-31-60",
                    LocalDate.of(2026, 4, 1), asOf.minusDays(45), GstPartyType.CUSTOMER, custA.getId(), custA.getName(),
                    false, "500.0000", "500.0000");

            // 4. DueDate = asOf - 90 -> exact boundary 61-90 bucket (400.0000)
            savePostedDoc(docRepo, orgA.getId(), GstDocumentType.SALES_INVOICE, "INV-61-90",
                    LocalDate.of(2026, 3, 1), asOf.minusDays(90), GstPartyType.CUSTOMER, custA.getId(), custA.getName(),
                    false, "400.0000", "400.0000");

            // 5. DueDate = asOf - 91 -> 90+ bucket (300.0000)
            savePostedDoc(docRepo, orgA.getId(), GstDocumentType.SALES_INVOICE, "INV-90PLUS",
                    LocalDate.of(2026, 3, 1), asOf.minusDays(91), GstPartyType.CUSTOMER, custA.getId(), custA.getName(),
                    false, "300.0000", "300.0000");

            // 6. Fully settled invoice -> excluded from outstanding
            GstDocument invFullPaid = savePostedDoc(docRepo, orgA.getId(), GstDocumentType.SALES_INVOICE, "INV-FULL",
                    LocalDate.of(2026, 5, 1), asOf.minusDays(10), GstPartyType.CUSTOMER, custA.getId(), custA.getName(),
                    false, "200.0000", "200.0000");

            // 7. Reversed invoice -> excluded
            GstDocument invRev = savePostedDoc(docRepo, orgA.getId(), GstDocumentType.SALES_INVOICE, "INV-REV",
                    LocalDate.of(2026, 5, 1), asOf.minusDays(10), GstPartyType.CUSTOMER, custA.getId(), custA.getName(),
                    false, "999.0000", "999.0000");
            invRev.setStatus(GstDocumentStatus.REVERSED);
            docRepo.saveAndFlush(invRev);

            // 8. Credit Note -> must NOT appear as target outstanding
            savePostedDoc(docRepo, orgA.getId(), GstDocumentType.SALES_CREDIT_NOTE, "SCN-1",
                    LocalDate.of(2026, 5, 1), asOf.minusDays(10), GstPartyType.CUSTOMER, custA.getId(), custA.getName(),
                    false, "250.0000", "250.0000");

            // 9. Customer Receipt with unallocated advance (2000 total, 300 partial on inv1To30, 200 full on invFullPaid, 100 reversed, 250 future allocation after asOf)
            AccountingVoucher receipt = new AccountingVoucher();
            receipt.setOrganizationId(orgA.getId());
            receipt.setVoucherNumber("RV-9C-1");
            receipt.setVoucherType(VoucherType.RECEIPT);
            receipt.setVoucherDate(LocalDate.of(2026, 6, 15));
            receipt.setCustomerId(custA.getId());
            receipt.setAmount(new BigDecimal("2000.0000"));
            receipt.setStatus("POSTED");
            receipt = voucherRepo.saveAndFlush(receipt);

            // Partial 300 on inv1To30 before asOf
            alloc(settlementService, orgA.getId(), ArApPartyType.CUSTOMER, custA.getId(), receipt.getId(), inv1To30.getId(), "300.0000", LocalDate.of(2026, 6, 20));
            // Full 200 on invFullPaid before asOf
            alloc(settlementService, orgA.getId(), ArApPartyType.CUSTOMER, custA.getId(), receipt.getId(), invFullPaid.getId(), "200.0000", LocalDate.of(2026, 6, 21));
            // Reversed 100 on invDueToday -> restores 1000.0000 outstanding
            ArApAllocationResponse revAlloc = alloc(settlementService, orgA.getId(), ArApPartyType.CUSTOMER, custA.getId(), receipt.getId(), invDueToday.getId(), "100.0000", LocalDate.of(2026, 6, 22));
            settlementService.reverseAllocation(orgA.getId(), revAlloc.id(), "Restoring for test", LocalDate.of(2026, 6, 23), null, "9c@test.com");
            // Future allocation AFTER asOf (2026-07-05) on inv1To30 -> must NOT reduce 2026-06-30 asOf balance!
            alloc(settlementService, orgA.getId(), ArApPartyType.CUSTOMER, custA.getId(), receipt.getId(), inv1To30.getId(), "400.0000", asOf.plusDays(5));

            // Org B invoice -> must be isolated from Org A
            savePostedDoc(docRepo, orgB.getId(), GstDocumentType.SALES_INVOICE, "INV-ORGB",
                    LocalDate.of(2026, 5, 1), asOf.minusDays(20), GstPartyType.CUSTOMER, custB.getId(), custB.getName(),
                    false, "7777.0000", "7777.0000");

            // Supplier A (MSME) Reverse-Charge Purchase Bill: taxable=1000, grand=1180 -> authoritative=1000, overdue 20 days
            savePostedDoc(docRepo, orgA.getId(), GstDocumentType.PURCHASE_BILL, "PB-RCM-1",
                    LocalDate.of(2026, 5, 1), asOf.minusDays(20), GstPartyType.SUPPLIER, msmeSupp.getId(), msmeSupp.getName(),
                    true, "1000.0000", "1180.0000");
            // Supplier B (Non-MSME) Purchase Debit Note (normal): grand=600, current
            savePostedDoc(docRepo, orgA.getId(), GstDocumentType.PURCHASE_DEBIT_NOTE, "PDN-1",
                    LocalDate.of(2026, 6, 1), asOf.plusDays(5), GstPartyType.SUPPLIER, nonMsmeSupp.getId(), nonMsmeSupp.getName(),
                    false, "500.0000", "600.0000");

            // Verify Receivables Summary asOf 2026-06-30
            // Expected: current=1000, 1-30=700, 31-60=500, 61-90=400, 90+=300 -> total=2900, overdue=1900, openDocs=5
            ArApAgingSummaryDto arSummary = reportService.getReceivablesSummary(orgA.getId(), asOf);
            assertEquals(0, new BigDecimal("2900.0000").compareTo(arSummary.totalOutstanding()));
            assertEquals(0, new BigDecimal("1900.0000").compareTo(arSummary.totalOverdue()));
            assertEquals(0, new BigDecimal("1000.0000").compareTo(arSummary.currentAmount()));
            assertEquals(0, new BigDecimal("700.0000").compareTo(arSummary.days1To30Amount()));
            assertEquals(0, new BigDecimal("500.0000").compareTo(arSummary.days31To60Amount()));
            assertEquals(0, new BigDecimal("400.0000").compareTo(arSummary.days61To90Amount()));
            assertEquals(0, new BigDecimal("300.0000").compareTo(arSummary.daysOver90Amount()));
            assertEquals(5L, arSummary.openDocumentCount());
            assertEquals(4L, arSummary.overdueDocumentCount());

            // Verify asOfDate reproducibility after 2026-07-05 allocation (totalOutstanding drops by 400 -> 2500)
            ArApAgingSummaryDto arSummaryLater = reportService.getReceivablesSummary(orgA.getId(), asOf.plusDays(10));
            assertEquals(0, new BigDecimal("2500.0000").compareTo(arSummaryLater.totalOutstanding()));

            // Verify null dueDate fallback flag & search + pagination
            PaginatedResponse<ArApOutstandingDocumentDto> search1To30 = reportService.getOutstandingDocuments(
                    orgA.getId(), ArApPartyType.CUSTOMER, null, asOf, "INV-1-30", true, false, ArApAgingBucket.DAYS_1_30, 0, 10);
            assertEquals(1, search1To30.getTotalElements());
            assertTrue(search1To30.getContent().get(0).dueDateFallbackUsed());
            assertEquals(15, search1To30.getContent().get(0).daysOverdue());
            assertEquals(0, new BigDecimal("700.0000").compareTo(search1To30.getContent().get(0).outstandingAmount()));

            // Verify Payables Summary: RCM PB = 1000 (overdue), PDN = 600 (current) -> total 1600
            ArApAgingSummaryDto apSummary = reportService.getPayablesSummary(orgA.getId(), asOf);
            assertEquals(0, new BigDecimal("1600.0000").compareTo(apSummary.totalOutstanding()));
            assertEquals(0, new BigDecimal("1000.0000").compareTo(apSummary.totalOverdue()));
            assertEquals(0, new BigDecimal("600.0000").compareTo(apSummary.currentAmount()));
            assertEquals(0, new BigDecimal("1000.0000").compareTo(apSummary.days1To30Amount()));

            // Verify MSME report filtering + disclaimer + no false statutory conclusion
            ArApMsmeReportDto msmeOnly = reportService.getMsmeSupplierReport(
                    orgA.getId(), asOf, "MSME_ONLY", true, 15, null, 0, 10);
            assertEquals(1L, msmeOnly.suppliers().getTotalElements());
            assertEquals(0, new BigDecimal("1000.0000").compareTo(msmeOnly.totalMsmeOutstanding()));
            assertEquals(ArApReportService.STATUTORY_UNAVAILABLE_STATUS,
                    msmeOnly.suppliers().getContent().get(0).statutoryComplianceStatus());
            assertTrue(msmeOnly.suppliers().getContent().get(0).informationalAlert());

            // Verify Export matches API totals
            String csv = new String(exportService.exportReport(
                    orgA.getId(), "receivables-aging", ExportFormat.CSV, ArApPartyType.CUSTOMER, null, asOf, null, false, false, "ALL", null, 0),
                    StandardCharsets.UTF_8);
            assertTrue(csv.contains("2900.0000"));
            assertTrue(csv.contains("1900.0000"));

            // Stage 9D Feature B: MSME supplier metadata create/update/validation via CustomerSupplierService
            CustomerSupplierService csService = ctx.getBean(CustomerSupplierService.class);
            SupplierRequest badUdyam = new SupplierRequest();
            badUdyam.setName("Bad Udyam Co");
            badUdyam.setMsme(true);
            badUdyam.setMsmeUdyamNumber("INVALID-123");
            assertThrows(IllegalArgumentException.class, () ->
                    csService.createSupplier(orgA.getId(), badUdyam, null, "9d@test.com"));

            SupplierRequest validMsmeReq = new SupplierRequest();
            validMsmeReq.setName("Valid MSME Co");
            validMsmeReq.setMsme(true);
            validMsmeReq.setMsmeUdyamNumber("udyam-mh-01-1234567");
            SupplierResponse createdSupp = csService.createSupplier(orgA.getId(), validMsmeReq, null, "9d@test.com");
            assertTrue(createdSupp.isMsme());
            assertEquals("UDYAM-MH-01-1234567", createdSupp.getMsmeUdyamNumber());

            // Stage 9D Feature C: Credit-limit exposure (null/zero NO_LIMIT + EXCEEDED)
            custA.setCreditLimit(new BigDecimal("2000.0000"));
            custRepo.saveAndFlush(custA);
            Customer custNoLimit = custRepo.saveAndFlush(Customer.builder()
                    .organizationId(orgA.getId()).customerCode("C-NOLIM").name("No Limit Cust").creditLimit(BigDecimal.ZERO).build());
            ArApCreditExposureReportDto exposure = reportService.getCreditExposure(orgA.getId(), asOf, null, false, 0, 10);
            assertEquals(1L, exposure.customersExceedingLimit());
            ArApCreditExposureRowDto expA = exposure.customers().getContent().stream()
                    .filter(r -> r.customerId().equals(custA.getId())).findFirst().orElseThrow();
            assertEquals("EXCEEDED", expA.warningStatus());
            assertEquals(0, new BigDecimal("900.0000").compareTo(expA.excessExposure()));
            ArApCreditExposureRowDto expNoLim = exposure.customers().getContent().stream()
                    .filter(r -> r.customerId().equals(custNoLimit.getId())).findFirst().orElseThrow();
            assertEquals("NO_LIMIT", expNoLim.warningStatus());

            // Stage 9D Feature D: Account Statement + date range + party-statement export
            ArApAccountStatementDto stmt = reportService.getAccountStatement(
                    orgA.getId(), ArApPartyType.CUSTOMER, custA.getId(), LocalDate.of(2026, 6, 1), asOf);
            assertFalse(stmt.lines().isEmpty());
            assertTrue(stmt.unallocatedAdvances().compareTo(BigDecimal.ZERO) > 0);
            String stmtCsv = new String(exportService.exportReport(
                    orgA.getId(), "party-statement", ExportFormat.CSV, ArApPartyType.CUSTOMER, custA.getId(),
                    asOf, null, false, false, "ALL", null, 0, LocalDate.of(2026, 6, 1), asOf),
                    StandardCharsets.UTF_8);
            assertTrue(stmtCsv.contains("Alpha Traders"));

            // Stage 9D Feature E: Read-only Reconciliation Diagnostics (clean match + discrepancy detection without mutating)
            ArApReconciliationReportDto cleanRecon = reportService.getReconciliationReport(orgA.getId(), false, 0, 50);
            assertEquals(0L, cleanRecon.discrepancyCount());

            invDueToday = docRepo.findByIdAndOrganizationId(invDueToday.getId(), orgA.getId()).orElseThrow();
            invDueToday.setOutstandingAmount(new BigDecimal("123.0000"));
            docRepo.saveAndFlush(invDueToday);
            ArApReconciliationReportDto dirtyRecon = reportService.getReconciliationReport(orgA.getId(), true, 0, 50);
            assertTrue(dirtyRecon.discrepancyCount() >= 1L);
            assertEquals("DISCREPANCY", dirtyRecon.items().getContent().get(0).status());
            // Verify read-only: cached value was NOT auto-corrected
            assertEquals(0, new BigDecimal("123.0000").compareTo(
                    docRepo.findByIdAndOrganizationId(invDueToday.getId(), orgA.getId()).orElseThrow().getOutstandingAmount()));
        }
    }

    @Test
    void accountStatementOpeningRollforwardSupplierRcmSameDateAndExports_verifiedOnRealPostgres() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL Stage 9D.1 test");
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
            FinancialYearRepository fyRepo = ctx.getBean(FinancialYearRepository.class);
            AccountingPeriodRepository periodRepo = ctx.getBean(AccountingPeriodRepository.class);
            CustomerRepository custRepo = ctx.getBean(CustomerRepository.class);
            SupplierRepository suppRepo = ctx.getBean(SupplierRepository.class);
            AccountingVoucherRepository voucherRepo = ctx.getBean(AccountingVoucherRepository.class);
            GstDocumentRepository docRepo = ctx.getBean(GstDocumentRepository.class);
            ArApSettlementService settlementService = ctx.getBean(ArApSettlementService.class);
            ArApReportService reportService = ctx.getBean(ArApReportService.class);
            ArApExportService exportService = ctx.getBean(ArApExportService.class);

            Organization org = createOrg(orgRepo, "9D1 Statement Org");
            setupOpenPeriod(fyRepo, periodRepo, org.getId(), LocalDate.of(2026, 4, 1), LocalDate.of(2027, 3, 31));

            LocalDate fromDate = LocalDate.of(2026, 6, 1);
            LocalDate toDate = LocalDate.of(2026, 6, 30);

            // A & C: Customer with non-zero opening balance + pre-fromDate, same-date, post-toDate, and excluded statuses
            Customer cust = custRepo.saveAndFlush(Customer.builder()
                    .organizationId(org.getId()).customerCode("=C-9D1").name("+Stmt Customer")
                    .openingBalance(new BigDecimal("500.0000")).build());

            // Pre-fromDate: +300 invoice, -100 receipt => periodOpening = 500 + 300 - 100 = 700.0000
            savePostedDoc(docRepo, org.getId(), GstDocumentType.SALES_INVOICE, "INV-PRE",
                    LocalDate.of(2026, 5, 15), LocalDate.of(2026, 5, 25), GstPartyType.CUSTOMER, cust.getId(), cust.getName(),
                    false, "300.0000", "300.0000");
            savePostedVoucher(voucherRepo, org.getId(), "RV-PRE", VoucherType.RECEIPT, cust.getId(), null,
                    LocalDate.of(2026, 5, 20), "100.0000");

            // Same-date (2026-06-10) transactions in deterministic creation order:
            // 1) +400 invoice (with formula-like notes to verify CSV/XLSX formula escaping) -> running 1100.0000
            GstDocument invSd1 = savePostedDoc(docRepo, org.getId(), GstDocumentType.SALES_INVOICE, "INV-SD-1",
                    LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 20), GstPartyType.CUSTOMER, cust.getId(), cust.getName(),
                    false, "400.0000", "400.0000");
            invSd1.setNotes("=1+1");
            docRepo.saveAndFlush(invSd1);
            Thread.sleep(5);
            // 2) +150 debit note -> running 1250.0000
            savePostedDoc(docRepo, org.getId(), GstDocumentType.SALES_DEBIT_NOTE, "SDN-SD-2",
                    LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 20), GstPartyType.CUSTOMER, cust.getId(), cust.getName(),
                    false, "150.0000", "150.0000");
            Thread.sleep(5);
            // 3) -200 receipt -> running 1050.0000
            savePostedVoucher(voucherRepo, org.getId(), "RV-SD-3", VoucherType.RECEIPT, cust.getId(), null,
                    LocalDate.of(2026, 6, 10), "200.0000");
            Thread.sleep(5);
            // 4) -50 credit note -> running 1000.0000
            savePostedDoc(docRepo, org.getId(), GstDocumentType.SALES_CREDIT_NOTE, "SCN-SD-4",
                    LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 10), GstPartyType.CUSTOMER, cust.getId(), cust.getName(),
                    false, "50.0000", "50.0000");

            // Excluded statuses inside period: DRAFT, CANCELLED, REVERSED
            for (GstDocumentStatus st : List.of(GstDocumentStatus.DRAFT, GstDocumentStatus.CANCELLED, GstDocumentStatus.REVERSED)) {
                GstDocument excl = savePostedDoc(docRepo, org.getId(), GstDocumentType.SALES_INVOICE, "INV-" + st.name(),
                        LocalDate.of(2026, 6, 12), LocalDate.of(2026, 6, 20), GstPartyType.CUSTOMER, cust.getId(), cust.getName(),
                        false, "888.0000", "888.0000");
                excl.setStatus(st);
                docRepo.saveAndFlush(excl);
            }

            // Post-toDate transaction -> must be excluded from [2026-06-01, 2026-06-30]
            savePostedDoc(docRepo, org.getId(), GstDocumentType.SALES_INVOICE, "INV-POST",
                    LocalDate.of(2026, 7, 5), LocalDate.of(2026, 7, 15), GstPartyType.CUSTOMER, cust.getId(), cust.getName(),
                    false, "999.0000", "999.0000");

            ArApAccountStatementDto custStmt1 = reportService.getAccountStatement(
                    org.getId(), ArApPartyType.CUSTOMER, cust.getId(), fromDate, toDate);
            ArApAccountStatementDto custStmt2 = reportService.getAccountStatement(
                    org.getId(), ArApPartyType.CUSTOMER, cust.getId(), fromDate, toDate);

            assertEquals(0, new BigDecimal("700.0000").compareTo(custStmt1.openingBalance()));
            assertEquals(0, new BigDecimal("550.0000").compareTo(custStmt1.totalDebits()));
            assertEquals(0, new BigDecimal("250.0000").compareTo(custStmt1.totalCredits()));
            assertEquals(0, new BigDecimal("1000.0000").compareTo(custStmt1.closingBalance()));
            assertEquals(0, custStmt1.openingBalance().add(custStmt1.totalDebits()).subtract(custStmt1.totalCredits())
                    .compareTo(custStmt1.closingBalance()));

            assertEquals(4, custStmt1.lines().size());
            assertEquals(List.of("INV-SD-1", "SDN-SD-2", "RV-SD-3", "SCN-SD-4"),
                    custStmt1.lines().stream().map(ArApStatementLineDto::referenceNumber).toList());
            assertEquals(custStmt1.lines().stream().map(ArApStatementLineDto::referenceNumber).toList(),
                    custStmt2.lines().stream().map(ArApStatementLineDto::referenceNumber).toList());

            assertEquals(0, new BigDecimal("1100.0000").compareTo(custStmt1.lines().get(0).runningBalance()));
            assertEquals(4, custStmt1.lines().get(0).runningBalance().scale());
            assertEquals(0, new BigDecimal("1250.0000").compareTo(custStmt1.lines().get(1).runningBalance()));
            assertEquals(0, new BigDecimal("1050.0000").compareTo(custStmt1.lines().get(2).runningBalance()));
            assertEquals(0, new BigDecimal("1000.0000").compareTo(custStmt1.lines().get(3).runningBalance()));

            // B: Supplier statement with non-zero opening balance, RCM Purchase Bill, normal PDN, Payment + Allocation, Purchase CN
            Supplier supp = suppRepo.saveAndFlush(Supplier.builder()
                    .organizationId(org.getId()).supplierCode("S-9D1").name("Stmt Supplier")
                    .openingBalance(new BigDecimal("200.0000")).build());

            // RCM Purchase Bill: taxable 1000, grand 1180 -> must use 1000.0000 (+1000 -> 1200)
            GstDocument rcmPb = savePostedDoc(docRepo, org.getId(), GstDocumentType.PURCHASE_BILL, "PB-RCM-9D1",
                    LocalDate.of(2026, 6, 5), LocalDate.of(2026, 6, 15), GstPartyType.SUPPLIER, supp.getId(), supp.getName(),
                    true, "1000.0000", "1180.0000");
            Thread.sleep(5);
            // Normal Purchase Debit Note: taxable 100, grand 118 -> must use 118.0000 (+118 -> 1318)
            savePostedDoc(docRepo, org.getId(), GstDocumentType.PURCHASE_DEBIT_NOTE, "PDN-9D1",
                    LocalDate.of(2026, 6, 8), LocalDate.of(2026, 6, 18), GstPartyType.SUPPLIER, supp.getId(), supp.getName(),
                    false, "100.0000", "118.0000");
            Thread.sleep(5);
            // Payment voucher: 400.0000 (-400 -> 918)
            AccountingVoucher pmt = savePostedVoucher(voucherRepo, org.getId(), "PV-9D1", VoucherType.PAYMENT, null, supp.getId(),
                    LocalDate.of(2026, 6, 12), "400.0000");
            Thread.sleep(5);
            // Purchase Credit Note: 150.0000 (-150 -> 768)
            savePostedDoc(docRepo, org.getId(), GstDocumentType.PURCHASE_CREDIT_NOTE, "PCN-9D1",
                    LocalDate.of(2026, 6, 14), LocalDate.of(2026, 6, 14), GstPartyType.SUPPLIER, supp.getId(), supp.getName(),
                    false, "150.0000", "150.0000");

            // Allocate payment to RCM bill -> must appear in allocations WITHOUT double-counting in runningBalance
            alloc(settlementService, org.getId(), ArApPartyType.SUPPLIER, supp.getId(), pmt.getId(), rcmPb.getId(), "400.0000", LocalDate.of(2026, 6, 13));

            ArApAccountStatementDto suppStmt = reportService.getAccountStatement(
                    org.getId(), ArApPartyType.SUPPLIER, supp.getId(), fromDate, toDate);
            assertEquals(0, new BigDecimal("200.0000").compareTo(suppStmt.openingBalance()));
            assertEquals(0, new BigDecimal("1118.0000").compareTo(suppStmt.totalDebits()));
            assertEquals(0, new BigDecimal("550.0000").compareTo(suppStmt.totalCredits()));
            assertEquals(0, new BigDecimal("768.0000").compareTo(suppStmt.closingBalance()));
            assertEquals(1, suppStmt.allocations().size());
            assertEquals(0, new BigDecimal("1000.0000").compareTo(suppStmt.lines().get(0).debitAmount()));
            assertEquals(0, new BigDecimal("1200.0000").compareTo(suppStmt.lines().get(0).runningBalance()));
            assertEquals(0, new BigDecimal("768.0000").compareTo(suppStmt.lines().get(3).runningBalance()));

            // D: Party-statement exports (CSV, XLSX, PDF) + formula escaping + empty statement
            byte[] csvBytes = exportService.exportReport(
                    org.getId(), "party-statement", ExportFormat.CSV, ArApPartyType.CUSTOMER, cust.getId(),
                    toDate, null, false, false, "ALL", null, 0, fromDate, toDate);
            String csv = new String(csvBytes, StandardCharsets.UTF_8);
            assertTrue(csv.contains("+Stmt Customer"));
            assertTrue(csv.contains("=C-9D1"));
            assertTrue(csv.contains("'=1+1"), "CSV must neutralize leading '=' formula in cell");
            assertTrue(csv.contains("2026-06-01 to 2026-06-30"));
            assertTrue(csv.contains("700.0000"));
            assertTrue(csv.contains("1000.0000"));
            assertTrue(csv.contains("INV-SD-1"));

            byte[] xlsxBytes = exportService.exportReport(
                    org.getId(), "party-statement", ExportFormat.XLSX, ArApPartyType.CUSTOMER, cust.getId(),
                    toDate, null, false, false, "ALL", null, 0, fromDate, toDate);
            try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsxBytes))) {
                assertTrue(wb.getSheetAt(0).getRow(0).getCell(0).getStringCellValue().contains("+Stmt Customer"));
                assertEquals("700.0000", wb.getSheetAt(0).getRow(3).getCell(6).getStringCellValue());
                assertEquals("INV-SD-1", wb.getSheetAt(0).getRow(4).getCell(2).getStringCellValue());
                assertEquals("'=1+1", wb.getSheetAt(0).getRow(4).getCell(3).getStringCellValue());
                assertEquals("1000.0000", wb.getSheetAt(0).getRow(8).getCell(6).getStringCellValue());
            }

            byte[] pdfBytes = exportService.exportReport(
                    org.getId(), "party-statement", ExportFormat.PDF, ArApPartyType.CUSTOMER, cust.getId(),
                    toDate, null, false, false, "ALL", null, 0, fromDate, toDate);
            try (PdfReader reader = new PdfReader(pdfBytes)) {
                String pdfText = new PdfTextExtractor(reader).getTextFromPage(1);
                assertTrue(pdfText.contains("+Stmt Customer"));
                assertTrue(pdfText.contains("700.0000"));
                assertTrue(pdfText.contains("1000.0000"));
                assertTrue(pdfText.contains("INV-SD-1"));
            }

            // Empty statement handling
            Customer emptyCust = custRepo.saveAndFlush(Customer.builder()
                    .organizationId(org.getId()).customerCode("C-EMPTY").name("Empty Cust")
                    .openingBalance(new BigDecimal("50.0000")).build());
            ArApAccountStatementDto emptyStmt = reportService.getAccountStatement(
                    org.getId(), ArApPartyType.CUSTOMER, emptyCust.getId(), fromDate, toDate);
            assertTrue(emptyStmt.lines().isEmpty());
            assertEquals(0, new BigDecimal("50.0000").compareTo(emptyStmt.openingBalance()));
            assertEquals(0, new BigDecimal("50.0000").compareTo(emptyStmt.closingBalance()));
            byte[] emptyCsv = exportService.exportReport(
                    org.getId(), "party-statement", ExportFormat.CSV, ArApPartyType.CUSTOMER, emptyCust.getId(),
                    toDate, null, false, false, "ALL", null, 0, fromDate, toDate);
            assertTrue(new String(emptyCsv, StandardCharsets.UTF_8).contains("50.0000"));
        }
    }

    private static AccountingVoucher savePostedVoucher(AccountingVoucherRepository repo, UUID orgId, String number,
                                                       VoucherType type, UUID custId, UUID suppId,
                                                       LocalDate date, String amount) {
        AccountingVoucher v = new AccountingVoucher();
        v.setOrganizationId(orgId);
        v.setVoucherNumber(number);
        v.setVoucherType(type);
        v.setVoucherDate(date);
        v.setCustomerId(custId);
        v.setSupplierId(suppId);
        v.setAmount(new BigDecimal(amount));
        v.setStatus("POSTED");
        return repo.saveAndFlush(v);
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

    private static void setupOpenPeriod(FinancialYearRepository fyRepo, AccountingPeriodRepository periodRepo,
                                        UUID orgId, LocalDate start, LocalDate end) {
        FinancialYear fy = new FinancialYear();
        fy.setOrganizationId(orgId);
        fy.setName("FY-9C-" + orgId.toString().substring(0, 4));
        fy.setStartDate(start);
        fy.setEndDate(end);
        UUID fyId = fyRepo.saveAndFlush(fy).getId();

        AccountingPeriod p = new AccountingPeriod();
        p.setOrganizationId(orgId);
        p.setFinancialYearId(fyId);
        p.setPeriodNumber(1);
        p.setPeriodName("Open Period");
        p.setStartDate(start);
        p.setEndDate(end);
        p.setClosed(false);
        periodRepo.saveAndFlush(p);
    }

    private static GstDocument savePostedDoc(GstDocumentRepository repo, UUID orgId, GstDocumentType type,
                                             String number, LocalDate docDate, LocalDate dueDate,
                                             GstPartyType partyType, UUID partyId, String partyName,
                                             boolean rcm, String taxable, String grand) {
        GstDocument d = new GstDocument();
        d.setId(UUID.randomUUID());
        d.setOrganizationId(orgId);
        d.setDocumentType(type);
        d.setDocumentNumber(number);
        d.setDocumentDate(docDate);
        d.setDueDate(dueDate);
        d.setPartyType(partyType);
        d.setPartyId(partyId);
        d.setPartyName(partyName);
        d.setSupplierStateCode("27");
        d.setPlaceOfSupplyStateCode("27");
        d.setSupplyType(GstSupplyType.INTRA_STATE);
        d.setReverseCharge(rcm);
        d.setStatus(GstDocumentStatus.POSTED);
        d.setTaxableTotal(new BigDecimal(taxable));
        d.setGrandTotal(new BigDecimal(grand));
        boolean isCn = type == GstDocumentType.SALES_CREDIT_NOTE || type == GstDocumentType.PURCHASE_CREDIT_NOTE;
        d.setOutstandingAmount(isCn ? BigDecimal.ZERO.setScale(4)
                : (rcm && (type == GstDocumentType.PURCHASE_BILL || type == GstDocumentType.PURCHASE_DEBIT_NOTE)
                ? new BigDecimal(taxable) : new BigDecimal(grand)));
        return repo.saveAndFlush(d);
    }

    private static ArApAllocationResponse alloc(ArApSettlementService svc, UUID orgId, ArApPartyType partyType,
                                                UUID partyId, UUID voucherId, UUID targetId, String amt, LocalDate date) {
        ArApAllocationCreateRequest req = new ArApAllocationCreateRequest();
        req.setPartyType(partyType);
        req.setPartyId(partyId);
        req.setSourceType(ArApAllocationSourceType.VOUCHER);
        req.setSourceId(voucherId);
        req.setTargetDocumentId(targetId);
        req.setAllocatedAmount(new BigDecimal(amt));
        req.setAllocationDate(date);
        return svc.createManualAllocation(orgId, req, null, "9c@test.com");
    }
}
