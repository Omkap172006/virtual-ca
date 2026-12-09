package com.virtualca.model.accounting;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "bank_adjustment")
public class BankAdjustment {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "bank_account_id", nullable = false)
    private UUID bankAccountId;

    @Column(name = "bank_statement_transaction_id")
    private UUID bankStatementTransactionId;

    @Column(name = "voucher_id", nullable = false)
    private UUID voucherId;

    @Column(name = "journal_entry_id", nullable = false)
    private UUID journalEntryId;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 30)
    private BankAdjustmentCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", nullable = false, length = 10)
    private BankTransactionDirection direction;

    @Column(name = "counterpart_account_id", nullable = false)
    private UUID counterpartAccountId;

    @Column(name = "transaction_date", nullable = false)
    private LocalDate transactionDate;

    @Column(name = "amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "narration", nullable = false, length = 500)
    private String narration;

    @Column(name = "reference_number", length = 120)
    private String referenceNumber;

    @Column(name = "idempotency_key", length = 120)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private BankAdjustmentStatus status = BankAdjustmentStatus.POSTED;

    @Column(name = "created_by")
    private UUID createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "reversed_by")
    private UUID reversedBy;

    @Column(name = "reversed_at")
    private OffsetDateTime reversedAt;

    @Column(name = "reversal_reason", length = 500)
    private String reversalReason;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getBankAccountId() { return bankAccountId; }
    public void setBankAccountId(UUID bankAccountId) { this.bankAccountId = bankAccountId; }
    public UUID getBankStatementTransactionId() { return bankStatementTransactionId; }
    public void setBankStatementTransactionId(UUID bankStatementTransactionId) { this.bankStatementTransactionId = bankStatementTransactionId; }
    public UUID getVoucherId() { return voucherId; }
    public void setVoucherId(UUID voucherId) { this.voucherId = voucherId; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public BankAdjustmentCategory getCategory() { return category; }
    public void setCategory(BankAdjustmentCategory category) { this.category = category; }
    public BankTransactionDirection getDirection() { return direction; }
    public void setDirection(BankTransactionDirection direction) { this.direction = direction; }
    public UUID getCounterpartAccountId() { return counterpartAccountId; }
    public void setCounterpartAccountId(UUID counterpartAccountId) { this.counterpartAccountId = counterpartAccountId; }
    public LocalDate getTransactionDate() { return transactionDate; }
    public void setTransactionDate(LocalDate transactionDate) { this.transactionDate = transactionDate; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getNarration() { return narration; }
    public void setNarration(String narration) { this.narration = narration; }
    public String getReferenceNumber() { return referenceNumber; }
    public void setReferenceNumber(String referenceNumber) { this.referenceNumber = referenceNumber; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public BankAdjustmentStatus getStatus() { return status; }
    public void setStatus(BankAdjustmentStatus status) { this.status = status; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public UUID getReversedBy() { return reversedBy; }
    public void setReversedBy(UUID reversedBy) { this.reversedBy = reversedBy; }
    public OffsetDateTime getReversedAt() { return reversedAt; }
    public void setReversedAt(OffsetDateTime reversedAt) { this.reversedAt = reversedAt; }
    public String getReversalReason() { return reversalReason; }
    public void setReversalReason(String reversalReason) { this.reversalReason = reversalReason; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}
