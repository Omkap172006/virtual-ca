package com.virtualca.dto.hr;

import java.math.BigDecimal;

public class ExpenseAgingBucketRow {

    private String bucketLabel;
    private long claimCount;
    private BigDecimal outstandingAmount = BigDecimal.ZERO;

    public ExpenseAgingBucketRow() {}

    public ExpenseAgingBucketRow(String bucketLabel, long claimCount, BigDecimal outstandingAmount) {
        this.bucketLabel = bucketLabel;
        this.claimCount = claimCount;
        this.outstandingAmount = outstandingAmount != null ? outstandingAmount : BigDecimal.ZERO;
    }

    public String getBucketLabel() { return bucketLabel; }
    public void setBucketLabel(String bucketLabel) { this.bucketLabel = bucketLabel; }
    public long getClaimCount() { return claimCount; }
    public void setClaimCount(long claimCount) { this.claimCount = claimCount; }
    public BigDecimal getOutstandingAmount() { return outstandingAmount; }
    public void setOutstandingAmount(BigDecimal outstandingAmount) { this.outstandingAmount = outstandingAmount; }
}
