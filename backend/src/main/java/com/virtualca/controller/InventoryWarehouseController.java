package com.virtualca.controller;

import com.virtualca.dto.inventory.InventoryWarehouseRequest;
import com.virtualca.dto.inventory.InventoryWarehouseResponse;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.inventory.InventoryWarehouseService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/inventory/warehouses")
public class InventoryWarehouseController {

    private final InventoryWarehouseService warehouseService;

    public InventoryWarehouseController(InventoryWarehouseService warehouseService) {
        this.warehouseService = warehouseService;
    }

    @GetMapping
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<InventoryWarehouseResponse>> getWarehouses(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "activeOnly", required = false) Boolean activeOnly) {
        return ResponseEntity.ok(warehouseService.getWarehouses(orgId, activeOnly));
    }

    @PostMapping
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<InventoryWarehouseResponse> createWarehouse(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody InventoryWarehouseRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(warehouseService.createWarehouse(orgId, request, principal.getId(), principal.getEmail()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<InventoryWarehouseResponse> updateWarehouse(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody InventoryWarehouseRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(warehouseService.updateWarehouse(orgId, id, request, principal.getId(), principal.getEmail()));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<InventoryWarehouseResponse> setWarehouseStatus(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestParam("active") boolean active,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(warehouseService.setWarehouseStatus(orgId, id, active, principal.getId(), principal.getEmail()));
    }

    @PatchMapping("/{id}/default")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<InventoryWarehouseResponse> setDefaultWarehouse(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(warehouseService.setDefaultWarehouse(orgId, id, principal.getId(), principal.getEmail()));
    }
}
