package com.virtualca.dto.accounting.banking;

import com.virtualca.model.accounting.BankReconciliationItemClassification;
import com.virtualca.model.accounting.BankTransactionDirection;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class BankReconciliationItemResponse {
    private UUID id;
    private BankReconciliationItemClassification classification;
    private UUID bankStatementTransactionId;
    private UUID journalEntryId;
    private UUID journalEntryLineId;
    private LocalDate itemDate;
    private BankTransactionDirection direction;
    private BigDecimal originalAmount;
    private BigDecimal reconciledAmount;
    private String referenceNumber;
    private String description;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public BankReconciliationItemClassification getClassification() { return classification; }
    public void setClassification(BankReconciliationItemClassification classification) { this.classification = classification; }
    public UUID getBankStatementTransactionId() { return bankStatementTransactionId; }
    public void setBankStatementTransactionId(UUID bankStatementTransactionId) { this.bankStatementTransactionId = bankStatementTransactionId; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public UUID getJournalEntryLineId() { return journalEntryLineId; }
    public void setJournalEntryLineId(UUID journalEntryLineId) { this.journalEntryLineId = journalEntryLineId; }
    public LocalDate getItemDate() { return itemDate; }
    public void setItemDate(LocalDate itemDate) { this.itemDate = itemDate; }
    public BankTransactionDirection getDirection() { return direction; }
    public void setDirection(BankTransactionDirection direction) { this.direction = direction; }
    public BigDecimal getOriginalAmount() { return originalAmount; }
    public void setOriginalAmount(BigDecimal originalAmount) { this.originalAmount = originalAmount; }
    public BigDecimal getReconciledAmount() { return reconciledAmount; }
    public void setReconciledAmount(BigDecimal reconciledAmount) { this.reconciledAmount = reconciledAmount; }
    public String getReferenceNumber() { return referenceNumber; }
    public void setReferenceNumber(String referenceNumber) { this.referenceNumber = referenceNumber; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
