package com.virtualca.security;

import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class OrganizationSecurityEvaluatorTest {

    private OrganizationMemberRepository memberRepository;
    private OrganizationRepository organizationRepository;
    private OrganizationSecurityEvaluator evaluator;

    @BeforeEach
    void setUp() {
        memberRepository = Mockito.mock(OrganizationMemberRepository.class);
        organizationRepository = Mockito.mock(OrganizationRepository.class);
        evaluator = new OrganizationSecurityEvaluator(memberRepository, organizationRepository);
    }

    @Test
    void hasAccess_authorizedMemberWithMatchingOrgIdAndActive_returnsTrue() {
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        UserPrincipal principal = UserPrincipal.create(userId, "user@test.com", "", true);
        Authentication auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        Organization org = Organization.builder().id(orgId).isActive(true).build();

        when(memberRepository.existsByUserIdAndOrganizationId(userId, orgId)).thenReturn(true);
        when(organizationRepository.findById(orgId)).thenReturn(Optional.of(org));

        assertTrue(evaluator.hasAccess(auth, orgId, orgId));
    }

    @Test
    void hasAccess_organizationInactive_returnsFalse() {
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        UserPrincipal principal = UserPrincipal.create(userId, "user@test.com", "", true);
        Authentication auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        Organization org = Organization.builder().id(orgId).isActive(false).build();

        when(memberRepository.existsByUserIdAndOrganizationId(userId, orgId)).thenReturn(true);
        when(organizationRepository.findById(orgId)).thenReturn(Optional.of(org));

        assertFalse(evaluator.hasAccess(auth, orgId, orgId));
    }

    @Test
    void hasAccess_mismatchedXOrgIdHeader_returnsFalse() {
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        UUID spoofedOrgId = UUID.randomUUID();
        UserPrincipal principal = UserPrincipal.create(userId, "user@test.com", "", true);
        Authentication auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        assertFalse(evaluator.hasAccess(auth, orgId, spoofedOrgId));
    }

    @Test
    void hasAccess_userNotMemberOfOrg_returnsFalse() {
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        UserPrincipal principal = UserPrincipal.create(userId, "user@test.com", "", true);
        Authentication auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        when(memberRepository.existsByUserIdAndOrganizationId(userId, orgId)).thenReturn(false);

        assertFalse(evaluator.hasAccess(auth, orgId, orgId));
    }

    @Test
    void hasRole_matchingRole_returnsTrue() {
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        UserPrincipal principal = UserPrincipal.create(userId, "user@test.com", "", true);
        Authentication auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        Organization org = Organization.builder().id(orgId).isActive(true).build();
        OrganizationMember member = OrganizationMember.builder().userId(userId).organizationId(orgId).role("OWNER").build();

        when(memberRepository.findByUserIdAndOrganizationId(userId, orgId)).thenReturn(Optional.of(member));
        when(organizationRepository.findById(orgId)).thenReturn(Optional.of(org));

        assertTrue(evaluator.hasRole(auth, orgId, orgId, "OWNER", "ADMIN"));
    }

    @Test
    void hasRole_unauthorizedRole_returnsFalse() {
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        UserPrincipal principal = UserPrincipal.create(userId, "user@test.com", "", true);
        Authentication auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        Organization org = Organization.builder().id(orgId).isActive(true).build();
        OrganizationMember member = OrganizationMember.builder().userId(userId).organizationId(orgId).role("MEMBER").build();

        when(memberRepository.findByUserIdAndOrganizationId(userId, orgId)).thenReturn(Optional.of(member));
        when(organizationRepository.findById(orgId)).thenReturn(Optional.of(org));

        assertFalse(evaluator.hasRole(auth, orgId, orgId, "OWNER"));
    }

    @Test
    void hasRoleForRestore_allowsInactiveOrganizationIfOwner() {
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        UserPrincipal principal = UserPrincipal.create(userId, "user@test.com", "", true);
        Authentication auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        Organization org = Organization.builder().id(orgId).isActive(false).build();
        OrganizationMember member = OrganizationMember.builder().userId(userId).organizationId(orgId).role("OWNER").build();

        when(memberRepository.findByUserIdAndOrganizationId(userId, orgId)).thenReturn(Optional.of(member));
        when(organizationRepository.findById(orgId)).thenReturn(Optional.of(org));

        assertTrue(evaluator.hasRoleForRestore(auth, orgId, orgId, "OWNER"));
    }
}
