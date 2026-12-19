package com.virtualca.dto.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class FinancialYearClosingPreviewResponse {

    private UUID financialYearId;
    private String financialYearName;
    private LocalDate startDate;
    private LocalDate endDate;
    private UUID retainedEarningsAccountId;
    private String retainedEarningsAccountCode;
    private String retainedEarningsAccountName;
    private BigDecimal totalIncome = BigDecimal.ZERO;
    private BigDecimal totalExpenses = BigDecimal.ZERO;
    private BigDecimal netProfitOrLoss = BigDecimal.ZERO;
    private BigDecimal retainedEarningsTransferAmount = BigDecimal.ZERO;
    private String transferDirection; // CREDIT (profit), DEBIT (loss), NONE (zero)
    private boolean closingEntryRequired;
    private BigDecimal totalClosingDebit = BigDecimal.ZERO;
    private BigDecimal totalClosingCredit = BigDecimal.ZERO;
    private boolean balanced;
    private List<AccountBalanceItem> incomeAccounts = new ArrayList<>();
    private List<AccountBalanceItem> expenseAccounts = new ArrayList<>();
    private List<ClosingJournalLinePreview> journalLines = new ArrayList<>();

    public static class AccountBalanceItem {
        private UUID accountId;
        private String accountCode;
        private String accountName;
        private String accountType;
        private BigDecimal debitTotal;
        private BigDecimal creditTotal;
        private BigDecimal netBalance;

        public AccountBalanceItem() {}

        public AccountBalanceItem(UUID accountId, String accountCode, String accountName, String accountType,
                                  BigDecimal debitTotal, BigDecimal creditTotal, BigDecimal netBalance) {
            this.accountId = accountId;
            this.accountCode = accountCode;
            this.accountName = accountName;
            this.accountType = accountType;
            this.debitTotal = debitTotal;
            this.creditTotal = creditTotal;
            this.netBalance = netBalance;
        }

        public UUID getAccountId() { return accountId; }
        public void setAccountId(UUID accountId) { this.accountId = accountId; }
        public String getAccountCode() { return accountCode; }
        public void setAccountCode(String accountCode) { this.accountCode = accountCode; }
        public String getAccountName() { return accountName; }
        public void setAccountName(String accountName) { this.accountName = accountName; }
        public String getAccountType() { return accountType; }
        public void setAccountType(String accountType) { this.accountType = accountType; }
        public BigDecimal getDebitTotal() { return debitTotal; }
        public void setDebitTotal(BigDecimal debitTotal) { this.debitTotal = debitTotal; }
        public BigDecimal getCreditTotal() { return creditTotal; }
        public void setCreditTotal(BigDecimal creditTotal) { this.creditTotal = creditTotal; }
        public BigDecimal getNetBalance() { return netBalance; }
        public void setNetBalance(BigDecimal netBalance) { this.netBalance = netBalance; }
    }

    public static class ClosingJournalLinePreview {
        private UUID accountId;
        private String accountCode;
        private String accountName;
        private BigDecimal debitAmount;
        private BigDecimal creditAmount;
        private String description;

        public ClosingJournalLinePreview() {}

        public ClosingJournalLinePreview(UUID accountId, String accountCode, String accountName,
                                         BigDecimal debitAmount, BigDecimal creditAmount, String description) {
            this.accountId = accountId;
            this.accountCode = accountCode;
            this.accountName = accountName;
            this.debitAmount = debitAmount;
            this.creditAmount = creditAmount;
            this.description = description;
        }

        public UUID getAccountId() { return accountId; }
        public void setAccountId(UUID accountId) { this.accountId = accountId; }
        public String getAccountCode() { return accountCode; }
        public void setAccountCode(String accountCode) { this.accountCode = accountCode; }
        public String getAccountName() { return accountName; }
        public void setAccountName(String accountName) { this.accountName = accountName; }
        public BigDecimal getDebitAmount() { return debitAmount; }
        public void setDebitAmount(BigDecimal debitAmount) { this.debitAmount = debitAmount; }
        public BigDecimal getCreditAmount() { return creditAmount; }
        public void setCreditAmount(BigDecimal creditAmount) { this.creditAmount = creditAmount; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
    }

    public UUID getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(UUID financialYearId) { this.financialYearId = financialYearId; }
    public String getFinancialYearName() { return financialYearName; }
    public void setFinancialYearName(String financialYearName) { this.financialYearName = financialYearName; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public UUID getRetainedEarningsAccountId() { return retainedEarningsAccountId; }
    public void setRetainedEarningsAccountId(UUID retainedEarningsAccountId) { this.retainedEarningsAccountId = retainedEarningsAccountId; }
    public String getRetainedEarningsAccountCode() { return retainedEarningsAccountCode; }
    public void setRetainedEarningsAccountCode(String retainedEarningsAccountCode) { this.retainedEarningsAccountCode = retainedEarningsAccountCode; }
    public String getRetainedEarningsAccountName() { return retainedEarningsAccountName; }
    public void setRetainedEarningsAccountName(String retainedEarningsAccountName) { this.retainedEarningsAccountName = retainedEarningsAccountName; }
    public BigDecimal getTotalIncome() { return totalIncome; }
    public void setTotalIncome(BigDecimal totalIncome) { this.totalIncome = totalIncome; }
    public BigDecimal getTotalExpenses() { return totalExpenses; }
    public void setTotalExpenses(BigDecimal totalExpenses) { this.totalExpenses = totalExpenses; }
    public BigDecimal getNetProfitOrLoss() { return netProfitOrLoss; }
    public void setNetProfitOrLoss(BigDecimal netProfitOrLoss) { this.netProfitOrLoss = netProfitOrLoss; }
    public BigDecimal getRetainedEarningsTransferAmount() { return retainedEarningsTransferAmount; }
    public void setRetainedEarningsTransferAmount(BigDecimal retainedEarningsTransferAmount) { this.retainedEarningsTransferAmount = retainedEarningsTransferAmount; }
    public String getTransferDirection() { return transferDirection; }
    public void setTransferDirection(String transferDirection) { this.transferDirection = transferDirection; }
    public boolean isClosingEntryRequired() { return closingEntryRequired; }
    public void setClosingEntryRequired(boolean closingEntryRequired) { this.closingEntryRequired = closingEntryRequired; }
    public BigDecimal getTotalClosingDebit() { return totalClosingDebit; }
    public void setTotalClosingDebit(BigDecimal totalClosingDebit) { this.totalClosingDebit = totalClosingDebit; }
    public BigDecimal getTotalClosingCredit() { return totalClosingCredit; }
    public void setTotalClosingCredit(BigDecimal totalClosingCredit) { this.totalClosingCredit = totalClosingCredit; }
    public boolean isBalanced() { return balanced; }
    public void setBalanced(boolean balanced) { this.balanced = balanced; }
    public List<AccountBalanceItem> getIncomeAccounts() { return incomeAccounts; }
    public void setIncomeAccounts(List<AccountBalanceItem> incomeAccounts) { this.incomeAccounts = incomeAccounts; }
    public List<AccountBalanceItem> getExpenseAccounts() { return expenseAccounts; }
    public void setExpenseAccounts(List<AccountBalanceItem> expenseAccounts) { this.expenseAccounts = expenseAccounts; }
    public List<ClosingJournalLinePreview> getJournalLines() { return journalLines; }
    public void setJournalLines(List<ClosingJournalLinePreview> journalLines) { this.journalLines = journalLines; }
}
