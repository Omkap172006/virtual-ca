package com.virtualca.dto.hr;

import java.math.BigDecimal;

public class ExpenseSummaryReportResponse {

    private long totalClaimsSubmitted;
    private long totalClaimsApproved;
    private long totalClaimsRejected;
    private long totalClaimsAccrued;
    private long totalClaimsPartiallyPaid;
    private long totalClaimsPaid;

    private BigDecimal totalSubmittedAmount = BigDecimal.ZERO;
    private BigDecimal totalApprovedAmount = BigDecimal.ZERO;
    private BigDecimal totalAccruedAmount = BigDecimal.ZERO;
    private BigDecimal totalPaidAmount = BigDecimal.ZERO;
    private BigDecimal totalOutstandingPayable = BigDecimal.ZERO;

    private long totalReversedAccrualsCount;
    private BigDecimal totalReversedAccrualsAmount = BigDecimal.ZERO;
    private long totalReversedPaymentsCount;
    private BigDecimal totalReversedPaymentsAmount = BigDecimal.ZERO;

    public long getTotalClaimsSubmitted() { return totalClaimsSubmitted; }
    public void setTotalClaimsSubmitted(long totalClaimsSubmitted) { this.totalClaimsSubmitted = totalClaimsSubmitted; }
    public long getTotalClaimsApproved() { return totalClaimsApproved; }
    public void setTotalClaimsApproved(long totalClaimsApproved) { this.totalClaimsApproved = totalClaimsApproved; }
    public long getTotalClaimsRejected() { return totalClaimsRejected; }
    public void setTotalClaimsRejected(long totalClaimsRejected) { this.totalClaimsRejected = totalClaimsRejected; }
    public long getTotalClaimsAccrued() { return totalClaimsAccrued; }
    public void setTotalClaimsAccrued(long totalClaimsAccrued) { this.totalClaimsAccrued = totalClaimsAccrued; }
    public long getTotalClaimsPartiallyPaid() { return totalClaimsPartiallyPaid; }
    public void setTotalClaimsPartiallyPaid(long totalClaimsPartiallyPaid) { this.totalClaimsPartiallyPaid = totalClaimsPartiallyPaid; }
    public long getTotalClaimsPaid() { return totalClaimsPaid; }
    public void setTotalClaimsPaid(long totalClaimsPaid) { this.totalClaimsPaid = totalClaimsPaid; }
    public BigDecimal getTotalSubmittedAmount() { return totalSubmittedAmount; }
    public void setTotalSubmittedAmount(BigDecimal totalSubmittedAmount) { this.totalSubmittedAmount = totalSubmittedAmount; }
    public BigDecimal getTotalApprovedAmount() { return totalApprovedAmount; }
    public void setTotalApprovedAmount(BigDecimal totalApprovedAmount) { this.totalApprovedAmount = totalApprovedAmount; }
    public BigDecimal getTotalAccruedAmount() { return totalAccruedAmount; }
    public void setTotalAccruedAmount(BigDecimal totalAccruedAmount) { this.totalAccruedAmount = totalAccruedAmount; }
    public BigDecimal getTotalPaidAmount() { return totalPaidAmount; }
    public void setTotalPaidAmount(BigDecimal totalPaidAmount) { this.totalPaidAmount = totalPaidAmount; }
    public BigDecimal getTotalOutstandingPayable() { return totalOutstandingPayable; }
    public void setTotalOutstandingPayable(BigDecimal totalOutstandingPayable) { this.totalOutstandingPayable = totalOutstandingPayable; }
    public long getTotalReversedAccrualsCount() { return totalReversedAccrualsCount; }
    public void setTotalReversedAccrualsCount(long totalReversedAccrualsCount) { this.totalReversedAccrualsCount = totalReversedAccrualsCount; }
    public BigDecimal getTotalReversedAccrualsAmount() { return totalReversedAccrualsAmount; }
    public void setTotalReversedAccrualsAmount(BigDecimal totalReversedAccrualsAmount) { this.totalReversedAccrualsAmount = totalReversedAccrualsAmount; }
    public long getTotalReversedPaymentsCount() { return totalReversedPaymentsCount; }
    public void setTotalReversedPaymentsCount(long totalReversedPaymentsCount) { this.totalReversedPaymentsCount = totalReversedPaymentsCount; }
    public BigDecimal getTotalReversedPaymentsAmount() { return totalReversedPaymentsAmount; }
    public void setTotalReversedPaymentsAmount(BigDecimal totalReversedPaymentsAmount) { this.totalReversedPaymentsAmount = totalReversedPaymentsAmount; }
}
