package com.virtualca.dto.accounting;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class ComparativeProfitLossResponse {

    private ComparisonPreset preset;
    private LocalDate currentStartDate;
    private LocalDate currentEndDate;
    private LocalDate comparisonStartDate;
    private LocalDate comparisonEndDate;
    private long currentPeriodDays;
    private long comparisonPeriodDays;
    private boolean unequalPeriodLengths;
    private boolean rangesOverlap;
    private UUID costCentreId;
    private boolean unallocatedOnly;

    private VarianceMetric totalRevenue;
    private VarianceMetric otherIncome;
    private VarianceMetric totalIncome;
    private VarianceMetric costOfGoodsSold;
    private VarianceMetric grossProfit;
    private VarianceMetric operatingExpenses;
    private VarianceMetric otherExpenses;
    private VarianceMetric totalExpenses;
    private VarianceMetric netProfit;

    private List<ComparativeAccountRow> accountRows = new ArrayList<>();

    public static class ComparativeAccountRow {
        private UUID accountId;
        private String accountCode;
        private String accountName;
        private String accountType;
        private VarianceMetric metric;

        public ComparativeAccountRow() {}

        public ComparativeAccountRow(UUID accountId, String accountCode, String accountName,
                                     String accountType, VarianceMetric metric) {
            this.accountId = accountId;
            this.accountCode = accountCode;
            this.accountName = accountName;
            this.accountType = accountType;
            this.metric = metric;
        }

        public UUID getAccountId() { return accountId; }
        public String getAccountCode() { return accountCode; }
        public String getAccountName() { return accountName; }
        public String getAccountType() { return accountType; }
        public VarianceMetric getMetric() { return metric; }
    }

    public ComparisonPreset getPreset() { return preset; }
    public void setPreset(ComparisonPreset preset) { this.preset = preset; }
    public LocalDate getCurrentStartDate() { return currentStartDate; }
    public void setCurrentStartDate(LocalDate currentStartDate) { this.currentStartDate = currentStartDate; }
    public LocalDate getCurrentEndDate() { return currentEndDate; }
    public void setCurrentEndDate(LocalDate currentEndDate) { this.currentEndDate = currentEndDate; }
    public LocalDate getComparisonStartDate() { return comparisonStartDate; }
    public void setComparisonStartDate(LocalDate comparisonStartDate) { this.comparisonStartDate = comparisonStartDate; }
    public LocalDate getComparisonEndDate() { return comparisonEndDate; }
    public void setComparisonEndDate(LocalDate comparisonEndDate) { this.comparisonEndDate = comparisonEndDate; }
    public long getCurrentPeriodDays() { return currentPeriodDays; }
    public void setCurrentPeriodDays(long currentPeriodDays) { this.currentPeriodDays = currentPeriodDays; }
    public long getComparisonPeriodDays() { return comparisonPeriodDays; }
    public void setComparisonPeriodDays(long comparisonPeriodDays) { this.comparisonPeriodDays = comparisonPeriodDays; }
    public boolean isUnequalPeriodLengths() { return unequalPeriodLengths; }
    public void setUnequalPeriodLengths(boolean unequalPeriodLengths) { this.unequalPeriodLengths = unequalPeriodLengths; }
    public boolean isRangesOverlap() { return rangesOverlap; }
    public void setRangesOverlap(boolean rangesOverlap) { this.rangesOverlap = rangesOverlap; }
    public UUID getCostCentreId() { return costCentreId; }
    public void setCostCentreId(UUID costCentreId) { this.costCentreId = costCentreId; }
    public boolean isUnallocatedOnly() { return unallocatedOnly; }
    public void setUnallocatedOnly(boolean unallocatedOnly) { this.unallocatedOnly = unallocatedOnly; }
    public VarianceMetric getTotalRevenue() { return totalRevenue; }
    public void setTotalRevenue(VarianceMetric totalRevenue) { this.totalRevenue = totalRevenue; }
    public VarianceMetric getOtherIncome() { return otherIncome; }
    public void setOtherIncome(VarianceMetric otherIncome) { this.otherIncome = otherIncome; }
    public VarianceMetric getTotalIncome() { return totalIncome; }
    public void setTotalIncome(VarianceMetric totalIncome) { this.totalIncome = totalIncome; }
    public VarianceMetric getCostOfGoodsSold() { return costOfGoodsSold; }
    public void setCostOfGoodsSold(VarianceMetric costOfGoodsSold) { this.costOfGoodsSold = costOfGoodsSold; }
    public VarianceMetric getGrossProfit() { return grossProfit; }
    public void setGrossProfit(VarianceMetric grossProfit) { this.grossProfit = grossProfit; }
    public VarianceMetric getOperatingExpenses() { return operatingExpenses; }
    public void setOperatingExpenses(VarianceMetric operatingExpenses) { this.operatingExpenses = operatingExpenses; }
    public VarianceMetric getOtherExpenses() { return otherExpenses; }
    public void setOtherExpenses(VarianceMetric otherExpenses) { this.otherExpenses = otherExpenses; }
    public VarianceMetric getTotalExpenses() { return totalExpenses; }
    public void setTotalExpenses(VarianceMetric totalExpenses) { this.totalExpenses = totalExpenses; }
    public VarianceMetric getNetProfit() { return netProfit; }
    public void setNetProfit(VarianceMetric netProfit) { this.netProfit = netProfit; }
    public List<ComparativeAccountRow> getAccountRows() { return accountRows; }
    public void setAccountRows(List<ComparativeAccountRow> accountRows) { this.accountRows = accountRows; }
}
