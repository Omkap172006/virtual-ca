package com.virtualca.controller;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.inventory.report.InventoryDashboardResponse;
import com.virtualca.dto.inventory.report.PurchaseSalesItemSummaryDto;
import com.virtualca.dto.inventory.report.StockLedgerResponse;
import com.virtualca.dto.inventory.report.StockSummaryRowDto;
import com.virtualca.dto.inventory.report.StockValuationResponse;
import com.virtualca.service.accounting.AccountingExportService.ExportFormat;
import com.virtualca.service.inventory.InventoryExportService;
import com.virtualca.service.inventory.InventoryReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/inventory/reports")
public class InventoryReportController {

    private final InventoryReportService reportService;
    private final InventoryExportService exportService;

    public InventoryReportController(InventoryReportService reportService,
                                     InventoryExportService exportService) {
        this.reportService = reportService;
        this.exportService = exportService;
    }

    @GetMapping("/dashboard")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<InventoryDashboardResponse> getDashboard(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "warehouseId", required = false) UUID warehouseId) {
        return ResponseEntity.ok(reportService.getDashboard(orgId, warehouseId));
    }

    @GetMapping("/stock-summary")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PaginatedResponse<StockSummaryRowDto>> getStockSummary(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "warehouseId", required = false) UUID warehouseId,
            @RequestParam(value = "categoryId", required = false) UUID categoryId,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "lowStockOnly", defaultValue = "false") boolean lowStockOnly,
            @RequestParam(value = "outOfStockOnly", defaultValue = "false") boolean outOfStockOnly,
            @RequestParam(value = "negativeOnly", defaultValue = "false") boolean negativeOnly,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(reportService.getStockSummary(
                orgId, warehouseId, categoryId, search, lowStockOnly, outOfStockOnly, negativeOnly, page, size));
    }

    @GetMapping("/stock-ledger")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<StockLedgerResponse> getStockLedger(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam("itemId") UUID itemId,
            @RequestParam(value = "warehouseId", required = false) UUID warehouseId,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(reportService.getStockLedger(orgId, itemId, warehouseId, fromDate, toDate, page, size));
    }

    @GetMapping("/valuation")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<StockValuationResponse> getValuation(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "warehouseId", required = false) UUID warehouseId,
            @RequestParam(value = "itemId", required = false) UUID itemId,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(reportService.getStockValuation(orgId, warehouseId, itemId, page, size));
    }

    @GetMapping("/purchase-sales-summary")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PaginatedResponse<PurchaseSalesItemSummaryDto>> getPurchaseSalesSummary(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(value = "itemId", required = false) UUID itemId,
            @RequestParam(value = "warehouseId", required = false) UUID warehouseId,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(reportService.getPurchaseSalesSummary(
                orgId, fromDate, toDate, itemId, warehouseId, page, size));
    }

    @GetMapping("/export/{reportType}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportReport(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @PathVariable("reportType") String reportType,
            @RequestParam(value = "format", defaultValue = "csv") String format,
            @RequestParam(value = "warehouseId", required = false) UUID warehouseId,
            @RequestParam(value = "categoryId", required = false) UUID categoryId,
            @RequestParam(value = "itemId", required = false) UUID itemId,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(value = "lowStockOnly", defaultValue = "false") boolean lowStockOnly,
            @RequestParam(value = "outOfStockOnly", defaultValue = "false") boolean outOfStockOnly,
            @RequestParam(value = "negativeOnly", defaultValue = "false") boolean negativeOnly) {
        ExportFormat fmt = ExportFormat.from(format);
        byte[] data = exportService.exportReport(
                orgId, reportType, fmt, warehouseId, categoryId, itemId, search,
                fromDate, toDate, lowStockOnly, outOfStockOnly, negativeOnly);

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
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"inventory_" + reportType + "_" + LocalDate.now() + ext + "\"")
                .contentType(mediaType)
                .body(data);
    }
}
