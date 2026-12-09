package com.virtualca.model.accounting;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "bank_reconciliation")
public class BankReconciliation {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "bank_account_id", nullable = false)
    private UUID bankAccountId;

    @Column(name = "as_of_date", nullable = false)
    private LocalDate asOfDate;

    @Column(name = "statement_opening_balance", precision = 19, scale = 4)
    private BigDecimal statementOpeningBalance;

    @Column(name = "statement_closing_balance", nullable = false, precision = 19, scale = 4)
    private BigDecimal statementClosingBalance;

    @Column(name = "book_balance", nullable = false, precision = 19, scale = 4)
    private BigDecimal bookBalance;

    @Column(name = "deposits_in_transit", nullable = false, precision = 19, scale = 4)
    private BigDecimal depositsInTransit = BigDecimal.ZERO;

    @Column(name = "outstanding_payments", nullable = false, precision = 19, scale = 4)
    private BigDecimal outstandingPayments = BigDecimal.ZERO;

    @Column(name = "unrecorded_statement_credits", nullable = false, precision = 19, scale = 4)
    private BigDecimal unrecordedStatementCredits = BigDecimal.ZERO;

    @Column(name = "unrecorded_statement_debits", nullable = false, precision = 19, scale = 4)
    private BigDecimal unrecordedStatementDebits = BigDecimal.ZERO;

    @Column(name = "adjusted_statement_balance", nullable = false, precision = 19, scale = 4)
    private BigDecimal adjustedStatementBalance;

    @Column(name = "adjusted_book_balance", nullable = false, precision = 19, scale = 4)
    private BigDecimal adjustedBookBalance;

    @Column(name = "difference_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal differenceAmount;

    @Column(name = "matched_amount_total", nullable = false, precision = 19, scale = 4)
    private BigDecimal matchedAmountTotal = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private BankReconciliationStatus status = BankReconciliationStatus.DRAFT;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "discrepancy_reason", length = 500)
    private String discrepancyReason;

    @Column(name = "snapshot_fingerprint", nullable = false, length = 64)
    private String snapshotFingerprint;

    @Column(name = "created_by")
    private UUID createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "finalized_by")
    private UUID finalizedBy;

    @Column(name = "finalized_at")
    private OffsetDateTime finalizedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getBankAccountId() { return bankAccountId; }
    public void setBankAccountId(UUID bankAccountId) { this.bankAccountId = bankAccountId; }
    public LocalDate getAsOfDate() { return asOfDate; }
    public void setAsOfDate(LocalDate asOfDate) { this.asOfDate = asOfDate; }
    public BigDecimal getStatementOpeningBalance() { return statementOpeningBalance; }
    public void setStatementOpeningBalance(BigDecimal statementOpeningBalance) { this.statementOpeningBalance = statementOpeningBalance; }
    public BigDecimal getStatementClosingBalance() { return statementClosingBalance; }
    public void setStatementClosingBalance(BigDecimal statementClosingBalance) { this.statementClosingBalance = statementClosingBalance; }
    public BigDecimal getBookBalance() { return bookBalance; }
    public void setBookBalance(BigDecimal bookBalance) { this.bookBalance = bookBalance; }
    public BigDecimal getDepositsInTransit() { return depositsInTransit; }
    public void setDepositsInTransit(BigDecimal depositsInTransit) { this.depositsInTransit = depositsInTransit; }
    public BigDecimal getOutstandingPayments() { return outstandingPayments; }
    public void setOutstandingPayments(BigDecimal outstandingPayments) { this.outstandingPayments = outstandingPayments; }
    public BigDecimal getUnrecordedStatementCredits() { return unrecordedStatementCredits; }
    public void setUnrecordedStatementCredits(BigDecimal unrecordedStatementCredits) { this.unrecordedStatementCredits = unrecordedStatementCredits; }
    public BigDecimal getUnrecordedStatementDebits() { return unrecordedStatementDebits; }
    public void setUnrecordedStatementDebits(BigDecimal unrecordedStatementDebits) { this.unrecordedStatementDebits = unrecordedStatementDebits; }
    public BigDecimal getAdjustedStatementBalance() { return adjustedStatementBalance; }
    public void setAdjustedStatementBalance(BigDecimal adjustedStatementBalance) { this.adjustedStatementBalance = adjustedStatementBalance; }
    public BigDecimal getAdjustedBookBalance() { return adjustedBookBalance; }
    public void setAdjustedBookBalance(BigDecimal adjustedBookBalance) { this.adjustedBookBalance = adjustedBookBalance; }
    public BigDecimal getDifferenceAmount() { return differenceAmount; }
    public void setDifferenceAmount(BigDecimal differenceAmount) { this.differenceAmount = differenceAmount; }
    public BigDecimal getMatchedAmountTotal() { return matchedAmountTotal; }
    public void setMatchedAmountTotal(BigDecimal matchedAmountTotal) { this.matchedAmountTotal = matchedAmountTotal; }
    public BankReconciliationStatus getStatus() { return status; }
    public void setStatus(BankReconciliationStatus status) { this.status = status; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public String getDiscrepancyReason() { return discrepancyReason; }
    public void setDiscrepancyReason(String discrepancyReason) { this.discrepancyReason = discrepancyReason; }
    public String getSnapshotFingerprint() { return snapshotFingerprint; }
    public void setSnapshotFingerprint(String snapshotFingerprint) { this.snapshotFingerprint = snapshotFingerprint; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public UUID getFinalizedBy() { return finalizedBy; }
    public void setFinalizedBy(UUID finalizedBy) { this.finalizedBy = finalizedBy; }
    public OffsetDateTime getFinalizedAt() { return finalizedAt; }
    public void setFinalizedAt(OffsetDateTime finalizedAt) { this.finalizedAt = finalizedAt; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}
