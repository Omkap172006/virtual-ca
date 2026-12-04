package com.virtualca.dto.accounting;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.NormalBalance;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class TrialBalanceResponse {

    private LocalDate startDate;
    private LocalDate endDate;
    private LocalDate asOfDate;
    private UUID financialYearId;
    private String financialYearName;
    private UUID accountingPeriodId;
    private String periodName;

    @JsonProperty("balanced")
    private boolean isBalanced;
    private BigDecimal difference = BigDecimal.ZERO;

    private BigDecimal totalOpeningDebit = BigDecimal.ZERO;
    private BigDecimal totalOpeningCredit = BigDecimal.ZERO;
    private BigDecimal totalPeriodDebit = BigDecimal.ZERO;
    private BigDecimal totalPeriodCredit = BigDecimal.ZERO;
    private BigDecimal totalClosingDebit = BigDecimal.ZERO;
    private BigDecimal totalClosingCredit = BigDecimal.ZERO;

    // Backward-compatibility aliases pointing to closing totals
    private BigDecimal totalDebit = BigDecimal.ZERO;
    private BigDecimal totalCredit = BigDecimal.ZERO;

    private List<TrialBalanceItem> accounts = new ArrayList<>();

    public static class TrialBalanceItem {
        private UUID accountId;
        private String accountCode;
        private String accountName;
        private AccountType accountType;
        private NormalBalance normalBalance;
        private UUID parentAccountId;

        private BigDecimal openingDebit = BigDecimal.ZERO;
        private BigDecimal openingCredit = BigDecimal.ZERO;
        private BigDecimal periodDebit = BigDecimal.ZERO;
        private BigDecimal periodCredit = BigDecimal.ZERO;
        private BigDecimal closingDebit = BigDecimal.ZERO;
        private BigDecimal closingCredit = BigDecimal.ZERO;

        // Backward-compatibility fields
        private BigDecimal debitBalance = BigDecimal.ZERO;
        private BigDecimal creditBalance = BigDecimal.ZERO;

        public TrialBalanceItem() {}

        public TrialBalanceItem(UUID accountId, String accountCode, String accountName, AccountType accountType,
                                BigDecimal debitBalance, BigDecimal creditBalance) {
            this.accountId = accountId;
            this.accountCode = accountCode;
            this.accountName = accountName;
            this.accountType = accountType;
            this.debitBalance = debitBalance;
            this.creditBalance = creditBalance;
            this.closingDebit = debitBalance;
            this.closingCredit = creditBalance;
        }

        public UUID getAccountId() { return accountId; }
        public void setAccountId(UUID accountId) { this.accountId = accountId; }

        public String getAccountCode() { return accountCode; }
        public void setAccountCode(String accountCode) { this.accountCode = accountCode; }

        public String getAccountName() { return accountName; }
        public void setAccountName(String accountName) { this.accountName = accountName; }

        public AccountType getAccountType() { return accountType; }
        public void setAccountType(AccountType accountType) { this.accountType = accountType; }

        public NormalBalance getNormalBalance() { return normalBalance; }
        public void setNormalBalance(NormalBalance normalBalance) { this.normalBalance = normalBalance; }

        public UUID getParentAccountId() { return parentAccountId; }
        public void setParentAccountId(UUID parentAccountId) { this.parentAccountId = parentAccountId; }

        public BigDecimal getOpeningDebit() { return openingDebit; }
        public void setOpeningDebit(BigDecimal openingDebit) { this.openingDebit = openingDebit; }

        public BigDecimal getOpeningCredit() { return openingCredit; }
        public void setOpeningCredit(BigDecimal openingCredit) { this.openingCredit = openingCredit; }

        public BigDecimal getPeriodDebit() { return periodDebit; }
        public void setPeriodDebit(BigDecimal periodDebit) { this.periodDebit = periodDebit; }

        public BigDecimal getPeriodCredit() { return periodCredit; }
        public void setPeriodCredit(BigDecimal periodCredit) { this.periodCredit = periodCredit; }

        public BigDecimal getClosingDebit() { return closingDebit; }
        public void setClosingDebit(BigDecimal closingDebit) {
            this.closingDebit = closingDebit;
            this.debitBalance = closingDebit;
        }

        public BigDecimal getClosingCredit() { return closingCredit; }
        public void setClosingCredit(BigDecimal closingCredit) {
            this.closingCredit = closingCredit;
            this.creditBalance = closingCredit;
        }

        public BigDecimal getDebitBalance() { return debitBalance; }
        public void setDebitBalance(BigDecimal debitBalance) {
            this.debitBalance = debitBalance;
            this.closingDebit = debitBalance;
        }

        public BigDecimal getCreditBalance() { return creditBalance; }
        public void setCreditBalance(BigDecimal creditBalance) {
            this.creditBalance = creditBalance;
            this.closingCredit = creditBalance;
        }
    }

    public TrialBalanceResponse() {}

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
        this.asOfDate = endDate;
    }

    public LocalDate getAsOfDate() { return asOfDate; }
    public void setAsOfDate(LocalDate asOfDate) {
        this.asOfDate = asOfDate;
        if (this.endDate == null) {
            this.endDate = asOfDate;
        }
    }

    public UUID getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(UUID financialYearId) { this.financialYearId = financialYearId; }

    public String getFinancialYearName() { return financialYearName; }
    public void setFinancialYearName(String financialYearName) { this.financialYearName = financialYearName; }

    public UUID getAccountingPeriodId() { return accountingPeriodId; }
    public void setAccountingPeriodId(UUID accountingPeriodId) { this.accountingPeriodId = accountingPeriodId; }

    public String getPeriodName() { return periodName; }
    public void setPeriodName(String periodName) { this.periodName = periodName; }

    @JsonProperty("balanced")
    public boolean isBalanced() { return isBalanced; }
    @JsonProperty("balanced")
    public void setBalanced(boolean balanced) { isBalanced = balanced; }

    public boolean getBalanced() { return isBalanced; }

    public BigDecimal getDifference() { return difference; }
    public void setDifference(BigDecimal difference) { this.difference = difference; }

    public BigDecimal getTotalOpeningDebit() { return totalOpeningDebit; }
    public void setTotalOpeningDebit(BigDecimal totalOpeningDebit) { this.totalOpeningDebit = totalOpeningDebit; }

    public BigDecimal getTotalOpeningCredit() { return totalOpeningCredit; }
    public void setTotalOpeningCredit(BigDecimal totalOpeningCredit) { this.totalOpeningCredit = totalOpeningCredit; }

    public BigDecimal getTotalPeriodDebit() { return totalPeriodDebit; }
    public void setTotalPeriodDebit(BigDecimal totalPeriodDebit) { this.totalPeriodDebit = totalPeriodDebit; }

    public BigDecimal getTotalPeriodCredit() { return totalPeriodCredit; }
    public void setTotalPeriodCredit(BigDecimal totalPeriodCredit) { this.totalPeriodCredit = totalPeriodCredit; }

    public BigDecimal getTotalClosingDebit() { return totalClosingDebit; }
    public void setTotalClosingDebit(BigDecimal totalClosingDebit) {
        this.totalClosingDebit = totalClosingDebit;
        this.totalDebit = totalClosingDebit;
    }

    public BigDecimal getTotalClosingCredit() { return totalClosingCredit; }
    public void setTotalClosingCredit(BigDecimal totalClosingCredit) {
        this.totalClosingCredit = totalClosingCredit;
        this.totalCredit = totalClosingCredit;
    }

    public BigDecimal getTotalDebit() { return totalDebit; }
    public void setTotalDebit(BigDecimal totalDebit) {
        this.totalDebit = totalDebit;
        this.totalClosingDebit = totalDebit;
    }

    public BigDecimal getTotalCredit() { return totalCredit; }
    public void setTotalCredit(BigDecimal totalCredit) {
        this.totalCredit = totalCredit;
        this.totalClosingCredit = totalCredit;
    }

    public List<TrialBalanceItem> getAccounts() { return accounts; }
    public void setAccounts(List<TrialBalanceItem> accounts) { this.accounts = accounts; }
}
