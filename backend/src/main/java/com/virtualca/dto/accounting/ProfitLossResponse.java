package com.virtualca.dto.accounting;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class ProfitLossResponse {

    private LocalDate startDate;
    private LocalDate endDate;
    private UUID financialYearId;
    private String financialYearName;
    private UUID accountingPeriodId;
    private String periodName;

    private BigDecimal totalRevenue = BigDecimal.ZERO;
    private BigDecimal otherIncome = BigDecimal.ZERO;
    private BigDecimal totalIncome = BigDecimal.ZERO;

    private BigDecimal costOfGoodsSold = BigDecimal.ZERO;
    private BigDecimal grossProfit = BigDecimal.ZERO;
    private BigDecimal operatingExpenses = BigDecimal.ZERO;
    private BigDecimal operatingProfit = BigDecimal.ZERO;
    private BigDecimal otherExpenses = BigDecimal.ZERO;
    private BigDecimal totalExpenses = BigDecimal.ZERO;

    private BigDecimal netProfit = BigDecimal.ZERO;

    // Optional comparison period metrics
    private boolean hasComparison;
    private LocalDate comparisonStartDate;
    private LocalDate comparisonEndDate;
    private BigDecimal comparisonTotalRevenue = BigDecimal.ZERO;
    private BigDecimal comparisonOtherIncome = BigDecimal.ZERO;
    private BigDecimal comparisonCostOfGoodsSold = BigDecimal.ZERO;
    private BigDecimal comparisonGrossProfit = BigDecimal.ZERO;
    private BigDecimal comparisonOperatingExpenses = BigDecimal.ZERO;
    private BigDecimal comparisonOtherExpenses = BigDecimal.ZERO;
    private BigDecimal comparisonNetProfit = BigDecimal.ZERO;
    private BigDecimal netProfitVariance = BigDecimal.ZERO;
    private BigDecimal netProfitVariancePercentage = BigDecimal.ZERO;

    private List<ReportLineItem> revenueItems = new ArrayList<>();
    private List<ReportLineItem> cogsItems = new ArrayList<>();
    private List<ReportLineItem> operatingExpenseItems = new ArrayList<>();
    private List<ReportLineItem> otherIncomeItems = new ArrayList<>();
    private List<ReportLineItem> otherExpenseItems = new ArrayList<>();

    public static class ReportLineItem {
        private UUID accountId;
        private String accountCode;
        private String accountName;
        private String accountSubtype;
        private UUID parentAccountId;
        private BigDecimal amount = BigDecimal.ZERO;
        private BigDecimal previousAmount = BigDecimal.ZERO;
        private BigDecimal variance = BigDecimal.ZERO;
        private BigDecimal variancePercentage = BigDecimal.ZERO;

        public ReportLineItem() {}

        public ReportLineItem(UUID accountId, String accountCode, String accountName, BigDecimal amount) {
            this(accountId, accountCode, accountName, null, null, amount, BigDecimal.ZERO);
        }

        public ReportLineItem(UUID accountId, String accountCode, String accountName,
                              String accountSubtype, UUID parentAccountId,
                              BigDecimal amount, BigDecimal previousAmount) {
            this.accountId = accountId;
            this.accountCode = accountCode;
            this.accountName = accountName;
            this.accountSubtype = accountSubtype;
            this.parentAccountId = parentAccountId;
            this.amount = amount != null ? amount : BigDecimal.ZERO;
            this.previousAmount = previousAmount != null ? previousAmount : BigDecimal.ZERO;
            this.variance = this.amount.subtract(this.previousAmount);
            if (this.previousAmount.compareTo(BigDecimal.ZERO) != 0) {
                this.variancePercentage = this.variance.divide(this.previousAmount.abs(), 4, RoundingMode.HALF_UP)
                        .multiply(new BigDecimal("100"));
            }
        }

        public UUID getAccountId() { return accountId; }
        public void setAccountId(UUID accountId) { this.accountId = accountId; }

        public String getAccountCode() { return accountCode; }
        public void setAccountCode(String accountCode) { this.accountCode = accountCode; }

        public String getAccountName() { return accountName; }
        public void setAccountName(String accountName) { this.accountName = accountName; }

        public String getAccountSubtype() { return accountSubtype; }
        public void setAccountSubtype(String accountSubtype) { this.accountSubtype = accountSubtype; }

        public UUID getParentAccountId() { return parentAccountId; }
        public void setParentAccountId(UUID parentAccountId) { this.parentAccountId = parentAccountId; }

        public BigDecimal getAmount() { return amount; }
        public void setAmount(BigDecimal amount) {
            this.amount = amount != null ? amount : BigDecimal.ZERO;
            this.variance = this.amount.subtract(this.previousAmount != null ? this.previousAmount : BigDecimal.ZERO);
        }

        public BigDecimal getPreviousAmount() { return previousAmount; }
        public void setPreviousAmount(BigDecimal previousAmount) {
            this.previousAmount = previousAmount != null ? previousAmount : BigDecimal.ZERO;
            this.variance = (this.amount != null ? this.amount : BigDecimal.ZERO).subtract(this.previousAmount);
        }

        public BigDecimal getVariance() { return variance; }
        public void setVariance(BigDecimal variance) { this.variance = variance; }

        public BigDecimal getVariancePercentage() { return variancePercentage; }
        public void setVariancePercentage(BigDecimal variancePercentage) { this.variancePercentage = variancePercentage; }
    }

    public ProfitLossResponse() {}

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }

    public UUID getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(UUID financialYearId) { this.financialYearId = financialYearId; }

    public String getFinancialYearName() { return financialYearName; }
    public void setFinancialYearName(String financialYearName) { this.financialYearName = financialYearName; }

    public UUID getAccountingPeriodId() { return accountingPeriodId; }
    public void setAccountingPeriodId(UUID accountingPeriodId) { this.accountingPeriodId = accountingPeriodId; }

    public String getPeriodName() { return periodName; }
    public void setPeriodName(String periodName) { this.periodName = periodName; }

    public BigDecimal getTotalRevenue() { return totalRevenue; }
    public void setTotalRevenue(BigDecimal totalRevenue) { this.totalRevenue = totalRevenue; }

    public BigDecimal getOtherIncome() { return otherIncome; }
    public void setOtherIncome(BigDecimal otherIncome) { this.otherIncome = otherIncome; }

    public BigDecimal getTotalIncome() { return totalIncome; }
    public void setTotalIncome(BigDecimal totalIncome) { this.totalIncome = totalIncome; }

    public BigDecimal getCostOfGoodsSold() { return costOfGoodsSold; }
    public void setCostOfGoodsSold(BigDecimal costOfGoodsSold) { this.costOfGoodsSold = costOfGoodsSold; }

    public BigDecimal getGrossProfit() { return grossProfit; }
    public void setGrossProfit(BigDecimal grossProfit) { this.grossProfit = grossProfit; }

    public BigDecimal getOperatingExpenses() { return operatingExpenses; }
    public void setOperatingExpenses(BigDecimal operatingExpenses) { this.operatingExpenses = operatingExpenses; }

    public BigDecimal getOperatingProfit() { return operatingProfit; }
    public void setOperatingProfit(BigDecimal operatingProfit) { this.operatingProfit = operatingProfit; }

    public BigDecimal getOtherExpenses() { return otherExpenses; }
    public void setOtherExpenses(BigDecimal otherExpenses) { this.otherExpenses = otherExpenses; }

    public BigDecimal getTotalExpenses() { return totalExpenses; }
    public void setTotalExpenses(BigDecimal totalExpenses) { this.totalExpenses = totalExpenses; }

    public BigDecimal getNetProfit() { return netProfit; }
    public void setNetProfit(BigDecimal netProfit) { this.netProfit = netProfit; }

    public boolean isHasComparison() { return hasComparison; }
    public void setHasComparison(boolean hasComparison) { this.hasComparison = hasComparison; }

    public LocalDate getComparisonStartDate() { return comparisonStartDate; }
    public void setComparisonStartDate(LocalDate comparisonStartDate) { this.comparisonStartDate = comparisonStartDate; }

    public LocalDate getComparisonEndDate() { return comparisonEndDate; }
    public void setComparisonEndDate(LocalDate comparisonEndDate) { this.comparisonEndDate = comparisonEndDate; }

    public BigDecimal getComparisonTotalRevenue() { return comparisonTotalRevenue; }
    public void setComparisonTotalRevenue(BigDecimal comparisonTotalRevenue) { this.comparisonTotalRevenue = comparisonTotalRevenue; }

    public BigDecimal getComparisonOtherIncome() { return comparisonOtherIncome; }
    public void setComparisonOtherIncome(BigDecimal comparisonOtherIncome) { this.comparisonOtherIncome = comparisonOtherIncome; }

    public BigDecimal getComparisonCostOfGoodsSold() { return comparisonCostOfGoodsSold; }
    public void setComparisonCostOfGoodsSold(BigDecimal comparisonCostOfGoodsSold) { this.comparisonCostOfGoodsSold = comparisonCostOfGoodsSold; }

    public BigDecimal getComparisonGrossProfit() { return comparisonGrossProfit; }
    public void setComparisonGrossProfit(BigDecimal comparisonGrossProfit) { this.comparisonGrossProfit = comparisonGrossProfit; }

    public BigDecimal getComparisonOperatingExpenses() { return comparisonOperatingExpenses; }
    public void setComparisonOperatingExpenses(BigDecimal comparisonOperatingExpenses) { this.comparisonOperatingExpenses = comparisonOperatingExpenses; }

    public BigDecimal getComparisonOtherExpenses() { return comparisonOtherExpenses; }
    public void setComparisonOtherExpenses(BigDecimal comparisonOtherExpenses) { this.comparisonOtherExpenses = comparisonOtherExpenses; }

    public BigDecimal getComparisonNetProfit() { return comparisonNetProfit; }
    public void setComparisonNetProfit(BigDecimal comparisonNetProfit) { this.comparisonNetProfit = comparisonNetProfit; }

    public BigDecimal getNetProfitVariance() { return netProfitVariance; }
    public void setNetProfitVariance(BigDecimal netProfitVariance) { this.netProfitVariance = netProfitVariance; }

    public BigDecimal getNetProfitVariancePercentage() { return netProfitVariancePercentage; }
    public void setNetProfitVariancePercentage(BigDecimal netProfitVariancePercentage) { this.netProfitVariancePercentage = netProfitVariancePercentage; }

    public List<ReportLineItem> getRevenueItems() { return revenueItems; }
    public void setRevenueItems(List<ReportLineItem> revenueItems) { this.revenueItems = revenueItems; }

    public List<ReportLineItem> getCogsItems() { return cogsItems; }
    public void setCogsItems(List<ReportLineItem> cogsItems) { this.cogsItems = cogsItems; }

    public List<ReportLineItem> getOperatingExpenseItems() { return operatingExpenseItems; }
    public void setOperatingExpenseItems(List<ReportLineItem> operatingExpenseItems) { this.operatingExpenseItems = operatingExpenseItems; }

    public List<ReportLineItem> getOtherIncomeItems() { return otherIncomeItems; }
    public void setOtherIncomeItems(List<ReportLineItem> otherIncomeItems) { this.otherIncomeItems = otherIncomeItems; }

    public List<ReportLineItem> getOtherExpenseItems() { return otherExpenseItems; }
    public void setOtherExpenseItems(List<ReportLineItem> otherExpenseItems) { this.otherExpenseItems = otherExpenseItems; }
}
