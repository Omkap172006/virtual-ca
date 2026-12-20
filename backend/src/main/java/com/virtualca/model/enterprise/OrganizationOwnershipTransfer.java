package com.virtualca.model.enterprise;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "organization_ownership_transfer")
public class OrganizationOwnershipTransfer {
    @Id @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;
    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;
    @Column(name = "from_owner_user_id", nullable = false)
    private UUID fromOwnerUserId;
    @Column(name = "to_owner_user_id", nullable = false)
    private UUID toOwnerUserId;
    @Column(name = "previous_owner_new_role", nullable = false, length = 50)
    private String previousOwnerNewRole = "ADMIN";
    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;
    @Column(nullable = false, length = 30)
    private String status = "PENDING";
    @Column(name = "expires_at", nullable = false)
    private OffsetDateTime expiresAt;
    @Column(name = "decided_at")
    private OffsetDateTime decidedAt;
    @Column(name = "decision_reason", columnDefinition = "TEXT")
    private String decisionReason;
    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt = OffsetDateTime.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getFromOwnerUserId() { return fromOwnerUserId; }
    public void setFromOwnerUserId(UUID fromOwnerUserId) { this.fromOwnerUserId = fromOwnerUserId; }
    public UUID getToOwnerUserId() { return toOwnerUserId; }
    public void setToOwnerUserId(UUID toOwnerUserId) { this.toOwnerUserId = toOwnerUserId; }
    public String getPreviousOwnerNewRole() { return previousOwnerNewRole; }
    public void setPreviousOwnerNewRole(String previousOwnerNewRole) { this.previousOwnerNewRole = previousOwnerNewRole; }
    public String getTokenHash() { return tokenHash; }
    public void setTokenHash(String tokenHash) { this.tokenHash = tokenHash; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public OffsetDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(OffsetDateTime expiresAt) { this.expiresAt = expiresAt; }
    public OffsetDateTime getDecidedAt() { return decidedAt; }
    public void setDecidedAt(OffsetDateTime decidedAt) { this.decidedAt = decidedAt; }
    public String getDecisionReason() { return decisionReason; }
    public void setDecisionReason(String decisionReason) { this.decisionReason = decisionReason; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
}
