package com.virtualca.dto.accounting.fixedassets;

import com.virtualca.model.accounting.DepreciationMethod;
import com.virtualca.model.accounting.DepreciationScheduleStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class FixedAssetDepreciationReportItem {

    private UUID scheduleLineId;
    private UUID assetId;
    private String assetCode;
    private String assetName;
    private String categoryName;
    private int scheduleVersion;
    private int periodNumber;
    private LocalDate periodStartDate;
    private LocalDate periodEndDate;
    private DepreciationMethod method;
    private BigDecimal scheduledAmount;
    private BigDecimal postedAmount;
    private BigDecimal closingAccumulatedDepreciation;
    private BigDecimal remainingBookValue;
    private DepreciationScheduleStatus status;
    private UUID journalEntryId;
    private String journalEntryNumber;
    private LocalDate postingDate;

    public UUID getScheduleLineId() { return scheduleLineId; }
    public void setScheduleLineId(UUID scheduleLineId) { this.scheduleLineId = scheduleLineId; }
    public UUID getAssetId() { return assetId; }
    public void setAssetId(UUID assetId) { this.assetId = assetId; }
    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String assetCode) { this.assetCode = assetCode; }
    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    public int getScheduleVersion() { return scheduleVersion; }
    public void setScheduleVersion(int scheduleVersion) { this.scheduleVersion = scheduleVersion; }
    public int getPeriodNumber() { return periodNumber; }
    public void setPeriodNumber(int periodNumber) { this.periodNumber = periodNumber; }
    public LocalDate getPeriodStartDate() { return periodStartDate; }
    public void setPeriodStartDate(LocalDate periodStartDate) { this.periodStartDate = periodStartDate; }
    public LocalDate getPeriodEndDate() { return periodEndDate; }
    public void setPeriodEndDate(LocalDate periodEndDate) { this.periodEndDate = periodEndDate; }
    public DepreciationMethod getMethod() { return method; }
    public void setMethod(DepreciationMethod method) { this.method = method; }
    public BigDecimal getScheduledAmount() { return scheduledAmount; }
    public void setScheduledAmount(BigDecimal scheduledAmount) { this.scheduledAmount = scheduledAmount; }
    public BigDecimal getPostedAmount() { return postedAmount; }
    public void setPostedAmount(BigDecimal postedAmount) { this.postedAmount = postedAmount; }
    public BigDecimal getClosingAccumulatedDepreciation() { return closingAccumulatedDepreciation; }
    public void setClosingAccumulatedDepreciation(BigDecimal closingAccumulatedDepreciation) { this.closingAccumulatedDepreciation = closingAccumulatedDepreciation; }
    public BigDecimal getRemainingBookValue() { return remainingBookValue; }
    public void setRemainingBookValue(BigDecimal remainingBookValue) { this.remainingBookValue = remainingBookValue; }
    public DepreciationScheduleStatus getStatus() { return status; }
    public void setStatus(DepreciationScheduleStatus status) { this.status = status; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public String getJournalEntryNumber() { return journalEntryNumber; }
    public void setJournalEntryNumber(String journalEntryNumber) { this.journalEntryNumber = journalEntryNumber; }
    public LocalDate getPostingDate() { return postingDate; }
    public void setPostingDate(LocalDate postingDate) { this.postingDate = postingDate; }
}
