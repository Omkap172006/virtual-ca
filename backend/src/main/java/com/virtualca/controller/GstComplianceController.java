package com.virtualca.controller;

import com.virtualca.dto.gst.GstComplianceConfigRequest;
import com.virtualca.dto.gst.GstComplianceConfigResponse;
import com.virtualca.dto.gst.GstComplianceTestAuthRequest;
import com.virtualca.dto.gst.GstComplianceTestAuthResponse;
import com.virtualca.model.gst.GstComplianceEnvironment;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.gst.GstComplianceConfigService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/gst/compliance")
public class GstComplianceController {

    private final GstComplianceConfigService configService;

    public GstComplianceController(GstComplianceConfigService configService) {
        this.configService = configService;
    }

    @GetMapping("/config")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<GstComplianceConfigResponse>> getConfigs(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "gstin", required = false) String gstin,
            @RequestParam(value = "environment", required = false) GstComplianceEnvironment environment) {
        return ResponseEntity.ok(configService.getConfigs(orgId, gstin, environment));
    }

    @PutMapping("/config")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstComplianceConfigResponse> upsertConfig(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody GstComplianceConfigRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(configService.upsertConfig(orgId, request, principal.getId(), principal.getUsername()));
    }

    @PostMapping("/config/test-auth")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<GstComplianceTestAuthResponse> testAuth(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody GstComplianceTestAuthRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(configService.testAuth(orgId, request, principal.getId(), principal.getUsername()));
    }
}
