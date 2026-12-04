package com.virtualca.dto.accounting;

import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.NormalBalance;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class GeneralLedgerResponse {

    private UUID accountId;
    private String accountCode;
    private String accountName;
    private AccountType accountType;
    private NormalBalance normalBalance;
    private BigDecimal openingBalance = BigDecimal.ZERO;
    private BigDecimal totalDebit = BigDecimal.ZERO;
    private BigDecimal totalCredit = BigDecimal.ZERO;
    private BigDecimal closingBalance = BigDecimal.ZERO;
    private List<LedgerEntryItem> entries = new ArrayList<>();

    public static class LedgerEntryItem {
        private UUID journalEntryId;
        private String entryNumber;
        private UUID voucherId;
        private String voucherNumber;
        private String voucherType;
        private LocalDate date;
        private String referenceNumber;
        private String description;
        private BigDecimal debitAmount = BigDecimal.ZERO;
        private BigDecimal creditAmount = BigDecimal.ZERO;
        private BigDecimal runningBalance = BigDecimal.ZERO;

        public LedgerEntryItem() {}

        public LedgerEntryItem(UUID journalEntryId, String entryNumber, LocalDate date, String referenceNumber,
                               String description, BigDecimal debitAmount, BigDecimal creditAmount, BigDecimal runningBalance) {
            this.journalEntryId = journalEntryId;
            this.entryNumber = entryNumber;
            this.date = date;
            this.referenceNumber = referenceNumber;
            this.description = description;
            this.debitAmount = debitAmount;
            this.creditAmount = creditAmount;
            this.runningBalance = runningBalance;
        }

        public LedgerEntryItem(UUID journalEntryId, String entryNumber, UUID voucherId, String voucherNumber, String voucherType,
                               LocalDate date, String referenceNumber, String description,
                               BigDecimal debitAmount, BigDecimal creditAmount, BigDecimal runningBalance) {
            this.journalEntryId = journalEntryId;
            this.entryNumber = entryNumber;
            this.voucherId = voucherId;
            this.voucherNumber = voucherNumber;
            this.voucherType = voucherType;
            this.date = date;
            this.referenceNumber = referenceNumber;
            this.description = description;
            this.debitAmount = debitAmount;
            this.creditAmount = creditAmount;
            this.runningBalance = runningBalance;
        }

        public UUID getJournalEntryId() { return journalEntryId; }
        public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
        public String getEntryNumber() { return entryNumber; }
        public void setEntryNumber(String entryNumber) { this.entryNumber = entryNumber; }
        public UUID getVoucherId() { return voucherId; }
        public void setVoucherId(UUID voucherId) { this.voucherId = voucherId; }
        public String getVoucherNumber() { return voucherNumber; }
        public void setVoucherNumber(String voucherNumber) { this.voucherNumber = voucherNumber; }
        public String getVoucherType() { return voucherType; }
        public void setVoucherType(String voucherType) { this.voucherType = voucherType; }
        public LocalDate getDate() { return date; }
        public void setDate(LocalDate date) { this.date = date; }
        public String getReferenceNumber() { return referenceNumber; }
        public void setReferenceNumber(String referenceNumber) { this.referenceNumber = referenceNumber; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public BigDecimal getDebitAmount() { return debitAmount; }
        public void setDebitAmount(BigDecimal debitAmount) { this.debitAmount = debitAmount; }
        public BigDecimal getCreditAmount() { return creditAmount; }
        public void setCreditAmount(BigDecimal creditAmount) { this.creditAmount = creditAmount; }
        public BigDecimal getRunningBalance() { return runningBalance; }
        public void setRunningBalance(BigDecimal runningBalance) { this.runningBalance = runningBalance; }
    }

    public GeneralLedgerResponse() {}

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
    public BigDecimal getOpeningBalance() { return openingBalance; }
    public void setOpeningBalance(BigDecimal openingBalance) { this.openingBalance = openingBalance; }
    public BigDecimal getTotalDebit() { return totalDebit; }
    public void setTotalDebit(BigDecimal totalDebit) { this.totalDebit = totalDebit; }
    public BigDecimal getTotalCredit() { return totalCredit; }
    public void setTotalCredit(BigDecimal totalCredit) { this.totalCredit = totalCredit; }
    public BigDecimal getClosingBalance() { return closingBalance; }
    public void setClosingBalance(BigDecimal closingBalance) { this.closingBalance = closingBalance; }
    public List<LedgerEntryItem> getEntries() { return entries; }
    public void setEntries(List<LedgerEntryItem> entries) { this.entries = entries; }
}

