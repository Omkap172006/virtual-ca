package com.virtualca.service;

import com.virtualca.dto.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.AuditLog;
import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.Role;
import com.virtualca.model.User;
import com.virtualca.repository.AuditLogRepository;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.UserRepository;
import jakarta.validation.Valid;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class OrganizationService {

    private final OrganizationRepository repository;
    private final OrganizationMemberRepository memberRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final AuditLogService auditLogService;

    public OrganizationService(OrganizationRepository repository,
                               OrganizationMemberRepository memberRepository,
                               UserRepository userRepository,
                               AuditLogRepository auditLogRepository,
                               AuditLogService auditLogService) {
        this.repository = repository;
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public OrganizationResponse createOrganization(@Valid OrganizationCreateRequest request) {
        return createOrganization(request, null, null);
    }

    @Transactional
    public OrganizationResponse createOrganization(@Valid OrganizationCreateRequest request, UUID creatorUserId, String creatorEmail) {
        Organization org = Organization.builder()
                .businessName(request.getBusinessName())
                .businessCategory(request.getBusinessCategory())
                .country(request.getCountry())
                .interfaceLanguage(request.getInterfaceLanguage())
                .currency(request.getCurrency())
                .businessAddress(request.getBusinessAddress())
                .contactEmail(request.getContactEmail())
                .contactNumber(request.getContactNumber())
                .taxId(request.getTaxId())
                .isActive(true)
                .build();
        Organization saved = repository.save(org);

        if (creatorUserId != null) {
            OrganizationMember member = OrganizationMember.builder()
                    .userId(creatorUserId)
                    .organizationId(saved.getId())
                    .role("OWNER")
                    .build();
            memberRepository.save(member);
        }

        auditLogService.logEvent(saved.getId(), creatorUserId, creatorEmail, "ORGANIZATION_CREATED",
                "Organization created: " + saved.getBusinessName());

        OrganizationResponse resp = mapToResponse(saved);
        if (creatorUserId != null) {
            resp.setCurrentRole("OWNER");
        }
        return resp;
    }

    @Transactional(readOnly = true)
    public List<OrganizationResponse> getUserOrganizations(UUID userId) {
        if (userId == null) {
            return Collections.emptyList();
        }
        List<OrganizationMember> memberships = memberRepository.findByUserId(userId);
        if (memberships.isEmpty()) {
            return Collections.emptyList();
        }

        Map<UUID, String> roleByOrgId = memberships.stream()
                .collect(Collectors.toMap(OrganizationMember::getOrganizationId, OrganizationMember::getRole, (r1, r2) -> r1));

        List<Organization> orgs = repository.findAllByIdInAndIsActiveTrue(roleByOrgId.keySet());
        return orgs.stream()
                .map(org -> {
                    OrganizationResponse resp = mapToResponse(org);
                    resp.setCurrentRole(roleByOrgId.get(org.getId()));
                    return resp;
                })
                .sorted(Comparator.comparing(OrganizationResponse::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public OrganizationResponse getOrganization(UUID id) {
        return getOrganization(id, null);
    }

    @Transactional(readOnly = true)
    public OrganizationResponse getOrganization(UUID id, UUID currentUserId) {
        Organization org = repository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found or inactive with id: " + id));
        OrganizationResponse resp = mapToResponse(org);
        if (currentUserId != null) {
            memberRepository.findByUserIdAndOrganizationId(currentUserId, id)
                    .ifPresent(m -> resp.setCurrentRole(m.getRole()));
        }
        return resp;
    }

    @Transactional
    public OrganizationResponse updateOrganization(UUID id, @Valid OrganizationUpdateRequest request) {
        return updateOrganization(id, request, null, null);
    }

    @Transactional
    public OrganizationResponse updateOrganization(UUID id, @Valid OrganizationUpdateRequest request,
                                                  UUID actorUserId, String actorEmail) {
        Organization org = repository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found or inactive with id: " + id));

        org.setBusinessName(request.getBusinessName());
        org.setBusinessCategory(request.getBusinessCategory());
        org.setCountry(request.getCountry());
        org.setInterfaceLanguage(request.getInterfaceLanguage());
        org.setCurrency(request.getCurrency());
        org.setBusinessAddress(request.getBusinessAddress());
        org.setAddressLine1(com.virtualca.service.gst.IndianAddressValidator.trimToNull(request.getAddressLine1()));
        org.setAddressLine2(com.virtualca.service.gst.IndianAddressValidator.trimToNull(request.getAddressLine2()));
        org.setCity(com.virtualca.service.gst.IndianAddressValidator.trimToNull(request.getCity()));
        org.setPincode(com.virtualca.service.gst.IndianAddressValidator.normalizeAndValidatePincode(
                request.getPincode(), "Organization PIN code"));
        String normalizedOrgState = com.virtualca.service.gst.IndianAddressValidator.normalizeAndValidateStateCode(
                request.getStateCode(), "Organization");
        com.virtualca.service.gst.IndianAddressValidator.validateStateCodeMatchesGstinIfBothPresent(
                normalizedOrgState, request.getTaxId(), "Organization");
        org.setStateCode(normalizedOrgState);
        org.setContactEmail(request.getContactEmail());
        org.setContactNumber(request.getContactNumber());
        org.setTaxId(request.getTaxId());

        Organization saved = repository.save(org);
        auditLogService.logEvent(id, actorUserId, actorEmail, "ORGANIZATION_UPDATED",
                "Organization profile updated");

        OrganizationResponse resp = mapToResponse(saved);
        if (actorUserId != null) {
            memberRepository.findByUserIdAndOrganizationId(actorUserId, id)
                    .ifPresent(m -> resp.setCurrentRole(m.getRole()));
        }
        return resp;
    }

    @Transactional
    public void softDeleteOrganization(UUID id, UUID actorUserId, String actorEmail) {
        Organization org = repository.findByIdAndIsActiveTrue(id)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found or inactive with id: " + id));

        org.setActive(false);
        repository.save(org);

        auditLogService.logEvent(id, actorUserId, actorEmail, "ORGANIZATION_DEACTIVATED",
                "Organization deactivated by owner");
    }

    @Transactional
    public OrganizationResponse restoreOrganization(UUID id, UUID actorUserId, String actorEmail) {
        Organization org = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found with id: " + id));

        org.setActive(true);
        Organization saved = repository.save(org);

        auditLogService.logEvent(id, actorUserId, actorEmail, "ORGANIZATION_RESTORED",
                "Organization restored by owner");

        OrganizationResponse resp = mapToResponse(saved);
        if (actorUserId != null) {
            memberRepository.findByUserIdAndOrganizationId(actorUserId, id)
                    .ifPresent(m -> resp.setCurrentRole(m.getRole()));
        }
        return resp;
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> getMembers(UUID orgId) {
        ensureOrganizationIsActive(orgId);
        List<OrganizationMember> members = memberRepository.findByOrganizationId(orgId);
        if (members.isEmpty()) {
            return Collections.emptyList();
        }

        List<MemberResponse> responses = new ArrayList<>();
        for (OrganizationMember m : members) {
            Optional<User> userOpt = userRepository.findById(m.getUserId());
            String fullName = userOpt.map(User::getFullName).orElse("Unknown User");
            String email = userOpt.map(User::getEmail).orElse("unknown@virtualca.com");
            responses.add(new MemberResponse(
                    m.getId(),
                    m.getUserId(),
                    fullName,
                    email,
                    m.getRole(),
                    m.getCreatedAt()
            ));
        }
        return responses;
    }

    @Transactional
    public MemberResponse addMember(UUID orgId, @Valid AddMemberRequest request, UUID actorUserId, String actorEmail) {
        ensureOrganizationIsActive(orgId);

        if (!Role.isValid(request.getRole())) {
            throw new IllegalArgumentException("Invalid role: " + request.getRole() + ". Must be OWNER, ADMIN, or MEMBER");
        }

        User targetUser = userRepository.findByEmail(request.getEmail().trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + request.getEmail()));

        if (memberRepository.existsByUserIdAndOrganizationId(targetUser.getId(), orgId)) {
            throw new IllegalArgumentException("User is already a member of this organization");
        }

        String role = request.getRole().trim().toUpperCase();
        OrganizationMember member = OrganizationMember.builder()
                .organizationId(orgId)
                .userId(targetUser.getId())
                .role(role)
                .build();
        OrganizationMember saved = memberRepository.save(member);

        auditLogService.logEvent(orgId, actorUserId, actorEmail, "MEMBER_ADDED",
                "Added member " + targetUser.getEmail() + " with role " + role);

        return new MemberResponse(
                saved.getId(),
                targetUser.getId(),
                targetUser.getFullName(),
                targetUser.getEmail(),
                saved.getRole(),
                saved.getCreatedAt()
        );
    }

    @Transactional
    public MemberResponse updateMemberRole(UUID orgId, UUID memberId, @Valid UpdateMemberRoleRequest request,
                                           UUID actorUserId, String actorEmail) {
        ensureOrganizationIsActive(orgId);

        if (!Role.isValid(request.getRole())) {
            throw new IllegalArgumentException("Invalid role: " + request.getRole() + ". Must be OWNER, ADMIN, or MEMBER");
        }

        OrganizationMember member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ResourceNotFoundException("Member record not found with id: " + memberId));

        if (!member.getOrganizationId().equals(orgId)) {
            throw new IllegalArgumentException("Member does not belong to specified organization");
        }

        String targetRole = request.getRole().trim().toUpperCase();
        if ("OWNER".equalsIgnoreCase(member.getRole()) && !targetRole.equalsIgnoreCase("OWNER")) {
            long ownerCount = memberRepository.countByOrganizationIdAndRole(orgId, "OWNER");
            if (ownerCount <= 1) {
                throw new IllegalStateException("Cannot demote the sole owner of the organization");
            }
        }

        member.setRole(targetRole);
        OrganizationMember updated = memberRepository.save(member);

        User user = userRepository.findById(member.getUserId()).orElse(null);
        String userEmail = user != null ? user.getEmail() : member.getUserId().toString();
        String userFullName = user != null ? user.getFullName() : "User";

        auditLogService.logEvent(orgId, actorUserId, actorEmail, "ROLE_CHANGED",
                "Changed role of member " + userEmail + " to " + targetRole);

        return new MemberResponse(
                updated.getId(),
                updated.getUserId(),
                userFullName,
                userEmail,
                updated.getRole(),
                updated.getCreatedAt()
        );
    }

    @Transactional
    public void removeMember(UUID orgId, UUID memberId, UUID actorUserId, String actorEmail) {
        ensureOrganizationIsActive(orgId);

        OrganizationMember member = memberRepository.findById(memberId)
                .orElseThrow(() -> new ResourceNotFoundException("Member record not found with id: " + memberId));

        if (!member.getOrganizationId().equals(orgId)) {
            throw new IllegalArgumentException("Member does not belong to specified organization");
        }

        if ("OWNER".equalsIgnoreCase(member.getRole())) {
            long ownerCount = memberRepository.countByOrganizationIdAndRole(orgId, "OWNER");
            if (ownerCount <= 1) {
                throw new IllegalStateException("Cannot remove the sole owner of the organization");
            }
        }

        memberRepository.delete(member);

        User user = userRepository.findById(member.getUserId()).orElse(null);
        String userEmail = user != null ? user.getEmail() : member.getUserId().toString();

        auditLogService.logEvent(orgId, actorUserId, actorEmail, "MEMBER_REMOVED",
                "Removed member " + userEmail + " from organization");
    }

    @Transactional
    public void transferOwnership(UUID orgId, @Valid TransferOwnershipRequest request,
                                  UUID currentOwnerUserId, String actorEmail) {
        ensureOrganizationIsActive(orgId);

        if (currentOwnerUserId.equals(request.getNewOwnerUserId())) {
            throw new IllegalArgumentException("Target user is already the current owner");
        }

        OrganizationMember currentOwnerMember = memberRepository.findByUserIdAndOrganizationId(currentOwnerUserId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Current owner membership not found"));

        OrganizationMember targetMember = memberRepository.findByUserIdAndOrganizationId(request.getNewOwnerUserId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Target user is not a member of this organization"));

        currentOwnerMember.setRole("ADMIN");
        targetMember.setRole("OWNER");

        memberRepository.save(currentOwnerMember);
        memberRepository.save(targetMember);

        User newOwner = userRepository.findById(request.getNewOwnerUserId()).orElse(null);
        String newOwnerEmail = newOwner != null ? newOwner.getEmail() : request.getNewOwnerUserId().toString();

        auditLogService.logEvent(orgId, currentOwnerUserId, actorEmail, "OWNERSHIP_TRANSFERRED",
                "Transferred ownership of organization to " + newOwnerEmail);
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> getAuditLogs(UUID orgId) {
        ensureOrganizationIsActive(orgId);
        List<AuditLog> logs = auditLogRepository.findByOrganizationIdOrderByCreatedAtDesc(orgId);
        return logs.stream()
                .map(log -> new AuditLogResponse(
                        log.getId(),
                        log.getOrganizationId(),
                        log.getActorUserId(),
                        log.getActorEmail(),
                        log.getEventType(),
                        log.getDescription(),
                        log.getCreatedAt()
                ))
                .collect(Collectors.toList());
    }

    private void ensureOrganizationIsActive(UUID orgId) {
        boolean active = repository.findById(orgId)
                .map(Organization::isActive)
                .orElse(false);
        if (!active) {
            throw new ResourceNotFoundException("Organization not found or inactive with id: " + orgId);
        }
    }

    private OrganizationResponse mapToResponse(Organization org) {
        OrganizationResponse resp = OrganizationResponse.builder()
                .id(org.getId())
                .businessName(org.getBusinessName())
                .businessCategory(org.getBusinessCategory())
                .country(org.getCountry())
                .interfaceLanguage(org.getInterfaceLanguage())
                .currency(org.getCurrency())
                .isActive(org.isActive())
                .businessAddress(org.getBusinessAddress())
                .contactEmail(org.getContactEmail())
                .contactNumber(org.getContactNumber())
                .taxId(org.getTaxId())
                .createdAt(org.getCreatedAt())
                .updatedAt(org.getUpdatedAt())
                .build();
        resp.setAddressLine1(org.getAddressLine1());
        resp.setAddressLine2(org.getAddressLine2());
        resp.setCity(org.getCity());
        resp.setPincode(org.getPincode());
        resp.setStateCode(org.getStateCode());
        return resp;
    }
}
