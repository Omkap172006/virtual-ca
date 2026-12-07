package com.virtualca.controller;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.inventory.InventoryOpeningStockRequest;
import com.virtualca.dto.inventory.InventoryOpeningStockResponse;
import com.virtualca.dto.inventory.InventoryReversalRequest;
import com.virtualca.model.inventory.InventoryOpeningStockStatus;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.inventory.InventoryOpeningStockService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/inventory/opening-stock")
public class InventoryOpeningStockController {

    private final InventoryOpeningStockService openingStockService;

    public InventoryOpeningStockController(InventoryOpeningStockService openingStockService) {
        this.openingStockService = openingStockService;
    }

    @GetMapping
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PaginatedResponse<InventoryOpeningStockResponse>> searchOpeningStock(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "warehouseId", required = false) UUID warehouseId,
            @RequestParam(value = "status", required = false) InventoryOpeningStockStatus status,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(openingStockService.searchOpeningStock(orgId, warehouseId, status, page, size));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<InventoryOpeningStockResponse> getOpeningStock(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(openingStockService.getOpeningStock(orgId, id));
    }

    @PostMapping
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<InventoryOpeningStockResponse> createDraft(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody InventoryOpeningStockRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(openingStockService.createDraft(orgId, request, principal.getId(), principal.getEmail()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<InventoryOpeningStockResponse> updateDraft(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody InventoryOpeningStockRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(openingStockService.updateDraft(orgId, id, request, principal.getId(), principal.getEmail()));
    }

    @PostMapping("/{id}/post")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<InventoryOpeningStockResponse> postOpeningStock(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(openingStockService.postOpeningStock(orgId, id, principal.getId(), principal.getEmail()));
    }

    @PostMapping("/{id}/reverse")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<InventoryOpeningStockResponse> reverseOpeningStock(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody(required = false) InventoryReversalRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String reason = request != null ? request.getReason() : null;
        return ResponseEntity.ok(openingStockService.reverseOpeningStock(orgId, id, reason, principal.getId(), principal.getEmail()));
    }
}
