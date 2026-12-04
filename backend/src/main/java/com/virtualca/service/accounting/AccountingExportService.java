package com.virtualca.service.accounting;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.virtualca.dto.accounting.*;
import com.virtualca.model.Organization;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.util.*;

@Service
public class AccountingExportService {

    public enum ExportFormat {
        CSV, XLSX, PDF;

        public static ExportFormat from(String raw) {
            if (raw == null || raw.isBlank()) return CSV;
            String normalized = raw.trim().toUpperCase();
            if ("EXCEL".equals(normalized) || "XLSX".equals(normalized)) return XLSX;
            if ("PDF".equals(normalized)) return PDF;
            if ("CSV".equals(normalized)) return CSV;
            throw new IllegalArgumentException("Unsupported export format: " + raw + ". Supported formats: csv, xlsx, pdf");
        }
    }

    private record ExportRow(List<String> cells, boolean summary) {}

    private record ExportDocument(
            String organizationName,
            String currency,
            String reportTitle,
            String subtitle,
            String generatedDate,
            List<String> headers,
            List<ExportRow> rows,
            Set<Integer> numericColumns
    ) {}

    private record OrgMeta(String name, String currency) {}

    private final ChartOfAccountRepository accountRepository;
    private final DoubleEntryAccountingEngine doubleEntryEngine;
    private final VoucherService voucherService;
    private final FinancialReportService reportService;
    private final CustomerSupplierService customerSupplierService;
    private final OrganizationRepository organizationRepository;

    public AccountingExportService(ChartOfAccountRepository accountRepository,
                                   DoubleEntryAccountingEngine doubleEntryEngine,
                                   VoucherService voucherService,
                                   FinancialReportService reportService,
                                   CustomerSupplierService customerSupplierService) {
        this(accountRepository, doubleEntryEngine, voucherService, reportService, customerSupplierService, null);
    }

    @Autowired
    public AccountingExportService(ChartOfAccountRepository accountRepository,
                                   DoubleEntryAccountingEngine doubleEntryEngine,
                                   VoucherService voucherService,
                                   FinancialReportService reportService,
                                   CustomerSupplierService customerSupplierService,
                                   OrganizationRepository organizationRepository) {
        this.accountRepository = accountRepository;
        this.doubleEntryEngine = doubleEntryEngine;
        this.voucherService = voucherService;
        this.reportService = reportService;
        this.customerSupplierService = customerSupplierService;
        this.organizationRepository = organizationRepository;
    }

    // -------------------------------------------------------------------------
    // Backward-compatible CSV entry points
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public byte[] exportChartOfAccountsCsv(UUID organizationId) {
        return exportChartOfAccounts(organizationId, ExportFormat.CSV);
    }

    @Transactional(readOnly = true)
    public byte[] exportJournalEntriesCsv(UUID organizationId, LocalDate startDate, LocalDate endDate, String status) {
        return exportJournalEntries(organizationId, startDate, endDate, null, null, status, ExportFormat.CSV);
    }

    @Transactional(readOnly = true)
    public byte[] exportVouchersCsv(UUID organizationId, VoucherType type, String status, LocalDate startDate, LocalDate endDate) {
        return exportVouchers(organizationId, type, status, startDate, endDate, null, null, ExportFormat.CSV);
    }

    @Transactional(readOnly = true)
    public byte[] exportGeneralLedgerCsv(UUID organizationId, UUID accountId, LocalDate startDate, LocalDate endDate) {
        return exportGeneralLedger(organizationId, accountId, startDate, endDate, null, null, ExportFormat.CSV);
    }

    @Transactional(readOnly = true)
    public byte[] exportTrialBalanceCsv(UUID organizationId, LocalDate asOfDate, LocalDate startDate, LocalDate endDate,
                                        UUID financialYearId, UUID accountingPeriodId, boolean includeZeroBalances) {
        return exportTrialBalance(organizationId, asOfDate, startDate, endDate, financialYearId, accountingPeriodId, includeZeroBalances, ExportFormat.CSV);
    }

    @Transactional(readOnly = true)
    public byte[] exportProfitLossCsv(UUID organizationId, LocalDate startDate, LocalDate endDate,
                                      UUID financialYearId, UUID accountingPeriodId) {
        return exportProfitLoss(organizationId, startDate, endDate, financialYearId, accountingPeriodId, ExportFormat.CSV);
    }

    @Transactional(readOnly = true)
    public byte[] exportBalanceSheetCsv(UUID organizationId, LocalDate asOfDate, UUID financialYearId, UUID accountingPeriodId) {
        return exportBalanceSheet(organizationId, asOfDate, financialYearId, accountingPeriodId, ExportFormat.CSV);
    }

    @Transactional(readOnly = true)
    public byte[] exportCashFlowCsv(UUID organizationId, LocalDate startDate, LocalDate endDate,
                                    UUID financialYearId, UUID accountingPeriodId) {
        return exportCashFlow(organizationId, startDate, endDate, financialYearId, accountingPeriodId, ExportFormat.CSV);
    }

    @Transactional(readOnly = true)
    public byte[] exportCustomersCsv(UUID organizationId) {
        return exportCustomers(organizationId, null, null, ExportFormat.CSV);
    }

    @Transactional(readOnly = true)
    public byte[] exportSuppliersCsv(UUID organizationId) {
        return exportSuppliers(organizationId, null, null, ExportFormat.CSV);
    }

    // -------------------------------------------------------------------------
    // Unified Format-Aware Export Entry Points (CSV, XLSX, PDF)
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public byte[] exportChartOfAccounts(UUID organizationId, ExportFormat format) {
        OrgMeta org = resolveOrgMeta(organizationId);
        List<ChartOfAccount> accounts = accountRepository.findByOrganizationIdOrderByAccountCodeAsc(organizationId);
        List<ExportRow> rows = new ArrayList<>();
        for (ChartOfAccount a : accounts) {
            rows.add(new ExportRow(List.of(
                    safe(a.getAccountCode()),
                    safe(a.getAccountName()),
                    a.getAccountType() != null ? a.getAccountType().name() : "",
                    safe(a.getAccountSubtype()),
                    a.getNormalBalance() != null ? a.getNormalBalance().name() : "",
                    formatDecimal(a.getOpeningBalance()),
                    formatDecimal(a.getCurrentBalance()),
                    a.isActive() ? "ACTIVE" : "INACTIVE"
            ), false));
        }

        ExportDocument doc = new ExportDocument(
                org.name(),
                org.currency(),
                "Chart of Accounts",
                "Total Accounts: " + accounts.size() + " | Currency: " + org.currency(),
                LocalDate.now().toString(),
                List.of("Account Code", "Account Name", "Classification", "Subtype", "Normal Balance",
                        "Opening Balance (" + org.currency() + ")", "Current Balance (" + org.currency() + ")", "Status"),
                rows,
                Set.of(5, 6)
        );
        return render(doc, format, false);
    }

    @Transactional(readOnly = true)
    public byte[] exportJournalEntries(UUID organizationId, LocalDate startDate, LocalDate endDate,
                                       UUID financialYearId, UUID accountingPeriodId, String status, ExportFormat format) {
        OrgMeta org = resolveOrgMeta(organizationId);
        FinancialReportService.DateScope scope = resolveScope(organizationId, startDate, endDate, financialYearId, accountingPeriodId);

        JournalEntryStatus entryStatus = null;
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status.trim())) {
            try {
                entryStatus = JournalEntryStatus.valueOf(status.trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {}
        }

        List<JournalEntryResponse> entries = doubleEntryEngine.getJournalEntries(
                organizationId, entryStatus, scope.startDate(), scope.endDate());
        List<ExportRow> rows = new ArrayList<>();
        BigDecimal grandDebit = BigDecimal.ZERO;
        BigDecimal grandCredit = BigDecimal.ZERO;

        for (JournalEntryResponse je : entries) {
            if (je.getLines() != null && !je.getLines().isEmpty()) {
                for (JournalEntryLineResponse line : je.getLines()) {
                    BigDecimal dr = line.getDebitAmount() != null ? line.getDebitAmount() : BigDecimal.ZERO;
                    BigDecimal cr = line.getCreditAmount() != null ? line.getCreditAmount() : BigDecimal.ZERO;
                    grandDebit = grandDebit.add(dr);
                    grandCredit = grandCredit.add(cr);
                    rows.add(new ExportRow(List.of(
                            safe(je.getEntryNumber()),
                            je.getEntryDate() != null ? je.getEntryDate().toString() : "",
                            je.getPostingDate() != null ? je.getPostingDate().toString() : "",
                            safe(je.getReferenceNumber()),
                            safe(je.getDescription()),
                            je.getStatus() != null ? je.getStatus().name() : "",
                            formatDecimal(je.getTotalDebit()),
                            formatDecimal(je.getTotalCredit()),
                            String.valueOf(line.getLineNumber()),
                            safe(line.getAccountCode()),
                            safe(line.getAccountName()),
                            formatDecimal(dr),
                            formatDecimal(cr),
                            safe(line.getDescription())
                    ), false));
                }
            } else {
                rows.add(new ExportRow(List.of(
                        safe(je.getEntryNumber()),
                        je.getEntryDate() != null ? je.getEntryDate().toString() : "",
                        je.getPostingDate() != null ? je.getPostingDate().toString() : "",
                        safe(je.getReferenceNumber()),
                        safe(je.getDescription()),
                        je.getStatus() != null ? je.getStatus().name() : "",
                        formatDecimal(je.getTotalDebit()),
                        formatDecimal(je.getTotalCredit()),
                        "", "", "", "0.00", "0.00", ""
                ), false));
            }
        }

        rows.add(new ExportRow(List.of(
                "TOTALS", "", "", "", "", "",
                formatDecimal(grandDebit), formatDecimal(grandCredit),
                "", "", "", formatDecimal(grandDebit), formatDecimal(grandCredit), ""
        ), true));

        ExportDocument doc = new ExportDocument(
                org.name(),
                org.currency(),
                "Journal Entries Register",
                buildPeriodSubtitle(scope, org.currency(), status != null ? "Status: " + status : null),
                LocalDate.now().toString(),
                List.of("Entry Number", "Entry Date", "Posting Date", "Reference", "Description", "Status",
                        "Total Debit", "Total Credit", "Line #", "Account Code", "Account Name",
                        "Line Debit", "Line Credit", "Line Description"),
                rows,
                Set.of(6, 7, 8, 11, 12)
        );
        return render(doc, format, true);
    }

    @Transactional(readOnly = true)
    public byte[] exportVouchers(UUID organizationId, VoucherType type, String status,
                                 LocalDate startDate, LocalDate endDate,
                                 UUID financialYearId, UUID accountingPeriodId, ExportFormat format) {
        OrgMeta org = resolveOrgMeta(organizationId);
        FinancialReportService.DateScope scope = resolveScope(organizationId, startDate, endDate, financialYearId, accountingPeriodId);

        String effectiveStatus = (status != null && !"ALL".equalsIgnoreCase(status.trim())) ? status : null;
        List<VoucherResponse> vouchers = voucherService.getVouchers(
                organizationId, type, effectiveStatus, scope.startDate(), scope.endDate(), null);

        List<ExportRow> rows = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (VoucherResponse v : vouchers) {
            BigDecimal amt = v.getAmount() != null ? v.getAmount() : BigDecimal.ZERO;
            totalAmount = totalAmount.add(amt);
            rows.add(new ExportRow(List.of(
                    safe(v.getVoucherNumber()),
                    v.getVoucherType() != null ? v.getVoucherType().name() : "",
                    v.getVoucherDate() != null ? v.getVoucherDate().toString() : "",
                    safe(v.getStatus()),
                    formatDecimal(amt),
                    safe(v.getReferenceNumber()),
                    safe(v.getDescription() != null ? v.getDescription() : v.getNarration()),
                    safe(v.getJournalEntryNumber())
            ), false));
        }

        rows.add(new ExportRow(List.of(
                "TOTALS", "", "", "", formatDecimal(totalAmount), "", "", ""
        ), true));

        ExportDocument doc = new ExportDocument(
                org.name(),
                org.currency(),
                "Accounting Vouchers Register",
                buildPeriodSubtitle(scope, org.currency(), type != null ? "Type: " + type.name() : null),
                LocalDate.now().toString(),
                List.of("Voucher Number", "Voucher Type", "Voucher Date", "Status",
                        "Amount (" + org.currency() + ")", "Reference Number", "Description", "Linked Journal Entry"),
                rows,
                Set.of(4)
        );
        return render(doc, format, true);
    }

    @Transactional(readOnly = true)
    public byte[] exportGeneralLedger(UUID organizationId, UUID accountId,
                                      LocalDate startDate, LocalDate endDate,
                                      UUID financialYearId, UUID accountingPeriodId, ExportFormat format) {
        OrgMeta org = resolveOrgMeta(organizationId);
        FinancialReportService.DateScope scope = resolveScope(organizationId, startDate, endDate, financialYearId, accountingPeriodId);
        GeneralLedgerResponse ledger = reportService.getGeneralLedger(
                organizationId, accountId, scope.startDate(), scope.endDate());

        List<ExportRow> rows = new ArrayList<>();
        rows.add(new ExportRow(List.of(
                "", "", "", "", "", "Opening Balance", "", "", formatDecimal(ledger.getOpeningBalance())
        ), true));

        if (ledger.getEntries() != null) {
            for (GeneralLedgerResponse.LedgerEntryItem entry : ledger.getEntries()) {
                rows.add(new ExportRow(List.of(
                        entry.getDate() != null ? entry.getDate().toString() : "",
                        safe(entry.getEntryNumber()),
                        safe(entry.getVoucherNumber()),
                        safe(entry.getVoucherType()),
                        safe(entry.getReferenceNumber()),
                        safe(entry.getDescription()),
                        formatDecimal(entry.getDebitAmount()),
                        formatDecimal(entry.getCreditAmount()),
                        formatDecimal(entry.getRunningBalance())
                ), false));
            }
        }

        rows.add(new ExportRow(List.of(
                "TOTALS", "", "", "", "", "Closing Balance",
                formatDecimal(ledger.getTotalDebit()),
                formatDecimal(ledger.getTotalCredit()),
                formatDecimal(ledger.getClosingBalance())
        ), true));

        String subtitle = "Account: " + safe(ledger.getAccountCode()) + " - " + safe(ledger.getAccountName())
                + " (" + ledger.getAccountType() + " / " + ledger.getNormalBalance() + ") | "
                + buildPeriodSubtitle(scope, org.currency(), null);

        ExportDocument doc = new ExportDocument(
                org.name(),
                org.currency(),
                "General Ledger Statement",
                subtitle,
                LocalDate.now().toString(),
                List.of("Date", "Entry Number", "Voucher #", "Voucher Type", "Reference", "Description",
                        "Debit (" + org.currency() + ")", "Credit (" + org.currency() + ")", "Running Balance (" + org.currency() + ")"),
                rows,
                Set.of(6, 7, 8)
        );
        return render(doc, format, true);
    }

    @Transactional(readOnly = true)
    public byte[] exportTrialBalance(UUID organizationId, LocalDate asOfDate, LocalDate startDate, LocalDate endDate,
                                     UUID financialYearId, UUID accountingPeriodId, boolean includeZeroBalances,
                                     ExportFormat format) {
        OrgMeta org = resolveOrgMeta(organizationId);
        TrialBalanceResponse tb;
        if (startDate != null || endDate != null || financialYearId != null || accountingPeriodId != null) {
            tb = reportService.getTrialBalance(organizationId, startDate, endDate, financialYearId, accountingPeriodId, includeZeroBalances);
        } else {
            tb = reportService.getTrialBalance(organizationId, asOfDate);
        }

        List<ExportRow> rows = new ArrayList<>();
        if (tb.getAccounts() != null) {
            for (TrialBalanceResponse.TrialBalanceItem item : tb.getAccounts()) {
                rows.add(new ExportRow(List.of(
                        safe(item.getAccountCode()),
                        safe(item.getAccountName()),
                        item.getAccountType() != null ? item.getAccountType().name() : "",
                        item.getNormalBalance() != null ? item.getNormalBalance().name() : "",
                        formatDecimal(item.getOpeningDebit()),
                        formatDecimal(item.getOpeningCredit()),
                        formatDecimal(item.getPeriodDebit()),
                        formatDecimal(item.getPeriodCredit()),
                        formatDecimal(item.getClosingDebit() != null ? item.getClosingDebit() : item.getDebitBalance()),
                        formatDecimal(item.getClosingCredit() != null ? item.getClosingCredit() : item.getCreditBalance())
                ), false));
            }
        }

        rows.add(new ExportRow(List.of(
                "TOTALS", "", "", "",
                formatDecimal(tb.getTotalOpeningDebit()),
                formatDecimal(tb.getTotalOpeningCredit()),
                formatDecimal(tb.getTotalPeriodDebit()),
                formatDecimal(tb.getTotalPeriodCredit()),
                formatDecimal(tb.getTotalClosingDebit() != null ? tb.getTotalClosingDebit() : tb.getTotalDebit()),
                formatDecimal(tb.getTotalClosingCredit() != null ? tb.getTotalClosingCredit() : tb.getTotalCredit())
        ), true));

        String subtitle = "As of Date: " + tb.getAsOfDate()
                + (tb.getPeriodName() != null ? " | Period: " + tb.getPeriodName() : "")
                + " | Status: " + (tb.isBalanced() ? "BALANCED" : "DISCREPANCY DETECTED")
                + " | Currency: " + org.currency();

        ExportDocument doc = new ExportDocument(
                org.name(),
                org.currency(),
                "Trial Balance",
                subtitle,
                LocalDate.now().toString(),
                List.of("Account Code", "Account Name", "Classification", "Normal Balance",
                        "Opening Debit", "Opening Credit", "Period Debit", "Period Credit",
                        "Closing Debit", "Closing Credit"),
                rows,
                Set.of(4, 5, 6, 7, 8, 9)
        );
        return render(doc, format, true);
    }

    @Transactional(readOnly = true)
    public byte[] exportProfitLoss(UUID organizationId, LocalDate startDate, LocalDate endDate,
                                   UUID financialYearId, UUID accountingPeriodId, ExportFormat format) {
        OrgMeta org = resolveOrgMeta(organizationId);
        ProfitLossResponse pnl = reportService.getProfitAndLoss(organizationId, startDate, endDate, financialYearId, accountingPeriodId, null, null);

        List<ExportRow> rows = new ArrayList<>();
        addReportLines(rows, "Revenue from Operations", pnl.getRevenueItems(), pnl.getTotalRevenue());
        addReportLines(rows, "Cost of Goods Sold (COGS)", pnl.getCogsItems(), pnl.getCostOfGoodsSold());
        rows.add(new ExportRow(List.of("GROSS PROFIT", "", "", formatDecimal(pnl.getGrossProfit())), true));
        addReportLines(rows, "Operating Expenses", pnl.getOperatingExpenseItems(), pnl.getOperatingExpenses());
        rows.add(new ExportRow(List.of("OPERATING PROFIT", "", "", formatDecimal(pnl.getOperatingProfit())), true));
        if (pnl.getOtherIncomeItems() != null && !pnl.getOtherIncomeItems().isEmpty()) {
            addReportLines(rows, "Other Income", pnl.getOtherIncomeItems(), pnl.getOtherIncome());
        }
        if (pnl.getOtherExpenseItems() != null && !pnl.getOtherExpenseItems().isEmpty()) {
            addReportLines(rows, "Other Expenses", pnl.getOtherExpenseItems(), pnl.getOtherExpenses());
        }
        rows.add(new ExportRow(List.of("TOTAL INCOME", "", "", formatDecimal(pnl.getTotalIncome())), true));
        rows.add(new ExportRow(List.of("TOTAL EXPENSES", "", "", formatDecimal(pnl.getTotalExpenses())), true));
        rows.add(new ExportRow(List.of("NET PROFIT / (LOSS)", "", "", formatDecimal(pnl.getNetProfit())), true));

        String subtitle = "From " + pnl.getStartDate() + " to " + pnl.getEndDate()
                + (pnl.getPeriodName() != null ? " | " + pnl.getPeriodName() : "")
                + " | Currency: " + org.currency();

        ExportDocument doc = new ExportDocument(
                org.name(),
                org.currency(),
                "Statement of Profit and Loss",
                subtitle,
                LocalDate.now().toString(),
                List.of("Category", "Account Code", "Account Name", "Amount (" + org.currency() + ")"),
                rows,
                Set.of(3)
        );
        return render(doc, format, true);
    }

    @Transactional(readOnly = true)
    public byte[] exportBalanceSheet(UUID organizationId, LocalDate asOfDate,
                                     UUID financialYearId, UUID accountingPeriodId, ExportFormat format) {
        OrgMeta org = resolveOrgMeta(organizationId);
        BalanceSheetResponse bs = reportService.getBalanceSheet(organizationId, asOfDate, financialYearId, accountingPeriodId);

        List<ExportRow> rows = new ArrayList<>();
        addReportLines(rows, "Current Assets", bs.getCurrentAssetItems(), bs.getCurrentAssetsTotal());
        addReportLines(rows, "Fixed Assets", bs.getFixedAssetItems(), bs.getFixedAssetsTotal());
        rows.add(new ExportRow(List.of("TOTAL ASSETS", "", "", formatDecimal(bs.getTotalAssets())), true));

        addReportLines(rows, "Current Liabilities", bs.getCurrentLiabilityItems(), bs.getCurrentLiabilitiesTotal());
        addReportLines(rows, "Long-Term Liabilities", bs.getLongTermLiabilityItems(), bs.getLongTermLiabilitiesTotal());
        rows.add(new ExportRow(List.of("TOTAL LIABILITIES", "", "", formatDecimal(bs.getTotalLiabilities())), true));

        addReportLines(rows, "Capital & Owner Equity", bs.getEquityItems(), bs.getCapitalEquity());
        rows.add(new ExportRow(List.of("Prior Retained Earnings", "", "", formatDecimal(bs.getPriorRetainedEarnings())), false));
        rows.add(new ExportRow(List.of("Current Period Net Profit", "", "", formatDecimal(bs.getCurrentPeriodProfit())), false));
        rows.add(new ExportRow(List.of("TOTAL EQUITY", "", "", formatDecimal(bs.getTotalEquity())), true));
        rows.add(new ExportRow(List.of("TOTAL LIABILITIES & EQUITY", "", "", formatDecimal(bs.getTotalLiabilitiesAndEquity())), true));

        String subtitle = "As of Date: " + bs.getAsOfDate()
                + " | Equation: " + (bs.isBalanced() ? "BALANCED" : "IMBALANCE DETECTED")
                + " | Currency: " + org.currency();

        ExportDocument doc = new ExportDocument(
                org.name(),
                org.currency(),
                "Balance Sheet",
                subtitle,
                LocalDate.now().toString(),
                List.of("Category", "Account Code", "Account Name", "Amount (" + org.currency() + ")"),
                rows,
                Set.of(3)
        );
        return render(doc, format, true);
    }

    @Transactional(readOnly = true)
    public byte[] exportCashFlow(UUID organizationId, LocalDate startDate, LocalDate endDate,
                                 UUID financialYearId, UUID accountingPeriodId, ExportFormat format) {
        OrgMeta org = resolveOrgMeta(organizationId);
        CashFlowResponse cf = reportService.getCashFlowStatement(organizationId, startDate, endDate, financialYearId, accountingPeriodId);

        List<ExportRow> rows = new ArrayList<>();
        rows.add(new ExportRow(List.of("Opening Cash Balance", "", "", formatDecimal(cf.getOpeningCashBalance())), true));
        addReportLines(rows, "Operating Activities", cf.getOperatingItems(), cf.getOperatingActivitiesTotal());
        addReportLines(rows, "Investing Activities", cf.getInvestingItems(), cf.getInvestingActivitiesTotal());
        addReportLines(rows, "Financing Activities", cf.getFinancingItems(), cf.getFinancingActivitiesTotal());
        if (cf.getUnclassifiedItems() != null && !cf.getUnclassifiedItems().isEmpty()) {
            addReportLines(rows, "Other Cash Transactions", cf.getUnclassifiedItems(), cf.getUnclassifiedActivitiesTotal());
        }
        rows.add(new ExportRow(List.of("Net Increase / (Decrease) in Cash", "", "", formatDecimal(cf.getNetCashFlow())), true));
        rows.add(new ExportRow(List.of("Ending Cash & Equivalents", "", "", formatDecimal(cf.getClosingCashBalance())), true));
        rows.add(new ExportRow(List.of("General Ledger Closing Cash", "", "", formatDecimal(cf.getLedgerClosingCashBalance())), true));

        String subtitle = "From " + cf.getStartDate() + " to " + cf.getEndDate()
                + " | GL Reconciled: " + (cf.isReconciledWithLedger() ? "YES" : "NO")
                + " | Currency: " + org.currency();

        ExportDocument doc = new ExportDocument(
                org.name(),
                org.currency(),
                "Cash Flow Statement",
                subtitle,
                LocalDate.now().toString(),
                List.of("Category", "Account Code", "Account Name", "Amount (" + org.currency() + ")"),
                rows,
                Set.of(3)
        );
        return render(doc, format, true);
    }

    @Transactional(readOnly = true)
    public byte[] exportCustomers(UUID organizationId, String search, Boolean isActive, ExportFormat format) {
        OrgMeta org = resolveOrgMeta(organizationId);
        List<CustomerResponse> customers = customerSupplierService.getCustomers(organizationId);
        String q = (search != null && !search.isBlank()) ? search.trim().toLowerCase() : null;

        List<ExportRow> rows = new ArrayList<>();
        BigDecimal totalOutstanding = BigDecimal.ZERO;
        for (CustomerResponse c : customers) {
            if (isActive != null && c.isActive() != isActive) continue;
            if (q != null && !matchesQuery(q, c.getCustomerCode(), c.getName(), c.getCompanyName(), c.getEmail(), c.getPhone(), c.getGstin())) {
                continue;
            }
            BigDecimal outstanding = c.getOutstandingBalance() != null ? c.getOutstandingBalance() : BigDecimal.ZERO;
            totalOutstanding = totalOutstanding.add(outstanding);
            rows.add(new ExportRow(List.of(
                    safe(c.getCustomerCode()),
                    safe(c.getName()),
                    safe(c.getCompanyName()),
                    safe(c.getContactPerson()),
                    safe(c.getEmail()),
                    safe(c.getPhone()),
                    safe(c.getCountry()),
                    safe(c.getState()),
                    safe(c.getGstin()),
                    safe(c.getPan()),
                    safe(c.getCurrency()),
                    formatDecimal(c.getOpeningBalance()),
                    formatDecimal(c.getCreditLimit()),
                    safe(c.getPaymentTerms()),
                    formatDecimal(outstanding),
                    c.isActive() ? "ACTIVE" : "INACTIVE"
            ), false));
        }

        rows.add(new ExportRow(List.of(
                "TOTALS", "", "", "", "", "", "", "", "", "", "", "", "", "",
                formatDecimal(totalOutstanding), ""
        ), true));

        ExportDocument doc = new ExportDocument(
                org.name(),
                org.currency(),
                "Customer Directory & Receivables",
                "Total Customers: " + (rows.size() - 1) + " | Currency: " + org.currency(),
                LocalDate.now().toString(),
                List.of("Customer Code", "Customer Name", "Company Name", "Contact Person", "Email", "Phone",
                        "Country", "State", "GSTIN", "PAN", "Currency", "Opening Balance", "Credit Limit",
                        "Payment Terms", "Outstanding Balance", "Status"),
                rows,
                Set.of(11, 12, 14)
        );
        return render(doc, format, true);
    }

    @Transactional(readOnly = true)
    public byte[] exportSuppliers(UUID organizationId, String search, Boolean isActive, ExportFormat format) {
        OrgMeta org = resolveOrgMeta(organizationId);
        List<SupplierResponse> suppliers = customerSupplierService.getSuppliers(organizationId);
        String q = (search != null && !search.isBlank()) ? search.trim().toLowerCase() : null;

        List<ExportRow> rows = new ArrayList<>();
        BigDecimal totalOutstanding = BigDecimal.ZERO;
        for (SupplierResponse s : suppliers) {
            if (isActive != null && s.isActive() != isActive) continue;
            if (q != null && !matchesQuery(q, s.getSupplierCode(), s.getName(), s.getCompanyName(), s.getEmail(), s.getPhone(), s.getGstin())) {
                continue;
            }
            BigDecimal outstanding = s.getOutstandingBalance() != null ? s.getOutstandingBalance() : BigDecimal.ZERO;
            totalOutstanding = totalOutstanding.add(outstanding);
            rows.add(new ExportRow(List.of(
                    safe(s.getSupplierCode()),
                    safe(s.getName()),
                    safe(s.getCompanyName()),
                    safe(s.getContactPerson()),
                    safe(s.getEmail()),
                    safe(s.getPhone()),
                    safe(s.getCountry()),
                    safe(s.getState()),
                    safe(s.getGstin()),
                    safe(s.getPan()),
                    safe(s.getCurrency()),
                    formatDecimal(s.getOpeningBalance()),
                    safe(s.getPaymentTerms()),
                    formatDecimal(outstanding),
                    s.isActive() ? "ACTIVE" : "INACTIVE"
            ), false));
        }

        rows.add(new ExportRow(List.of(
                "TOTALS", "", "", "", "", "", "", "", "", "", "", "", "",
                formatDecimal(totalOutstanding), ""
        ), true));

        ExportDocument doc = new ExportDocument(
                org.name(),
                org.currency(),
                "Supplier Directory & Payables",
                "Total Suppliers: " + (rows.size() - 1) + " | Currency: " + org.currency(),
                LocalDate.now().toString(),
                List.of("Supplier Code", "Supplier Name", "Company Name", "Contact Person", "Email", "Phone",
                        "Country", "State", "GSTIN", "PAN", "Currency", "Opening Balance",
                        "Payment Terms", "Outstanding Balance", "Status"),
                rows,
                Set.of(11, 13)
        );
        return render(doc, format, true);
    }

    // -------------------------------------------------------------------------
    // Renderers: CSV, XLSX, PDF
    // -------------------------------------------------------------------------

    private byte[] render(ExportDocument doc, ExportFormat format, boolean includeMetadataInCsv) {
        return switch (format) {
            case CSV -> renderCsv(doc, includeMetadataInCsv);
            case XLSX -> renderXlsx(doc);
            case PDF -> renderPdf(doc);
        };
    }

    private byte[] renderCsv(ExportDocument doc, boolean includeMetadataHeader) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (PrintWriter writer = new PrintWriter(out, true, StandardCharsets.UTF_8)) {
            if (includeMetadataHeader) {
                writer.println(csvEscape(doc.organizationName() + " - " + doc.reportTitle()));
                writer.println(csvEscape(doc.subtitle() + " | Generated: " + doc.generatedDate()));
            }
            writer.println(String.join(",", doc.headers().stream().map(this::csvEscape).toList()));
            for (ExportRow row : doc.rows()) {
                writer.println(String.join(",", row.cells().stream().map(this::csvEscape).toList()));
            }
        }
        return out.toByteArray();
    }

    private byte[] renderXlsx(ExportDocument doc) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            String safeSheetName = doc.reportTitle().replaceAll("[\\\\/?*\\[\\]:]", " ").trim();
            if (safeSheetName.length() > 31) safeSheetName = safeSheetName.substring(0, 31);
            Sheet sheet = workbook.createSheet(safeSheetName.isEmpty() ? "Report" : safeSheetName);

            XSSFColor brandOrange = new XSSFColor(new byte[]{(byte) 255, (byte) 102, (byte) 0}, null);
            XSSFColor softTint = new XSSFColor(new byte[]{(byte) 255, (byte) 247, (byte) 237}, null);

            XSSFFont titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 14);
            titleFont.setColor(brandOrange);

            XSSFFont metaFont = workbook.createFont();
            metaFont.setFontHeightInPoints((short) 10);

            XSSFFont headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(new XSSFColor(new byte[]{(byte) 255, (byte) 255, (byte) 255}, null));

            XSSFFont boldFont = workbook.createFont();
            boldFont.setBold(true);

            CellStyle titleStyle = workbook.createCellStyle();
            titleStyle.setFont(titleFont);

            CellStyle metaStyle = workbook.createCellStyle();
            metaStyle.setFont(metaFont);

            XSSFCellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(brandOrange);
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            DataFormat df = workbook.createDataFormat();
            short numFormat = df.getFormat("#,##0.00");

            CellStyle textStyle = workbook.createCellStyle();
            textStyle.setBorderBottom(BorderStyle.THIN);

            CellStyle numStyle = workbook.createCellStyle();
            numStyle.setAlignment(HorizontalAlignment.RIGHT);
            numStyle.setDataFormat(numFormat);
            numStyle.setBorderBottom(BorderStyle.THIN);

            XSSFCellStyle summaryTextStyle = workbook.createCellStyle();
            summaryTextStyle.setFont(boldFont);
            summaryTextStyle.setFillForegroundColor(softTint);
            summaryTextStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            summaryTextStyle.setBorderTop(BorderStyle.THIN);
            summaryTextStyle.setBorderBottom(BorderStyle.DOUBLE);

            XSSFCellStyle summaryNumStyle = workbook.createCellStyle();
            summaryNumStyle.setFont(boldFont);
            summaryNumStyle.setAlignment(HorizontalAlignment.RIGHT);
            summaryNumStyle.setDataFormat(numFormat);
            summaryNumStyle.setFillForegroundColor(softTint);
            summaryNumStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            summaryNumStyle.setBorderTop(BorderStyle.THIN);
            summaryNumStyle.setBorderBottom(BorderStyle.DOUBLE);

            int colCount = doc.headers().size();
            int rowIdx = 0;

            Row orgRow = sheet.createRow(rowIdx++);
            Cell orgCell = orgRow.createCell(0);
            orgCell.setCellValue(doc.organizationName() + " — " + doc.reportTitle());
            orgCell.setCellStyle(titleStyle);
            if (colCount > 1) {
                sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, colCount - 1));
            }

            Row subRow = sheet.createRow(rowIdx++);
            Cell subCell = subRow.createCell(0);
            subCell.setCellValue(doc.subtitle() + " | Generated: " + doc.generatedDate());
            subCell.setCellStyle(metaStyle);
            if (colCount > 1) {
                sheet.addMergedRegion(new CellRangeAddress(1, 1, 0, colCount - 1));
            }

            rowIdx++; // blank spacer row

            int headerRowIdx = rowIdx;
            Row headerRow = sheet.createRow(rowIdx++);
            headerRow.setHeightInPoints(22);
            for (int c = 0; c < colCount; c++) {
                Cell cell = headerRow.createCell(c);
                cell.setCellValue(doc.headers().get(c));
                cell.setCellStyle(headerStyle);
            }

            for (ExportRow er : doc.rows()) {
                Row row = sheet.createRow(rowIdx++);
                for (int c = 0; c < colCount; c++) {
                    String val = c < er.cells().size() ? er.cells().get(c) : "";
                    Cell cell = row.createCell(c);
                    boolean isNumCol = doc.numericColumns().contains(c);
                    Double parsed = isNumCol ? tryParseNumber(val) : null;
                    if (parsed != null) {
                        cell.setCellValue(parsed);
                        cell.setCellStyle(er.summary() ? summaryNumStyle : numStyle);
                    } else {
                        cell.setCellValue(val);
                        cell.setCellStyle(er.summary() ? summaryTextStyle : textStyle);
                    }
                }
            }

            sheet.createFreezePane(0, headerRowIdx + 1);
            for (int c = 0; c < colCount; c++) {
                sheet.autoSizeColumn(c);
                int width = sheet.getColumnWidth(c) + 512;
                sheet.setColumnWidth(c, Math.min(width, 12000));
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate Excel export: " + e.getMessage(), e);
        }
    }

    private byte[] renderPdf(ExportDocument doc) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            boolean landscape = doc.headers().size() > 6;
            Document document = new Document(landscape ? PageSize.A4.rotate() : PageSize.A4, 24, 24, 28, 28);
            PdfWriter.getInstance(document, out);
            document.open();

            Color brandOrange = new Color(255, 102, 0);
            Color headerBg = new Color(255, 102, 0);
            Color stripeBg = new Color(248, 250, 252);
            Color summaryBg = new Color(255, 247, 237);
            Color borderGray = new Color(226, 232, 240);

            Font orgFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, brandOrange);
            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, new Color(30, 41, 59));
            Font metaFont = FontFactory.getFont(FontFactory.HELVETICA, 8.5f, new Color(100, 116, 139));
            Font thFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8f, Color.WHITE);
            Font tdFont = FontFactory.getFont(FontFactory.HELVETICA, 8f, new Color(15, 23, 42));
            Font summaryFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8f, new Color(15, 23, 42));

            Paragraph orgPara = new Paragraph(doc.organizationName(), orgFont);
            orgPara.setSpacingAfter(2f);
            document.add(orgPara);

            Paragraph titlePara = new Paragraph(doc.reportTitle(), titleFont);
            titlePara.setSpacingAfter(2f);
            document.add(titlePara);

            Paragraph metaPara = new Paragraph(
                    doc.subtitle() + "   |   Generated: " + doc.generatedDate(), metaFont);
            metaPara.setSpacingAfter(10f);
            document.add(metaPara);

            int colCount = doc.headers().size();
            PdfPTable table = new PdfPTable(colCount);
            table.setWidthPercentage(100);
            table.setHeaderRows(1);

            for (int c = 0; c < colCount; c++) {
                PdfPCell cell = new PdfPCell(new Phrase(doc.headers().get(c), thFont));
                cell.setBackgroundColor(headerBg);
                cell.setBorderColor(headerBg);
                cell.setPadding(5f);
                cell.setHorizontalAlignment(doc.numericColumns().contains(c) ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
                table.addCell(cell);
            }

            int idx = 0;
            for (ExportRow er : doc.rows()) {
                boolean isStripe = !er.summary() && (idx % 2 == 1);
                for (int c = 0; c < colCount; c++) {
                    String rawVal = c < er.cells().size() ? er.cells().get(c) : "";
                    boolean isNum = doc.numericColumns().contains(c);
                    String displayVal = isNum ? formatIndianNumberIfNumeric(rawVal) : rawVal;

                    PdfPCell cell = new PdfPCell(new Phrase(displayVal, er.summary() ? summaryFont : tdFont));
                    cell.setPadding(4.5f);
                    cell.setBorderColor(borderGray);
                    if (er.summary()) {
                        cell.setBackgroundColor(summaryBg);
                    } else if (isStripe) {
                        cell.setBackgroundColor(stripeBg);
                    }
                    cell.setHorizontalAlignment(isNum ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
                    table.addCell(cell);
                }
                idx++;
            }

            document.add(table);

            Paragraph footer = new Paragraph(
                    "Generated by Virtual CA  |  All figures in " + doc.currency(), metaFont);
            footer.setSpacingBefore(8f);
            footer.setAlignment(Element.ALIGN_RIGHT);
            document.add(footer);

            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate PDF export: " + e.getMessage(), e);
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private FinancialReportService.DateScope resolveScope(UUID organizationId, LocalDate startDate, LocalDate endDate,
                                                          UUID financialYearId, UUID accountingPeriodId) {
        if (financialYearId == null && accountingPeriodId == null) {
            return new FinancialReportService.DateScope(startDate, endDate, null, null, null, null);
        }
        return reportService.resolveDateScope(organizationId, startDate, endDate, financialYearId, accountingPeriodId);
    }

    private OrgMeta resolveOrgMeta(UUID organizationId) {
        if (organizationRepository != null) {
            Optional<Organization> opt = organizationRepository.findById(organizationId);
            if (opt.isPresent()) {
                Organization org = opt.get();
                String name = org.getBusinessName() != null && !org.getBusinessName().isBlank()
                        ? org.getBusinessName() : "Virtual CA Organization";
                String curr = org.getCurrency() != null && !org.getCurrency().isBlank()
                        ? org.getCurrency() : "INR";
                return new OrgMeta(name, curr);
            }
        }
        return new OrgMeta("Virtual CA Organization", "INR");
    }

    private String buildPeriodSubtitle(FinancialReportService.DateScope scope, String currency, String extra) {
        List<String> parts = new ArrayList<>();
        if (scope.financialYearName() != null) parts.add("FY: " + scope.financialYearName());
        if (scope.periodName() != null) parts.add("Period: " + scope.periodName());
        if (scope.startDate() != null || scope.endDate() != null) {
            parts.add("Range: " + (scope.startDate() != null ? scope.startDate() : "Beginning")
                    + " to " + (scope.endDate() != null ? scope.endDate() : LocalDate.now()));
        }
        if (extra != null && !extra.isBlank()) parts.add(extra);
        parts.add("Currency: " + currency);
        return String.join(" | ", parts);
    }

    private void addReportLines(List<ExportRow> rows, String sectionName,
                                List<ProfitLossResponse.ReportLineItem> items, BigDecimal subtotal) {
        if (items != null) {
            for (ProfitLossResponse.ReportLineItem item : items) {
                rows.add(new ExportRow(List.of(
                        sectionName,
                        safe(item.getAccountCode()),
                        safe(item.getAccountName()),
                        formatDecimal(item.getAmount())
                ), false));
            }
        }
        rows.add(new ExportRow(List.of(
                sectionName + " Subtotal", "", "", formatDecimal(subtotal)
        ), true));
    }

    private boolean matchesQuery(String q, String... values) {
        for (String v : values) {
            if (v != null && v.toLowerCase().contains(q)) return true;
        }
        return false;
    }

    private String safe(String val) {
        return val != null ? val : "";
    }

    private String formatDecimal(BigDecimal val) {
        if (val == null) return "0.00";
        return val.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private Double tryParseNumber(String val) {
        if (val == null || val.isBlank()) return null;
        try {
            return Double.parseDouble(val.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String formatIndianNumberIfNumeric(String rawVal) {
        if (rawVal == null || rawVal.isBlank()) return "";
        try {
            BigDecimal bd = new BigDecimal(rawVal.trim()).setScale(2, RoundingMode.HALF_UP);
            DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ENGLISH);
            DecimalFormat df = new DecimalFormat("##,##,##0.00", symbols);
            return df.format(bd);
        } catch (NumberFormatException e) {
            return rawVal;
        }
    }

    private String csvEscape(String val) {
        if (val == null) return "";
        if (val.contains(",") || val.contains("\"") || val.contains("\n") || val.contains("\r")) {
            return "\"" + val.replace("\"", "\"\"") + "\"";
        }
        return val;
    }
}
