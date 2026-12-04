package com.virtualca.security;

import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;

@Component("orgSecurity")
public class OrganizationSecurityEvaluator {

    private static final Logger log = LoggerFactory.getLogger(OrganizationSecurityEvaluator.class);

    private final OrganizationMemberRepository memberRepository;
    private final OrganizationRepository organizationRepository;

    public OrganizationSecurityEvaluator(OrganizationMemberRepository memberRepository,
                                         OrganizationRepository organizationRepository) {
        this.memberRepository = memberRepository;
        this.organizationRepository = organizationRepository;
    }

    public boolean hasAccess(Authentication authentication, UUID organizationId, UUID xOrgId) {
        if (!validateBaseAccess(authentication, organizationId, xOrgId)) {
            return false;
        }

        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        boolean isMember = memberRepository.existsByUserIdAndOrganizationId(principal.getId(), organizationId);
        if (!isMember) {
            log.warn("Tenant isolation enforcement: User {} is not a member of organization {}",
                    principal.getId(), organizationId);
            return false;
        }

        Optional<Organization> orgOpt = organizationRepository.findById(organizationId);
        if (orgOpt.isEmpty() || !orgOpt.get().isActive()) {
            log.warn("Access denied: Organization {} is inactive or does not exist", organizationId);
            return false;
        }

        return true;
    }

    public boolean hasRole(Authentication authentication, UUID organizationId, UUID xOrgId, String... allowedRoles) {
        return checkRole(authentication, organizationId, xOrgId, false, allowedRoles);
    }

    public boolean hasRoleForRestore(Authentication authentication, UUID organizationId, UUID xOrgId, String... allowedRoles) {
        return checkRole(authentication, organizationId, xOrgId, true, allowedRoles);
    }

    private boolean checkRole(Authentication authentication, UUID organizationId, UUID xOrgId,
                              boolean allowInactive, String... allowedRoles) {
        if (!validateBaseAccess(authentication, organizationId, xOrgId)) {
            return false;
        }

        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        Optional<OrganizationMember> memberOpt = memberRepository.findByUserIdAndOrganizationId(principal.getId(), organizationId);
        if (memberOpt.isEmpty()) {
            log.warn("Access denied: User {} has no membership in organization {}", principal.getId(), organizationId);
            return false;
        }

        Optional<Organization> orgOpt = organizationRepository.findById(organizationId);
        if (orgOpt.isEmpty()) {
            log.warn("Access denied: Organization {} does not exist", organizationId);
            return false;
        }

        if (!allowInactive && !orgOpt.get().isActive()) {
            log.warn("Access denied: Organization {} is inactive", organizationId);
            return false;
        }

        String userRole = memberOpt.get().getRole();
        boolean roleAllowed = Arrays.stream(allowedRoles)
                .anyMatch(allowed -> allowed.equalsIgnoreCase(userRole));

        if (!roleAllowed) {
            log.warn("Access denied: User {} has role {} in organization {}, required one of {}",
                    principal.getId(), userRole, organizationId, Arrays.toString(allowedRoles));
        }

        return roleAllowed;
    }

    private boolean validateBaseAccess(Authentication authentication, UUID organizationId, UUID xOrgId) {
        if (authentication == null || !authentication.isAuthenticated()) {
            log.warn("Access denied: Unauthenticated request");
            return false;
        }

        if (!(authentication.getPrincipal() instanceof UserPrincipal)) {
            log.warn("Access denied: Principal is not a UserPrincipal: {}", authentication.getPrincipal());
            return false;
        }

        if (organizationId == null) {
            log.warn("Access denied: organizationId is null");
            return false;
        }

        if (xOrgId != null && !xOrgId.equals(organizationId)) {
            log.warn("Tenant isolation violation: X-Org-Id header {} does not match requested organization id {}",
                    xOrgId, organizationId);
            return false;
        }

        return true;
    }
}
