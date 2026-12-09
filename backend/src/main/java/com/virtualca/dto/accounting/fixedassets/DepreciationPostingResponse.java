package com.virtualca.dto.accounting.fixedassets;

import com.virtualca.model.accounting.DepreciationScheduleStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public class DepreciationPostingResponse {

    private UUID scheduleLineId;
    private UUID assetId;
    private String assetCode;
    private String assetName;
    private int scheduleVersion;
    private int periodNumber;
    private LocalDate periodStartDate;
    private LocalDate periodEndDate;
    private BigDecimal depreciationAmount;
    private DepreciationScheduleStatus status;
    private LocalDate postingDate;
    private UUID journalEntryId;
    private String journalEntryNumber;
    private UUID reversalJournalEntryId;
    private String reversalReason;
    private OffsetDateTime postedAt;
    private OffsetDateTime reversedAt;
    private boolean idempotentReplay;

    public UUID getScheduleLineId() { return scheduleLineId; }
    public void setScheduleLineId(UUID scheduleLineId) { this.scheduleLineId = scheduleLineId; }
    public UUID getAssetId() { return assetId; }
    public void setAssetId(UUID assetId) { this.assetId = assetId; }
    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String assetCode) { this.assetCode = assetCode; }
    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }
    public int getScheduleVersion() { return scheduleVersion; }
    public void setScheduleVersion(int scheduleVersion) { this.scheduleVersion = scheduleVersion; }
    public int getPeriodNumber() { return periodNumber; }
    public void setPeriodNumber(int periodNumber) { this.periodNumber = periodNumber; }
    public LocalDate getPeriodStartDate() { return periodStartDate; }
    public void setPeriodStartDate(LocalDate periodStartDate) { this.periodStartDate = periodStartDate; }
    public LocalDate getPeriodEndDate() { return periodEndDate; }
    public void setPeriodEndDate(LocalDate periodEndDate) { this.periodEndDate = periodEndDate; }
    public BigDecimal getDepreciationAmount() { return depreciationAmount; }
    public void setDepreciationAmount(BigDecimal depreciationAmount) { this.depreciationAmount = depreciationAmount; }
    public DepreciationScheduleStatus getStatus() { return status; }
    public void setStatus(DepreciationScheduleStatus status) { this.status = status; }
    public LocalDate getPostingDate() { return postingDate; }
    public void setPostingDate(LocalDate postingDate) { this.postingDate = postingDate; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public String getJournalEntryNumber() { return journalEntryNumber; }
    public void setJournalEntryNumber(String journalEntryNumber) { this.journalEntryNumber = journalEntryNumber; }
    public UUID getReversalJournalEntryId() { return reversalJournalEntryId; }
    public void setReversalJournalEntryId(UUID reversalJournalEntryId) { this.reversalJournalEntryId = reversalJournalEntryId; }
    public String getReversalReason() { return reversalReason; }
    public void setReversalReason(String reversalReason) { this.reversalReason = reversalReason; }
    public OffsetDateTime getPostedAt() { return postedAt; }
    public void setPostedAt(OffsetDateTime postedAt) { this.postedAt = postedAt; }
    public OffsetDateTime getReversedAt() { return reversedAt; }
    public void setReversedAt(OffsetDateTime reversedAt) { this.reversedAt = reversedAt; }
    public boolean isIdempotentReplay() { return idempotentReplay; }
    public void setIdempotentReplay(boolean idempotentReplay) { this.idempotentReplay = idempotentReplay; }
}
