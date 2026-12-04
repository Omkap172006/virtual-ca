package com.virtualca.service;

import com.virtualca.dto.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.AuditLog;
import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.repository.AuditLogRepository;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.UserRepository;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class OrganizationServiceTest {

    private OrganizationRepository repository;
    private OrganizationMemberRepository memberRepository;
    private UserRepository userRepository;
    private AuditLogRepository auditLogRepository;
    private AuditLogService auditLogService;
    private OrganizationService service;
    private Validator validator;

    @BeforeEach
    void setUp() {
        repository = Mockito.mock(OrganizationRepository.class);
        memberRepository = Mockito.mock(OrganizationMemberRepository.class);
        userRepository = Mockito.mock(UserRepository.class);
        auditLogRepository = Mockito.mock(AuditLogRepository.class);
        auditLogService = Mockito.mock(AuditLogService.class);

        service = new OrganizationService(repository, memberRepository, userRepository, auditLogRepository, auditLogService);
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            validator = factory.getValidator();
        }
    }

    @Test
    void createOrganization_validRequest_success() {
        OrganizationCreateRequest req = new OrganizationCreateRequest();
        req.setBusinessName("My Shop");
        req.setBusinessCategory("Retail & E-commerce");
        req.setCountry("India");
        req.setInterfaceLanguage("mr");
        req.setCurrency("INR");

        Organization saved = Organization.builder()
                .id(UUID.randomUUID())
                .businessName(req.getBusinessName())
                .businessCategory(req.getBusinessCategory())
                .country(req.getCountry())
                .interfaceLanguage(req.getInterfaceLanguage())
                .currency(req.getCurrency())
                .isActive(true)
                .build();
        when(repository.save(any(Organization.class))).thenReturn(saved);

        OrganizationResponse resp = service.createOrganization(req);
        assertNotNull(resp.getId());
        assertEquals("My Shop", resp.getBusinessName());
        verify(repository, times(1)).save(any(Organization.class));
    }

    @Test
    void createOrganization_withCreatorUser_assignsMembershipAndAuditLog() {
        OrganizationCreateRequest req = new OrganizationCreateRequest();
        req.setBusinessName("My Shop");
        req.setBusinessCategory("Retail & E-commerce");
        req.setCountry("India");
        req.setInterfaceLanguage("mr");
        req.setCurrency("INR");

        UUID creatorUserId = UUID.randomUUID();
        Organization saved = Organization.builder()
                .id(UUID.randomUUID())
                .businessName(req.getBusinessName())
                .isActive(true)
                .build();
        when(repository.save(any(Organization.class))).thenReturn(saved);

        OrganizationResponse resp = service.createOrganization(req, creatorUserId, "owner@virtualca.com");
        assertNotNull(resp.getId());
        assertEquals("OWNER", resp.getCurrentRole());
        verify(memberRepository, times(1)).save(any(OrganizationMember.class));
        verify(auditLogService, times(1)).logEvent(eq(saved.getId()), eq(creatorUserId), eq("owner@virtualca.com"), eq("ORGANIZATION_CREATED"), anyString());
    }

    @Test
    void getUserOrganizations_returnsActiveOrganizationsWithRoles() {
        UUID userId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();

        OrganizationMember member = OrganizationMember.builder().userId(userId).organizationId(orgId).role("OWNER").build();
        when(memberRepository.findByUserId(userId)).thenReturn(List.of(member));

        Organization org = Organization.builder().id(orgId).businessName("Org 1").isActive(true).build();
        when(repository.findAllByIdInAndIsActiveTrue(anyCollection())).thenReturn(List.of(org));

        List<OrganizationResponse> orgs = service.getUserOrganizations(userId);
        assertEquals(1, orgs.size());
        assertEquals(orgId, orgs.get(0).getId());
        assertEquals("OWNER", orgs.get(0).getCurrentRole());
    }

    @Test
    void getOrganization_existingActiveId_success() {
        UUID id = UUID.randomUUID();
        Organization org = Organization.builder()
                .id(id)
                .businessName("Existing Shop")
                .businessCategory("Retail & E-commerce")
                .country("India")
                .interfaceLanguage("mr")
                .currency("INR")
                .isActive(true)
                .build();

        when(repository.findByIdAndIsActiveTrue(id)).thenReturn(Optional.of(org));

        OrganizationResponse resp = service.getOrganization(id);
        assertNotNull(resp);
        assertEquals(id, resp.getId());
        assertEquals("Existing Shop", resp.getBusinessName());
    }

    @Test
    void getOrganization_notFound_throwsException() {
        UUID id = UUID.randomUUID();
        when(repository.findByIdAndIsActiveTrue(id)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.getOrganization(id));
    }

    @Test
    void softDeleteOrganization_marksInactiveAndLogsEvent() {
        UUID id = UUID.randomUUID();
        Organization org = Organization.builder().id(id).businessName("Test Org").isActive(true).build();
        when(repository.findByIdAndIsActiveTrue(id)).thenReturn(Optional.of(org));

        service.softDeleteOrganization(id, UUID.randomUUID(), "owner@test.com");
        assertFalse(org.isActive());
        verify(repository, times(1)).save(org);
        verify(auditLogService, times(1)).logEvent(eq(id), any(), eq("owner@test.com"), eq("ORGANIZATION_DEACTIVATED"), anyString());
    }

    @Test
    void restoreOrganization_marksActiveAndLogsEvent() {
        UUID id = UUID.randomUUID();
        Organization org = Organization.builder().id(id).businessName("Test Org").isActive(false).build();
        when(repository.findById(id)).thenReturn(Optional.of(org));
        when(repository.save(any(Organization.class))).thenReturn(org);

        OrganizationResponse resp = service.restoreOrganization(id, UUID.randomUUID(), "owner@test.com");
        assertTrue(resp.isActive());
        verify(auditLogService, times(1)).logEvent(eq(id), any(), eq("owner@test.com"), eq("ORGANIZATION_RESTORED"), anyString());
    }

    @Test
    void addMember_validRequest_success() {
        UUID orgId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Organization org = Organization.builder().id(orgId).isActive(true).build();
        when(repository.findById(orgId)).thenReturn(Optional.of(org));

        User targetUser = User.builder().id(userId).email("member@test.com").fullName("Target User").build();
        when(userRepository.findByEmail("member@test.com")).thenReturn(Optional.of(targetUser));
        when(memberRepository.existsByUserIdAndOrganizationId(userId, orgId)).thenReturn(false);

        OrganizationMember savedMember = OrganizationMember.builder().id(UUID.randomUUID()).organizationId(orgId).userId(userId).role("ADMIN").build();
        when(memberRepository.save(any(OrganizationMember.class))).thenReturn(savedMember);

        AddMemberRequest req = new AddMemberRequest("member@test.com", "ADMIN");
        MemberResponse resp = service.addMember(orgId, req, UUID.randomUUID(), "owner@test.com");

        assertNotNull(resp);
        assertEquals("Target User", resp.getFullName());
        assertEquals("ADMIN", resp.getRole());
    }

    @Test
    void removeMember_soleOwner_throwsException() {
        UUID orgId = UUID.randomUUID();
        UUID memberId = UUID.randomUUID();
        Organization org = Organization.builder().id(orgId).isActive(true).build();
        when(repository.findById(orgId)).thenReturn(Optional.of(org));

        OrganizationMember member = OrganizationMember.builder().id(memberId).organizationId(orgId).role("OWNER").build();
        when(memberRepository.findById(memberId)).thenReturn(Optional.of(member));
        when(memberRepository.countByOrganizationIdAndRole(orgId, "OWNER")).thenReturn(1L);

        assertThrows(IllegalStateException.class, () -> service.removeMember(orgId, memberId, UUID.randomUUID(), "owner@test.com"));
    }

    @Test
    void transferOwnership_switchesRolesCorrectly() {
        UUID orgId = UUID.randomUUID();
        UUID ownerUserId = UUID.randomUUID();
        UUID targetUserId = UUID.randomUUID();
        Organization org = Organization.builder().id(orgId).isActive(true).build();
        when(repository.findById(orgId)).thenReturn(Optional.of(org));

        OrganizationMember currentOwner = OrganizationMember.builder().organizationId(orgId).userId(ownerUserId).role("OWNER").build();
        OrganizationMember targetMember = OrganizationMember.builder().organizationId(orgId).userId(targetUserId).role("ADMIN").build();

        when(memberRepository.findByUserIdAndOrganizationId(ownerUserId, orgId)).thenReturn(Optional.of(currentOwner));
        when(memberRepository.findByUserIdAndOrganizationId(targetUserId, orgId)).thenReturn(Optional.of(targetMember));

        TransferOwnershipRequest req = new TransferOwnershipRequest(targetUserId);
        service.transferOwnership(orgId, req, ownerUserId, "owner@test.com");

        assertEquals("ADMIN", currentOwner.getRole());
        assertEquals("OWNER", targetMember.getRole());
        verify(auditLogService, times(1)).logEvent(eq(orgId), eq(ownerUserId), eq("owner@test.com"), eq("OWNERSHIP_TRANSFERRED"), anyString());
    }
}
