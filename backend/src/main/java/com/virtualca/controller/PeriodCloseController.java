package com.virtualca.controller;

import com.virtualca.dto.accounting.PeriodCloseAcknowledgeRequest;
import com.virtualca.dto.accounting.PeriodCloseChecklistResponse;
import com.virtualca.dto.accounting.PeriodCloseEvaluateRequest;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.accounting.PeriodCloseChecklistService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/accounting/period-close/checklists")
public class PeriodCloseController {

    private final PeriodCloseChecklistService checklistService;

    public PeriodCloseController(PeriodCloseChecklistService checklistService) {
        this.checklistService = checklistService;
    }

    @PostMapping("/evaluate")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PeriodCloseChecklistResponse> evaluate(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody PeriodCloseEvaluateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(checklistService.evaluate(
                orgId, request.getAccountingPeriodId(), principal.getId(), principal.getEmail()));
    }

    @GetMapping("/{checklistId}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PeriodCloseChecklistResponse> getById(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("checklistId") UUID checklistId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(checklistService.getById(orgId, checklistId));
    }

    @GetMapping("/period/{periodId}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PeriodCloseChecklistResponse> getByPeriod(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("periodId") UUID periodId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(checklistService.getByPeriod(orgId, periodId));
    }

    @PostMapping("/{checklistId}/items/{itemId}/acknowledge")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<PeriodCloseChecklistResponse> acknowledgeItem(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("checklistId") UUID checklistId,
            @PathVariable("itemId") UUID itemId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody PeriodCloseAcknowledgeRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(checklistService.acknowledgeItem(
                orgId, checklistId, itemId, request.getReason(), principal.getId(), principal.getEmail()));
    }
}
