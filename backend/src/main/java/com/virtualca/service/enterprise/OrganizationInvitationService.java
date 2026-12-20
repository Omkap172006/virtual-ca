package com.virtualca.service.enterprise;

import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.model.enterprise.OrganizationInvitation;
import com.virtualca.model.enterprise.OrganizationRole;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.repository.enterprise.OrganizationInvitationRepository;
import com.virtualca.repository.enterprise.OrganizationRoleRepository;
import com.virtualca.service.AuditLogService;
import com.virtualca.service.RefreshTokenService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Service
public class OrganizationInvitationService {

    private static final SecureRandom RANDOM = new SecureRandom();

    public record IssuedInvitation(OrganizationInvitation invitation, String rawToken) {}

    private final OrganizationInvitationRepository invitationRepo;
    private final OrganizationMemberRepository memberRepo;
    private final OrganizationRoleRepository roleRepo;
    private final UserRepository userRepo;
    private final InvitationNotifier notifier;
    private final AuditLogService auditLogService;

    public OrganizationInvitationService(OrganizationInvitationRepository invitationRepo,
                                         OrganizationMemberRepository memberRepo,
                                         OrganizationRoleRepository roleRepo,
                                         UserRepository userRepo,
                                         InvitationNotifier notifier,
                                         AuditLogService auditLogService) {
        this.invitationRepo = invitationRepo;
        this.memberRepo = memberRepo;
        this.roleRepo = roleRepo;
        this.userRepo = userRepo;
        this.notifier = notifier;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public IssuedInvitation invite(UUID orgId, String rawEmail, String rawRole, UUID customRoleId,
                                   int expiryDays, UUID actorId, String actorEmail) {
        String email = normalizeEmail(rawEmail);
        String role = normalizeRole(rawRole);
        if ("OWNER".equals(role)) {
            throw new IllegalArgumentException("Invitations cannot grant OWNER role");
        }
        if (customRoleId != null) {
            OrganizationRole cr = roleRepo.findByIdAndOrganizationId(customRoleId, orgId)
                    .orElseThrow(() -> new IllegalArgumentException("Custom role does not belong to this organization"));
            if (!cr.isActive()) {
                throw new IllegalStateException("Cannot invite with an inactive custom role");
            }
        }
        if (invitationRepo.existsPendingByOrgAndEmail(orgId, email)) {
            throw new IllegalStateException("A pending invitation already exists for this email");
        }

        // Reject if already an active member
        userRepo.findByEmail(email).ifPresent(existing -> {
            if (memberRepo.existsByUserIdAndOrganizationId(existing.getId(), orgId)) {
                throw new IllegalStateException("User is already a member of this organization");
            }
        });

        String rawToken = generateToken();
        OffsetDateTime expiresAt = OffsetDateTime.now().plusDays(Math.max(1, Math.min(expiryDays, 30)));
        OrganizationInvitation inv = new OrganizationInvitation();
        inv.setOrganizationId(orgId);
        inv.setEmail(email);
        inv.setRole(role);
        inv.setCustomRoleId(customRoleId);
        inv.setTokenHash(RefreshTokenService.sha256Hex(rawToken));
        inv.setStatus("PENDING");
        inv.setInvitedByUserId(actorId);
        inv.setExpiresAt(expiresAt);
        inv = invitationRepo.save(inv);

        notifier.notifyInvitation(orgId, email, role, expiresAt);
        auditLogService.logEvent(orgId, actorId, actorEmail, "ORG_INVITATION_CREATED",
                "Invited " + email + " as " + role);
        return new IssuedInvitation(inv, rawToken);
    }

    @Transactional
    public OrganizationMember accept(UUID expectedOrgId, String rawToken, UUID acceptingUserId, String acceptingEmail) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("Invitation token is required");
        }
        String hash = RefreshTokenService.sha256Hex(rawToken);
        OrganizationInvitation inv = invitationRepo.findByTokenHashForUpdate(hash)
                .orElseThrow(() -> new IllegalArgumentException("Invalid invitation token"));

        if (expectedOrgId != null && !expectedOrgId.equals(inv.getOrganizationId())) {
            throw new SecurityException("Invitation does not belong to the requested organization");
        }
        if (!"PENDING".equals(inv.getStatus())) {
            throw new IllegalStateException("Invitation is no longer pending (" + inv.getStatus() + ")");
        }
        if (!inv.getExpiresAt().isAfter(OffsetDateTime.now())) {
            inv.setStatus("EXPIRED");
            invitationRepo.save(inv);
            throw new IllegalStateException("Invitation has expired");
        }

        User user = userRepo.findById(acceptingUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Accepting user not found"));
        if (!user.isActive()) {
            throw new IllegalStateException("User account is inactive");
        }
        if (!inv.getEmail().equalsIgnoreCase(user.getEmail())) {
            throw new SecurityException("Invitation email does not match authenticated user");
        }
        if (memberRepo.existsByUserIdAndOrganizationId(acceptingUserId, inv.getOrganizationId())) {
            throw new IllegalStateException("User is already a member of this organization");
        }

        OrganizationMember member = new OrganizationMember();
        member.setOrganizationId(inv.getOrganizationId());
        member.setUserId(acceptingUserId);
        member.setRole(inv.getRole());
        member.setCustomRoleId(inv.getCustomRoleId());
        member = memberRepo.save(member);

        inv.setStatus("ACCEPTED");
        inv.setAcceptedByUserId(acceptingUserId);
        inv.setAcceptedAt(OffsetDateTime.now());
        invitationRepo.save(inv);

        auditLogService.logEvent(inv.getOrganizationId(), acceptingUserId, acceptingEmail, "ORG_INVITATION_ACCEPTED",
                "Accepted invitation as " + inv.getRole());
        return member;
    }

    @Transactional
    public IssuedInvitation resend(UUID orgId, UUID invitationId, UUID actorId, String actorEmail) {
        OrganizationInvitation inv = invitationRepo.findByIdAndOrganizationId(invitationId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));
        if (!"PENDING".equals(inv.getStatus())) {
            throw new IllegalStateException("Only pending invitations can be resent");
        }
        String rawToken = generateToken();
        inv.setTokenHash(RefreshTokenService.sha256Hex(rawToken));
        inv.setExpiresAt(OffsetDateTime.now().plusDays(7));
        inv = invitationRepo.save(inv);
        notifier.notifyInvitation(orgId, inv.getEmail(), inv.getRole(), inv.getExpiresAt());
        auditLogService.logEvent(orgId, actorId, actorEmail, "ORG_INVITATION_RESENT", "Resent invitation " + inv.getId());
        return new IssuedInvitation(inv, rawToken);
    }

    @Transactional
    public OrganizationInvitation revoke(UUID orgId, UUID invitationId, UUID actorId, String actorEmail) {
        OrganizationInvitation inv = invitationRepo.findByIdAndOrganizationId(invitationId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));
        if (!"PENDING".equals(inv.getStatus())) {
            throw new IllegalStateException("Only pending invitations can be revoked");
        }
        inv.setStatus("REVOKED");
        inv.setRevokedAt(OffsetDateTime.now());
        inv = invitationRepo.save(inv);
        auditLogService.logEvent(orgId, actorId, actorEmail, "ORG_INVITATION_REVOKED", "Revoked invitation " + inv.getId());
        return inv;
    }

    @Transactional(readOnly = true)
    public List<OrganizationInvitation> list(UUID orgId) {
        return invitationRepo.findByOrganizationIdOrderByCreatedAtDesc(orgId);
    }

    private String generateToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String normalizeEmail(String email) {
        if (email == null || email.isBlank() || !email.contains("@")) {
            throw new IllegalArgumentException("Valid email address is required");
        }
        return email.trim().toLowerCase();
    }

    private String normalizeRole(String role) {
        if (role == null || role.isBlank()) {
            return "MEMBER";
        }
        String r = role.trim().toUpperCase();
        if (!List.of("OWNER", "ADMIN", "MEMBER").contains(r)) {
            throw new IllegalArgumentException("Role must be ADMIN or MEMBER");
        }
        return r;
    }
}
