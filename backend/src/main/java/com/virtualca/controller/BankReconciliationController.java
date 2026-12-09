package com.virtualca.controller;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.banking.BankReconciliationCreateRequest;
import com.virtualca.dto.accounting.banking.BankReconciliationFinalizeRequest;
import com.virtualca.dto.accounting.banking.BankReconciliationResponse;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.accounting.BankReconciliationService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/accounting/banking")
public class BankReconciliationController {

    private final BankReconciliationService reconciliationService;

    public BankReconciliationController(BankReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    @GetMapping("/accounts/{accountId}/reconciliations/preview")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<BankReconciliationResponse> previewReconciliation(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "asOfDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate,
            @RequestParam(value = "statementOpeningBalance", required = false) BigDecimal statementOpeningBalance,
            @RequestParam(value = "statementClosingBalance", required = false) BigDecimal statementClosingBalance) {
        return ResponseEntity.ok(reconciliationService.previewReconciliation(
                orgId, accountId, asOfDate, statementOpeningBalance, statementClosingBalance));
    }

    @PostMapping("/accounts/{accountId}/reconciliations")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<BankReconciliationResponse> createDraft(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody BankReconciliationCreateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        BankReconciliationResponse created = reconciliationService.createDraft(
                orgId, accountId, request, principal.getId(), principal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/accounts/{accountId}/reconciliations")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PaginatedResponse<BankReconciliationResponse>> listReconciliations(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(reconciliationService.listReconciliations(orgId, accountId, page, size));
    }

    @GetMapping("/reconciliations/{reconciliationId}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<BankReconciliationResponse> getReconciliation(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("reconciliationId") UUID reconciliationId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(reconciliationService.getReconciliation(orgId, reconciliationId));
    }

    @PostMapping("/reconciliations/{reconciliationId}/finalize")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<BankReconciliationResponse> finalizeReconciliation(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("reconciliationId") UUID reconciliationId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody(required = false) BankReconciliationFinalizeRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(reconciliationService.finalizeReconciliation(
                orgId, reconciliationId, request, principal.getId(), principal.getUsername()));
    }

    @GetMapping("/reconciliations/{reconciliationId}/export")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<byte[]> exportReconciliation(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("reconciliationId") UUID reconciliationId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        byte[] csv = reconciliationService.exportReconciliationCsv(orgId, reconciliationId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"bank_reconciliation_" + reconciliationId + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }
}
