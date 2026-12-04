package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.*;
import com.virtualca.model.Organization;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.service.accounting.AccountingExportService.ExportFormat;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AccountingExportServiceTest {

    private ChartOfAccountRepository accountRepository;
    private DoubleEntryAccountingEngine doubleEntryEngine;
    private VoucherService voucherService;
    private FinancialReportService reportService;
    private CustomerSupplierService customerSupplierService;
    private OrganizationRepository organizationRepository;

    private AccountingExportService exportService;

    private final UUID orgId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        accountRepository = mock(ChartOfAccountRepository.class);
        doubleEntryEngine = mock(DoubleEntryAccountingEngine.class);
        voucherService = mock(VoucherService.class);
        reportService = mock(FinancialReportService.class);
        customerSupplierService = mock(CustomerSupplierService.class);
        organizationRepository = mock(OrganizationRepository.class);

        Organization org = new Organization();
        org.setId(orgId);
        org.setBusinessName("Patrikar Enterprises Pvt Ltd");
        org.setCurrency("INR");
        when(organizationRepository.findById(orgId)).thenReturn(Optional.of(org));

        exportService = new AccountingExportService(
                accountRepository,
                doubleEntryEngine,
                voucherService,
                reportService,
                customerSupplierService,
                organizationRepository
        );
    }

    @Test
    void testExportChartOfAccountsCsv() {
        ChartOfAccount acc = ChartOfAccount.builder()
                .id(UUID.randomUUID())
                .organizationId(orgId)
                .accountCode("1010")
                .accountName("Cash on Hand")
                .accountType(AccountType.ASSET)
                .normalBalance(NormalBalance.DEBIT)
                .openingBalance(new BigDecimal("1000.00"))
                .currentBalance(new BigDecimal("2500.00"))
                .isActive(true)
                .build();

        when(accountRepository.findByOrganizationIdOrderByAccountCodeAsc(orgId))
                .thenReturn(List.of(acc));

        byte[] csvBytes = exportService.exportChartOfAccountsCsv(orgId);
        assertNotNull(csvBytes);
        String csv = new String(csvBytes, StandardCharsets.UTF_8);

        assertTrue(csv.contains("Account Code,Account Name"));
        assertTrue(csv.contains("1010"));
        assertTrue(csv.contains("Cash on Hand"));
        assertTrue(csv.contains("2500.00"));
    }

    @Test
    void testExportCustomersCsv() {
        CustomerResponse c = new CustomerResponse();
        c.setId(UUID.randomUUID());
        c.setCustomerCode("CUST-0001");
        c.setName("Test Customer");
        c.setEmail("customer@test.com");
        c.setCountry("India");
        c.setGstin("27AAACB1234A1Z5");
        c.setCreditLimit(new BigDecimal("25000.00"));
        c.setOutstandingBalance(new BigDecimal("12000.00"));
        c.setActive(true);

        when(customerSupplierService.getCustomers(orgId)).thenReturn(List.of(c));

        byte[] csvBytes = exportService.exportCustomersCsv(orgId);
        assertNotNull(csvBytes);
        String csv = new String(csvBytes, StandardCharsets.UTF_8);

        assertTrue(csv.contains("Customer Code,Customer Name"));
        assertTrue(csv.contains("CUST-0001"));
        assertTrue(csv.contains("Test Customer"));
        assertTrue(csv.contains("12000.00"));
    }

    @Test
    void testExportTrialBalanceCsv() {
        TrialBalanceResponse tb = new TrialBalanceResponse();
        tb.setAsOfDate(LocalDate.now());
        tb.setBalanced(true);
        tb.setTotalOpeningDebit(new BigDecimal("5000.00"));
        tb.setTotalOpeningCredit(new BigDecimal("5000.00"));
        tb.setTotalClosingDebit(new BigDecimal("12000.00"));
        tb.setTotalClosingCredit(new BigDecimal("12000.00"));

        TrialBalanceResponse.TrialBalanceItem item = new TrialBalanceResponse.TrialBalanceItem();
        item.setAccountCode("1010");
        item.setAccountName("Cash");
        item.setAccountType(AccountType.ASSET);
        item.setNormalBalance(NormalBalance.DEBIT);
        item.setClosingDebit(new BigDecimal("12000.00"));
        tb.setAccounts(List.of(item));

        when(reportService.getTrialBalance(eq(orgId), any(LocalDate.class))).thenReturn(tb);

        byte[] csvBytes = exportService.exportTrialBalanceCsv(orgId, LocalDate.now(), null, null, null, null, true);
        assertNotNull(csvBytes);
        String csv = new String(csvBytes, StandardCharsets.UTF_8);

        assertTrue(csv.contains("Patrikar Enterprises Pvt Ltd - Trial Balance"));
        assertTrue(csv.contains("As of Date:"));
        assertTrue(csv.contains("BALANCED"));
        assertTrue(csv.contains("1010"));
        assertTrue(csv.contains("Cash"));
    }

    @Test
    void testExportTrialBalanceExcelAndPdf() throws Exception {
        TrialBalanceResponse tb = new TrialBalanceResponse();
        tb.setAsOfDate(LocalDate.of(2026, 4, 30));
        tb.setBalanced(true);
        tb.setTotalOpeningDebit(new BigDecimal("5000.00"));
        tb.setTotalOpeningCredit(new BigDecimal("5000.00"));
        tb.setTotalClosingDebit(new BigDecimal("12000.00"));
        tb.setTotalClosingCredit(new BigDecimal("12000.00"));

        TrialBalanceResponse.TrialBalanceItem item = new TrialBalanceResponse.TrialBalanceItem();
        item.setAccountCode("1010");
        item.setAccountName("Cash on Hand");
        item.setAccountType(AccountType.ASSET);
        item.setNormalBalance(NormalBalance.DEBIT);
        item.setClosingDebit(new BigDecimal("12000.00"));
        tb.setAccounts(List.of(item));

        when(reportService.getTrialBalance(eq(orgId), any(LocalDate.class))).thenReturn(tb);

        byte[] xlsxBytes = exportService.exportTrialBalance(orgId, LocalDate.of(2026, 4, 30), null, null, null, null, true, ExportFormat.XLSX);
        assertNotNull(xlsxBytes);
        assertTrue(xlsxBytes.length > 500);
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsxBytes))) {
            Sheet sheet = wb.getSheetAt(0);
            assertTrue(sheet.getRow(0).getCell(0).getStringCellValue().contains("Patrikar Enterprises Pvt Ltd"));
            assertEquals("1010", sheet.getRow(4).getCell(0).getStringCellValue());
            assertEquals(12000.0, sheet.getRow(4).getCell(8).getNumericCellValue(), 0.01);
        }

        byte[] pdfBytes = exportService.exportTrialBalance(orgId, LocalDate.of(2026, 4, 30), null, null, null, null, true, ExportFormat.PDF);
        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 500);
        assertEquals("%PDF-", new String(pdfBytes, 0, 5, StandardCharsets.US_ASCII));
    }

    @Test
    void testExportAllReportsInExcelAndPdf() throws Exception {
        ProfitLossResponse pnl = new ProfitLossResponse();
        pnl.setStartDate(LocalDate.of(2026, 4, 1));
        pnl.setEndDate(LocalDate.of(2026, 4, 30));
        pnl.setTotalRevenue(new BigDecimal("50000.00"));
        pnl.setTotalIncome(new BigDecimal("50000.00"));
        pnl.setNetProfit(new BigDecimal("20000.00"));
        when(reportService.getProfitAndLoss(eq(orgId), any(), any(), any(), any(), any(), any())).thenReturn(pnl);

        BalanceSheetResponse bs = new BalanceSheetResponse();
        bs.setAsOfDate(LocalDate.of(2026, 4, 30));
        bs.setBalanced(true);
        bs.setTotalAssets(new BigDecimal("100000.00"));
        bs.setTotalLiabilitiesAndEquity(new BigDecimal("100000.00"));
        when(reportService.getBalanceSheet(eq(orgId), any(), any(), any())).thenReturn(bs);

        CashFlowResponse cf = new CashFlowResponse();
        cf.setStartDate(LocalDate.of(2026, 4, 1));
        cf.setEndDate(LocalDate.of(2026, 4, 30));
        cf.setReconciledWithLedger(true);
        cf.setClosingCashBalance(new BigDecimal("35000.00"));
        when(reportService.getCashFlowStatement(eq(orgId), any(), any(), any(), any())).thenReturn(cf);

        GeneralLedgerResponse gl = new GeneralLedgerResponse();
        gl.setAccountCode("1010");
        gl.setAccountName("Cash");
        gl.setAccountType(AccountType.ASSET);
        gl.setNormalBalance(NormalBalance.DEBIT);
        UUID accId = UUID.randomUUID();
        when(reportService.getGeneralLedger(eq(orgId), eq(accId), any(), any())).thenReturn(gl);

        when(doubleEntryEngine.getJournalEntries(eq(orgId), any(), any(), any())).thenReturn(List.of());
        when(voucherService.getVouchers(eq(orgId), any(), any(), any(), any(), any())).thenReturn(List.of());
        when(customerSupplierService.getSuppliers(orgId)).thenReturn(List.of());

        for (ExportFormat fmt : List.of(ExportFormat.CSV, ExportFormat.XLSX, ExportFormat.PDF)) {
            assertTrue(exportService.exportProfitLoss(orgId, null, null, null, null, fmt).length > 50);
            assertTrue(exportService.exportBalanceSheet(orgId, null, null, null, fmt).length > 50);
            assertTrue(exportService.exportCashFlow(orgId, null, null, null, null, fmt).length > 50);
            assertTrue(exportService.exportGeneralLedger(orgId, accId, null, null, null, null, fmt).length > 50);
            assertTrue(exportService.exportJournalEntries(orgId, null, null, null, null, null, fmt).length > 50);
            assertTrue(exportService.exportVouchers(orgId, null, null, null, null, null, null, fmt).length > 50);
            assertTrue(exportService.exportSuppliers(orgId, null, null, fmt).length > 50);
        }

        assertThrows(IllegalArgumentException.class, () -> ExportFormat.from("docx"));
    }
}

