package com.virtualca.controller;

import com.virtualca.dto.hr.AttendanceRecordResponse;
import com.virtualca.dto.hr.AttendanceSummaryResponse;
import com.virtualca.dto.hr.EmployeeShiftAssignmentResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.hr.Employee;
import com.virtualca.repository.hr.EmployeeRepository;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.hr.AttendanceService;
import com.virtualca.service.hr.EmployeeShiftAssignmentService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/self-service/attendance")
public class AttendanceSelfServiceController {

    private final EmployeeRepository employeeRepository;
    private final AttendanceService attendanceService;
    private final EmployeeShiftAssignmentService shiftAssignmentService;

    public AttendanceSelfServiceController(EmployeeRepository employeeRepository,
                                           AttendanceService attendanceService,
                                           EmployeeShiftAssignmentService shiftAssignmentService) {
        this.employeeRepository = employeeRepository;
        this.attendanceService = attendanceService;
        this.shiftAssignmentService = shiftAssignmentService;
    }

    private Employee resolveLinkedEmployee(UUID orgId, UUID userId) {
        return employeeRepository.findByOrganizationIdAndUserId(orgId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("No employee profile is linked to your user account in this organization"));
    }

    @GetMapping("/history")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<AttendanceRecordResponse>> getMyHistory(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("startDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam("endDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        Employee emp = resolveLinkedEmployee(orgId, principal.getId());
        return ResponseEntity.ok(attendanceService.getByEmployeeRange(orgId, emp.getId(), startDate, endDate));
    }

    @GetMapping("/summary")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<AttendanceSummaryResponse> getMySummary(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("year") int year,
            @RequestParam("month") int month,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        Employee emp = resolveLinkedEmployee(orgId, principal.getId());
        List<AttendanceSummaryResponse> list = attendanceService.getMonthlySummaries(orgId, year, month, emp.getId(), null);
        return ResponseEntity.ok(list.isEmpty() ? new AttendanceSummaryResponse() : list.get(0));
    }

    @GetMapping("/shift")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<EmployeeShiftAssignmentResponse> getMyShift(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam(value = "date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        Employee emp = resolveLinkedEmployee(orgId, principal.getId());
        LocalDate target = date != null ? date : LocalDate.now();
        return shiftAssignmentService.getEffectiveAssignmentResponse(orgId, emp.getId(), target)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
