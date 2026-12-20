package com.virtualca.dto.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class CostCentreProfitLossResponse {

    private LocalDate startDate;
    private LocalDate endDate;
    private UUID financialYearId;
    private String financialYearName;
    private BigDecimal totalIncome = BigDecimal.ZERO;
    private BigDecimal totalExpenses = BigDecimal.ZERO;
    private BigDecimal netProfit = BigDecimal.ZERO;
    private List<CostCentreBucket> buckets = new ArrayList<>();

    public static class AccountLine {
        private UUID accountId;
        private String accountCode;
        private String accountName;
        private String accountType;
        private BigDecimal amount;

        public AccountLine() {}

        public AccountLine(UUID accountId, String accountCode, String accountName, String accountType, BigDecimal amount) {
            this.accountId = accountId;
            this.accountCode = accountCode;
            this.accountName = accountName;
            this.accountType = accountType;
            this.amount = amount;
        }

        public UUID getAccountId() { return accountId; }
        public String getAccountCode() { return accountCode; }
        public String getAccountName() { return accountName; }
        public String getAccountType() { return accountType; }
        public BigDecimal getAmount() { return amount; }
    }

    public static class CostCentreBucket {
        private UUID costCentreId;
        private String costCentreCode;
        private String costCentreName;
        private boolean unallocated;
        private boolean active;
        private BigDecimal income = BigDecimal.ZERO;
        private BigDecimal expenses = BigDecimal.ZERO;
        private BigDecimal netProfit = BigDecimal.ZERO;
        private List<AccountLine> accounts = new ArrayList<>();

        public UUID getCostCentreId() { return costCentreId; }
        public void setCostCentreId(UUID costCentreId) { this.costCentreId = costCentreId; }
        public String getCostCentreCode() { return costCentreCode; }
        public void setCostCentreCode(String costCentreCode) { this.costCentreCode = costCentreCode; }
        public String getCostCentreName() { return costCentreName; }
        public void setCostCentreName(String costCentreName) { this.costCentreName = costCentreName; }
        public boolean isUnallocated() { return unallocated; }
        public void setUnallocated(boolean unallocated) { this.unallocated = unallocated; }
        public boolean isActive() { return active; }
        public void setActive(boolean active) { this.active = active; }
        public BigDecimal getIncome() { return income; }
        public void setIncome(BigDecimal income) { this.income = income; }
        public BigDecimal getExpenses() { return expenses; }
        public void setExpenses(BigDecimal expenses) { this.expenses = expenses; }
        public BigDecimal getNetProfit() { return netProfit; }
        public void setNetProfit(BigDecimal netProfit) { this.netProfit = netProfit; }
        public List<AccountLine> getAccounts() { return accounts; }
        public void setAccounts(List<AccountLine> accounts) { this.accounts = accounts; }
    }

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public UUID getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(UUID financialYearId) { this.financialYearId = financialYearId; }
    public String getFinancialYearName() { return financialYearName; }
    public void setFinancialYearName(String financialYearName) { this.financialYearName = financialYearName; }
    public BigDecimal getTotalIncome() { return totalIncome; }
    public void setTotalIncome(BigDecimal totalIncome) { this.totalIncome = totalIncome; }
    public BigDecimal getTotalExpenses() { return totalExpenses; }
    public void setTotalExpenses(BigDecimal totalExpenses) { this.totalExpenses = totalExpenses; }
    public BigDecimal getNetProfit() { return netProfit; }
    public void setNetProfit(BigDecimal netProfit) { this.netProfit = netProfit; }
    public List<CostCentreBucket> getBuckets() { return buckets; }
    public void setBuckets(List<CostCentreBucket> buckets) { this.buckets = buckets; }
}
