package com.virtualca.model.accounting;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "period_reopen_log")
public class PeriodReopenLog {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "accounting_period_id", nullable = false)
    private UUID accountingPeriodId;

    @Column(name = "reopened_by", nullable = false)
    private UUID reopenedBy;

    @Column(nullable = false, length = 1000)
    private String reason;

    @Column(name = "reopened_at", nullable = false)
    private OffsetDateTime reopenedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        OffsetDateTime now = OffsetDateTime.now();
        if (this.reopenedAt == null) this.reopenedAt = now;
        if (this.createdAt == null) this.createdAt = now;
    }

    public UUID getId() { return id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getAccountingPeriodId() { return accountingPeriodId; }
    public void setAccountingPeriodId(UUID accountingPeriodId) { this.accountingPeriodId = accountingPeriodId; }
    public UUID getReopenedBy() { return reopenedBy; }
    public void setReopenedBy(UUID reopenedBy) { this.reopenedBy = reopenedBy; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public OffsetDateTime getReopenedAt() { return reopenedAt; }
    public void setReopenedAt(OffsetDateTime reopenedAt) { this.reopenedAt = reopenedAt; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
