package com.virtualca.model.accounting;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "fixed_asset_disposal")
public class FixedAssetDisposal {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "asset_id", nullable = false)
    private UUID assetId;

    @Enumerated(EnumType.STRING)
    @Column(name = "disposal_type", nullable = false, length = 20)
    private DisposalType disposalType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private DisposalStatus status = DisposalStatus.POSTED;

    @Enumerated(EnumType.STRING)
    @Column(name = "prior_asset_status", nullable = false, length = 30)
    private FixedAssetStatus priorAssetStatus;

    @Column(name = "disposal_date", nullable = false)
    private LocalDate disposalDate;

    @Column(name = "accounting_period_id")
    private UUID accountingPeriodId;

    @Column(name = "asset_cost", nullable = false, precision = 19, scale = 4)
    private BigDecimal assetCost;

    @Column(name = "accumulated_depreciation", nullable = false, precision = 19, scale = 4)
    private BigDecimal accumulatedDepreciation;

    @Column(name = "net_book_value", nullable = false, precision = 19, scale = 4)
    private BigDecimal netBookValue;

    @Column(name = "proceeds_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal proceedsAmount = BigDecimal.ZERO;

    @Column(name = "gain_loss_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal gainLossAmount = BigDecimal.ZERO;

    @Column(name = "proceeds_account_id")
    private UUID proceedsAccountId;

    @Column(name = "gain_loss_account_id", nullable = false)
    private UUID gainLossAccountId;

    @Column(name = "journal_entry_id", nullable = false)
    private UUID journalEntryId;

    @Column(name = "reversal_journal_entry_id")
    private UUID reversalJournalEntryId;

    @Column(name = "reason", nullable = false, length = 500)
    private String reason;

    @Column(name = "notes", length = 1000)
    private String notes;

    @Column(name = "idempotency_key", length = 120)
    private String idempotencyKey;

    @Column(name = "created_by")
    private UUID createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "reversed_by")
    private UUID reversedBy;

    @Column(name = "reversed_at")
    private OffsetDateTime reversedAt;

    @Column(name = "reversal_reason", length = 500)
    private String reversalReason;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getAssetId() { return assetId; }
    public void setAssetId(UUID assetId) { this.assetId = assetId; }
    public DisposalType getDisposalType() { return disposalType; }
    public void setDisposalType(DisposalType disposalType) { this.disposalType = disposalType; }
    public DisposalStatus getStatus() { return status; }
    public void setStatus(DisposalStatus status) { this.status = status; }
    public FixedAssetStatus getPriorAssetStatus() { return priorAssetStatus; }
    public void setPriorAssetStatus(FixedAssetStatus priorAssetStatus) { this.priorAssetStatus = priorAssetStatus; }
    public LocalDate getDisposalDate() { return disposalDate; }
    public void setDisposalDate(LocalDate disposalDate) { this.disposalDate = disposalDate; }
    public UUID getAccountingPeriodId() { return accountingPeriodId; }
    public void setAccountingPeriodId(UUID accountingPeriodId) { this.accountingPeriodId = accountingPeriodId; }
    public BigDecimal getAssetCost() { return assetCost; }
    public void setAssetCost(BigDecimal assetCost) { this.assetCost = assetCost; }
    public BigDecimal getAccumulatedDepreciation() { return accumulatedDepreciation; }
    public void setAccumulatedDepreciation(BigDecimal accumulatedDepreciation) { this.accumulatedDepreciation = accumulatedDepreciation; }
    public BigDecimal getNetBookValue() { return netBookValue; }
    public void setNetBookValue(BigDecimal netBookValue) { this.netBookValue = netBookValue; }
    public BigDecimal getProceedsAmount() { return proceedsAmount; }
    public void setProceedsAmount(BigDecimal proceedsAmount) { this.proceedsAmount = proceedsAmount; }
    public BigDecimal getGainLossAmount() { return gainLossAmount; }
    public void setGainLossAmount(BigDecimal gainLossAmount) { this.gainLossAmount = gainLossAmount; }
    public UUID getProceedsAccountId() { return proceedsAccountId; }
    public void setProceedsAccountId(UUID proceedsAccountId) { this.proceedsAccountId = proceedsAccountId; }
    public UUID getGainLossAccountId() { return gainLossAccountId; }
    public void setGainLossAccountId(UUID gainLossAccountId) { this.gainLossAccountId = gainLossAccountId; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public UUID getReversalJournalEntryId() { return reversalJournalEntryId; }
    public void setReversalJournalEntryId(UUID reversalJournalEntryId) { this.reversalJournalEntryId = reversalJournalEntryId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public UUID getReversedBy() { return reversedBy; }
    public void setReversedBy(UUID reversedBy) { this.reversedBy = reversedBy; }
    public OffsetDateTime getReversedAt() { return reversedAt; }
    public void setReversedAt(OffsetDateTime reversedAt) { this.reversedAt = reversedAt; }
    public String getReversalReason() { return reversalReason; }
    public void setReversalReason(String reversalReason) { this.reversalReason = reversalReason; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}
