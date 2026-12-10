package com.virtualca.dto.accounting.fixedassets;

import java.math.BigDecimal;
import java.time.LocalDate;

public class FixedAssetSummaryReportResponse {

    private LocalDate fromDate;
    private LocalDate toDate;
    private BigDecimal totalAssetCost;
    private BigDecimal totalAccumulatedDepreciation;
    private BigDecimal totalNetBookValue;
    private long totalCount;
    private long draftCount;
    private long activeCount;
    private long fullyDepreciatedCount;
    private long disposedCount;
    private long writtenOffCount;
    private BigDecimal periodDepreciationPosted;
    private BigDecimal periodDisposalProceeds;
    private BigDecimal periodDisposalGainLoss;

    public LocalDate getFromDate() { return fromDate; }
    public void setFromDate(LocalDate fromDate) { this.fromDate = fromDate; }
    public LocalDate getToDate() { return toDate; }
    public void setToDate(LocalDate toDate) { this.toDate = toDate; }
    public BigDecimal getTotalAssetCost() { return totalAssetCost; }
    public void setTotalAssetCost(BigDecimal totalAssetCost) { this.totalAssetCost = totalAssetCost; }
    public BigDecimal getTotalAccumulatedDepreciation() { return totalAccumulatedDepreciation; }
    public void setTotalAccumulatedDepreciation(BigDecimal totalAccumulatedDepreciation) { this.totalAccumulatedDepreciation = totalAccumulatedDepreciation; }
    public BigDecimal getTotalNetBookValue() { return totalNetBookValue; }
    public void setTotalNetBookValue(BigDecimal totalNetBookValue) { this.totalNetBookValue = totalNetBookValue; }
    public long getTotalCount() { return totalCount; }
    public void setTotalCount(long totalCount) { this.totalCount = totalCount; }
    public long getDraftCount() { return draftCount; }
    public void setDraftCount(long draftCount) { this.draftCount = draftCount; }
    public long getActiveCount() { return activeCount; }
    public void setActiveCount(long activeCount) { this.activeCount = activeCount; }
    public long getFullyDepreciatedCount() { return fullyDepreciatedCount; }
    public void setFullyDepreciatedCount(long fullyDepreciatedCount) { this.fullyDepreciatedCount = fullyDepreciatedCount; }
    public long getDisposedCount() { return disposedCount; }
    public void setDisposedCount(long disposedCount) { this.disposedCount = disposedCount; }
    public long getWrittenOffCount() { return writtenOffCount; }
    public void setWrittenOffCount(long writtenOffCount) { this.writtenOffCount = writtenOffCount; }
    public BigDecimal getPeriodDepreciationPosted() { return periodDepreciationPosted; }
    public void setPeriodDepreciationPosted(BigDecimal periodDepreciationPosted) { this.periodDepreciationPosted = periodDepreciationPosted; }
    public BigDecimal getPeriodDisposalProceeds() { return periodDisposalProceeds; }
    public void setPeriodDisposalProceeds(BigDecimal periodDisposalProceeds) { this.periodDisposalProceeds = periodDisposalProceeds; }
    public BigDecimal getPeriodDisposalGainLoss() { return periodDisposalGainLoss; }
    public void setPeriodDisposalGainLoss(BigDecimal periodDisposalGainLoss) { this.periodDisposalGainLoss = periodDisposalGainLoss; }
}
