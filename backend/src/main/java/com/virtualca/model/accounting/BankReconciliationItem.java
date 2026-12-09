package com.virtualca.model.accounting;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "bank_reconciliation_item")
public class BankReconciliationItem {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "reconciliation_id", nullable = false)
    private UUID reconciliationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "classification", nullable = false, length = 40)
    private BankReconciliationItemClassification classification;

    @Column(name = "bank_statement_transaction_id")
    private UUID bankStatementTransactionId;

    @Column(name = "journal_entry_id")
    private UUID journalEntryId;

    @Column(name = "journal_entry_line_id")
    private UUID journalEntryLineId;

    @Column(name = "item_date", nullable = false)
    private LocalDate itemDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", nullable = false, length = 10)
    private BankTransactionDirection direction;

    @Column(name = "original_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal originalAmount;

    @Column(name = "reconciled_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal reconciledAmount;

    @Column(name = "reference_number", length = 120)
    private String referenceNumber;

    @Column(name = "description", length = 500)
    private String description;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getReconciliationId() { return reconciliationId; }
    public void setReconciliationId(UUID reconciliationId) { this.reconciliationId = reconciliationId; }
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
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
