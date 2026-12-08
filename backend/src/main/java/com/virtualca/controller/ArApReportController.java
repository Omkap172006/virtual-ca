package com.virtualca.controller;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.arap.*;
import com.virtualca.model.accounting.ArApPartyType;
import com.virtualca.service.accounting.AccountingExportService.ExportFormat;
import com.virtualca.service.accounting.ArApExportService;
import com.virtualca.service.accounting.ArApReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/accounting/ar-ap/reports")
public class ArApReportController {

    private final ArApReportService reportService;
    private final ArApExportService exportService;

    public ArApReportController(ArApReportService reportService, ArApExportService exportService) {
        this.reportService = reportService;
        this.exportService = exportService;
    }

    @GetMapping("/receivables/summary")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<ArApAgingSummaryDto> getReceivablesSummary(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "asOfDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate) {
        return ResponseEntity.ok(reportService.getReceivablesSummary(orgId, asOfDate));
    }

    @GetMapping("/payables/summary")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<ArApAgingSummaryDto> getPayablesSummary(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "asOfDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate) {
        return ResponseEntity.ok(reportService.getPayablesSummary(orgId, asOfDate));
    }

    @GetMapping("/customers/aging")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PaginatedResponse<ArApPartyAgingRowDto>> getCustomerAging(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "asOfDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "overdueOnly", defaultValue = "false") boolean overdueOnly,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(reportService.getCustomerAging(orgId, asOfDate, search, overdueOnly, page, size));
    }

    @GetMapping("/suppliers/aging")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PaginatedResponse<ArApPartyAgingRowDto>> getSupplierAging(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "asOfDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "overdueOnly", defaultValue = "false") boolean overdueOnly,
            @RequestParam(value = "msmeOnly", defaultValue = "false") boolean msmeOnly,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(reportService.getSupplierAging(orgId, asOfDate, search, overdueOnly, msmeOnly, page, size));
    }

    @GetMapping("/outstanding-documents")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PaginatedResponse<ArApOutstandingDocumentDto>> getOutstandingDocuments(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam("partyType") ArApPartyType partyType,
            @RequestParam(value = "partyId", required = false) UUID partyId,
            @RequestParam(value = "asOfDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "overdueOnly", defaultValue = "false") boolean overdueOnly,
            @RequestParam(value = "msmeOnly", defaultValue = "false") boolean msmeOnly,
            @RequestParam(value = "agingBucket", required = false) ArApAgingBucket agingBucket,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(reportService.getOutstandingDocuments(
                orgId, partyType, partyId, asOfDate, search, overdueOnly, msmeOnly, agingBucket, page, size));
    }

    @GetMapping("/party-aging")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<ArApPartyAgingDetailDto> getPartyAgingDetail(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam("partyType") ArApPartyType partyType,
            @RequestParam("partyId") UUID partyId,
            @RequestParam(value = "asOfDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(reportService.getPartyAgingDetail(orgId, partyType, partyId, asOfDate, page, size));
    }

    @GetMapping("/msme-suppliers")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<ArApMsmeReportDto> getMsmeSuppliers(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "asOfDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate,
            @RequestParam(value = "msmeFilter", defaultValue = "ALL") String msmeFilter,
            @RequestParam(value = "overdueOnly", defaultValue = "false") boolean overdueOnly,
            @RequestParam(value = "alertThresholdDays", defaultValue = "0") int alertThresholdDays,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(reportService.getMsmeSupplierReport(
                orgId, asOfDate, msmeFilter, overdueOnly, alertThresholdDays, search, page, size));
    }

    @GetMapping("/credit-exposure")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<ArApCreditExposureReportDto> getCreditExposure(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "asOfDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "exceededOnly", defaultValue = "false") boolean exceededOnly,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(reportService.getCreditExposure(orgId, asOfDate, search, exceededOnly, page, size));
    }

    @GetMapping("/statement")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<ArApAccountStatementDto> getAccountStatement(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam("partyType") ArApPartyType partyType,
            @RequestParam("partyId") UUID partyId,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        return ResponseEntity.ok(reportService.getAccountStatement(orgId, partyType, partyId, fromDate, toDate));
    }

    @GetMapping("/reconciliation")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<ArApReconciliationReportDto> getReconciliation(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "discrepanciesOnly", defaultValue = "false") boolean discrepanciesOnly,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(reportService.getReconciliationReport(orgId, discrepanciesOnly, page, size));
    }

    @GetMapping("/export/{reportType}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportReport(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @PathVariable("reportType") String reportType,
            @RequestParam(value = "format", defaultValue = "csv") String format,
            @RequestParam(value = "partyType", required = false) ArApPartyType partyType,
            @RequestParam(value = "partyId", required = false) UUID partyId,
            @RequestParam(value = "asOfDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "overdueOnly", defaultValue = "false") boolean overdueOnly,
            @RequestParam(value = "msmeOnly", defaultValue = "false") boolean msmeOnly,
            @RequestParam(value = "msmeFilter", defaultValue = "ALL") String msmeFilter,
            @RequestParam(value = "agingBucket", required = false) ArApAgingBucket agingBucket,
            @RequestParam(value = "alertThresholdDays", defaultValue = "0") int alertThresholdDays,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        ExportFormat fmt = ExportFormat.from(format);
        byte[] data = exportService.exportReport(
                orgId, reportType, fmt, partyType, partyId, asOfDate, search,
                overdueOnly, msmeOnly, msmeFilter, agingBucket, alertThresholdDays, fromDate, toDate);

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
        String safeName = reportType.replaceAll("[^a-zA-Z0-9_-]", "_") + "." + ext;
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + safeName + "\"")
                .contentType(mediaType)
                .body(data);
    }
}
