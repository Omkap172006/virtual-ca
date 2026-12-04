package com.virtualca.controller;

import com.virtualca.dto.*;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.OrganizationService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/organizations")
public class OrganizationController {

    private final OrganizationService service;

    public OrganizationController(OrganizationService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<OrganizationResponse>> getUserOrganizations(@AuthenticationPrincipal UserPrincipal principal) {
        List<OrganizationResponse> orgs = service.getUserOrganizations(principal.getId());
        return ResponseEntity.ok(orgs);
    }

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<OrganizationResponse> create(@Valid @RequestBody OrganizationCreateRequest request,
                                                       @AuthenticationPrincipal UserPrincipal principal) {
        UUID creatorUserId = principal != null ? principal.getId() : null;
        String creatorEmail = principal != null ? principal.getUsername() : null;
        OrganizationResponse response = service.createOrganization(request, creatorUserId, creatorEmail);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #id, #orgId)")
    public ResponseEntity<OrganizationResponse> get(@PathVariable("id") UUID id,
                                                     @RequestHeader(value = "X-Org-Id", required = false) UUID orgId,
                                                     @AuthenticationPrincipal UserPrincipal principal) {
        UUID currentUserId = principal != null ? principal.getId() : null;
        OrganizationResponse response = service.getOrganization(id, currentUserId);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #id, #orgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<OrganizationResponse> update(@PathVariable("id") UUID id,
                                                        @Valid @RequestBody OrganizationUpdateRequest request,
                                                        @RequestHeader(value = "X-Org-Id", required = false) UUID orgId,
                                                        @AuthenticationPrincipal UserPrincipal principal) {
        UUID actorUserId = principal != null ? principal.getId() : null;
        String actorEmail = principal != null ? principal.getUsername() : null;
        OrganizationResponse response = service.updateOrganization(id, request, actorUserId, actorEmail);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #id, #orgId, 'OWNER')")
    public ResponseEntity<Void> softDelete(@PathVariable("id") UUID id,
                                           @RequestHeader(value = "X-Org-Id", required = false) UUID orgId,
                                           @AuthenticationPrincipal UserPrincipal principal) {
        UUID actorUserId = principal != null ? principal.getId() : null;
        String actorEmail = principal != null ? principal.getUsername() : null;
        service.softDeleteOrganization(id, actorUserId, actorEmail);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/restore")
    @PreAuthorize("@orgSecurity.hasRoleForRestore(authentication, #id, #orgId, 'OWNER')")
    public ResponseEntity<OrganizationResponse> restore(@PathVariable("id") UUID id,
                                                        @RequestHeader(value = "X-Org-Id", required = false) UUID orgId,
                                                        @AuthenticationPrincipal UserPrincipal principal) {
        UUID actorUserId = principal != null ? principal.getId() : null;
        String actorEmail = principal != null ? principal.getUsername() : null;
        OrganizationResponse response = service.restoreOrganization(id, actorUserId, actorEmail);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}/members")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #id, #orgId)")
    public ResponseEntity<List<MemberResponse>> getMembers(@PathVariable("id") UUID id,
                                                           @RequestHeader(value = "X-Org-Id", required = false) UUID orgId) {
        List<MemberResponse> members = service.getMembers(id);
        return ResponseEntity.ok(members);
    }

    @PostMapping("/{id}/members")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #id, #orgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<MemberResponse> addMember(@PathVariable("id") UUID id,
                                                    @Valid @RequestBody AddMemberRequest request,
                                                    @RequestHeader(value = "X-Org-Id", required = false) UUID orgId,
                                                    @AuthenticationPrincipal UserPrincipal principal) {
        UUID actorUserId = principal != null ? principal.getId() : null;
        String actorEmail = principal != null ? principal.getUsername() : null;
        MemberResponse response = service.addMember(id, request, actorUserId, actorEmail);
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}/members/{memberId}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #id, #orgId, 'OWNER')")
    public ResponseEntity<MemberResponse> updateMemberRole(@PathVariable("id") UUID id,
                                                           @PathVariable("memberId") UUID memberId,
                                                           @Valid @RequestBody UpdateMemberRoleRequest request,
                                                           @RequestHeader(value = "X-Org-Id", required = false) UUID orgId,
                                                           @AuthenticationPrincipal UserPrincipal principal) {
        UUID actorUserId = principal != null ? principal.getId() : null;
        String actorEmail = principal != null ? principal.getUsername() : null;
        MemberResponse response = service.updateMemberRole(id, memberId, request, actorUserId, actorEmail);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{id}/members/{memberId}")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #id, #orgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<Void> removeMember(@PathVariable("id") UUID id,
                                             @PathVariable("memberId") UUID memberId,
                                             @RequestHeader(value = "X-Org-Id", required = false) UUID orgId,
                                             @AuthenticationPrincipal UserPrincipal principal) {
        UUID actorUserId = principal != null ? principal.getId() : null;
        String actorEmail = principal != null ? principal.getUsername() : null;
        service.removeMember(id, memberId, actorUserId, actorEmail);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/transfer-ownership")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #id, #orgId, 'OWNER')")
    public ResponseEntity<Void> transferOwnership(@PathVariable("id") UUID id,
                                                  @Valid @RequestBody TransferOwnershipRequest request,
                                                  @RequestHeader(value = "X-Org-Id", required = false) UUID orgId,
                                                  @AuthenticationPrincipal UserPrincipal principal) {
        service.transferOwnership(id, request, principal.getId(), principal.getUsername());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/audit-logs")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #id, #orgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<AuditLogResponse>> getAuditLogs(@PathVariable("id") UUID id,
                                                               @RequestHeader(value = "X-Org-Id", required = false) UUID orgId) {
        List<AuditLogResponse> logs = service.getAuditLogs(id);
        return ResponseEntity.ok(logs);
    }
}
