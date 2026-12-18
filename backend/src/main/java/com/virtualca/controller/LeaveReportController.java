package com.virtualca.controller;

import com.virtualca.service.accounting.AccountingExportService.ExportFormat;
import com.virtualca.service.hr.LeaveExportService;
import com.virtualca.service.hr.LeaveReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/leave/reports")
public class LeaveReportController {

    private final LeaveReportService reportService;
    private final LeaveExportService exportService;

    public LeaveReportController(LeaveReportService reportService, LeaveExportService exportService) {
        this.reportService = reportService;
        this.exportService = exportService;
    }

    @GetMapping("/balances")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<Map<String, Object>>> balanceSummary(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("leaveYear") int leaveYear,
            @RequestParam(value = "departmentId", required = false) UUID departmentId,
            @RequestParam(value = "leaveTypeId", required = false) UUID leaveTypeId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.getBalanceSummary(orgId, leaveYear, departmentId, leaveTypeId));
    }

    @GetMapping("/departments")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<Map<String, Object>>> departmentUtilization(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.getDepartmentUtilization(orgId, fromDate, toDate));
    }

    @GetMapping("/employees")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<Map<String, Object>>> employeeUtilization(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.getEmployeeUtilization(orgId, fromDate, toDate));
    }

    @GetMapping("/export/{reportType}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<byte[]> exportReport(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("reportType") String reportType,
            @RequestParam("format") ExportFormat format,
            @RequestParam(value = "leaveYear", defaultValue = "2026") int leaveYear,
            @RequestParam(value = "departmentId", required = false) UUID departmentId,
            @RequestParam(value = "leaveTypeId", required = false) UUID leaveTypeId,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        String type = reportType.trim().toUpperCase(Locale.ROOT);
        byte[] bytes = switch (type) {
            case "BALANCES" -> exportService.exportBalanceSummary(orgId, leaveYear, departmentId, leaveTypeId, format);
            case "DEPARTMENTS" -> exportService.exportDepartmentUtilization(orgId, fromDate, toDate, format);
            case "EMPLOYEES" -> exportService.exportEmployeeUtilization(orgId, fromDate, toDate, format);
            default -> throw new IllegalArgumentException("Unsupported leave export type: " + reportType);
        };
        MediaType mt = switch (format) {
            case CSV -> MediaType.parseMediaType("text/csv");
            case XLSX -> MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            case PDF -> MediaType.APPLICATION_PDF;
        };
        String safeFile = "leave-" + type.toLowerCase(Locale.ROOT) + "." + format.name().toLowerCase(Locale.ROOT);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + safeFile + "\"")
                .contentType(mt)
                .body(bytes);
    }
}
