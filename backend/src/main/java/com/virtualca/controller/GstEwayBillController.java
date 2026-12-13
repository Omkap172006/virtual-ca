package com.virtualca.controller;

import com.virtualca.dto.gst.*;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.gst.GstEwayBillService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/gst/e-way-bill")
public class GstEwayBillController {

    private final GstEwayBillService ewayBillService;

    public GstEwayBillController(GstEwayBillService ewayBillService) {
        this.ewayBillService = ewayBillService;
    }

    @PostMapping("/{documentId}/generate")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstEwayBillResponse> generateStandalone(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("documentId") UUID documentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody GstEwayBillGenerateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ewayBillService.generateStandalone(
                orgId, documentId, request, principal.getId(), principal.getUsername()));
    }

    @PostMapping("/{documentId}/generate-by-irn")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstEwayBillResponse> generateByIrn(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("documentId") UUID documentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody GstEwayBillGenerateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ewayBillService.generateByIrn(
                orgId, documentId, request, principal.getId(), principal.getUsername()));
    }

    @GetMapping("/{documentId}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<GstEwayBillResponse> getEwayBill(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("documentId") UUID documentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(ewayBillService.getEwayBill(orgId, documentId));
    }

    @GetMapping("/{documentId}/history")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<GstEwayBillAttemptResponse>> getHistory(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("documentId") UUID documentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(ewayBillService.getAttemptHistory(orgId, documentId));
    }

    @PostMapping("/{documentId}/status-check")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstEwayBillResponse> statusCheck(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("documentId") UUID documentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ewayBillService.checkStatus(
                orgId, documentId, principal.getId(), principal.getUsername()));
    }

    @PutMapping("/{documentId}/vehicle")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstEwayBillResponse> updateVehicle(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("documentId") UUID documentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody GstEwayBillVehicleUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ewayBillService.updateVehicle(
                orgId, documentId, request, principal.getId(), principal.getUsername()));
    }

    @PutMapping("/{documentId}/transporter")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstEwayBillResponse> updateTransporter(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("documentId") UUID documentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody GstEwayBillTransporterUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ewayBillService.updateTransporter(
                orgId, documentId, request, principal.getId(), principal.getUsername()));
    }

    @PostMapping("/{documentId}/extend")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstEwayBillResponse> extendValidity(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("documentId") UUID documentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody GstEwayBillExtendRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ewayBillService.extendValidity(
                orgId, documentId, request, principal.getId(), principal.getUsername()));
    }

    @PostMapping("/{documentId}/cancel")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstEwayBillResponse> cancelEwayBill(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("documentId") UUID documentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody GstEwayBillCancelRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ewayBillService.cancelEwayBill(
                orgId, documentId, request, principal.getId(), principal.getUsername()));
    }
}
