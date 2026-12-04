package com.virtualca.dto.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class PartyTransactionItem {

    private UUID id;
    private LocalDate entryDate;
    private String entryNumber;
    private UUID journalEntryId;
    private UUID voucherId;
    private String voucherNumber;
    private String voucherType;
    private String referenceNumber;
    private String description;
    private BigDecimal debitAmount = BigDecimal.ZERO;
    private BigDecimal creditAmount = BigDecimal.ZERO;
    private BigDecimal runningBalance = BigDecimal.ZERO;

    public PartyTransactionItem() {}

    public PartyTransactionItem(UUID id, LocalDate entryDate, String entryNumber, UUID journalEntryId,
                                UUID voucherId, String voucherNumber, String voucherType, String referenceNumber,
                                String description, BigDecimal debitAmount, BigDecimal creditAmount,
                                BigDecimal runningBalance) {
        this.id = id;
        this.entryDate = entryDate;
        this.entryNumber = entryNumber;
        this.journalEntryId = journalEntryId;
        this.voucherId = voucherId;
        this.voucherNumber = voucherNumber;
        this.voucherType = voucherType;
        this.referenceNumber = referenceNumber;
        this.description = description;
        this.debitAmount = debitAmount != null ? debitAmount : BigDecimal.ZERO;
        this.creditAmount = creditAmount != null ? creditAmount : BigDecimal.ZERO;
        this.runningBalance = runningBalance != null ? runningBalance : BigDecimal.ZERO;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public LocalDate getEntryDate() { return entryDate; }
    public void setEntryDate(LocalDate entryDate) { this.entryDate = entryDate; }
    public String getEntryNumber() { return entryNumber; }
    public void setEntryNumber(String entryNumber) { this.entryNumber = entryNumber; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public UUID getVoucherId() { return voucherId; }
    public void setVoucherId(UUID voucherId) { this.voucherId = voucherId; }
    public String getVoucherNumber() { return voucherNumber; }
    public void setVoucherNumber(String voucherNumber) { this.voucherNumber = voucherNumber; }
    public String getVoucherType() { return voucherType; }
    public void setVoucherType(String voucherType) { this.voucherType = voucherType; }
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

