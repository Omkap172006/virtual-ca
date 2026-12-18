package com.virtualca.controller;

import com.virtualca.security.UserPrincipal;
import com.virtualca.service.hr.PayrollAttendanceLopService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/payroll/attendance")
public class PayrollAttendanceController {

    private final PayrollAttendanceLopService lopService;

    public PayrollAttendanceController(PayrollAttendanceLopService lopService) {
        this.lopService = lopService;
    }

    @GetMapping("/policy")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> getPolicy(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(lopService.policyToDto(lopService.getEffectivePolicy(orgId)));
    }

    @PutMapping("/policy")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> savePolicy(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(lopService.savePolicy(orgId, body, principal.getId(), principal.getEmail()));
    }

    @GetMapping("/preview")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> preview(
            @RequestParam("organizationId") UUID orgId,
            @RequestParam("periodId") UUID periodId,
            @RequestParam("employeeId") UUID employeeId,
            @RequestParam(value = "grossSalary", required = false) BigDecimal grossSalary,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(lopService.previewForEmployee(orgId, periodId, employeeId, grossSalary));
    }

    @GetMapping("/runs/{runId}/snapshots")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<Map<String, Object>>> listSnapshots(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("runId") UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(lopService.listSnapshotsForRun(orgId, runId));
    }

    @PostMapping("/runs/{runId}/snapshots/refresh")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<Map<String, Object>>> refreshSnapshots(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("runId") UUID runId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(lopService.refreshSnapshotsForRun(orgId, runId, principal.getId(), principal.getEmail()));
    }
}
