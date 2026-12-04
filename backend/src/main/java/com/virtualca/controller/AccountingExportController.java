package com.virtualca.controller;

import com.virtualca.model.accounting.VoucherType;
import com.virtualca.service.accounting.AccountingExportService;
import com.virtualca.service.accounting.AccountingExportService.ExportFormat;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/accounting/export")
public class AccountingExportController {

    private final AccountingExportService exportService;

    public AccountingExportController(AccountingExportService exportService) {
        this.exportService = exportService;
    }

    private ResponseEntity<byte[]> fileResponse(byte[] data, String baseFilename, ExportFormat fmt) {
        String ext = switch (fmt) {
            case CSV -> ".csv";
            case XLSX -> ".xlsx";
            case PDF -> ".pdf";
        };
        MediaType mediaType = switch (fmt) {
            case CSV -> MediaType.parseMediaType("text/csv; charset=UTF-8");
            case XLSX -> MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            case PDF -> MediaType.APPLICATION_PDF;
        };
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + baseFilename + ext + "\"")
                .contentType(mediaType)
                .body(data);
    }

    @GetMapping("/chart-of-accounts")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportChartOfAccounts(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "format", defaultValue = "csv") String format) {
        ExportFormat fmt = ExportFormat.from(format);
        byte[] data = exportService.exportChartOfAccounts(orgId, fmt);
        return fileResponse(data, "chart_of_accounts_" + LocalDate.now(), fmt);
    }

    @GetMapping("/journal-entries")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportJournalEntries(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "accountingPeriodId", required = false) UUID accountingPeriodId,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "format", defaultValue = "csv") String format) {
        ExportFormat fmt = ExportFormat.from(format);
        byte[] data = exportService.exportJournalEntries(orgId, startDate, endDate, financialYearId, accountingPeriodId, status, fmt);
        return fileResponse(data, "journal_entries_" + LocalDate.now(), fmt);
    }

    @GetMapping("/vouchers")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportVouchers(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "type", required = false) VoucherType type,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "accountingPeriodId", required = false) UUID accountingPeriodId,
            @RequestParam(value = "format", defaultValue = "csv") String format) {
        ExportFormat fmt = ExportFormat.from(format);
        byte[] data = exportService.exportVouchers(orgId, type, status, startDate, endDate, financialYearId, accountingPeriodId, fmt);
        return fileResponse(data, "vouchers_" + LocalDate.now(), fmt);
    }

    @GetMapping("/general-ledger/{accountId}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportGeneralLedger(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "accountingPeriodId", required = false) UUID accountingPeriodId,
            @RequestParam(value = "format", defaultValue = "csv") String format) {
        ExportFormat fmt = ExportFormat.from(format);
        byte[] data = exportService.exportGeneralLedger(orgId, accountId, startDate, endDate, financialYearId, accountingPeriodId, fmt);
        return fileResponse(data, "general_ledger_" + accountId + "_" + LocalDate.now(), fmt);
    }

    @GetMapping("/trial-balance")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportTrialBalance(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "asOfDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "accountingPeriodId", required = false) UUID accountingPeriodId,
            @RequestParam(value = "includeZeroBalances", defaultValue = "false") boolean includeZeroBalances,
            @RequestParam(value = "format", defaultValue = "csv") String format) {
        ExportFormat fmt = ExportFormat.from(format);
        byte[] data = exportService.exportTrialBalance(orgId, asOfDate, startDate, endDate, financialYearId, accountingPeriodId, includeZeroBalances, fmt);
        return fileResponse(data, "trial_balance_" + LocalDate.now(), fmt);
    }

    @GetMapping("/profit-loss")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportProfitLoss(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "accountingPeriodId", required = false) UUID accountingPeriodId,
            @RequestParam(value = "format", defaultValue = "csv") String format) {
        ExportFormat fmt = ExportFormat.from(format);
        byte[] data = exportService.exportProfitLoss(orgId, startDate, endDate, financialYearId, accountingPeriodId, fmt);
        return fileResponse(data, "profit_loss_" + LocalDate.now(), fmt);
    }

    @GetMapping("/balance-sheet")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportBalanceSheet(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "asOfDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "accountingPeriodId", required = false) UUID accountingPeriodId,
            @RequestParam(value = "format", defaultValue = "csv") String format) {
        ExportFormat fmt = ExportFormat.from(format);
        byte[] data = exportService.exportBalanceSheet(orgId, asOfDate, financialYearId, accountingPeriodId, fmt);
        return fileResponse(data, "balance_sheet_" + LocalDate.now(), fmt);
    }

    @GetMapping("/cash-flow")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportCashFlow(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "accountingPeriodId", required = false) UUID accountingPeriodId,
            @RequestParam(value = "format", defaultValue = "csv") String format) {
        ExportFormat fmt = ExportFormat.from(format);
        byte[] data = exportService.exportCashFlow(orgId, startDate, endDate, financialYearId, accountingPeriodId, fmt);
        return fileResponse(data, "cash_flow_" + LocalDate.now(), fmt);
    }

    @GetMapping("/customers")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportCustomers(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "isActive", required = false) Boolean isActive,
            @RequestParam(value = "format", defaultValue = "csv") String format) {
        ExportFormat fmt = ExportFormat.from(format);
        byte[] data = exportService.exportCustomers(orgId, search, isActive, fmt);
        return fileResponse(data, "customers_" + LocalDate.now(), fmt);
    }

    @GetMapping("/suppliers")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportSuppliers(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "isActive", required = false) Boolean isActive,
            @RequestParam(value = "format", defaultValue = "csv") String format) {
        ExportFormat fmt = ExportFormat.from(format);
        byte[] data = exportService.exportSuppliers(orgId, search, isActive, fmt);
        return fileResponse(data, "suppliers_" + LocalDate.now(), fmt);
    }
}
