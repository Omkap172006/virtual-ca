package com.virtualca.controller;

import com.virtualca.model.hr.Employee;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.hr.EmployeeSelfService;
import com.virtualca.service.hr.OptionalHolidayService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
public class OptionalHolidayController {

    private final OptionalHolidayService optionalHolidayService;
    private final EmployeeSelfService employeeSelfService;

    public OptionalHolidayController(OptionalHolidayService optionalHolidayService,
                                     EmployeeSelfService employeeSelfService) {
        this.optionalHolidayService = optionalHolidayService;
        this.employeeSelfService = employeeSelfService;
    }

    @GetMapping("/api/hr/holidays/optional-selections")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<Map<String, Object>>> listOrgSelections(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(optionalHolidayService.listForOrg(orgId));
    }

    @PostMapping("/api/hr/holidays/optional-selections/{id}/approve")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> approve(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(optionalHolidayService.decideSelection(orgId, id, true, null, principal.getId(), principal.getEmail()));
    }

    @PostMapping("/api/hr/holidays/optional-selections/{id}/reject")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> reject(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(optionalHolidayService.decideSelection(orgId, id, false, body.get("reason"), principal.getId(), principal.getEmail()));
    }

    @GetMapping("/api/hr/self-service/holidays/optional-selections")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<Map<String, Object>>> listMySelections(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        Employee emp = employeeSelfService.resolveLinkedEmployee(orgId, principal.getId());
        return ResponseEntity.ok(optionalHolidayService.listForEmployee(orgId, emp.getId()));
    }

    @PostMapping("/api/hr/self-service/holidays/optional-selections")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<Map<String, Object>> requestMySelection(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal principal) {
        Employee emp = employeeSelfService.resolveLinkedEmployee(orgId, principal.getId());
        UUID entryId = UUID.fromString(body.get("holidayEntryId"));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(optionalHolidayService.requestSelection(orgId, emp.getId(), entryId, body.get("remarks"), principal.getId(), principal.getEmail()));
    }

    @PostMapping("/api/hr/self-service/holidays/optional-selections/{id}/cancel")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<Map<String, Object>> cancelMySelection(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal principal) {
        Employee emp = employeeSelfService.resolveLinkedEmployee(orgId, principal.getId());
        String reason = body != null ? body.get("reason") : null;
        return ResponseEntity.ok(optionalHolidayService.cancelSelection(orgId, id, emp.getId(), reason, principal.getId(), principal.getEmail()));
    }
}
