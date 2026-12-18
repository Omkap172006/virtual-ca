package com.virtualca.controller;

import com.virtualca.model.hr.AttendanceStatus;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.hr.AttendanceCorrectionService;
import com.virtualca.service.hr.AttendanceImportService;
import com.virtualca.service.hr.AttendanceReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/attendance")
public class AttendanceStage15EController {

    private final AttendanceImportService importService;
    private final AttendanceCorrectionService correctionService;
    private final AttendanceReportService reportService;

    public AttendanceStage15EController(AttendanceImportService importService,
                                        AttendanceCorrectionService correctionService,
                                        AttendanceReportService reportService) {
        this.importService = importService;
        this.correctionService = correctionService;
        this.reportService = reportService;
    }

    // ---- CSV Bulk Import ----

    @GetMapping("/import/template")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<byte[]> downloadTemplate(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"attendance-template.csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(AttendanceImportService.CSV_TEMPLATE.getBytes(StandardCharsets.UTF_8));
    }

    @PostMapping("/import/preview")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> previewImport(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(importService.previewCsv(orgId, body.get("fileName"), body.get("csvContent")));
    }

    @PostMapping("/import/commit")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> commitImport(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(importService.importCsv(
                orgId, body.get("fileName"), body.get("csvContent"), principal.getId(), principal.getEmail()));
    }

    @GetMapping("/import/batches")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<Map<String, Object>>> listBatches(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(importService.listBatches(orgId));
    }

    @GetMapping("/import/batches/{batchId}/rows")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<Map<String, Object>>> listBatchRows(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("batchId") UUID batchId,
            @RequestParam(value = "rowStatus", required = false) String rowStatus,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(importService.listBatchRows(orgId, batchId, rowStatus));
    }

    // ---- Immutable Attendance Corrections ----

    @PostMapping("/{recordId}/correct")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> correctRecord(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("recordId") UUID recordId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserPrincipal principal) {
        AttendanceStatus status = body.get("status") != null && !String.valueOf(body.get("status")).isBlank()
                ? AttendanceStatus.valueOf(String.valueOf(body.get("status")).toUpperCase()) : null;
        UUID shiftId = body.get("shiftId") != null && !String.valueOf(body.get("shiftId")).isBlank()
                ? UUID.fromString(String.valueOf(body.get("shiftId"))) : null;
        OffsetDateTime checkIn = body.get("checkInAt") != null && !String.valueOf(body.get("checkInAt")).isBlank()
                ? OffsetDateTime.parse(String.valueOf(body.get("checkInAt"))) : null;
        OffsetDateTime checkOut = body.get("checkOutAt") != null && !String.valueOf(body.get("checkOutAt")).isBlank()
                ? OffsetDateTime.parse(String.valueOf(body.get("checkOutAt"))) : null;
        String timezone = body.get("timezone") != null ? String.valueOf(body.get("timezone")) : null;
        String remarks = body.get("remarks") != null ? String.valueOf(body.get("remarks")) : null;
        String reason = body.get("reason") != null ? String.valueOf(body.get("reason")) : null;
        boolean derive = Boolean.parseBoolean(String.valueOf(body.getOrDefault("deriveStatusFromHours", false)));

        return ResponseEntity.ok(correctionService.correctAttendance(
                orgId, recordId, status, shiftId, checkIn, checkOut, timezone, remarks, reason, derive,
                principal.getId(), principal.getEmail()));
    }

    @GetMapping("/{recordId}/corrections")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<Map<String, Object>>> listRecordCorrections(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("recordId") UUID recordId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(correctionService.listForRecord(orgId, recordId));
    }

    @GetMapping("/corrections")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<Map<String, Object>>> searchCorrections(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam(value = "employeeId", required = false) UUID employeeId,
            @RequestParam(value = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(value = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(correctionService.searchHistory(orgId, employeeId, startDate, endDate));
    }

    // ---- Reports & Exports ----

    @GetMapping("/reports/departments")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<Map<String, Object>>> departmentReport(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("startDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam("endDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.departmentSummary(orgId, startDate, endDate));
    }

    @GetMapping("/reports/absences")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<Map<String, Object>>> absencesReport(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("startDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam("endDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "departmentId", required = false) UUID departmentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.absenceAndHalfDayReport(orgId, startDate, endDate, departmentId));
    }

    @GetMapping("/reports/late-early")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<Map<String, Object>>> lateEarlyReport(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("startDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam("endDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "departmentId", required = false) UUID departmentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.lateAndEarlyReport(orgId, startDate, endDate, departmentId));
    }

    @GetMapping("/reports/missing-punch")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<Map<String, Object>>> missingPunchReport(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("startDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam("endDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "departmentId", required = false) UUID departmentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reportService.missingPunchReport(orgId, startDate, endDate, departmentId));
    }

    @GetMapping("/reports/export/{reportType}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<byte[]> exportReport(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("reportType") String reportType,
            @RequestParam("format") String format,
            @RequestParam("startDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam("endDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "departmentId", required = false) UUID departmentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        List<Map<String, Object>> rows = switch (reportType.toUpperCase()) {
            case "DEPARTMENTS" -> reportService.departmentSummary(orgId, startDate, endDate);
            case "ABSENCES" -> reportService.absenceAndHalfDayReport(orgId, startDate, endDate, departmentId);
            case "LATE_EARLY" -> reportService.lateAndEarlyReport(orgId, startDate, endDate, departmentId);
            case "MISSING_PUNCH" -> reportService.missingPunchReport(orgId, startDate, endDate, departmentId);
            case "CORRECTIONS" -> correctionService.searchHistory(orgId, null, startDate, endDate);
            default -> throw new IllegalArgumentException("Unsupported report type: " + reportType);
        };
        if ("XLSX".equalsIgnoreCase(format)) {
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"attendance-" + reportType.toLowerCase() + ".xlsx\"")
                    .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .body(reportService.exportXlsx(reportType.toUpperCase(), rows));
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"attendance-" + reportType.toLowerCase() + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(reportService.exportCsv(rows));
    }
}
