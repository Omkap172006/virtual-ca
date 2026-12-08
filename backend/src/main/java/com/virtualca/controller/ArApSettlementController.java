package com.virtualca.controller;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.arap.*;
import com.virtualca.model.accounting.ArApPartyType;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.accounting.ArApSettlementService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/accounting/ar-ap")
public class ArApSettlementController {

    private final ArApSettlementService settlementService;

    public ArApSettlementController(ArApSettlementService settlementService) {
        this.settlementService = settlementService;
    }

    @PostMapping("/allocations")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<ArApAllocationResponse> createAllocation(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody ArApAllocationCreateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        ArApAllocationResponse created = settlementService.createManualAllocation(
                orgId, request, principal.getId(), principal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/allocations/{id}/reverse")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<ArApAllocationResponse> reverseAllocation(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody ArApAllocationReverseRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(settlementService.reverseAllocation(
                orgId, id, request.getReason(), request.getReversalDate(),
                principal.getId(), principal.getUsername()));
    }

    @GetMapping("/allocations")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PaginatedResponse<ArApAllocationResponse>> listAllocations(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "partyType", required = false) ArApPartyType partyType,
            @RequestParam(value = "partyId", required = false) UUID partyId,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(settlementService.listAllocations(orgId, partyType, partyId, page, size));
    }

    @GetMapping("/open-targets")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<ArApOpenTargetDto>> getOpenTargets(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam("partyType") ArApPartyType partyType,
            @RequestParam("partyId") UUID partyId) {
        return ResponseEntity.ok(settlementService.getOpenTargets(orgId, partyType, partyId));
    }

    @GetMapping("/available-sources")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<ArApAvailableSourceDto>> getAvailableSources(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam("partyType") ArApPartyType partyType,
            @RequestParam("partyId") UUID partyId) {
        return ResponseEntity.ok(settlementService.getAvailableSources(orgId, partyType, partyId));
    }

    @GetMapping("/party-summary")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<ArApPartySettlementSummaryDto> getPartySettlementSummary(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam("partyType") ArApPartyType partyType,
            @RequestParam("partyId") UUID partyId) {
        return ResponseEntity.ok(settlementService.getPartySettlementSummary(orgId, partyType, partyId));
    }
}
