package com.virtualca.controller;

import com.virtualca.dto.gst.*;
import com.virtualca.model.gst.GstCodeType;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.gst.GstFoundationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/gst")
public class GstController {

    private final GstFoundationService gstFoundationService;

    public GstController(GstFoundationService gstFoundationService) {
        this.gstFoundationService = gstFoundationService;
    }

    @PostMapping("/validate-gstin")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<GstinValidationResponse> validateGstin(@RequestBody Map<String, String> payload) {
        String gstin = payload != null ? payload.get("gstin") : null;
        return ResponseEntity.ok(gstFoundationService.validateGstin(gstin));
    }

    @GetMapping("/settings")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<GstSettingsResponse> getSettings(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(gstFoundationService.getSettings(orgId));
    }

    @PutMapping("/settings")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstSettingsResponse> upsertSettings(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody GstSettingsRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(gstFoundationService.upsertSettings(orgId, request, principal.getId()));
    }

    @GetMapping("/tax-rates")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<GstTaxRateResponse>> getTaxRates(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "activeOnly", required = false) Boolean activeOnly) {
        return ResponseEntity.ok(gstFoundationService.getTaxRates(orgId, activeOnly));
    }

    @PostMapping("/tax-rates")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstTaxRateResponse> createTaxRate(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody GstTaxRateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(gstFoundationService.createTaxRate(orgId, request, principal.getId()));
    }

    @PutMapping("/tax-rates/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstTaxRateResponse> updateTaxRate(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody GstTaxRateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(gstFoundationService.updateTaxRate(orgId, id, request, principal.getId()));
    }

    @PatchMapping("/tax-rates/{id}/status")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstTaxRateResponse> setTaxRateStatus(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestParam("active") boolean active,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(gstFoundationService.setTaxRateStatus(orgId, id, active, principal.getId()));
    }

    @GetMapping("/hsn-sac")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<GstHsnSacResponse>> getHsnSacCodes(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "codeType", required = false) GstCodeType codeType) {
        return ResponseEntity.ok(gstFoundationService.getHsnSacCodes(orgId, codeType));
    }

    @PostMapping("/hsn-sac")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstHsnSacResponse> createHsnSacCode(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody GstHsnSacRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(gstFoundationService.createHsnSacCode(orgId, request, principal.getId()));
    }

    @PutMapping("/hsn-sac/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstHsnSacResponse> updateHsnSacCode(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody GstHsnSacRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(gstFoundationService.updateHsnSacCode(orgId, id, request, principal.getId()));
    }

    @PatchMapping("/hsn-sac/{id}/status")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstHsnSacResponse> setHsnSacStatus(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestParam("active") boolean active,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(gstFoundationService.setHsnSacStatus(orgId, id, active, principal.getId()));
    }
}
