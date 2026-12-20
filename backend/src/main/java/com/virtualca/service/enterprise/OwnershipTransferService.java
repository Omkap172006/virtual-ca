package com.virtualca.service.enterprise;

import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.model.enterprise.OrganizationOwnershipTransfer;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.repository.enterprise.OrganizationOwnershipTransferRepository;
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
public class OwnershipTransferService {

    private static final SecureRandom RANDOM = new SecureRandom();

    public record IssuedTransfer(OrganizationOwnershipTransfer transfer, String rawToken) {}

    private final OrganizationOwnershipTransferRepository transferRepo;
    private final OrganizationMemberRepository memberRepo;
    private final UserRepository userRepo;
    private final RefreshTokenService refreshTokenService;
    private final AuditLogService auditLogService;

    public OwnershipTransferService(OrganizationOwnershipTransferRepository transferRepo,
                                    OrganizationMemberRepository memberRepo,
                                    UserRepository userRepo,
                                    RefreshTokenService refreshTokenService,
                                    AuditLogService auditLogService) {
        this.transferRepo = transferRepo;
        this.memberRepo = memberRepo;
        this.userRepo = userRepo;
        this.refreshTokenService = refreshTokenService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public IssuedTransfer initiate(UUID orgId, UUID currentOwnerId, String currentOwnerEmail,
                                   UUID targetUserId, String previousOwnerNewRole) {
        OrganizationMember ownerMember = memberRepo.findByOrganizationIdAndUserIdForUpdate(orgId, currentOwnerId)
                .orElseThrow(() -> new SecurityException("Not a member of this organization"));
        if (!"OWNER".equalsIgnoreCase(ownerMember.getRole())) {
            throw new SecurityException("Only the current OWNER can initiate ownership transfer");
        }
        if (currentOwnerId.equals(targetUserId)) {
            throw new IllegalArgumentException("Target user is already the OWNER");
        }
        if (transferRepo.existsByOrganizationIdAndStatus(orgId, "PENDING")) {
            throw new IllegalStateException("An ownership transfer is already pending for this organization");
        }

        OrganizationMember targetMember = memberRepo.findByUserIdAndOrganizationId(targetUserId, orgId)
                .orElseThrow(() -> new IllegalArgumentException("Target user must be an active member of this organization"));
        User targetUser = userRepo.findById(targetUserMemberUserId(targetMember))
                .orElseThrow(() -> new ResourceNotFoundException("Target user not found"));
        if (!targetUser.isActive()) {
            throw new IllegalStateException("Target user account is inactive");
        }

        String prevRole = (previousOwnerNewRole == null || previousOwnerNewRole.isBlank())
                ? "ADMIN" : previousOwnerNewRole.trim().toUpperCase();
        if (!"ADMIN".equals(prevRole) && !"MEMBER".equals(prevRole)) {
            throw new IllegalArgumentException("Previous owner new role must be ADMIN or MEMBER");
        }

        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        OrganizationOwnershipTransfer t = new OrganizationOwnershipTransfer();
        t.setOrganizationId(orgId);
        t.setFromOwnerUserId(currentOwnerId);
        t.setToOwnerUserId(targetUserId);
        t.setPreviousOwnerNewRole(prevRole);
        t.setTokenHash(RefreshTokenService.sha256Hex(rawToken));
        t.setStatus("PENDING");
        t.setExpiresAt(OffsetDateTime.now().plusHours(48));
        t = transferRepo.save(t);

        auditLogService.logEvent(orgId, currentOwnerId, currentOwnerEmail, "ORG_OWNERSHIP_TRANSFER_INITIATED",
                "Initiated transfer to " + targetUserId + " (old owner -> " + prevRole + ")");
        return new IssuedTransfer(t, rawToken);
    }

    @Transactional
    public OrganizationOwnershipTransfer accept(UUID expectedOrgId, String rawToken, UUID acceptingUserId, String acceptingEmail) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("Transfer token is required");
        }
        String hash = RefreshTokenService.sha256Hex(rawToken);
        OrganizationOwnershipTransfer t = transferRepo.findByTokenHashForUpdate(hash)
                .orElseThrow(() -> new IllegalArgumentException("Invalid transfer token"));

        if (expectedOrgId != null && !expectedOrgId.equals(t.getOrganizationId())) {
            throw new SecurityException("Transfer does not belong to this organization");
        }
        if (!"PENDING".equals(t.getStatus())) {
            throw new IllegalStateException("Transfer is no longer pending (" + t.getStatus() + ")");
        }
        if (!t.getExpiresAt().isAfter(OffsetDateTime.now())) {
            t.setStatus("EXPIRED");
            t.setDecidedAt(OffsetDateTime.now());
            transferRepo.save(t);
            throw new IllegalStateException("Ownership transfer has expired");
        }
        if (!t.getToOwnerUserId().equals(acceptingUserId)) {
            throw new SecurityException("Only the designated target user can accept this transfer");
        }

        // Lock both members in deterministic UUID order to prevent deadlocks
        UUID firstId = t.getFromOwnerUserId().compareTo(t.getToOwnerUserId()) < 0 ? t.getFromOwnerUserId() : t.getToOwnerUserId();
        UUID secondId = firstId.equals(t.getFromOwnerUserId()) ? t.getToOwnerUserId() : t.getFromOwnerUserId();
        memberRepo.findByOrganizationIdAndUserIdForUpdate(t.getOrganizationId(), firstId);
        memberRepo.findByOrganizationIdAndUserIdForUpdate(t.getOrganizationId(), secondId);

        OrganizationMember oldOwner = memberRepo.findByUserIdAndOrganizationId(t.getFromOwnerUserId(), t.getOrganizationId())
                .orElseThrow(() -> new IllegalStateException("Original owner membership no longer exists"));
        OrganizationMember newOwner = memberRepo.findByUserIdAndOrganizationId(t.getToOwnerUserId(), t.getOrganizationId())
                .orElseThrow(() -> new IllegalStateException("Target membership no longer exists"));

        if (!"OWNER".equalsIgnoreCase(oldOwner.getRole())) {
            throw new IllegalStateException("Initiator is no longer the OWNER");
        }

        oldOwner.setRole(t.getPreviousOwnerNewRole());
        newOwner.setRole("OWNER");
        newOwner.setCustomRoleId(null);
        memberRepo.save(oldOwner);
        memberRepo.save(newOwner);

        t.setStatus("ACCEPTED");
        t.setDecidedAt(OffsetDateTime.now());
        t = transferRepo.save(t);

        // Revoke old owner's refresh tokens so stale sessions refresh cleanly
        refreshTokenService.revokeAllForUser(t.getFromOwnerUserId(), "OWNERSHIP_TRANSFERRED");

        auditLogService.logEvent(t.getOrganizationId(), acceptingUserId, acceptingEmail, "ORG_OWNERSHIP_TRANSFER_ACCEPTED",
                "Ownership transferred from " + t.getFromOwnerUserId() + " to " + t.getToOwnerUserId());
        return t;
    }

    @Transactional
    public OrganizationOwnershipTransfer reject(UUID expectedOrgId, String rawToken, UUID userId, String email, String reason) {
        String hash = RefreshTokenService.sha256Hex(rawToken);
        OrganizationOwnershipTransfer t = transferRepo.findByTokenHashForUpdate(hash)
                .orElseThrow(() -> new IllegalArgumentException("Invalid transfer token"));
        if (expectedOrgId != null && !expectedOrgId.equals(t.getOrganizationId())) {
            throw new SecurityException("Transfer does not belong to this organization");
        }
        if (!"PENDING".equals(t.getStatus())) {
            throw new IllegalStateException("Transfer is no longer pending");
        }
        if (!t.getToOwnerUserId().equals(userId)) {
            throw new SecurityException("Only the target user can reject this transfer");
        }
        t.setStatus("REJECTED");
        t.setDecidedAt(OffsetDateTime.now());
        t.setDecisionReason(reason);
        t = transferRepo.save(t);
        auditLogService.logEvent(t.getOrganizationId(), userId, email, "ORG_OWNERSHIP_TRANSFER_REJECTED",
                "Ownership transfer rejected: " + reason);
        return t;
    }

    @Transactional(readOnly = true)
    public List<OrganizationOwnershipTransfer> list(UUID orgId) {
        return transferRepo.findByOrganizationIdOrderByCreatedAtDesc(orgId);
    }

    private UUID targetUserMemberUserId(OrganizationMember m) {
        return m.getUserId();
    }
}
