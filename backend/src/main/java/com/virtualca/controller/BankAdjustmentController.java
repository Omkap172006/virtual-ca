package com.virtualca.controller;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.banking.*;
import com.virtualca.model.accounting.BankAdjustmentCategory;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.accounting.BankAdjustmentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.UUID;

@RestController
@RequestMapping("/api/accounting/banking")
public class BankAdjustmentController {

    private final BankAdjustmentService adjustmentService;

    public BankAdjustmentController(BankAdjustmentService adjustmentService) {
        this.adjustmentService = adjustmentService;
    }

    @GetMapping("/accounts/{accountId}/transactions/{transactionId}/adjustment-preview")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<BankAdjustmentPreviewResponse> previewAdjustment(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @PathVariable("transactionId") UUID transactionId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "category", required = false) BankAdjustmentCategory category,
            @RequestParam(value = "counterpartAccountId", required = false) UUID counterpartAccountId,
            @RequestParam(value = "amount", required = false) BigDecimal amount,
            @RequestParam(value = "narration", required = false) String narration) {
        return ResponseEntity.ok(adjustmentService.previewFromTransaction(
                orgId, accountId, transactionId, category, counterpartAccountId, amount, narration));
    }

    @PostMapping("/accounts/{accountId}/transactions/{transactionId}/adjustments")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<BankAdjustmentResponse> postFromTransaction(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @PathVariable("transactionId") UUID transactionId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody BankAdjustmentCreateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        BankAdjustmentResponse created = adjustmentService.postAdjustmentFromTransaction(
                orgId, accountId, transactionId, request, principal.getId(), principal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/accounts/{accountId}/adjustments/manual")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<BankAdjustmentResponse> postManual(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody BankAdjustmentCreateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        BankAdjustmentResponse created = adjustmentService.postManualAdjustment(
                orgId, accountId, request, principal.getId(), principal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/accounts/{accountId}/adjustments")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PaginatedResponse<BankAdjustmentResponse>> listAdjustments(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(adjustmentService.listAdjustments(orgId, accountId, page, size));
    }

    @GetMapping("/adjustments/{adjustmentId}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<BankAdjustmentResponse> getAdjustment(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("adjustmentId") UUID adjustmentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(adjustmentService.getAdjustment(orgId, adjustmentId));
    }

    @PostMapping("/adjustments/{adjustmentId}/reverse")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<BankAdjustmentResponse> reverseAdjustment(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("adjustmentId") UUID adjustmentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody BankAdjustmentReverseRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(adjustmentService.reverseAdjustment(
                orgId, adjustmentId, request, principal.getId(), principal.getUsername()));
    }
}
