package com.virtualca.dto.accounting;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class BalanceSheetResponse {

    private LocalDate asOfDate;
    private UUID financialYearId;
    private String financialYearName;
    private UUID accountingPeriodId;
    private String periodName;

    // Assets
    private BigDecimal currentAssetsTotal = BigDecimal.ZERO;
    private BigDecimal fixedAssetsTotal = BigDecimal.ZERO;
    private BigDecimal totalAssets = BigDecimal.ZERO;

    // Liabilities
    private BigDecimal currentLiabilitiesTotal = BigDecimal.ZERO;
    private BigDecimal longTermLiabilitiesTotal = BigDecimal.ZERO;
    private BigDecimal totalLiabilities = BigDecimal.ZERO;

    // Equity Breakdown
    private BigDecimal capitalEquity = BigDecimal.ZERO;
    private BigDecimal priorRetainedEarnings = BigDecimal.ZERO;
    private BigDecimal retainedEarnings = BigDecimal.ZERO;
    private BigDecimal currentPeriodProfit = BigDecimal.ZERO;
    private BigDecimal totalEquity = BigDecimal.ZERO;

    // Verification & Accounting Equation Status
    @JsonProperty("balanced")
    private boolean isBalanced;
    private BigDecimal imbalanceAmount = BigDecimal.ZERO;
    private BigDecimal totalLiabilitiesAndEquity = BigDecimal.ZERO;

    // Line items
    private List<ProfitLossResponse.ReportLineItem> currentAssetItems = new ArrayList<>();
    private List<ProfitLossResponse.ReportLineItem> fixedAssetItems = new ArrayList<>();
    private List<ProfitLossResponse.ReportLineItem> currentLiabilityItems = new ArrayList<>();
    private List<ProfitLossResponse.ReportLineItem> longTermLiabilityItems = new ArrayList<>();
    private List<ProfitLossResponse.ReportLineItem> equityItems = new ArrayList<>();

    public BalanceSheetResponse() {}

    public LocalDate getAsOfDate() { return asOfDate; }
    public void setAsOfDate(LocalDate asOfDate) { this.asOfDate = asOfDate; }

    public UUID getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(UUID financialYearId) { this.financialYearId = financialYearId; }

    public String getFinancialYearName() { return financialYearName; }
    public void setFinancialYearName(String financialYearName) { this.financialYearName = financialYearName; }

    public UUID getAccountingPeriodId() { return accountingPeriodId; }
    public void setAccountingPeriodId(UUID accountingPeriodId) { this.accountingPeriodId = accountingPeriodId; }

    public String getPeriodName() { return periodName; }
    public void setPeriodName(String periodName) { this.periodName = periodName; }

    public BigDecimal getCurrentAssetsTotal() { return currentAssetsTotal; }
    public void setCurrentAssetsTotal(BigDecimal currentAssetsTotal) { this.currentAssetsTotal = currentAssetsTotal; }

    public BigDecimal getFixedAssetsTotal() { return fixedAssetsTotal; }
    public void setFixedAssetsTotal(BigDecimal fixedAssetsTotal) { this.fixedAssetsTotal = fixedAssetsTotal; }

    public BigDecimal getTotalAssets() { return totalAssets; }
    public void setTotalAssets(BigDecimal totalAssets) { this.totalAssets = totalAssets; }

    public BigDecimal getCurrentLiabilitiesTotal() { return currentLiabilitiesTotal; }
    public void setCurrentLiabilitiesTotal(BigDecimal currentLiabilitiesTotal) { this.currentLiabilitiesTotal = currentLiabilitiesTotal; }

    public BigDecimal getLongTermLiabilitiesTotal() { return longTermLiabilitiesTotal; }
    public void setLongTermLiabilitiesTotal(BigDecimal longTermLiabilitiesTotal) { this.longTermLiabilitiesTotal = longTermLiabilitiesTotal; }

    public BigDecimal getTotalLiabilities() { return totalLiabilities; }
    public void setTotalLiabilities(BigDecimal totalLiabilities) { this.totalLiabilities = totalLiabilities; }

    public BigDecimal getCapitalEquity() { return capitalEquity; }
    public void setCapitalEquity(BigDecimal capitalEquity) { this.capitalEquity = capitalEquity; }

    public BigDecimal getPriorRetainedEarnings() { return priorRetainedEarnings; }
    public void setPriorRetainedEarnings(BigDecimal priorRetainedEarnings) { this.priorRetainedEarnings = priorRetainedEarnings; }

    public BigDecimal getRetainedEarnings() { return retainedEarnings; }
    public void setRetainedEarnings(BigDecimal retainedEarnings) { this.retainedEarnings = retainedEarnings; }

    public BigDecimal getCurrentPeriodProfit() { return currentPeriodProfit; }
    public void setCurrentPeriodProfit(BigDecimal currentPeriodProfit) { this.currentPeriodProfit = currentPeriodProfit; }

    public BigDecimal getTotalEquity() { return totalEquity; }
    public void setTotalEquity(BigDecimal totalEquity) { this.totalEquity = totalEquity; }

    public boolean isBalanced() { return isBalanced; }
    public void setBalanced(boolean balanced) { isBalanced = balanced; }

    public BigDecimal getImbalanceAmount() { return imbalanceAmount; }
    public void setImbalanceAmount(BigDecimal imbalanceAmount) { this.imbalanceAmount = imbalanceAmount; }

    public BigDecimal getTotalLiabilitiesAndEquity() { return totalLiabilitiesAndEquity; }
    public void setTotalLiabilitiesAndEquity(BigDecimal totalLiabilitiesAndEquity) { this.totalLiabilitiesAndEquity = totalLiabilitiesAndEquity; }

    public List<ProfitLossResponse.ReportLineItem> getCurrentAssetItems() { return currentAssetItems; }
    public void setCurrentAssetItems(List<ProfitLossResponse.ReportLineItem> currentAssetItems) { this.currentAssetItems = currentAssetItems; }

    public List<ProfitLossResponse.ReportLineItem> getFixedAssetItems() { return fixedAssetItems; }
    public void setFixedAssetItems(List<ProfitLossResponse.ReportLineItem> fixedAssetItems) { this.fixedAssetItems = fixedAssetItems; }

    public List<ProfitLossResponse.ReportLineItem> getCurrentLiabilityItems() { return currentLiabilityItems; }
    public void setCurrentLiabilityItems(List<ProfitLossResponse.ReportLineItem> currentLiabilityItems) { this.currentLiabilityItems = currentLiabilityItems; }

    public List<ProfitLossResponse.ReportLineItem> getLongTermLiabilityItems() { return longTermLiabilityItems; }
    public void setLongTermLiabilityItems(List<ProfitLossResponse.ReportLineItem> longTermLiabilityItems) { this.longTermLiabilityItems = longTermLiabilityItems; }

    public List<ProfitLossResponse.ReportLineItem> getEquityItems() { return equityItems; }
    public void setEquityItems(List<ProfitLossResponse.ReportLineItem> equityItems) { this.equityItems = equityItems; }
}
