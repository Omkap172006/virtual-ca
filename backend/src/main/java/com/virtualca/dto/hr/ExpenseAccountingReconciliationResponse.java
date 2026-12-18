package com.virtualca.dto.hr;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class ExpenseAccountingReconciliationResponse {

    private long approvedAwaitingAccrualCount;
    private BigDecimal approvedAwaitingAccrualAmount = BigDecimal.ZERO;

    private long postedAccrualsCount;
    private BigDecimal postedAccrualsAmount = BigDecimal.ZERO;

    private long reversedAccrualsCount;
    private BigDecimal reversedAccrualsAmount = BigDecimal.ZERO;

    private long postedAllocationsCount;
    private BigDecimal postedAllocationsAmount = BigDecimal.ZERO;

    private long reversedAllocationsCount;
    private BigDecimal reversedAllocationsAmount = BigDecimal.ZERO;

    private BigDecimal outstandingPayable = BigDecimal.ZERO;
    private List<ExpenseReconciliationMismatchRow> mismatches = new ArrayList<>();

    public long getApprovedAwaitingAccrualCount() { return approvedAwaitingAccrualCount; }
    public void setApprovedAwaitingAccrualCount(long approvedAwaitingAccrualCount) { this.approvedAwaitingAccrualCount = approvedAwaitingAccrualCount; }
    public BigDecimal getApprovedAwaitingAccrualAmount() { return approvedAwaitingAccrualAmount; }
    public void setApprovedAwaitingAccrualAmount(BigDecimal approvedAwaitingAccrualAmount) { this.approvedAwaitingAccrualAmount = approvedAwaitingAccrualAmount; }
    public long getPostedAccrualsCount() { return postedAccrualsCount; }
    public void setPostedAccrualsCount(long postedAccrualsCount) { this.postedAccrualsCount = postedAccrualsCount; }
    public BigDecimal getPostedAccrualsAmount() { return postedAccrualsAmount; }
    public void setPostedAccrualsAmount(BigDecimal postedAccrualsAmount) { this.postedAccrualsAmount = postedAccrualsAmount; }
    public long getReversedAccrualsCount() { return reversedAccrualsCount; }
    public void setReversedAccrualsCount(long reversedAccrualsCount) { this.reversedAccrualsCount = reversedAccrualsCount; }
    public BigDecimal getReversedAccrualsAmount() { return reversedAccrualsAmount; }
    public void setReversedAccrualsAmount(BigDecimal reversedAccrualsAmount) { this.reversedAccrualsAmount = reversedAccrualsAmount; }
    public long getPostedAllocationsCount() { return postedAllocationsCount; }
    public void setPostedAllocationsCount(long postedAllocationsCount) { this.postedAllocationsCount = postedAllocationsCount; }
    public BigDecimal getPostedAllocationsAmount() { return postedAllocationsAmount; }
    public void setPostedAllocationsAmount(BigDecimal postedAllocationsAmount) { this.postedAllocationsAmount = postedAllocationsAmount; }
    public long getReversedAllocationsCount() { return reversedAllocationsCount; }
    public void setReversedAllocationsCount(long reversedAllocationsCount) { this.reversedAllocationsCount = reversedAllocationsCount; }
    public BigDecimal getReversedAllocationsAmount() { return reversedAllocationsAmount; }
    public void setReversedAllocationsAmount(BigDecimal reversedAllocationsAmount) { this.reversedAllocationsAmount = reversedAllocationsAmount; }
    public BigDecimal getOutstandingPayable() { return outstandingPayable; }
    public void setOutstandingPayable(BigDecimal outstandingPayable) { this.outstandingPayable = outstandingPayable; }
    public List<ExpenseReconciliationMismatchRow> getMismatches() { return mismatches; }
    public void setMismatches(List<ExpenseReconciliationMismatchRow> mismatches) { this.mismatches = mismatches; }
}
