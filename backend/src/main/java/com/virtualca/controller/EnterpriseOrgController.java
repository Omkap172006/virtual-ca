package com.virtualca.controller;

import com.virtualca.model.OrganizationMember;
import com.virtualca.model.enterprise.*;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.security.UserPrincipal;
import com.virtualca.service.enterprise.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.*;

@RestController
@RequestMapping("/api/enterprise/org")
public class EnterpriseOrgController {

    private final OrganizationInvitationService invitationService;
    private final OwnershipTransferService transferService;
    private final OrganizationRoleService roleService;
    private final ApprovalWorkflowService workflowService;
    private final OrganizationMemberRepository memberRepo;

    public EnterpriseOrgController(OrganizationInvitationService invitationService,
                                   OwnershipTransferService transferService,
                                   OrganizationRoleService roleService,
                                   ApprovalWorkflowService workflowService,
                                   OrganizationMemberRepository memberRepo) {
        this.invitationService = invitationService;
        this.transferService = transferService;
        this.roleService = roleService;
        this.workflowService = workflowService;
        this.memberRepo = memberRepo;
    }

    // --- Members ---
    @GetMapping("/members")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<Map<String, Object>>> listMembers(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        List<Map<String, Object>> out = memberRepo.findByOrganizationId(orgId).stream().map(m -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", m.getId());
            row.put("userId", m.getUserId());
            row.put("role", m.getRole());
            row.put("customRoleId", m.getCustomRoleId());
            row.put("createdAt", m.getCreatedAt());
            return row;
        }).toList();
        return ResponseEntity.ok(out);
    }

    // --- Invitations ---
    @GetMapping("/invitations")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<Map<String, Object>>> listInvitations(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(invitationService.list(orgId).stream().map(this::toInvDto).toList());
    }

    @PostMapping("/invitations")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> createInvitation(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserPrincipal principal) {
        String email = (String) body.get("email");
        String role = (String) body.getOrDefault("role", "MEMBER");
        UUID customRoleId = body.get("customRoleId") != null && !body.get("customRoleId").toString().isBlank()
                ? UUID.fromString(body.get("customRoleId").toString()) : null;
        int expiryDays = body.get("expiryDays") instanceof Number n ? n.intValue() : 7;
        var issued = invitationService.invite(orgId, email, role, customRoleId, expiryDays,
                principal.getId(), principal.getUsername());
        Map<String, Object> dto = new LinkedHashMap<>(toInvDto(issued.invitation()));
        dto.put("invitationToken", issued.rawToken()); // Returned once on creation for mock/dev handoff
        return ResponseEntity.status(HttpStatus.CREATED).body(dto);
    }

    @PostMapping("/invitations/accept")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> acceptInvitation(
            @RequestParam(value = "organizationId", required = false) UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal principal) {
        UUID expectedOrg = orgId != null ? orgId : xOrgId;
        OrganizationMember member = invitationService.accept(expectedOrg, body.get("token"),
                principal.getId(), principal.getUsername());
        return ResponseEntity.ok(Map.of(
                "membershipId", member.getId(),
                "organizationId", member.getOrganizationId(),
                "role", member.getRole()));
    }

    @PostMapping("/invitations/{id}/resend")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> resendInvitation(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @PathVariable("id") UUID invitationId,
            @AuthenticationPrincipal UserPrincipal principal) {
        var issued = invitationService.resend(orgId, invitationId, principal.getId(), principal.getUsername());
        Map<String, Object> dto = new LinkedHashMap<>(toInvDto(issued.invitation()));
        dto.put("invitationToken", issued.rawToken());
        return ResponseEntity.ok(dto);
    }

    @PostMapping("/invitations/{id}/revoke")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> revokeInvitation(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @PathVariable("id") UUID invitationId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(toInvDto(invitationService.revoke(orgId, invitationId, principal.getId(), principal.getUsername())));
    }

    // --- Ownership Transfer ---
    @GetMapping("/ownership-transfers")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    public ResponseEntity<List<Map<String, Object>>> listTransfers(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(transferService.list(orgId).stream().map(this::toTransferDto).toList());
    }

    @PostMapping("/ownership-transfers")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER')")
    public ResponseEntity<Map<String, Object>> initiateTransfer(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal principal) {
        UUID targetUserId = UUID.fromString(body.get("targetUserId"));
        String prevRole = body.getOrDefault("previousOwnerNewRole", "ADMIN");
        var issued = transferService.initiate(orgId, principal.getId(), principal.getUsername(), targetUserId, prevRole);
        Map<String, Object> dto = new LinkedHashMap<>(toTransferDto(issued.transfer()));
        dto.put("transferToken", issued.rawToken());
        return ResponseEntity.status(HttpStatus.CREATED).body(dto);
    }

    @PostMapping("/ownership-transfers/accept")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> acceptTransfer(
            @RequestParam(value = "organizationId", required = false) UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal principal) {
        UUID expectedOrg = orgId != null ? orgId : xOrgId;
        return ResponseEntity.ok(toTransferDto(transferService.accept(expectedOrg, body.get("token"),
                principal.getId(), principal.getUsername())));
    }

    @PostMapping("/ownership-transfers/reject")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> rejectTransfer(
            @RequestParam(value = "organizationId", required = false) UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal principal) {
        UUID expectedOrg = orgId != null ? orgId : xOrgId;
        return ResponseEntity.ok(toTransferDto(transferService.reject(expectedOrg, body.get("token"),
                principal.getId(), principal.getUsername(), body.get("reason"))));
    }

    // --- Custom Roles & Permissions ---
    @GetMapping("/permissions")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<Map<String, Object>> getPermissions(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(Map.of(
                "supportedPermissions", OrganizationRoleService.SUPPORTED_PERMISSIONS,
                "myPermissions", roleService.getEffectivePermissions(orgId, principal.getId())));
    }

    @GetMapping("/roles")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<Map<String, Object>>> listRoles(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(roleService.listRoles(orgId).stream().map(r -> {
            Map<String, Object> dto = new LinkedHashMap<>();
            dto.put("id", r.getId());
            dto.put("roleCode", r.getRoleCode());
            dto.put("roleName", r.getRoleName());
            dto.put("description", r.getDescription());
            dto.put("active", r.isActive());
            dto.put("permissions", roleService.listRolePermissions(orgId, r.getId()));
            return dto;
        }).toList());
    }

    @PostMapping("/roles")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, Object>> createRole(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserPrincipal principal) {
        Set<String> perms = body.get("permissions") instanceof Collection<?> c
                ? new HashSet<>(c.stream().map(Object::toString).toList()) : Collections.emptySet();
        OrganizationRole r = roleService.createCustomRole(orgId, (String) body.get("roleCode"),
                (String) body.get("roleName"), (String) body.get("description"),
                perms, principal.getId(), principal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "id", r.getId(), "roleCode", r.getRoleCode(), "roleName", r.getRoleName(), "active", r.isActive()));
    }

    // --- Approval Workflows ---
    @GetMapping("/workflows")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<ApprovalWorkflowDefinition>> listWorkflows(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId) {
        return ResponseEntity.ok(workflowService.listDefinitions(orgId));
    }

    @PostMapping("/workflows")
    @PreAuthorize("@orgSecurity.hasRole(authentication, #orgId, #xOrgId, 'OWNER', 'ADMIN')")
    @SuppressWarnings("unchecked")
    public ResponseEntity<ApprovalWorkflowDefinition> createWorkflow(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestBody Map<String, Object> body,
            @AuthenticationPrincipal UserPrincipal principal) {
        BigDecimal min = body.get("minAmount") != null ? new BigDecimal(body.get("minAmount").toString()) : null;
        BigDecimal max = body.get("maxAmount") != null ? new BigDecimal(body.get("maxAmount").toString()) : null;
        boolean preventSelf = body.get("preventSelfApproval") == null || Boolean.parseBoolean(body.get("preventSelfApproval").toString());
        List<ApprovalWorkflowService.StepInput> steps = new ArrayList<>();
        if (body.get("steps") instanceof List<?> rawSteps) {
            for (Object item : rawSteps) {
                Map<String, Object> sm = (Map<String, Object>) item;
                int order = ((Number) sm.get("stepOrder")).intValue();
                String sname = (String) sm.get("stepName");
                String srole = (String) sm.get("approverRole");
                UUID suser = sm.get("approverUserId") != null && !sm.get("approverUserId").toString().isBlank()
                        ? UUID.fromString(sm.get("approverUserId").toString()) : null;
                steps.add(new ApprovalWorkflowService.StepInput(order, sname, srole, suser));
            }
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(workflowService.createDefinition(
                orgId, (String) body.get("moduleCode"), (String) body.get("name"),
                (String) body.get("description"), min, max, preventSelf, steps,
                principal.getId(), principal.getUsername()));
    }

    @GetMapping("/approvals")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<List<ApprovalWorkflowInstance>> listApprovals(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @RequestParam(value = "status", required = false) String status) {
        return ResponseEntity.ok(workflowService.listInstances(orgId, status));
    }

    @PostMapping("/approvals/{id}/decide")
    @PreAuthorize("@orgSecurity.hasAccess(authentication, #orgId, #xOrgId)")
    public ResponseEntity<ApprovalWorkflowInstance> decideApproval(
            @RequestParam("organizationId") UUID orgId,
            @RequestHeader(value = "X-Org-Id", required = false) UUID xOrgId,
            @PathVariable("id") UUID instanceId,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(workflowService.decide(orgId, instanceId,
                body.get("decision"), body.get("reason"), principal.getId(), principal.getUsername()));
    }

    private Map<String, Object> toInvDto(OrganizationInvitation i) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", i.getId());
        m.put("email", i.getEmail());
        m.put("role", i.getRole());
        m.put("customRoleId", i.getCustomRoleId());
        m.put("status", i.getStatus());
        m.put("expiresAt", i.getExpiresAt());
        m.put("createdAt", i.getCreatedAt());
        return m;
    }

    private Map<String, Object> toTransferDto(OrganizationOwnershipTransfer t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.getId());
        m.put("fromOwnerUserId", t.getFromOwnerUserId());
        m.put("toOwnerUserId", t.getToOwnerUserId());
        m.put("previousOwnerNewRole", t.getPreviousOwnerNewRole());
        m.put("status", t.getStatus());
        m.put("expiresAt", t.getExpiresAt());
        m.put("decidedAt", t.getDecidedAt());
        m.put("decisionReason", t.getDecisionReason());
        return m;
    }
}
