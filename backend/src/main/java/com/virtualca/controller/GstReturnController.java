package com.virtualca.controller;

import com.virtualca.dto.gst.GstReturnPeriodResponse;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.gst.GstReturnPeriodService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/gst/returns")
public class GstReturnController {

    private final GstReturnPeriodService periodService;

    public GstReturnController(GstReturnPeriodService periodService) {
        this.periodService = periodService;
    }

    @GetMapping("/periods")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<GstReturnPeriodResponse>> listPeriods(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(periodService.listPeriods(orgId));
    }

    @GetMapping("/periods/{id}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<GstReturnPeriodResponse> getPeriodById(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(periodService.getPeriodById(orgId, id));
    }

    @PostMapping("/periods/generate")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<GstReturnPeriodResponse>> generatePeriods(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("financialYearId") UUID financialYearId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(periodService.generatePeriodsForFinancialYear(orgId, financialYearId, principal.getId(), principal.getUsername()));
    }
}
