package com.virtualca.dto.accounting.fixedassets;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public class FixedAssetCapitalizationOptionsResponse {

    private UUID assetId;
    private String assetCode;
    private String assetName;
    private BigDecimal assetCost;
    private UUID assetAccountId;
    private String assetAccountCode;
    private String assetAccountName;
    private List<EligibleTransactionOption> eligibleVouchers;
    private List<EligibleTransactionOption> eligibleJournalEntries;
    private List<FundingAccountOption> fundingAccounts;

    public static class EligibleTransactionOption {
        private UUID id;
        private String number;
        private LocalDate date;
        private BigDecimal amount;
        private String referenceNumber;
        private String description;
        private UUID journalEntryId;
        private UUID supplierId;

        public UUID getId() { return id; }
        public void setId(UUID id) { this.id = id; }
        public String getNumber() { return number; }
        public void setNumber(String number) { this.number = number; }
        public LocalDate getDate() { return date; }
        public void setDate(LocalDate date) { this.date = date; }
        public BigDecimal getAmount() { return amount; }
        public void setAmount(BigDecimal amount) { this.amount = amount; }
        public String getReferenceNumber() { return referenceNumber; }
        public void setReferenceNumber(String referenceNumber) { this.referenceNumber = referenceNumber; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        public UUID getJournalEntryId() { return journalEntryId; }
        public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
        public UUID getSupplierId() { return supplierId; }
        public void setSupplierId(UUID supplierId) { this.supplierId = supplierId; }
    }

    public static class FundingAccountOption {
        private UUID id;
        private String accountCode;
        private String accountName;
        private String accountType;
        private String accountSubtype;

        public UUID getId() { return id; }
        public void setId(UUID id) { this.id = id; }
        public String getAccountCode() { return accountCode; }
        public void setAccountCode(String accountCode) { this.accountCode = accountCode; }
        public String getAccountName() { return accountName; }
        public void setAccountName(String accountName) { this.accountName = accountName; }
        public String getAccountType() { return accountType; }
        public void setAccountType(String accountType) { this.accountType = accountType; }
        public String getAccountSubtype() { return accountSubtype; }
        public void setAccountSubtype(String accountSubtype) { this.accountSubtype = accountSubtype; }
    }

    public UUID getAssetId() { return assetId; }
    public void setAssetId(UUID assetId) { this.assetId = assetId; }
    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String assetCode) { this.assetCode = assetCode; }
    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }
    public BigDecimal getAssetCost() { return assetCost; }
    public void setAssetCost(BigDecimal assetCost) { this.assetCost = assetCost; }
    public UUID getAssetAccountId() { return assetAccountId; }
    public void setAssetAccountId(UUID assetAccountId) { this.assetAccountId = assetAccountId; }
    public String getAssetAccountCode() { return assetAccountCode; }
    public void setAssetAccountCode(String assetAccountCode) { this.assetAccountCode = assetAccountCode; }
    public String getAssetAccountName() { return assetAccountName; }
    public void setAssetAccountName(String assetAccountName) { this.assetAccountName = assetAccountName; }
    public List<EligibleTransactionOption> getEligibleVouchers() { return eligibleVouchers; }
    public void setEligibleVouchers(List<EligibleTransactionOption> eligibleVouchers) { this.eligibleVouchers = eligibleVouchers; }
    public List<EligibleTransactionOption> getEligibleJournalEntries() { return eligibleJournalEntries; }
    public void setEligibleJournalEntries(List<EligibleTransactionOption> eligibleJournalEntries) { this.eligibleJournalEntries = eligibleJournalEntries; }
    public List<FundingAccountOption> getFundingAccounts() { return fundingAccounts; }
    public void setFundingAccounts(List<FundingAccountOption> fundingAccounts) { this.fundingAccounts = fundingAccounts; }
}
