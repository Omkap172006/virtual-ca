package com.virtualca.controller;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.hr.*;
import com.virtualca.model.hr.LeaveApplicationStatus;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.hr.LeaveApplicationService;
import com.virtualca.service.hr.LeaveBalanceService;
import com.virtualca.service.hr.LeavePolicyService;
import com.virtualca.service.hr.LeaveTypeService;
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
@RequestMapping("/api/hr/leave")
public class LeaveController {

    private final LeaveTypeService leaveTypeService;
    private final LeavePolicyService leavePolicyService;
    private final LeaveBalanceService leaveBalanceService;
    private final LeaveApplicationService leaveApplicationService;

    public LeaveController(LeaveTypeService leaveTypeService,
                           LeavePolicyService leavePolicyService,
                           LeaveBalanceService leaveBalanceService,
                           LeaveApplicationService leaveApplicationService) {
        this.leaveTypeService = leaveTypeService;
        this.leavePolicyService = leavePolicyService;
        this.leaveBalanceService = leaveBalanceService;
        this.leaveApplicationService = leaveApplicationService;
    }

    // ---- Leave Types ----

    @GetMapping("/types")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<LeaveTypeResponse>> listTypes(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam(value = "activeOnly", required = false) Boolean activeOnly,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(leaveTypeService.list(orgId, activeOnly));
    }

    @GetMapping("/types/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<LeaveTypeResponse> getType(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(leaveTypeService.getById(orgId, id));
    }

    @PostMapping("/types")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<LeaveTypeResponse> createType(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody LeaveTypeRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(leaveTypeService.create(orgId, request, principal.getId(), principal.getEmail()));
    }

    @PutMapping("/types/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<LeaveTypeResponse> updateType(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody LeaveTypeRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(leaveTypeService.update(orgId, id, request, principal.getId(), principal.getEmail()));
    }

    @PostMapping("/types/{id}/activate")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<LeaveTypeResponse> activateType(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(leaveTypeService.setActive(orgId, id, true, principal.getId(), principal.getEmail()));
    }

    @PostMapping("/types/{id}/deactivate")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<LeaveTypeResponse> deactivateType(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(leaveTypeService.setActive(orgId, id, false, principal.getId(), principal.getEmail()));
    }

    // ---- Leave Policies ----

    @GetMapping("/policies")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<LeavePolicyResponse>> listPolicies(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(leavePolicyService.list(orgId));
    }

    @PostMapping("/policies")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<LeavePolicyResponse> createPolicy(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody LeavePolicyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(leavePolicyService.create(orgId, request, principal.getId(), principal.getEmail()));
    }

    @PutMapping("/policies/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<LeavePolicyResponse> updatePolicy(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody LeavePolicyRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(leavePolicyService.update(orgId, id, request, principal.getId(), principal.getEmail()));
    }

    // ---- Leave Balances ----

    @GetMapping("/balances")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<LeaveBalanceResponse>> listOrgBalances(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("leaveYear") int leaveYear,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(leaveBalanceService.listForOrg(orgId, leaveYear));
    }

    @GetMapping("/balances/employee/{employeeId}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<LeaveBalanceResponse>> listEmployeeBalances(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("employeeId") UUID employeeId,
            @RequestParam("leaveYear") int leaveYear,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(leaveBalanceService.listForEmployee(orgId, employeeId, leaveYear));
    }

    @GetMapping("/balances/{balanceId}/transactions")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<LeaveBalanceTransactionResponse>> listBalanceTransactions(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("balanceId") UUID balanceId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(leaveBalanceService.listTransactions(orgId, balanceId));
    }

    @PostMapping("/balances/opening")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<LeaveBalanceResponse> recordOpeningBalance(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody LeaveBalanceOpeningRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(leaveBalanceService.recordOpeningBalance(orgId, request, principal.getId(), principal.getEmail()));
    }

    @PostMapping("/balances/accrual")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<LeaveBalanceResponse> recordAccrual(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody LeaveBalanceAccrualRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(leaveBalanceService.recordAccrual(orgId, request, principal.getId(), principal.getEmail()));
    }

    @PostMapping("/balances/adjust")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<LeaveBalanceResponse> adjustBalance(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody LeaveBalanceAdjustmentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(leaveBalanceService.adjustBalance(orgId, request, principal.getId(), principal.getEmail()));
    }

    // ---- Leave Applications (Admin; Approval/Rejection belongs to Stage 15C) ----

    @GetMapping("/applications")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PaginatedResponse<LeaveApplicationResponse>> searchApplications(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam(value = "employeeId", required = false) UUID employeeId,
            @RequestParam(value = "leaveTypeId", required = false) UUID leaveTypeId,
            @RequestParam(value = "status", required = false) LeaveApplicationStatus status,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(leaveApplicationService.search(orgId, employeeId, leaveTypeId, status, fromDate, toDate, page, size));
    }

    @GetMapping("/applications/{appId}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<LeaveApplicationResponse> getApplication(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("appId") UUID appId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(leaveApplicationService.getById(orgId, appId));
    }

    @PostMapping("/applications")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<LeaveApplicationResponse> createApplication(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody LeaveApplicationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        if (request.getEmployeeId() == null) {
            throw new IllegalArgumentException("employeeId is required when creating a leave application on behalf of an employee");
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(leaveApplicationService.createDraft(orgId, request.getEmployeeId(), request, principal.getId(), principal.getEmail()));
    }

    @PutMapping("/applications/{appId}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<LeaveApplicationResponse> updateApplication(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("appId") UUID appId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody LeaveApplicationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(leaveApplicationService.updateDraft(orgId, appId, request, null, principal.getId(), principal.getEmail()));
    }

    @PostMapping("/applications/{appId}/submit")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<LeaveApplicationResponse> submitApplication(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("appId") UUID appId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(leaveApplicationService.submitApplication(orgId, appId, null, principal.getId(), principal.getEmail()));
    }

    @PostMapping("/applications/{appId}/approve")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<LeaveApplicationResponse> approveApplication(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("appId") UUID appId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(leaveApplicationService.approveApplication(orgId, appId, principal.getId(), principal.getEmail()));
    }

    @PostMapping("/applications/{appId}/reject")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<LeaveApplicationResponse> rejectApplication(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("appId") UUID appId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody LeaveDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(leaveApplicationService.rejectApplication(orgId, appId, request.getReason(), principal.getId(), principal.getEmail()));
    }

    @PostMapping("/applications/{appId}/cancel")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<LeaveApplicationResponse> cancelApplication(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("appId") UUID appId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody(required = false) LeaveDecisionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String reason = request != null ? request.getReason() : null;
        return ResponseEntity.ok(leaveApplicationService.cancelApplication(orgId, appId, reason, null, principal.getId(), principal.getEmail()));
    }
}
