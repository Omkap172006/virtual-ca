package com.virtualca.dto.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class ComparativeTrialBalanceResponse {

    private ComparisonPreset preset;
    private LocalDate currentStartDate;
    private LocalDate currentEndDate;
    private LocalDate comparisonStartDate;
    private LocalDate comparisonEndDate;
    private long currentPeriodDays;
    private long comparisonPeriodDays;
    private boolean unequalPeriodLengths;
    private boolean currentBalanced;
    private boolean comparisonBalanced;

    private VarianceMetric totalDebit;
    private VarianceMetric totalCredit;
    private List<TrialBalanceRow> rows = new ArrayList<>();

    public static class TrialBalanceRow {
        private UUID accountId;
        private String accountCode;
        private String accountName;
        private String accountType;
        private BigDecimal currentDebit;
        private BigDecimal currentCredit;
        private BigDecimal currentClosingBalance;
        private BigDecimal comparisonDebit;
        private BigDecimal comparisonCredit;
        private BigDecimal comparisonClosingBalance;
        private VarianceMetric closingVariance;

        public UUID getAccountId() { return accountId; }
        public void setAccountId(UUID accountId) { this.accountId = accountId; }
        public String getAccountCode() { return accountCode; }
        public void setAccountCode(String accountCode) { this.accountCode = accountCode; }
        public String getAccountName() { return accountName; }
        public void setAccountName(String accountName) { this.accountName = accountName; }
        public String getAccountType() { return accountType; }
        public void setAccountType(String accountType) { this.accountType = accountType; }
        public BigDecimal getCurrentDebit() { return currentDebit; }
        public void setCurrentDebit(BigDecimal currentDebit) { this.currentDebit = currentDebit; }
        public BigDecimal getCurrentCredit() { return currentCredit; }
        public void setCurrentCredit(BigDecimal currentCredit) { this.currentCredit = currentCredit; }
        public BigDecimal getCurrentClosingBalance() { return currentClosingBalance; }
        public void setCurrentClosingBalance(BigDecimal currentClosingBalance) { this.currentClosingBalance = currentClosingBalance; }
        public BigDecimal getComparisonDebit() { return comparisonDebit; }
        public void setComparisonDebit(BigDecimal comparisonDebit) { this.comparisonDebit = comparisonDebit; }
        public BigDecimal getComparisonCredit() { return comparisonCredit; }
        public void setComparisonCredit(BigDecimal comparisonCredit) { this.comparisonCredit = comparisonCredit; }
        public BigDecimal getComparisonClosingBalance() { return comparisonClosingBalance; }
        public void setComparisonClosingBalance(BigDecimal comparisonClosingBalance) { this.comparisonClosingBalance = comparisonClosingBalance; }
        public VarianceMetric getClosingVariance() { return closingVariance; }
        public void setClosingVariance(VarianceMetric closingVariance) { this.closingVariance = closingVariance; }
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
    public boolean isCurrentBalanced() { return currentBalanced; }
    public void setCurrentBalanced(boolean currentBalanced) { this.currentBalanced = currentBalanced; }
    public boolean isComparisonBalanced() { return comparisonBalanced; }
    public void setComparisonBalanced(boolean comparisonBalanced) { this.comparisonBalanced = comparisonBalanced; }
    public VarianceMetric getTotalDebit() { return totalDebit; }
    public void setTotalDebit(VarianceMetric totalDebit) { this.totalDebit = totalDebit; }
    public VarianceMetric getTotalCredit() { return totalCredit; }
    public void setTotalCredit(VarianceMetric totalCredit) { this.totalCredit = totalCredit; }
    public List<TrialBalanceRow> getRows() { return rows; }
    public void setRows(List<TrialBalanceRow> rows) { this.rows = rows; }
}
