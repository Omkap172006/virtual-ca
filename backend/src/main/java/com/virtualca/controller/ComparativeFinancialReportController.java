package com.virtualca.controller;

import com.virtualca.dto.accounting.*;
import com.virtualca.service.accounting.ComparativeFinancialReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/accounting/reports/comparative")
public class ComparativeFinancialReportController {

    private final ComparativeFinancialReportService service;

    public ComparativeFinancialReportController(ComparativeFinancialReportService service) {
        this.service = service;
    }

    @GetMapping("/profit-loss")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<ComparativeProfitLossResponse> getComparativeProfitLoss(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "preset", required = false) ComparisonPreset preset,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "comparisonStartDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate comparisonStartDate,
            @RequestParam(value = "comparisonEndDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate comparisonEndDate,
            @RequestParam(value = "comparisonFinancialYearId", required = false) UUID comparisonFinancialYearId,
            @RequestParam(value = "costCentreId", required = false) UUID costCentreId,
            @RequestParam(value = "unallocatedOnly", defaultValue = "false") boolean unallocatedOnly) {
        return ResponseEntity.ok(service.getComparativeProfitLoss(
                orgId, preset, startDate, endDate, financialYearId,
                comparisonStartDate, comparisonEndDate, comparisonFinancialYearId,
                costCentreId, unallocatedOnly));
    }

    @GetMapping("/profit-loss/export")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportComparativeProfitLoss(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "preset", required = false) ComparisonPreset preset,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "comparisonStartDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate comparisonStartDate,
            @RequestParam(value = "comparisonEndDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate comparisonEndDate,
            @RequestParam(value = "comparisonFinancialYearId", required = false) UUID comparisonFinancialYearId,
            @RequestParam(value = "costCentreId", required = false) UUID costCentreId,
            @RequestParam(value = "unallocatedOnly", defaultValue = "false") boolean unallocatedOnly) {
        ComparativeProfitLossResponse data = service.getComparativeProfitLoss(
                orgId, preset, startDate, endDate, financialYearId,
                comparisonStartDate, comparisonEndDate, comparisonFinancialYearId,
                costCentreId, unallocatedOnly);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"comparative-profit-loss.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(service.exportComparativeProfitLossCsv(data));
    }

    @GetMapping("/balance-sheet")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<ComparativeBalanceSheetResponse> getComparativeBalanceSheet(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam("asOfDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate,
            @RequestParam("comparisonAsOfDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate comparisonAsOfDate) {
        return ResponseEntity.ok(service.getComparativeBalanceSheet(orgId, asOfDate, comparisonAsOfDate));
    }

    @GetMapping("/balance-sheet/export")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportComparativeBalanceSheet(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam("asOfDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate,
            @RequestParam("comparisonAsOfDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate comparisonAsOfDate) {
        ComparativeBalanceSheetResponse data = service.getComparativeBalanceSheet(orgId, asOfDate, comparisonAsOfDate);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"comparative-balance-sheet.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(service.exportComparativeBalanceSheetCsv(data));
    }

    @GetMapping("/trial-balance")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<ComparativeTrialBalanceResponse> getComparativeTrialBalance(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "preset", required = false) ComparisonPreset preset,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "comparisonStartDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate comparisonStartDate,
            @RequestParam(value = "comparisonEndDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate comparisonEndDate,
            @RequestParam(value = "comparisonFinancialYearId", required = false) UUID comparisonFinancialYearId,
            @RequestParam(value = "includeZeroBalances", defaultValue = "false") boolean includeZeroBalances) {
        return ResponseEntity.ok(service.getComparativeTrialBalance(
                orgId, preset, startDate, endDate, financialYearId,
                comparisonStartDate, comparisonEndDate, comparisonFinancialYearId,
                includeZeroBalances));
    }

    @GetMapping("/trial-balance/export")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportComparativeTrialBalance(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "preset", required = false) ComparisonPreset preset,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "comparisonStartDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate comparisonStartDate,
            @RequestParam(value = "comparisonEndDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate comparisonEndDate,
            @RequestParam(value = "comparisonFinancialYearId", required = false) UUID comparisonFinancialYearId,
            @RequestParam(value = "includeZeroBalances", defaultValue = "false") boolean includeZeroBalances) {
        ComparativeTrialBalanceResponse data = service.getComparativeTrialBalance(
                orgId, preset, startDate, endDate, financialYearId,
                comparisonStartDate, comparisonEndDate, comparisonFinancialYearId,
                includeZeroBalances);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"comparative-trial-balance.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(service.exportComparativeTrialBalanceCsv(data));
    }

    @GetMapping("/cash-flow")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<ComparativeCashFlowResponse> getComparativeCashFlow(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "preset", required = false) ComparisonPreset preset,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "comparisonStartDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate comparisonStartDate,
            @RequestParam(value = "comparisonEndDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate comparisonEndDate,
            @RequestParam(value = "comparisonFinancialYearId", required = false) UUID comparisonFinancialYearId) {
        return ResponseEntity.ok(service.getComparativeCashFlow(
                orgId, preset, startDate, endDate, financialYearId,
                comparisonStartDate, comparisonEndDate, comparisonFinancialYearId));
    }

    @GetMapping("/cash-flow/export")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportComparativeCashFlow(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "preset", required = false) ComparisonPreset preset,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "comparisonStartDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate comparisonStartDate,
            @RequestParam(value = "comparisonEndDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate comparisonEndDate,
            @RequestParam(value = "comparisonFinancialYearId", required = false) UUID comparisonFinancialYearId) {
        ComparativeCashFlowResponse data = service.getComparativeCashFlow(
                orgId, preset, startDate, endDate, financialYearId,
                comparisonStartDate, comparisonEndDate, comparisonFinancialYearId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"comparative-cash-flow.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(service.exportComparativeCashFlowCsv(data));
    }
}
