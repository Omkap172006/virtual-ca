package com.virtualca.dto.accounting;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class AccountingDashboardSummary {

    private BigDecimal totalIncome = BigDecimal.ZERO;
    private BigDecimal totalExpenses = BigDecimal.ZERO;
    private BigDecimal netProfitOrLoss = BigDecimal.ZERO;
    private BigDecimal totalAssets = BigDecimal.ZERO;
    private BigDecimal totalLiabilities = BigDecimal.ZERO;
    private BigDecimal totalEquity = BigDecimal.ZERO;
    private BigDecimal cashBalance = BigDecimal.ZERO;
    private BigDecimal bankBalance = BigDecimal.ZERO;
    private BigDecimal cashAndBankBalance = BigDecimal.ZERO;
    private BigDecimal accountsReceivable = BigDecimal.ZERO;
    private BigDecimal accountsPayable = BigDecimal.ZERO;

    @JsonProperty("trialBalanceBalanced")
    private boolean isTrialBalanceBalanced;

    private BigDecimal trialBalanceDifference = BigDecimal.ZERO;
    private long totalAccountsCount;
    private long postedEntriesCount;
    private long draftEntriesCount;
    private long postedVouchersCount;
    private long draftVouchersCount;
    private String currency;

    private UUID financialYearId;
    private String financialYearName;
    private UUID accountingPeriodId;
    private String periodName;
    private LocalDate startDate;
    private LocalDate endDate;

    private List<JournalEntryResponse> recentTransactions = new ArrayList<>();
    private List<VoucherResponse> recentVouchers = new ArrayList<>();
    private List<AccountBalanceSummary> accountBalances = new ArrayList<>();

    public AccountingDashboardSummary() {}

    public BigDecimal getTotalIncome() { return totalIncome; }
    public void setTotalIncome(BigDecimal totalIncome) { this.totalIncome = totalIncome; }
    public BigDecimal getTotalExpenses() { return totalExpenses; }
    public void setTotalExpenses(BigDecimal totalExpenses) { this.totalExpenses = totalExpenses; }
    public BigDecimal getNetProfitOrLoss() { return netProfitOrLoss; }
    public void setNetProfitOrLoss(BigDecimal netProfitOrLoss) { this.netProfitOrLoss = netProfitOrLoss; }
    public BigDecimal getTotalAssets() { return totalAssets; }
    public void setTotalAssets(BigDecimal totalAssets) { this.totalAssets = totalAssets; }
    public BigDecimal getTotalLiabilities() { return totalLiabilities; }
    public void setTotalLiabilities(BigDecimal totalLiabilities) { this.totalLiabilities = totalLiabilities; }
    public BigDecimal getTotalEquity() { return totalEquity; }
    public void setTotalEquity(BigDecimal totalEquity) { this.totalEquity = totalEquity; }
    public BigDecimal getCashBalance() { return cashBalance; }
    public void setCashBalance(BigDecimal cashBalance) { this.cashBalance = cashBalance; }
    public BigDecimal getBankBalance() { return bankBalance; }
    public void setBankBalance(BigDecimal bankBalance) { this.bankBalance = bankBalance; }
    public BigDecimal getCashAndBankBalance() { return cashAndBankBalance; }
    public void setCashAndBankBalance(BigDecimal cashAndBankBalance) { this.cashAndBankBalance = cashAndBankBalance; }
    public BigDecimal getAccountsReceivable() { return accountsReceivable; }
    public void setAccountsReceivable(BigDecimal accountsReceivable) { this.accountsReceivable = accountsReceivable; }
    public BigDecimal getAccountsPayable() { return accountsPayable; }
    public void setAccountsPayable(BigDecimal accountsPayable) { this.accountsPayable = accountsPayable; }

    @JsonProperty("trialBalanceBalanced")
    public boolean isTrialBalanceBalanced() { return isTrialBalanceBalanced; }
    public void setTrialBalanceBalanced(boolean trialBalanceBalanced) { isTrialBalanceBalanced = trialBalanceBalanced; }

    public BigDecimal getTrialBalanceDifference() { return trialBalanceDifference; }
    public void setTrialBalanceDifference(BigDecimal trialBalanceDifference) { this.trialBalanceDifference = trialBalanceDifference; }
    public long getTotalAccountsCount() { return totalAccountsCount; }
    public void setTotalAccountsCount(long totalAccountsCount) { this.totalAccountsCount = totalAccountsCount; }
    public long getPostedEntriesCount() { return postedEntriesCount; }
    public void setPostedEntriesCount(long postedEntriesCount) { this.postedEntriesCount = postedEntriesCount; }
    public long getDraftEntriesCount() { return draftEntriesCount; }
    public void setDraftEntriesCount(long draftEntriesCount) { this.draftEntriesCount = draftEntriesCount; }
    public long getPostedVouchersCount() { return postedVouchersCount; }
    public void setPostedVouchersCount(long postedVouchersCount) { this.postedVouchersCount = postedVouchersCount; }
    public long getDraftVouchersCount() { return draftVouchersCount; }
    public void setDraftVouchersCount(long draftVouchersCount) { this.draftVouchersCount = draftVouchersCount; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public UUID getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(UUID financialYearId) { this.financialYearId = financialYearId; }
    public String getFinancialYearName() { return financialYearName; }
    public void setFinancialYearName(String financialYearName) { this.financialYearName = financialYearName; }
    public UUID getAccountingPeriodId() { return accountingPeriodId; }
    public void setAccountingPeriodId(UUID accountingPeriodId) { this.accountingPeriodId = accountingPeriodId; }
    public String getPeriodName() { return periodName; }
    public void setPeriodName(String periodName) { this.periodName = periodName; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }

    public List<JournalEntryResponse> getRecentTransactions() { return recentTransactions; }
    public void setRecentTransactions(List<JournalEntryResponse> recentTransactions) { this.recentTransactions = recentTransactions; }
    public List<VoucherResponse> getRecentVouchers() { return recentVouchers; }
    public void setRecentVouchers(List<VoucherResponse> recentVouchers) { this.recentVouchers = recentVouchers; }
    public List<AccountBalanceSummary> getAccountBalances() { return accountBalances; }
    public void setAccountBalances(List<AccountBalanceSummary> accountBalances) { this.accountBalances = accountBalances; }
}
