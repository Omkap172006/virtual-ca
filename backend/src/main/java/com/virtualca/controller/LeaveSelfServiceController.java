package com.virtualca.controller;

import com.virtualca.dto.hr.LeaveApplicationRequest;
import com.virtualca.dto.hr.LeaveApplicationResponse;
import com.virtualca.dto.hr.LeaveBalanceResponse;
import com.virtualca.dto.hr.LeaveDecisionRequest;
import com.virtualca.dto.hr.LeaveTypeResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.hr.Employee;
import com.virtualca.repository.hr.EmployeeRepository;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.hr.LeaveApplicationService;
import com.virtualca.service.hr.LeaveBalanceService;
import com.virtualca.service.hr.LeaveTypeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/self-service/leave")
public class LeaveSelfServiceController {

    private final EmployeeRepository employeeRepository;
    private final LeaveTypeService leaveTypeService;
    private final LeaveBalanceService leaveBalanceService;
    private final LeaveApplicationService leaveApplicationService;

    public LeaveSelfServiceController(EmployeeRepository employeeRepository,
                                      LeaveTypeService leaveTypeService,
                                      LeaveBalanceService leaveBalanceService,
                                      LeaveApplicationService leaveApplicationService) {
        this.employeeRepository = employeeRepository;
        this.leaveTypeService = leaveTypeService;
        this.leaveBalanceService = leaveBalanceService;
        this.leaveApplicationService = leaveApplicationService;
    }

    private Employee resolveLinkedEmployee(UUID orgId, UUID userId) {
        return employeeRepository.findByOrganizationIdAndUserId(orgId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("No employee profile is linked to your user account in this organization"));
    }

    @GetMapping("/types")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<LeaveTypeResponse>> listActiveTypes(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        resolveLinkedEmployee(orgId, principal.getId());
        return ResponseEntity.ok(leaveTypeService.list(orgId, true));
    }

    @GetMapping("/balances")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<LeaveBalanceResponse>> listMyBalances(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("leaveYear") int leaveYear,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        Employee emp = resolveLinkedEmployee(orgId, principal.getId());
        return ResponseEntity.ok(leaveBalanceService.listForEmployee(orgId, emp.getId(), leaveYear));
    }

    @GetMapping("/applications")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<LeaveApplicationResponse>> listMyApplications(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        Employee emp = resolveLinkedEmployee(orgId, principal.getId());
        return ResponseEntity.ok(leaveApplicationService.listForEmployee(orgId, emp.getId()));
    }

    @GetMapping("/applications/{appId}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<LeaveApplicationResponse> getMyApplication(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("appId") UUID appId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        Employee emp = resolveLinkedEmployee(orgId, principal.getId());
        LeaveApplicationResponse resp = leaveApplicationService.getById(orgId, appId);
        if (!emp.getId().equals(resp.getEmployeeId())) {
            throw new ResourceNotFoundException("Leave application not found");
        }
        return ResponseEntity.ok(resp);
    }

    @PostMapping("/applications")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<LeaveApplicationResponse> createMyDraft(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody LeaveApplicationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        // Always resolve employee from authenticated principal; never trust request.employeeId
        Employee emp = resolveLinkedEmployee(orgId, principal.getId());
        request.setEmployeeId(emp.getId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(leaveApplicationService.createDraft(orgId, emp.getId(), request, principal.getId(), principal.getEmail()));
    }

    @PutMapping("/applications/{appId}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<LeaveApplicationResponse> updateMyDraft(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("appId") UUID appId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody LeaveApplicationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        Employee emp = resolveLinkedEmployee(orgId, principal.getId());
        request.setEmployeeId(emp.getId());
        return ResponseEntity.ok(
                leaveApplicationService.updateDraft(orgId, appId, request, emp.getId(), principal.getId(), principal.getEmail()));
    }

    @PostMapping("/applications/{appId}/submit")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<LeaveApplicationResponse> submitMyApplication(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("appId") UUID appId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        Employee emp = resolveLinkedEmployee(orgId, principal.getId());
        return ResponseEntity.ok(
                leaveApplicationService.submitApplication(orgId, appId, emp.getId(), principal.getId(), principal.getEmail()));
    }

    @PostMapping("/applications/{appId}/cancel")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<LeaveApplicationResponse> cancelMyApplication(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("appId") UUID appId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody(required = false) LeaveDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        Employee emp = resolveLinkedEmployee(orgId, principal.getId());
        String reason = request != null ? request.getReason() : null;
        return ResponseEntity.ok(
                leaveApplicationService.cancelApplication(orgId, appId, reason, emp.getId(), principal.getId(), principal.getEmail()));
    }
}
