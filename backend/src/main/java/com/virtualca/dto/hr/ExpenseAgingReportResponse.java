package com.virtualca.dto.hr;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class ExpenseAgingReportResponse {

    private LocalDate asOfDate;
    private String agingBasis;
    private BigDecimal totalOutstandingPayable = BigDecimal.ZERO;
    private List<ExpenseAgingBucketRow> buckets = new ArrayList<>();
    private List<ExpenseClaimRegisterRow> claims = new ArrayList<>();

    public LocalDate getAsOfDate() { return asOfDate; }
    public void setAsOfDate(LocalDate asOfDate) { this.asOfDate = asOfDate; }
    public String getAgingBasis() { return agingBasis; }
    public void setAgingBasis(String agingBasis) { this.agingBasis = agingBasis; }
    public BigDecimal getTotalOutstandingPayable() { return totalOutstandingPayable; }
    public void setTotalOutstandingPayable(BigDecimal totalOutstandingPayable) { this.totalOutstandingPayable = totalOutstandingPayable; }
    public List<ExpenseAgingBucketRow> getBuckets() { return buckets; }
    public void setBuckets(List<ExpenseAgingBucketRow> buckets) { this.buckets = buckets; }
    public List<ExpenseClaimRegisterRow> getClaims() { return claims; }
    public void setClaims(List<ExpenseClaimRegisterRow> claims) { this.claims = claims; }
}
