package com.virtualca.controller;

import com.virtualca.dto.hr.AttendanceRecordRequest;
import com.virtualca.dto.hr.AttendanceRecordResponse;
import com.virtualca.dto.hr.AttendanceSummaryResponse;
import com.virtualca.dto.hr.AttendanceSyncResultResponse;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.hr.AttendanceService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/attendance")
public class AttendanceController {

    private final AttendanceService attendanceService;

    public AttendanceController(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @PostMapping
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<AttendanceRecordResponse> create(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody AttendanceRecordRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(attendanceService.create(orgId, request, principal.getId(), principal.getEmail()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<AttendanceRecordResponse> update(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody AttendanceRecordRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(attendanceService.update(orgId, id, request, principal.getId(), principal.getEmail()));
    }

    @GetMapping("/employee/{employeeId}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<AttendanceRecordResponse>> getByEmployee(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("employeeId") UUID employeeId,
            @RequestParam("startDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam("endDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(attendanceService.getByEmployeeRange(orgId, employeeId, startDate, endDate));
    }

    @GetMapping("/daily")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<AttendanceRecordResponse>> getDailyGrid(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(value = "departmentId", required = false) UUID departmentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(attendanceService.getDailyGrid(orgId, date, departmentId));
    }

    @GetMapping("/summary")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<AttendanceSummaryResponse>> getMonthlySummary(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("year") int year,
            @RequestParam("month") int month,
            @RequestParam(value = "employeeId", required = false) UUID employeeId,
            @RequestParam(value = "departmentId", required = false) UUID departmentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(attendanceService.getMonthlySummaries(orgId, year, month, employeeId, departmentId));
    }

    @PostMapping("/sync")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<AttendanceSyncResultResponse> syncLeaveAndHolidays(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("startDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam("endDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(value = "employeeId", required = false) UUID employeeId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(attendanceService.syncLeaveAndHolidays(
                orgId, startDate, endDate, employeeId, principal.getId(), principal.getEmail()));
    }
}
