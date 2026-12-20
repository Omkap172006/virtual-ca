package com.virtualca.dto.accounting;

import java.time.LocalDate;

public class ComparativeCashFlowResponse {

    private ComparisonPreset preset;
    private LocalDate currentStartDate;
    private LocalDate currentEndDate;
    private LocalDate comparisonStartDate;
    private LocalDate comparisonEndDate;
    private long currentPeriodDays;
    private long comparisonPeriodDays;
    private boolean unequalPeriodLengths;
    private boolean currentReconciled;
    private boolean comparisonReconciled;

    private VarianceMetric operatingActivities;
    private VarianceMetric investingActivities;
    private VarianceMetric financingActivities;
    private VarianceMetric unclassifiedActivities;
    private VarianceMetric netCashFlow;
    private VarianceMetric openingCashBalance;
    private VarianceMetric closingCashBalance;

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
    public boolean isCurrentReconciled() { return currentReconciled; }
    public void setCurrentReconciled(boolean currentReconciled) { this.currentReconciled = currentReconciled; }
    public boolean isComparisonReconciled() { return comparisonReconciled; }
    public void setComparisonReconciled(boolean comparisonReconciled) { this.comparisonReconciled = comparisonReconciled; }
    public VarianceMetric getOperatingActivities() { return operatingActivities; }
    public void setOperatingActivities(VarianceMetric operatingActivities) { this.operatingActivities = operatingActivities; }
    public VarianceMetric getInvestingActivities() { return investingActivities; }
    public void setInvestingActivities(VarianceMetric investingActivities) { this.investingActivities = investingActivities; }
    public VarianceMetric getFinancingActivities() { return financingActivities; }
    public void setFinancingActivities(VarianceMetric financingActivities) { this.financingActivities = financingActivities; }
    public VarianceMetric getUnclassifiedActivities() { return unclassifiedActivities; }
    public void setUnclassifiedActivities(VarianceMetric unclassifiedActivities) { this.unclassifiedActivities = unclassifiedActivities; }
    public VarianceMetric getNetCashFlow() { return netCashFlow; }
    public void setNetCashFlow(VarianceMetric netCashFlow) { this.netCashFlow = netCashFlow; }
    public VarianceMetric getOpeningCashBalance() { return openingCashBalance; }
    public void setOpeningCashBalance(VarianceMetric openingCashBalance) { this.openingCashBalance = openingCashBalance; }
    public VarianceMetric getClosingCashBalance() { return closingCashBalance; }
    public void setClosingCashBalance(VarianceMetric closingCashBalance) { this.closingCashBalance = closingCashBalance; }
}
