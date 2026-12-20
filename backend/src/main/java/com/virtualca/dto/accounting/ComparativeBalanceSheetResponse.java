package com.virtualca.dto.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class ComparativeBalanceSheetResponse {

    private LocalDate currentAsOfDate;
    private LocalDate comparisonAsOfDate;
    private boolean currentBalanced;
    private boolean comparisonBalanced;
    private BigDecimal currentImbalance;
    private BigDecimal comparisonImbalance;

    private VarianceMetric currentAssetsTotal;
    private VarianceMetric fixedAssetsTotal;
    private VarianceMetric totalAssets;
    private VarianceMetric currentLiabilitiesTotal;
    private VarianceMetric longTermLiabilitiesTotal;
    private VarianceMetric totalLiabilities;
    private VarianceMetric capitalEquity;
    private VarianceMetric retainedEarnings;
    private VarianceMetric totalEquity;
    private VarianceMetric totalLiabilitiesAndEquity;

    private List<ComparativeProfitLossResponse.ComparativeAccountRow> assetRows = new ArrayList<>();
    private List<ComparativeProfitLossResponse.ComparativeAccountRow> liabilityRows = new ArrayList<>();
    private List<ComparativeProfitLossResponse.ComparativeAccountRow> equityRows = new ArrayList<>();

    public LocalDate getCurrentAsOfDate() { return currentAsOfDate; }
    public void setCurrentAsOfDate(LocalDate currentAsOfDate) { this.currentAsOfDate = currentAsOfDate; }
    public LocalDate getComparisonAsOfDate() { return comparisonAsOfDate; }
    public void setComparisonAsOfDate(LocalDate comparisonAsOfDate) { this.comparisonAsOfDate = comparisonAsOfDate; }
    public boolean isCurrentBalanced() { return currentBalanced; }
    public void setCurrentBalanced(boolean currentBalanced) { this.currentBalanced = currentBalanced; }
    public boolean isComparisonBalanced() { return comparisonBalanced; }
    public void setComparisonBalanced(boolean comparisonBalanced) { this.comparisonBalanced = comparisonBalanced; }
    public BigDecimal getCurrentImbalance() { return currentImbalance; }
    public void setCurrentImbalance(BigDecimal currentImbalance) { this.currentImbalance = currentImbalance; }
    public BigDecimal getComparisonImbalance() { return comparisonImbalance; }
    public void setComparisonImbalance(BigDecimal comparisonImbalance) { this.comparisonImbalance = comparisonImbalance; }
    public VarianceMetric getCurrentAssetsTotal() { return currentAssetsTotal; }
    public void setCurrentAssetsTotal(VarianceMetric currentAssetsTotal) { this.currentAssetsTotal = currentAssetsTotal; }
    public VarianceMetric getFixedAssetsTotal() { return fixedAssetsTotal; }
    public void setFixedAssetsTotal(VarianceMetric fixedAssetsTotal) { this.fixedAssetsTotal = fixedAssetsTotal; }
    public VarianceMetric getTotalAssets() { return totalAssets; }
    public void setTotalAssets(VarianceMetric totalAssets) { this.totalAssets = totalAssets; }
    public VarianceMetric getCurrentLiabilitiesTotal() { return currentLiabilitiesTotal; }
    public void setCurrentLiabilitiesTotal(VarianceMetric currentLiabilitiesTotal) { this.currentLiabilitiesTotal = currentLiabilitiesTotal; }
    public VarianceMetric getLongTermLiabilitiesTotal() { return longTermLiabilitiesTotal; }
    public void setLongTermLiabilitiesTotal(VarianceMetric longTermLiabilitiesTotal) { this.longTermLiabilitiesTotal = longTermLiabilitiesTotal; }
    public VarianceMetric getTotalLiabilities() { return totalLiabilities; }
    public void setTotalLiabilities(VarianceMetric totalLiabilities) { this.totalLiabilities = totalLiabilities; }
    public VarianceMetric getCapitalEquity() { return capitalEquity; }
    public void setCapitalEquity(VarianceMetric capitalEquity) { this.capitalEquity = capitalEquity; }
    public VarianceMetric getRetainedEarnings() { return retainedEarnings; }
    public void setRetainedEarnings(VarianceMetric retainedEarnings) { this.retainedEarnings = retainedEarnings; }
    public VarianceMetric getTotalEquity() { return totalEquity; }
    public void setTotalEquity(VarianceMetric totalEquity) { this.totalEquity = totalEquity; }
    public VarianceMetric getTotalLiabilitiesAndEquity() { return totalLiabilitiesAndEquity; }
    public void setTotalLiabilitiesAndEquity(VarianceMetric totalLiabilitiesAndEquity) { this.totalLiabilitiesAndEquity = totalLiabilitiesAndEquity; }
    public List<ComparativeProfitLossResponse.ComparativeAccountRow> getAssetRows() { return assetRows; }
    public void setAssetRows(List<ComparativeProfitLossResponse.ComparativeAccountRow> assetRows) { this.assetRows = assetRows; }
    public List<ComparativeProfitLossResponse.ComparativeAccountRow> getLiabilityRows() { return liabilityRows; }
    public void setLiabilityRows(List<ComparativeProfitLossResponse.ComparativeAccountRow> liabilityRows) { this.liabilityRows = liabilityRows; }
    public List<ComparativeProfitLossResponse.ComparativeAccountRow> getEquityRows() { return equityRows; }
    public void setEquityRows(List<ComparativeProfitLossResponse.ComparativeAccountRow> equityRows) { this.equityRows = equityRows; }
}
