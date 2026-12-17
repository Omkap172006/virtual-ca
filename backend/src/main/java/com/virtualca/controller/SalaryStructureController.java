package com.virtualca.controller;

import com.virtualca.dto.hr.SalaryStructureRequest;
import com.virtualca.dto.hr.SalaryStructureResponse;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.hr.SalaryStructureService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/hr/salary-structures")
public class SalaryStructureController {

    private final SalaryStructureService structureService;

    public SalaryStructureController(SalaryStructureService structureService) {
        this.structureService = structureService;
    }

    @GetMapping
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<SalaryStructureResponse>> listStructures(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "activeOnly", required = false) Boolean activeOnly) {
        return ResponseEntity.ok(structureService.listStructures(orgId, activeOnly));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<SalaryStructureResponse> getStructure(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(structureService.getStructure(orgId, id));
    }

    @PostMapping
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<SalaryStructureResponse> createStructure(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody SalaryStructureRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(structureService.createStructure(orgId, request, principal.getId(), principal.getUsername()));
    }

    @PutMapping("/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<SalaryStructureResponse> updateStructure(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @Valid @RequestBody SalaryStructureRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(structureService.updateStructure(
                orgId, id, request, principal.getId(), principal.getUsername()));
    }

    @PatchMapping("/{id}/active")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<SalaryStructureResponse> setActive(
            @RequestParam("organizationId") UUID orgId,
            @PathVariable("id") UUID id,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam("active") boolean active,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(structureService.setActive(
                orgId, id, active, principal.getId(), principal.getUsername()));
    }
}
