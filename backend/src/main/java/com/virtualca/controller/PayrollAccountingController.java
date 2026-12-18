package com.virtualca.controller;

import com.virtualca.dto.hr.*;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.hr.PayrollAccountingService;
import com.virtualca.service.hr.PayrollDisbursementService;
import com.virtualca.service.hr.PayrollReconciliationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/payroll")
public class PayrollAccountingController {

    private final PayrollAccountingService accountingService;
    private final PayrollDisbursementService disbursementService;
    private final PayrollReconciliationService reconciliationService;

    public PayrollAccountingController(PayrollAccountingService accountingService,
                                       PayrollDisbursementService disbursementService,
                                       PayrollReconciliationService reconciliationService) {
        this.accountingService = accountingService;
        this.disbursementService = disbursementService;
        this.reconciliationService = reconciliationService;
    }

    @PostMapping("/accounting/runs/{runId}/accrual")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollAccountingRecordResponse> postAccrual(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("runId") UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody PayrollAccrualPostRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(accountingService.postAccrual(orgId, runId, request, principal.getId(), principal.getEmail()));
    }

    @GetMapping("/accounting/runs/{runId}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollAccountingRecordResponse> getAccrualByRun(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("runId") UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(accountingService.getAccrualByRun(orgId, runId));
    }

    @GetMapping("/accounting/history")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<PayrollAccountingRecordResponse>> listAccrualHistory(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(accountingService.listAccrualHistory(orgId));
    }

    @PostMapping("/accounting/runs/{runId}/reverse")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollAccountingRecordResponse> reverseAccrual(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("runId") UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody PayrollReasonRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(
                accountingService.reverseAccrual(orgId, runId, request.getReason(), principal.getId(), principal.getEmail()));
    }

    @PostMapping("/disbursements")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollPaymentAllocationResponse> disburseSalary(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody PayrollDisbursementRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(disbursementService.disburseSalary(orgId, request, principal.getId(), principal.getEmail()));
    }

    @PostMapping("/disbursements/{allocationId}/reverse")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollPaymentAllocationResponse> reverseDisbursement(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("allocationId") UUID allocationId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody PayrollReasonRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(
                disbursementService.reverseDisbursement(orgId, allocationId, request.getReason(), principal.getId(), principal.getEmail()));
    }

    @GetMapping("/disbursements/runs/{runId}/payables")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<PayrollEmployeePayableResponse>> getRunEmployeePayables(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("runId") UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(disbursementService.getRunEmployeePayables(orgId, runId));
    }

    @GetMapping("/disbursements/runs/{runId}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<PayrollPaymentAllocationResponse>> listRunAllocations(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("runId") UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(disbursementService.listRunAllocations(orgId, runId));
    }

    @GetMapping("/disbursements/employees/{employeeId}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<PayrollPaymentAllocationResponse>> listEmployeeAllocations(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("employeeId") UUID employeeId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(disbursementService.listEmployeeAllocations(orgId, employeeId));
    }

    @GetMapping("/reports/runs/{runId}/reconciliation")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollReconciliationResponse> getReconciliation(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("runId") UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reconciliationService.getReconciliation(orgId, runId));
    }
}
