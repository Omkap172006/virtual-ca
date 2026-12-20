package com.virtualca.service.enterprise;

import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.enterprise.OrganizationRole;
import com.virtualca.model.enterprise.OrganizationRoleAudit;
import com.virtualca.model.enterprise.OrganizationRolePermission;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.enterprise.OrganizationRoleAuditRepository;
import com.virtualca.repository.enterprise.OrganizationRolePermissionRepository;
import com.virtualca.repository.enterprise.OrganizationRoleRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.*;

@Service
public class OrganizationRoleService {

    public static final Set<String> SUPPORTED_PERMISSIONS = Set.of(
            "ORG_MANAGE_MEMBERS", "ORG_MANAGE_ROLES", "ORG_MANAGE_WORKFLOWS",
            "ACCOUNTING_VIEW", "ACCOUNTING_POST", "ACCOUNTING_REVERSE",
            "REPORTS_VIEW", "REPORTS_EXPORT",
            "INVOICE_MANAGE", "INVENTORY_MANAGE", "BANKING_MANAGE",
            "FIXED_ASSET_MANAGE", "PAYROLL_MANAGE", "EXPENSE_APPROVE"
    );

    private static final Set<String> ADMIN_PERMISSIONS = Set.of(
            "ORG_MANAGE_MEMBERS", "ORG_MANAGE_WORKFLOWS",
            "ACCOUNTING_VIEW", "ACCOUNTING_POST", "ACCOUNTING_REVERSE",
            "REPORTS_VIEW", "REPORTS_EXPORT",
            "INVOICE_MANAGE", "INVENTORY_MANAGE", "BANKING_MANAGE",
            "FIXED_ASSET_MANAGE", "PAYROLL_MANAGE", "EXPENSE_APPROVE"
    );

    private static final Set<String> MEMBER_PERMISSIONS = Set.of(
            "ACCOUNTING_VIEW", "REPORTS_VIEW"
    );

    private final OrganizationRoleRepository roleRepo;
    private final OrganizationRolePermissionRepository permRepo;
    private final OrganizationRoleAuditRepository roleAuditRepo;
    private final OrganizationMemberRepository memberRepo;
    private final AuditLogService auditLogService;

    public OrganizationRoleService(OrganizationRoleRepository roleRepo,
                                   OrganizationRolePermissionRepository permRepo,
                                   OrganizationRoleAuditRepository roleAuditRepo,
                                   OrganizationMemberRepository memberRepo,
                                   AuditLogService auditLogService) {
        this.roleRepo = roleRepo;
        this.permRepo = permRepo;
        this.roleAuditRepo = roleAuditRepo;
        this.memberRepo = memberRepo;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public Set<String> getEffectivePermissions(UUID orgId, UUID userId) {
        Optional<OrganizationMember> memOpt = memberRepo.findByUserIdAndOrganizationId(userId, orgId);
        if (memOpt.isEmpty()) return Collections.emptySet();
        OrganizationMember m = memOpt.get();
        String role = m.getRole() != null ? m.getRole().toUpperCase() : "MEMBER";
        if ("OWNER".equals(role)) {
            return SUPPORTED_PERMISSIONS;
        }
        Set<String> perms = new HashSet<>("ADMIN".equals(role) ? ADMIN_PERMISSIONS : MEMBER_PERMISSIONS);
        if (m.getCustomRoleId() != null) {
            roleRepo.findByIdAndOrganizationId(m.getCustomRoleId(), orgId)
                    .filter(OrganizationRole::isActive)
                    .ifPresent(cr -> permRepo.findByRoleIdAndOrganizationId(cr.getId(), orgId)
                            .forEach(p -> perms.add(p.getPermissionCode())));
        }
        return perms;
    }

    @Transactional(readOnly = true)
    public boolean hasPermission(UUID orgId, UUID userId, String permissionCode) {
        return getEffectivePermissions(orgId, userId).contains(permissionCode);
    }

    @Transactional
    public OrganizationRole createCustomRole(UUID orgId, String code, String name, String description,
                                             Set<String> permissions, UUID actorId, String actorEmail) {
        if (code == null || code.isBlank()) throw new IllegalArgumentException("Role code is required");
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Role name is required");
        String normCode = code.trim().toUpperCase();
        if (Set.of("OWNER", "ADMIN", "MEMBER").contains(normCode)) {
            throw new IllegalArgumentException("Cannot override built-in system role codes");
        }
        if (roleRepo.existsByOrganizationIdAndCodeIgnoreCase(orgId, normCode)) {
            throw new IllegalStateException("Role code already exists in this organization");
        }
        validatePermissionsAssignableByActor(orgId, actorId, permissions);

        OrganizationRole role = new OrganizationRole();
        role.setOrganizationId(orgId);
        role.setRoleCode(normCode);
        role.setRoleName(name.trim());
        role.setDescription(description);
        role.setSystem(false);
        role.setActive(true);
        role.setCreatedByUserId(actorId);
        role = roleRepo.save(role);

        savePermissions(orgId, role.getId(), permissions);
        recordRoleAudit(orgId, role.getId(), "ROLE_CREATED", actorId,
                "Created custom role " + normCode + " with perms " + permissions);
        auditLogService.logEvent(orgId, actorId, actorEmail, "ORG_ROLE_CREATED", "Created custom role " + normCode);
        return role;
    }

    @Transactional
    public OrganizationRole updateCustomRole(UUID orgId, UUID roleId, String name, String description,
                                             Boolean active, Set<String> permissions, UUID actorId, String actorEmail) {
        OrganizationRole role = roleRepo.findByIdAndOrganizationId(roleId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Role not found in this organization"));
        if (role.isSystem()) {
            throw new IllegalStateException("Built-in system roles cannot be modified");
        }
        if (name != null && !name.isBlank()) role.setRoleName(name.trim());
        if (description != null) role.setDescription(description);
        if (active != null) role.setActive(active);
        role.setUpdatedAt(OffsetDateTime.now());
        role = roleRepo.save(role);

        if (permissions != null) {
            validatePermissionsAssignableByActor(orgId, actorId, permissions);
            permRepo.deleteByRoleIdAndOrganizationId(role.getId(), orgId);
            savePermissions(orgId, role.getId(), permissions);
        }
        recordRoleAudit(orgId, role.getId(), "ROLE_UPDATED", actorId,
                "Updated role " + role.getRoleCode() + " active=" + role.isActive());
        auditLogService.logEvent(orgId, actorId, actorEmail, "ORG_ROLE_UPDATED", "Updated custom role " + role.getRoleCode());
        return role;
    }

    @Transactional
    public OrganizationMember assignCustomRole(UUID orgId, UUID targetUserId, UUID customRoleId,
                                               UUID actorId, String actorEmail) {
        OrganizationMember target = memberRepo.findByOrganizationIdAndUserIdForUpdate(orgId, targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found in this organization"));
        if ("OWNER".equalsIgnoreCase(target.getRole())) {
            throw new IllegalStateException("Cannot assign custom role override to the organization OWNER");
        }
        if (customRoleId != null) {
            OrganizationRole role = roleRepo.findByIdAndOrganizationId(customRoleId, orgId)
                    .orElseThrow(() -> new IllegalArgumentException("Custom role does not belong to this organization"));
            if (!role.isActive()) {
                throw new IllegalStateException("Cannot assign an inactive custom role");
            }
            Set<String> rolePerms = new HashSet<>();
            permRepo.findByRoleIdAndOrganizationId(role.getId(), orgId)
                    .forEach(p -> rolePerms.add(p.getPermissionCode()));
            validatePermissionsAssignableByActor(orgId, actorId, rolePerms);
        }
        target.setCustomRoleId(customRoleId);
        target = memberRepo.save(target);
        recordRoleAudit(orgId, customRoleId, "ROLE_ASSIGNED", actorId,
                "Assigned custom role " + customRoleId + " to user " + targetUserId);
        auditLogService.logEvent(orgId, actorId, actorEmail, "ORG_MEMBER_ROLE_ASSIGNED",
                "Assigned custom role to " + targetUserId);
        return target;
    }

    @Transactional(readOnly = true)
    public List<OrganizationRole> listRoles(UUID orgId) {
        return roleRepo.findByOrganizationIdOrderByRoleNameAsc(orgId);
    }

    @Transactional(readOnly = true)
    public List<String> listRolePermissions(UUID orgId, UUID roleId) {
        return permRepo.findByRoleIdAndOrganizationId(roleId, orgId).stream()
                .map(OrganizationRolePermission::getPermissionCode).sorted().toList();
    }

    @Transactional(readOnly = true)
    public List<OrganizationRoleAudit> listAudit(UUID orgId) {
        return roleAuditRepo.findByOrganizationIdOrderByCreatedAtDesc(orgId);
    }

    private void validatePermissionsAssignableByActor(UUID orgId, UUID actorId, Set<String> permissions) {
        if (permissions == null || permissions.isEmpty()) return;
        for (String p : permissions) {
            if (!SUPPORTED_PERMISSIONS.contains(p)) {
                throw new IllegalArgumentException("Unsupported permission: " + p);
            }
        }
        Set<String> actorPerms = getEffectivePermissions(orgId, actorId);
        if (!actorPerms.containsAll(permissions)) {
            throw new SecurityException("Cannot grant permissions you do not possess");
        }
    }

    private void savePermissions(UUID orgId, UUID roleId, Set<String> permissions) {
        if (permissions == null) return;
        for (String code : permissions) {
            OrganizationRolePermission p = new OrganizationRolePermission();
            p.setOrganizationId(orgId);
            p.setRoleId(roleId);
            p.setPermissionCode(code);
            permRepo.save(p);
        }
    }

    private void recordRoleAudit(UUID orgId, UUID roleId, String action, UUID actorId, String details) {
        OrganizationRoleAudit audit = new OrganizationRoleAudit();
        audit.setOrganizationId(orgId);
        audit.setRoleId(roleId);
        audit.setAction(action);
        audit.setActorUserId(actorId);
        audit.setDetails(details);
        roleAuditRepo.save(audit);
    }
}
