package com.virtualca.controller;

import com.virtualca.dto.gst.*;
import com.virtualca.model.gst.GstReturnType;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.gst.GstGlReconciliationService;
import com.virtualca.service.gst.GstReturnPeriodService;
import com.virtualca.service.gst.GstReturnSubmissionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/gst/returns")
public class GstReturnController {

    private final GstReturnPeriodService periodService;
    private final GstReturnSubmissionService submissionService;
    private final GstGlReconciliationService reconciliationService;

    public GstReturnController(GstReturnPeriodService periodService,
                               GstReturnSubmissionService submissionService,
                               GstGlReconciliationService reconciliationService) {
        this.periodService = periodService;
        this.submissionService = submissionService;
        this.reconciliationService = reconciliationService;
    }

    @GetMapping("/periods")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<GstReturnPeriodResponse>> listPeriods(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(periodService.listPeriods(orgId));
    }

    @GetMapping("/periods/{id}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<GstReturnPeriodResponse> getPeriodById(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(periodService.getPeriodById(orgId, id));
    }

    @PostMapping("/periods/generate")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<GstReturnPeriodResponse>> generatePeriods(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("financialYearId") UUID financialYearId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(periodService.generatePeriodsForFinancialYear(orgId, financialYearId, principal.getId(), principal.getUsername()));
    }

    // ==================== GSTR-1 ====================

    @GetMapping("/gstr1")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<Gstr1ReportResponse> getGstr1(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("returnPeriodId") UUID returnPeriodId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(submissionService.getGstr1View(orgId, returnPeriodId));
    }

    @PostMapping("/gstr1/generate")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstReturnSubmissionResponse> generateGstr1(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("returnPeriodId") UUID returnPeriodId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(submissionService.generateDraft(orgId, returnPeriodId, GstReturnType.GSTR1, principal.getId(), principal.getUsername()));
    }

    @PostMapping("/gstr1/recalculate")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstReturnSubmissionResponse> recalculateGstr1(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("returnPeriodId") UUID returnPeriodId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(
                submissionService.recalculateDraft(orgId, returnPeriodId, GstReturnType.GSTR1, principal.getId(), principal.getUsername()));
    }

    @PostMapping("/gstr1/finalize")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstReturnSubmissionResponse> finalizeGstr1(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("returnPeriodId") UUID returnPeriodId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody(required = false) GstReturnFinalizeRequest body,
            @AuthenticationPrincipal UserPrincipal principal) {
        String ref = body != null ? body.getFilingReference() : null;
        return ResponseEntity.ok(
                submissionService.finalizeReturn(orgId, returnPeriodId, GstReturnType.GSTR1, ref, principal.getId(), principal.getUsername()));
    }

    // ==================== GSTR-3B ====================

    @GetMapping("/gstr3b")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<Gstr3bReportResponse> getGstr3b(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("returnPeriodId") UUID returnPeriodId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(submissionService.getGstr3bView(orgId, returnPeriodId));
    }

    @PostMapping("/gstr3b/generate")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstReturnSubmissionResponse> generateGstr3b(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("returnPeriodId") UUID returnPeriodId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(submissionService.generateDraft(orgId, returnPeriodId, GstReturnType.GSTR3B, principal.getId(), principal.getUsername()));
    }

    @PostMapping("/gstr3b/recalculate")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstReturnSubmissionResponse> recalculateGstr3b(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("returnPeriodId") UUID returnPeriodId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(
                submissionService.recalculateDraft(orgId, returnPeriodId, GstReturnType.GSTR3B, principal.getId(), principal.getUsername()));
    }

    @PostMapping("/gstr3b/finalize")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstReturnSubmissionResponse> finalizeGstr3b(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("returnPeriodId") UUID returnPeriodId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody(required = false) GstReturnFinalizeRequest body,
            @AuthenticationPrincipal UserPrincipal principal) {
        String ref = body != null ? body.getFilingReference() : null;
        return ResponseEntity.ok(
                submissionService.finalizeReturn(orgId, returnPeriodId, GstReturnType.GSTR3B, ref, principal.getId(), principal.getUsername()));
    }

    // ==================== Reconciliation & History ====================

    @GetMapping("/reconciliation")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<GstGlReconciliationResponse> reconcilePeriod(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("returnPeriodId") UUID returnPeriodId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reconciliationService.reconcilePeriod(orgId, returnPeriodId));
    }

    @GetMapping("/history")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<GstReturnSubmissionResponse>> getHistory(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam(value = "returnPeriodId", required = false) UUID returnPeriodId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(submissionService.getHistory(orgId, returnPeriodId));
    }
}
