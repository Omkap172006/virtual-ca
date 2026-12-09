package com.virtualca.controller;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.banking.*;
import com.virtualca.model.accounting.*;
import com.virtualca.service.accounting.AccountingExportService.ExportFormat;
import com.virtualca.service.accounting.BankingExportService;
import com.virtualca.service.accounting.BankingReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/accounting/banking")
public class BankingReportController {

    private final BankingReportService reportService;
    private final BankingExportService exportService;

    public BankingReportController(BankingReportService reportService, BankingExportService exportService) {
        this.reportService = reportService;
        this.exportService = exportService;
    }

    @GetMapping("/accounts/{accountId}/reports/activity")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<BankAccountActivityReportResponse> getActivityReport(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        return ResponseEntity.ok(reportService.getBankAccountActivity(orgId, accountId, fromDate, toDate));
    }

    @GetMapping("/accounts/{accountId}/reports/activity/export")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportActivityReport(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(value = "format", defaultValue = "csv") String format) {
        ExportFormat fmt = ExportFormat.from(format);
        byte[] bytes = exportService.exportActivityReport(orgId, accountId, fromDate, toDate, fmt);
        return buildExportResponse(bytes, "bank_activity_" + accountId, fmt);
    }

    @GetMapping("/accounts/{accountId}/reports/transactions")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PaginatedResponse<BankStatementTransactionResponse>> getTransactionRegisterReport(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "importBatchId", required = false) UUID importBatchId,
            @RequestParam(value = "direction", required = false) BankTransactionDirection direction,
            @RequestParam(value = "status", required = false) BankTransactionStatus status,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(reportService.getTransactionRegisterReport(
                orgId, accountId, importBatchId, direction, status, fromDate, toDate, search, page, size));
    }

    @GetMapping("/accounts/{accountId}/reports/transactions/export")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportTransactionRegister(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "importBatchId", required = false) UUID importBatchId,
            @RequestParam(value = "direction", required = false) BankTransactionDirection direction,
            @RequestParam(value = "status", required = false) BankTransactionStatus status,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "format", defaultValue = "csv") String format) {
        ExportFormat fmt = ExportFormat.from(format);
        byte[] bytes = exportService.exportTransactionRegister(
                orgId, accountId, importBatchId, direction, status, fromDate, toDate, search, fmt);
        return buildExportResponse(bytes, "bank_transactions_" + accountId, fmt);
    }

    @GetMapping("/reconciliations/reports/history")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PaginatedResponse<BankReconciliationResponse>> getReconciliationHistoryReport(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "bankAccountId", required = false) UUID bankAccountId,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(reportService.getReconciliationHistoryReport(orgId, bankAccountId, page, size));
    }

    @GetMapping("/reconciliations/reports/history/export")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportReconciliationHistory(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "bankAccountId", required = false) UUID bankAccountId,
            @RequestParam(value = "format", defaultValue = "csv") String format) {
        ExportFormat fmt = ExportFormat.from(format);
        byte[] bytes = exportService.exportReconciliationHistory(orgId, bankAccountId, fmt);
        return buildExportResponse(bytes, "bank_reconciliation_history", fmt);
    }

    @GetMapping("/reconciliations/{reconciliationId}/report")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<BankReconciliationResponse> getReconciliationDetailReport(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("reconciliationId") UUID reconciliationId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.getReconciliationDetailReport(orgId, reconciliationId));
    }

    @GetMapping("/reconciliations/{reconciliationId}/report/export")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportReconciliationDetail(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("reconciliationId") UUID reconciliationId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "format", defaultValue = "csv") String format) {
        ExportFormat fmt = ExportFormat.from(format);
        byte[] bytes = exportService.exportReconciliationDetail(orgId, reconciliationId, fmt);
        return buildExportResponse(bytes, "bank_reconciliation_" + reconciliationId, fmt);
    }

    @GetMapping("/accounts/{accountId}/reports/adjustments")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PaginatedResponse<BankAdjustmentResponse>> getAdjustmentHistoryReport(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "status", required = false) BankAdjustmentStatus status,
            @RequestParam(value = "category", required = false) BankAdjustmentCategory category,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(reportService.getAdjustmentHistoryReport(
                orgId, accountId, status, category, fromDate, toDate, page, size));
    }

    @GetMapping("/accounts/{accountId}/reports/adjustments/export")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportAdjustmentHistory(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "status", required = false) BankAdjustmentStatus status,
            @RequestParam(value = "category", required = false) BankAdjustmentCategory category,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(value = "format", defaultValue = "csv") String format) {
        ExportFormat fmt = ExportFormat.from(format);
        byte[] bytes = exportService.exportAdjustmentHistory(orgId, accountId, status, category, fromDate, toDate, fmt);
        return buildExportResponse(bytes, "bank_adjustments_" + accountId, fmt);
    }

    private ResponseEntity<byte[]> buildExportResponse(byte[] content, String baseName, ExportFormat fmt) {
        String ext = switch (fmt) {
            case CSV -> "csv";
            case XLSX -> "xlsx";
            case PDF -> "pdf";
        };
        MediaType mediaType = switch (fmt) {
            case CSV -> MediaType.parseMediaType("text/csv; charset=UTF-8");
            case XLSX -> MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            case PDF -> MediaType.APPLICATION_PDF;
        };
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + baseName + "." + ext + "\"")
                .contentType(mediaType)
                .body(content);
    }
}
