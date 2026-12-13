package com.virtualca.controller;

import com.virtualca.dto.gst.GstEInvoiceAttemptResponse;
import com.virtualca.dto.gst.GstEInvoiceCancelRequest;
import com.virtualca.dto.gst.GstEInvoiceGenerateRequest;
import com.virtualca.dto.gst.GstEInvoiceResponse;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.gst.GstEInvoiceService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/gst/e-invoice")
public class GstEInvoiceController {

    private final GstEInvoiceService eInvoiceService;

    public GstEInvoiceController(GstEInvoiceService eInvoiceService) {
        this.eInvoiceService = eInvoiceService;
    }

    @PostMapping("/{documentId}/generate")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstEInvoiceResponse> generateIrn(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("documentId") UUID documentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody(required = false) GstEInvoiceGenerateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(eInvoiceService.generateIrn(
                orgId, documentId, request, principal.getId(), principal.getUsername()));
    }

    @GetMapping("/{documentId}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<GstEInvoiceResponse> getEInvoice(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("documentId") UUID documentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(eInvoiceService.getEInvoice(orgId, documentId));
    }

    @GetMapping("/{documentId}/history")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<GstEInvoiceAttemptResponse>> getHistory(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("documentId") UUID documentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(eInvoiceService.getAttemptHistory(orgId, documentId));
    }

    @PostMapping("/{documentId}/status-check")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstEInvoiceResponse> statusCheck(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("documentId") UUID documentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(eInvoiceService.checkStatus(
                orgId, documentId, principal.getId(), principal.getUsername()));
    }

    @PostMapping("/{documentId}/cancel")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstEInvoiceResponse> cancelIrn(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("documentId") UUID documentId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody GstEInvoiceCancelRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(eInvoiceService.cancelIrn(
                orgId, documentId, request, principal.getId(), principal.getUsername()));
    }
}
