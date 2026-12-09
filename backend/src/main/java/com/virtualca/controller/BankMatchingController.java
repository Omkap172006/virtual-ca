package com.virtualca.controller;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.banking.*;
import com.virtualca.model.accounting.BankMatchStatus;
import com.virtualca.model.accounting.BankTransactionDirection;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.accounting.BankTransactionMatchingService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/accounting/banking")
public class BankMatchingController {

    private final BankTransactionMatchingService matchingService;

    public BankMatchingController(BankTransactionMatchingService matchingService) {
        this.matchingService = matchingService;
    }

    @GetMapping("/accounts/{accountId}/transactions/{transactionId}/suggestions")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<BankMatchSuggestionResponse>> getSuggestions(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @PathVariable("transactionId") UUID transactionId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(matchingService.getSuggestions(orgId, accountId, transactionId));
    }

    @GetMapping("/accounts/{accountId}/book-entries")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PaginatedResponse<BookEntryCandidateResponse>> listBookEntries(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "direction", required = false) BankTransactionDirection direction,
            @RequestParam(value = "fromDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(value = "toDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(value = "minAmount", required = false) BigDecimal minAmount,
            @RequestParam(value = "maxAmount", required = false) BigDecimal maxAmount,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "unmatchedOnly", defaultValue = "true") boolean unmatchedOnly,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(matchingService.listEligibleBookEntries(
                orgId, accountId, direction, fromDate, toDate, minAmount, maxAmount, search, unmatchedOnly, page, size));
    }

    @PostMapping("/transactions/{transactionId}/matches")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<BankTransactionMatchResponse>> createMatches(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("transactionId") UUID transactionId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody BankMatchCreateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        List<BankTransactionMatchResponse> created = matchingService.createMatches(
                orgId, transactionId, request, principal.getId(), principal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/transactions/{transactionId}/matches")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<BankTransactionMatchResponse>> listTransactionMatches(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("transactionId") UUID transactionId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(matchingService.listMatchesForTransaction(orgId, transactionId));
    }

    @GetMapping("/accounts/{accountId}/matches")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PaginatedResponse<BankTransactionMatchResponse>> listAccountMatches(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "status", required = false) BankMatchStatus status,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(matchingService.listMatchesForAccount(orgId, accountId, status, page, size));
    }

    @PostMapping("/matches/{matchId}/reverse")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<BankTransactionMatchResponse> reverseMatch(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("matchId") UUID matchId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody BankMatchReverseRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(matchingService.reverseMatch(
                orgId, matchId, request, principal.getId(), principal.getUsername()));
    }

    @GetMapping("/accounts/{accountId}/matching-summary")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<BankMatchingSummaryResponse> getMatchingSummary(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("accountId") UUID accountId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(matchingService.getMatchingSummary(orgId, accountId));
    }
}
