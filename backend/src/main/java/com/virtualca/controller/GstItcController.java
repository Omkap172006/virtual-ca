package com.virtualca.controller;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.gst.*;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.gst.GstItcService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/gst/itc")
public class GstItcController {

    private final GstItcService itcService;

    public GstItcController(GstItcService itcService) {
        this.itcService = itcService;
    }

    @GetMapping("/register")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<GstItcRegisterResponse> getRegister(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("returnPeriodId") UUID returnPeriodId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "25") int size) {
        return ResponseEntity.ok(itcService.getItcRegister(orgId, returnPeriodId, page, size));
    }

    @PostMapping("/register/sync")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstItcRegisterResponse> syncRegister(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("returnPeriodId") UUID returnPeriodId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "25") int size,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(itcService.syncAndGetItcRegister(
                orgId, returnPeriodId, page, size, principal.getId(), principal.getUsername()));
    }

    @GetMapping("/adjustments")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<PaginatedResponse<GstItcAdjustmentResponse>> listAdjustments(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("returnPeriodId") UUID returnPeriodId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "25") int size) {
        return ResponseEntity.ok(itcService.listAdjustments(orgId, returnPeriodId, page, size));
    }

    @PostMapping("/adjustments")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstItcAdjustmentResponse> recordAdjustment(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody GstItcAdjustmentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(itcService.recordAdjustment(orgId, request, principal.getId(), principal.getUsername()));
    }

    @PatchMapping("/entries/{id}/review")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstItcEntryResponse> updateMatchAndReviewStatus(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody GstItcMatchUpdateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(itcService.updateMatchAndReviewStatus(
                orgId, id, request, principal.getId(), principal.getUsername()));
    }
}
