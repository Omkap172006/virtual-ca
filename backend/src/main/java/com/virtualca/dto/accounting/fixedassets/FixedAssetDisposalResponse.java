package com.virtualca.dto.accounting.fixedassets;

import com.virtualca.model.accounting.DisposalStatus;
import com.virtualca.model.accounting.DisposalType;
import com.virtualca.model.accounting.FixedAssetStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public class FixedAssetDisposalResponse {

    private UUID id;
    private UUID assetId;
    private String assetCode;
    private String assetName;
    private DisposalType disposalType;
    private DisposalStatus status;
    private FixedAssetStatus priorAssetStatus;
    private LocalDate disposalDate;
    private UUID accountingPeriodId;
    private BigDecimal assetCost;
    private BigDecimal accumulatedDepreciation;
    private BigDecimal netBookValue;
    private BigDecimal proceedsAmount;
    private BigDecimal gainLossAmount;
    private UUID proceedsAccountId;
    private String proceedsAccountName;
    private UUID gainLossAccountId;
    private String gainLossAccountName;
    private UUID journalEntryId;
    private String journalEntryNumber;
    private UUID reversalJournalEntryId;
    private String reason;
    private String notes;
    private OffsetDateTime createdAt;
    private OffsetDateTime reversedAt;
    private String reversalReason;
    private boolean idempotentReplay;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getAssetId() { return assetId; }
    public void setAssetId(UUID assetId) { this.assetId = assetId; }
    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String assetCode) { this.assetCode = assetCode; }
    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }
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
    public String getProceedsAccountName() { return proceedsAccountName; }
    public void setProceedsAccountName(String proceedsAccountName) { this.proceedsAccountName = proceedsAccountName; }
    public UUID getGainLossAccountId() { return gainLossAccountId; }
    public void setGainLossAccountId(UUID gainLossAccountId) { this.gainLossAccountId = gainLossAccountId; }
    public String getGainLossAccountName() { return gainLossAccountName; }
    public void setGainLossAccountName(String gainLossAccountName) { this.gainLossAccountName = gainLossAccountName; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public String getJournalEntryNumber() { return journalEntryNumber; }
    public void setJournalEntryNumber(String journalEntryNumber) { this.journalEntryNumber = journalEntryNumber; }
    public UUID getReversalJournalEntryId() { return reversalJournalEntryId; }
    public void setReversalJournalEntryId(UUID reversalJournalEntryId) { this.reversalJournalEntryId = reversalJournalEntryId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getReversedAt() { return reversedAt; }
    public void setReversedAt(OffsetDateTime reversedAt) { this.reversedAt = reversedAt; }
    public String getReversalReason() { return reversalReason; }
    public void setReversalReason(String reversalReason) { this.reversalReason = reversalReason; }
    public boolean isIdempotentReplay() { return idempotentReplay; }
    public void setIdempotentReplay(boolean idempotentReplay) { this.idempotentReplay = idempotentReplay; }
}
