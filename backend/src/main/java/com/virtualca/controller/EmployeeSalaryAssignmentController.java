package com.virtualca.controller;

import com.virtualca.dto.hr.EmployeeSalaryAssignmentEndRequest;
import com.virtualca.dto.hr.EmployeeSalaryAssignmentRequest;
import com.virtualca.dto.hr.EmployeeSalaryAssignmentResponse;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.hr.EmployeeSalaryAssignmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/employees/{employeeId}/salary-assignments")
public class EmployeeSalaryAssignmentController {

    private final EmployeeSalaryAssignmentService assignmentService;

    public EmployeeSalaryAssignmentController(EmployeeSalaryAssignmentService assignmentService) {
        this.assignmentService = assignmentService;
    }

    @GetMapping
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<EmployeeSalaryAssignmentResponse>> listAssignments(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("employeeId") UUID employeeId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(assignmentService.listAssignments(orgId, employeeId));
    }

    @PostMapping
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<EmployeeSalaryAssignmentResponse> createAssignment(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("employeeId") UUID employeeId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody EmployeeSalaryAssignmentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(assignmentService.createAssignment(
                        orgId, employeeId, request, principal.getId(), principal.getUsername()));
    }

    @PostMapping("/{assignmentId}/end")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<EmployeeSalaryAssignmentResponse> endAssignment(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("employeeId") UUID employeeId,
            @PathVariable("assignmentId") UUID assignmentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody EmployeeSalaryAssignmentEndRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(assignmentService.endAssignment(
                orgId, employeeId, assignmentId, request.getEffectiveTo(),
                principal.getId(), principal.getUsername()));
    }

    @PostMapping("/{assignmentId}/cancel")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<EmployeeSalaryAssignmentResponse> cancelAssignment(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("employeeId") UUID employeeId,
            @PathVariable("assignmentId") UUID assignmentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(assignmentService.cancelAssignment(
                orgId, employeeId, assignmentId, principal.getId(), principal.getUsername()));
    }
}
