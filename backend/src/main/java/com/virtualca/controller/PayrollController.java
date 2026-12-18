package com.virtualca.controller;

import com.virtualca.dto.hr.*;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.hr.PayrollPeriodService;
import com.virtualca.service.hr.PayrollRunService;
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
public class PayrollController {

    private final PayrollPeriodService periodService;
    private final PayrollRunService runService;

    public PayrollController(PayrollPeriodService periodService, PayrollRunService runService) {
        this.periodService = periodService;
        this.runService = runService;
    }

    @GetMapping("/periods")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<PayrollPeriodResponse>> listPeriods(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(periodService.listPeriods(orgId));
    }

    @GetMapping("/periods/{periodId}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollPeriodResponse> getPeriod(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("periodId") UUID periodId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(periodService.getPeriod(orgId, periodId));
    }

    @PostMapping("/periods")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollPeriodResponse> createPeriod(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody PayrollPeriodRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(periodService.createPeriod(orgId, request, principal.getId(), principal.getUsername()));
    }

    @PostMapping("/periods/{periodId}/close")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollPeriodResponse> closePeriod(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("periodId") UUID periodId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(periodService.closePeriod(orgId, periodId, principal.getId(), principal.getUsername()));
    }

    @GetMapping("/runs")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<PayrollRunResponse>> listRuns(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(runService.listRuns(orgId));
    }

    @GetMapping("/runs/{runId}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollRunResponse> getRun(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("runId") UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(runService.getRun(orgId, runId));
    }

    @PostMapping("/runs")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollRunResponse> createRun(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody PayrollRunCreateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(runService.createRun(orgId, request.getPayrollPeriodId(), principal.getId(), principal.getUsername()));
    }

    @PostMapping("/runs/{runId}/calculate")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollRunResponse> calculateRun(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("runId") UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(runService.calculateRun(orgId, runId, false, principal.getId(), principal.getUsername()));
    }

    @PostMapping("/runs/{runId}/recalculate")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollRunResponse> recalculateRun(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("runId") UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(runService.calculateRun(orgId, runId, true, principal.getId(), principal.getUsername()));
    }

    @GetMapping("/runs/{runId}/items")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<PayrollRunItemResponse>> getRunItems(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("runId") UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(runService.getRunItems(orgId, runId));
    }

    @GetMapping("/runs/{runId}/items/{itemId}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollRunItemResponse> getRunItemDetails(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("runId") UUID runId,
            @PathVariable("itemId") UUID itemId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(runService.getRunItemDetails(orgId, runId, itemId));
    }

    @PostMapping("/runs/{runId}/submit")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollRunResponse> submitRun(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("runId") UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(runService.submitRun(orgId, runId, principal.getId(), principal.getUsername()));
    }

    @PostMapping("/runs/{runId}/approve")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollRunResponse> approveRun(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("runId") UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(runService.approveRun(orgId, runId, principal.getId(), principal.getUsername()));
    }

    @PostMapping("/runs/{runId}/reject")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollRunResponse> rejectRun(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("runId") UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody PayrollReasonRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(runService.rejectRun(orgId, runId, request.getReason(), principal.getId(), principal.getUsername()));
    }

    @PostMapping("/runs/{runId}/finalize")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollRunResponse> finalizeRun(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("runId") UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(runService.finalizeRun(orgId, runId, principal.getId(), principal.getUsername()));
    }

    @PostMapping("/runs/{runId}/cancel")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PayrollRunResponse> cancelRun(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("runId") UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody PayrollReasonRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(runService.cancelRun(orgId, runId, request.getReason(), principal.getId(), principal.getUsername()));
    }
}
