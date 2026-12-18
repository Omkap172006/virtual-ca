package com.virtualca.controller;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.hr.*;
import com.virtualca.model.hr.ExpenseAccountingStatus;
import com.virtualca.model.hr.ExpenseClaimStatus;
import com.virtualca.model.hr.ExpenseReimbursementStatus;
import com.virtualca.service.accounting.AccountingExportService.ExportFormat;
import com.virtualca.service.hr.ExpenseExportService;
import com.virtualca.service.hr.ExpenseReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/expenses/reports")
public class ExpenseReportController {

    private final ExpenseReportService reportService;
    private final ExpenseExportService exportService;

    public ExpenseReportController(ExpenseReportService reportService, ExpenseExportService exportService) {
        this.reportService = reportService;
        this.exportService = exportService;
    }

    @GetMapping("/summary")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<ExpenseSummaryReportResponse> getSummary(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(value = "employeeId", required = false) UUID employeeId,
            @RequestParam(value = "departmentId", required = false) UUID departmentId,
            @RequestParam(value = "categoryId", required = false) UUID categoryId,
            @RequestParam(value = "status", required = false) ExpenseClaimStatus status,
            @RequestParam(value = "accrualStatus", required = false) ExpenseAccountingStatus accrualStatus,
            @RequestParam(value = "reimbursementStatus", required = false) ExpenseReimbursementStatus reimbursementStatus,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.getSummaryReport(
                orgId, financialYearId, fromDate, toDate, employeeId, departmentId, categoryId,
                status, accrualStatus, reimbursementStatus));
    }

    @GetMapping("/categories")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<ExpenseGroupReportRow>> getCategoryReport(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(value = "employeeId", required = false) UUID employeeId,
            @RequestParam(value = "departmentId", required = false) UUID departmentId,
            @RequestParam(value = "categoryId", required = false) UUID categoryId,
            @RequestParam(value = "status", required = false) ExpenseClaimStatus status,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.getCategoryReport(
                orgId, financialYearId, fromDate, toDate, employeeId, departmentId, categoryId, status));
    }

    @GetMapping("/employees")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<ExpenseGroupReportRow>> getEmployeeReport(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(value = "employeeId", required = false) UUID employeeId,
            @RequestParam(value = "departmentId", required = false) UUID departmentId,
            @RequestParam(value = "categoryId", required = false) UUID categoryId,
            @RequestParam(value = "status", required = false) ExpenseClaimStatus status,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.getEmployeeReport(
                orgId, financialYearId, fromDate, toDate, employeeId, departmentId, categoryId, status));
    }

    @GetMapping("/departments")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<ExpenseGroupReportRow>> getDepartmentReport(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(value = "departmentId", required = false) UUID departmentId,
            @RequestParam(value = "categoryId", required = false) UUID categoryId,
            @RequestParam(value = "status", required = false) ExpenseClaimStatus status,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.getDepartmentReport(
                orgId, financialYearId, fromDate, toDate, departmentId, categoryId, status));
    }

    @GetMapping("/register")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PaginatedResponse<ExpenseClaimRegisterRow>> getClaimRegister(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(value = "employeeId", required = false) UUID employeeId,
            @RequestParam(value = "departmentId", required = false) UUID departmentId,
            @RequestParam(value = "categoryId", required = false) UUID categoryId,
            @RequestParam(value = "status", required = false) ExpenseClaimStatus status,
            @RequestParam(value = "accrualStatus", required = false) ExpenseAccountingStatus accrualStatus,
            @RequestParam(value = "reimbursementStatus", required = false) ExpenseReimbursementStatus reimbursementStatus,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "sortBy", defaultValue = "claimDate") String sortBy,
            @RequestParam(value = "sortDir", defaultValue = "DESC") String sortDir,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.getClaimRegister(
                orgId, financialYearId, fromDate, toDate, employeeId, departmentId, categoryId,
                status, accrualStatus, reimbursementStatus, search, sortBy, sortDir, page, size));
    }

    @GetMapping("/aging")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<ExpenseAgingReportResponse> getAgingReport(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam(value = "asOfDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate,
            @RequestParam(value = "employeeId", required = false) UUID employeeId,
            @RequestParam(value = "departmentId", required = false) UUID departmentId,
            @RequestParam(value = "categoryId", required = false) UUID categoryId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.getAgingReport(orgId, asOfDate, employeeId, departmentId, categoryId));
    }

    @GetMapping("/reconciliation")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<ExpenseAccountingReconciliationResponse> getReconciliation(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.getAccountingReconciliation(orgId, financialYearId, fromDate, toDate));
    }

    @GetMapping("/export/{reportType}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<byte[]> exportReport(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("reportType") String reportType,
            @RequestParam("format") ExportFormat format,
            @RequestParam(value = "financialYearId", required = false) UUID financialYearId,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(value = "asOfDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate,
            @RequestParam(value = "employeeId", required = false) UUID employeeId,
            @RequestParam(value = "departmentId", required = false) UUID departmentId,
            @RequestParam(value = "categoryId", required = false) UUID categoryId,
            @RequestParam(value = "status", required = false) ExpenseClaimStatus status,
            @RequestParam(value = "accrualStatus", required = false) ExpenseAccountingStatus accrualStatus,
            @RequestParam(value = "reimbursementStatus", required = false) ExpenseReimbursementStatus reimbursementStatus,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "sortBy", defaultValue = "claimDate") String sortBy,
            @RequestParam(value = "sortDir", defaultValue = "DESC") String sortDir,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {

        String type = reportType.trim().toUpperCase(Locale.ROOT);
        byte[] bytes = switch (type) {
            case "SUMMARY" -> exportService.exportSummary(
                    orgId, financialYearId, fromDate, toDate, employeeId, departmentId, categoryId,
                    status, accrualStatus, reimbursementStatus, format);
            case "CLAIM_REGISTER" -> exportService.exportClaimRegister(
                    orgId, financialYearId, fromDate, toDate, employeeId, departmentId, categoryId,
                    status, accrualStatus, reimbursementStatus, search, sortBy, sortDir, format);
            case "CATEGORY" -> exportService.exportCategoryReport(
                    orgId, financialYearId, fromDate, toDate, employeeId, departmentId, categoryId, status, format);
            case "EMPLOYEE" -> exportService.exportEmployeeReport(
                    orgId, financialYearId, fromDate, toDate, employeeId, departmentId, categoryId, status, format);
            case "DEPARTMENT" -> exportService.exportDepartmentReport(
                    orgId, financialYearId, fromDate, toDate, departmentId, categoryId, status, format);
            case "AGING" -> exportService.exportAgingReport(orgId, asOfDate, employeeId, departmentId, categoryId, format);
            case "RECONCILIATION" -> exportService.exportReconciliation(orgId, financialYearId, fromDate, toDate, format);
            case "PAYMENTS" -> exportService.exportPaymentHistory(orgId, format);
            default -> throw new IllegalArgumentException("Unsupported expense export type: " + reportType);
        };

        MediaType mt = switch (format) {
            case CSV -> MediaType.parseMediaType("text/csv");
            case XLSX -> MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            case PDF -> MediaType.APPLICATION_PDF;
        };
        String safeFile = "expense-" + type.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "")
                + "." + format.name().toLowerCase(Locale.ROOT);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + safeFile + "\"")
                .contentType(mt)
                .body(bytes);
    }
}
