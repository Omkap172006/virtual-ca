package com.virtualca.controller;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.inventory.*;
import com.virtualca.model.inventory.InventoryItemType;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.inventory.InventoryCategoryService;
import com.virtualca.service.inventory.InventoryItemService;
import com.virtualca.service.inventory.InventorySettingsService;
import com.virtualca.service.inventory.InventoryUnitService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    private final InventorySettingsService settingsService;
    private final InventoryCategoryService categoryService;
    private final InventoryUnitService unitService;
    private final InventoryItemService itemService;

    public InventoryController(InventorySettingsService settingsService,
                               InventoryCategoryService categoryService,
                               InventoryUnitService unitService,
                               InventoryItemService itemService) {
        this.settingsService = settingsService;
        this.categoryService = categoryService;
        this.unitService = unitService;
        this.itemService = itemService;
    }

    // --- Settings ---

    @GetMapping("/settings")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<InventorySettingsResponse> getSettings(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(settingsService.getSettings(orgId));
    }

    @PutMapping("/settings")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<InventorySettingsResponse> upsertSettings(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody InventorySettingsRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(settingsService.upsertSettings(orgId, request, principal.getId(), principal.getEmail()));
    }

    // --- Categories ---

    @GetMapping("/categories")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<InventoryCategoryResponse>> getCategories(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "activeOnly", required = false) Boolean activeOnly) {
        return ResponseEntity.ok(categoryService.getCategories(orgId, activeOnly));
    }

    @PostMapping("/categories")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<InventoryCategoryResponse> createCategory(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody InventoryCategoryRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(categoryService.createCategory(orgId, request, principal.getId(), principal.getEmail()));
    }

    @PutMapping("/categories/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<InventoryCategoryResponse> updateCategory(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody InventoryCategoryRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(categoryService.updateCategory(orgId, id, request, principal.getId(), principal.getEmail()));
    }

    @PatchMapping("/categories/{id}/status")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<InventoryCategoryResponse> setCategoryStatus(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestParam("active") boolean active,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(categoryService.setCategoryStatus(orgId, id, active, principal.getId(), principal.getEmail()));
    }

    // --- Units ---

    @GetMapping("/units")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<InventoryUnitResponse>> getUnits(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "activeOnly", required = false) Boolean activeOnly) {
        return ResponseEntity.ok(unitService.getUnits(orgId, activeOnly));
    }

    @PostMapping("/units")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<InventoryUnitResponse> createUnit(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody InventoryUnitRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(unitService.createUnit(orgId, request, principal.getId(), principal.getEmail()));
    }

    @PutMapping("/units/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<InventoryUnitResponse> updateUnit(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody InventoryUnitRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(unitService.updateUnit(orgId, id, request, principal.getId(), principal.getEmail()));
    }

    @PatchMapping("/units/{id}/status")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<InventoryUnitResponse> setUnitStatus(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestParam("active") boolean active,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(unitService.setUnitStatus(orgId, id, active, principal.getId(), principal.getEmail()));
    }

    // --- Unit Conversions ---

    @GetMapping("/unit-conversions")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<InventoryUnitConversionResponse>> getConversions(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(unitService.getConversions(orgId));
    }

    @PostMapping("/unit-conversions")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<InventoryUnitConversionResponse> createConversion(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody InventoryUnitConversionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(unitService.createConversion(orgId, request, principal.getId(), principal.getEmail()));
    }

    @PutMapping("/unit-conversions/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<InventoryUnitConversionResponse> updateConversion(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody InventoryUnitConversionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(unitService.updateConversion(orgId, id, request, principal.getId(), principal.getEmail()));
    }

    // --- Items ---

    @GetMapping("/items")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PaginatedResponse<InventoryItemResponse>> searchItems(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "itemType", required = false) InventoryItemType itemType,
            @RequestParam(value = "categoryId", required = false) UUID categoryId,
            @RequestParam(value = "activeOnly", required = false) Boolean activeOnly,
            @RequestParam(value = "search", required = false) String search,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        return ResponseEntity.ok(itemService.searchItems(orgId, itemType, categoryId, activeOnly, search, page, size));
    }

    @GetMapping("/items/{id}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<InventoryItemResponse> getItem(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(itemService.getItem(orgId, id));
    }

    @PostMapping("/items")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<InventoryItemResponse> createItem(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody InventoryItemRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(itemService.createItem(orgId, request, principal.getId(), principal.getEmail()));
    }

    @PutMapping("/items/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<InventoryItemResponse> updateItem(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody InventoryItemRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(itemService.updateItem(orgId, id, request, principal.getId(), principal.getEmail()));
    }

    @PatchMapping("/items/{id}/status")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<InventoryItemResponse> setItemStatus(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestParam("active") boolean active,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(itemService.setItemStatus(orgId, id, active, principal.getId(), principal.getEmail()));
    }
}
