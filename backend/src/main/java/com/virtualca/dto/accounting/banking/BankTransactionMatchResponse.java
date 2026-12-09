package com.virtualca.dto.accounting.banking;

import com.virtualca.model.accounting.BankMatchSource;
import com.virtualca.model.accounting.BankMatchStatus;
import com.virtualca.model.accounting.BankTransactionDirection;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public class BankTransactionMatchResponse {
    private UUID id;
    private UUID bankAccountId;
    private UUID bankStatementTransactionId;
    private LocalDate transactionDate;
    private String transactionDescription;
    private String transactionReference;
    private BankTransactionDirection transactionDirection;
    private BigDecimal transactionAmount;
    private UUID journalEntryId;
    private UUID journalEntryLineId;
    private String entryNumber;
    private LocalDate entryDate;
    private UUID voucherId;
    private String voucherNumber;
    private String voucherType;
    private String entryReference;
    private String bookLineDescription;
    private String bookSide;
    private BigDecimal bookLineAmount;
    private BigDecimal matchedAmount;
    private BankMatchStatus status;
    private BankMatchSource matchSource;
    private String notes;
    private UUID createdBy;
    private OffsetDateTime createdAt;
    private UUID reversedBy;
    private OffsetDateTime reversedAt;
    private String reversalReason;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getBankAccountId() { return bankAccountId; }
    public void setBankAccountId(UUID bankAccountId) { this.bankAccountId = bankAccountId; }
    public UUID getBankStatementTransactionId() { return bankStatementTransactionId; }
    public void setBankStatementTransactionId(UUID bankStatementTransactionId) { this.bankStatementTransactionId = bankStatementTransactionId; }
    public LocalDate getTransactionDate() { return transactionDate; }
    public void setTransactionDate(LocalDate transactionDate) { this.transactionDate = transactionDate; }
    public String getTransactionDescription() { return transactionDescription; }
    public void setTransactionDescription(String transactionDescription) { this.transactionDescription = transactionDescription; }
    public String getTransactionReference() { return transactionReference; }
    public void setTransactionReference(String transactionReference) { this.transactionReference = transactionReference; }
    public BankTransactionDirection getTransactionDirection() { return transactionDirection; }
    public void setTransactionDirection(BankTransactionDirection transactionDirection) { this.transactionDirection = transactionDirection; }
    public BigDecimal getTransactionAmount() { return transactionAmount; }
    public void setTransactionAmount(BigDecimal transactionAmount) { this.transactionAmount = transactionAmount; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public UUID getJournalEntryLineId() { return journalEntryLineId; }
    public void setJournalEntryLineId(UUID journalEntryLineId) { this.journalEntryLineId = journalEntryLineId; }
    public String getEntryNumber() { return entryNumber; }
    public void setEntryNumber(String entryNumber) { this.entryNumber = entryNumber; }
    public LocalDate getEntryDate() { return entryDate; }
    public void setEntryDate(LocalDate entryDate) { this.entryDate = entryDate; }
    public UUID getVoucherId() { return voucherId; }
    public void setVoucherId(UUID voucherId) { this.voucherId = voucherId; }
    public String getVoucherNumber() { return voucherNumber; }
    public void setVoucherNumber(String voucherNumber) { this.voucherNumber = voucherNumber; }
    public String getVoucherType() { return voucherType; }
    public void setVoucherType(String voucherType) { this.voucherType = voucherType; }
    public String getEntryReference() { return entryReference; }
    public void setEntryReference(String entryReference) { this.entryReference = entryReference; }
    public String getBookLineDescription() { return bookLineDescription; }
    public void setBookLineDescription(String bookLineDescription) { this.bookLineDescription = bookLineDescription; }
    public String getBookSide() { return bookSide; }
    public void setBookSide(String bookSide) { this.bookSide = bookSide; }
    public BigDecimal getBookLineAmount() { return bookLineAmount; }
    public void setBookLineAmount(BigDecimal bookLineAmount) { this.bookLineAmount = bookLineAmount; }
    public BigDecimal getMatchedAmount() { return matchedAmount; }
    public void setMatchedAmount(BigDecimal matchedAmount) { this.matchedAmount = matchedAmount; }
    public BankMatchStatus getStatus() { return status; }
    public void setStatus(BankMatchStatus status) { this.status = status; }
    public BankMatchSource getMatchSource() { return matchSource; }
    public void setMatchSource(BankMatchSource matchSource) { this.matchSource = matchSource; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public UUID getReversedBy() { return reversedBy; }
    public void setReversedBy(UUID reversedBy) { this.reversedBy = reversedBy; }
    public OffsetDateTime getReversedAt() { return reversedAt; }
    public void setReversedAt(OffsetDateTime reversedAt) { this.reversedAt = reversedAt; }
    public String getReversalReason() { return reversalReason; }
    public void setReversalReason(String reversalReason) { this.reversalReason = reversalReason; }
}
