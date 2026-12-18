package com.virtualca.controller;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.hr.*;
import com.virtualca.service.accounting.AccountingExportService.ExportFormat;
import com.virtualca.service.hr.PayrollExportService;
import com.virtualca.service.hr.PayrollReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/payroll/reports")
public class PayrollReportController {

    private final PayrollReportService reportService;
    private final PayrollExportService exportService;

    public PayrollReportController(PayrollReportService reportService, PayrollExportService exportService) {
        this.reportService = reportService;
        this.exportService = exportService;
    }

    @GetMapping("/summary")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollReportSummaryResponse> getSummary(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam(value = "financialYear", required = false) String financialYear,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.getSummary(orgId, financialYear, fromDate, toDate));
    }

    @GetMapping("/register")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PaginatedResponse<PayrollRegisterRowResponse>> getRegister(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("payrollRunId") UUID runId,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.getRegister(orgId, runId, page, size));
    }

    @GetMapping("/departments")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<PayrollGroupSummaryRow>> getDepartmentSummary(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("payrollRunId") UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.getDepartmentSummary(orgId, runId));
    }

    @GetMapping("/designations")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<PayrollGroupSummaryRow>> getDesignationSummary(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("payrollRunId") UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.getDesignationSummary(orgId, runId));
    }

    @GetMapping("/components")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<PayrollComponentSummaryRow>> getComponentBreakdown(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("payrollRunId") UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.getComponentBreakdown(orgId, runId));
    }

    @GetMapping("/tds")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<PayrollTdsReportRow>> getTdsReport(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("financialYear") String financialYear,
            @RequestParam(value = "payrollRunId", required = false) UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.getTdsReport(orgId, financialYear, runId));
    }

    @GetMapping("/joinings-exits")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<EmployeeJoiningExitRow>> getJoiningsExits(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.getJoiningsExits(orgId, fromDate, toDate));
    }

    @GetMapping("/statement")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<EmployeeSalaryStatementResponse> getSalaryStatement(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("payrollRunId") UUID runId,
            @RequestParam("employeeId") UUID employeeId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.getSalaryStatement(orgId, runId, employeeId));
    }

    @GetMapping("/statement/pdf")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<byte[]> exportSalaryStatementPdf(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("payrollRunId") UUID runId,
            @RequestParam("employeeId") UUID employeeId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        byte[] bytes = exportService.exportSalaryStatementPdf(orgId, runId, employeeId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"salary-statement-" + runId + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(bytes);
    }

    @GetMapping("/audit-activity")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<PayrollAuditActivityRow>> getAuditActivity(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.getRecentAuditActivity(orgId));
    }

    @GetMapping("/export/{reportType}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<byte[]> exportReport(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("reportType") String reportType,
            @RequestParam("format") ExportFormat format,
            @RequestParam(value = "payrollRunId", required = false) UUID runId,
            @RequestParam(value = "financialYear", required = false) String financialYear,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        String type = reportType.trim().toUpperCase();
        byte[] bytes = switch (type) {
            case "REGISTER" -> exportService.exportRegister(orgId, runId, format);
            case "DEPARTMENT" -> exportService.exportDepartmentSummary(orgId, runId, format);
            case "RECONCILIATION" -> exportService.exportReconciliation(orgId, runId, format);
            case "DISBURSEMENT" -> exportService.exportDisbursements(orgId, runId, format);
            case "TDS" -> exportService.exportTdsReport(orgId, financialYear != null ? financialYear : "2026-27", runId, format);
            case "JOININGS_EXITS" -> exportService.exportJoiningsExits(orgId, fromDate, toDate, format);
            default -> throw new IllegalArgumentException("Unsupported payroll export type: " + reportType);
        };
        MediaType mt = switch (format) {
            case CSV -> MediaType.parseMediaType("text/csv");
            case XLSX -> MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            case PDF -> MediaType.APPLICATION_PDF;
        };
        String ext = format.name().toLowerCase();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"payroll-" + type.toLowerCase() + "." + ext + "\"")
                .contentType(mt)
                .body(bytes);
    }
}
