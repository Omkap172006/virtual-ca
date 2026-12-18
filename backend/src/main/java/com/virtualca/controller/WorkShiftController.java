package com.virtualca.controller;

import com.virtualca.dto.hr.EmployeeShiftAssignmentRequest;
import com.virtualca.dto.hr.EmployeeShiftAssignmentResponse;
import com.virtualca.dto.hr.WorkShiftRequest;
import com.virtualca.dto.hr.WorkShiftResponse;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.hr.EmployeeShiftAssignmentService;
import com.virtualca.service.hr.WorkShiftService;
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
@RequestMapping("/api/hr/shifts")
public class WorkShiftController {

    private final WorkShiftService workShiftService;
    private final EmployeeShiftAssignmentService assignmentService;

    public WorkShiftController(WorkShiftService workShiftService,
                               EmployeeShiftAssignmentService assignmentService) {
        this.workShiftService = workShiftService;
        this.assignmentService = assignmentService;
    }

    @GetMapping
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<WorkShiftResponse>> list(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam(value = "activeOnly", required = false) Boolean activeOnly,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(workShiftService.list(orgId, activeOnly));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<WorkShiftResponse> getById(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(workShiftService.getById(orgId, id));
    }

    @PostMapping
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<WorkShiftResponse> create(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody WorkShiftRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(workShiftService.create(orgId, request, principal.getId(), principal.getEmail()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<WorkShiftResponse> update(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody WorkShiftRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(workShiftService.update(orgId, id, request, principal.getId(), principal.getEmail()));
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<WorkShiftResponse> activate(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(workShiftService.setActive(orgId, id, true, principal.getId(), principal.getEmail()));
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<WorkShiftResponse> deactivate(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(workShiftService.setActive(orgId, id, false, principal.getId(), principal.getEmail()));
    }

    // ---- Assignments ----

    @GetMapping("/assignments")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<EmployeeShiftAssignmentResponse>> listAssignments(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam(value = "employeeId", required = false) UUID employeeId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        if (employeeId != null) {
            return ResponseEntity.ok(assignmentService.listForEmployee(orgId, employeeId));
        }
        return ResponseEntity.ok(assignmentService.listActiveForOrg(orgId));
    }

    @PostMapping("/assignments")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<EmployeeShiftAssignmentResponse> assign(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody EmployeeShiftAssignmentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(assignmentService.assign(orgId, request, principal.getId(), principal.getEmail()));
    }

    @PostMapping("/assignments/{assignmentId}/end")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<EmployeeShiftAssignmentResponse> endAssignment(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("assignmentId") UUID assignmentId,
            @RequestParam("effectiveTo") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate effectiveTo,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(assignmentService.endAssignment(orgId, assignmentId, effectiveTo, principal.getId(), principal.getEmail()));
    }
}
