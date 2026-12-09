package com.virtualca.dto.accounting.banking;

import com.virtualca.model.accounting.BankTransactionDirection;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class BookEntryCandidateResponse {
    private UUID journalEntryId;
    private UUID journalEntryLineId;
    private String entryNumber;
    private LocalDate entryDate;
    private String referenceNumber;
    private String description;
    private UUID voucherId;
    private String voucherNumber;
    private String voucherType;
    private String bookSide;
    private BankTransactionDirection expectedStatementDirection;
    private BigDecimal lineAmount;
    private BigDecimal matchedAmount;
    private BigDecimal unmatchedAmount;

    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public UUID getJournalEntryLineId() { return journalEntryLineId; }
    public void setJournalEntryLineId(UUID journalEntryLineId) { this.journalEntryLineId = journalEntryLineId; }
    public String getEntryNumber() { return entryNumber; }
    public void setEntryNumber(String entryNumber) { this.entryNumber = entryNumber; }
    public LocalDate getEntryDate() { return entryDate; }
    public void setEntryDate(LocalDate entryDate) { this.entryDate = entryDate; }
    public String getReferenceNumber() { return referenceNumber; }
    public void setReferenceNumber(String referenceNumber) { this.referenceNumber = referenceNumber; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public UUID getVoucherId() { return voucherId; }
    public void setVoucherId(UUID voucherId) { this.voucherId = voucherId; }
    public String getVoucherNumber() { return voucherNumber; }
    public void setVoucherNumber(String voucherNumber) { this.voucherNumber = voucherNumber; }
    public String getVoucherType() { return voucherType; }
    public void setVoucherType(String voucherType) { this.voucherType = voucherType; }
    public String getBookSide() { return bookSide; }
    public void setBookSide(String bookSide) { this.bookSide = bookSide; }
    public BankTransactionDirection getExpectedStatementDirection() { return expectedStatementDirection; }
    public void setExpectedStatementDirection(BankTransactionDirection expectedStatementDirection) { this.expectedStatementDirection = expectedStatementDirection; }
    public BigDecimal getLineAmount() { return lineAmount; }
    public void setLineAmount(BigDecimal lineAmount) { this.lineAmount = lineAmount; }
    public BigDecimal getMatchedAmount() { return matchedAmount; }
    public void setMatchedAmount(BigDecimal matchedAmount) { this.matchedAmount = matchedAmount; }
    public BigDecimal getUnmatchedAmount() { return unmatchedAmount; }
    public void setUnmatchedAmount(BigDecimal unmatchedAmount) { this.unmatchedAmount = unmatchedAmount; }
}
