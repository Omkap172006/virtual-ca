package com.virtualca.controller;

import com.virtualca.dto.accounting.CostCentreAccountSummaryItem;
import com.virtualca.dto.accounting.CostCentreComparisonResponse;
import com.virtualca.dto.accounting.CostCentreProfitLossResponse;
import com.virtualca.service.accounting.CostCentreReportService;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/accounting/reports/cost-centres")
public class CostCentreReportController {

    private final CostCentreReportService reportService;

    public CostCentreReportController(CostCentreReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/profit-loss")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<CostCentreProfitLossResponse> getProfitAndLoss(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "costCentreId", required = false) UUID costCentreId,
            @RequestParam(value = "unallocatedOnly", defaultValue = "false") boolean unallocatedOnly) {
        return ResponseEntity.ok(reportService.getProfitAndLoss(
                orgId, startDate, endDate, financialYearId, costCentreId, unallocatedOnly));
    }

    @GetMapping("/account-summary")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<Page<CostCentreAccountSummaryItem>> getAccountSummary(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "costCentreId", required = false) UUID costCentreId,
            @RequestParam(value = "unallocatedOnly", defaultValue = "false") boolean unallocatedOnly,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(reportService.getAccountSummary(
                orgId, startDate, endDate, financialYearId, costCentreId, unallocatedOnly, page, size));
    }

    @GetMapping("/comparison")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<CostCentreComparisonResponse> getComparison(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId) {
        return ResponseEntity.ok(reportService.getComparison(orgId, startDate, endDate, financialYearId));
    }
}
