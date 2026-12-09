package com.virtualca.dto.accounting.banking;

import com.virtualca.model.accounting.BankAdjustmentCategory;
import com.virtualca.model.accounting.BankAdjustmentStatus;
import com.virtualca.model.accounting.BankTransactionDirection;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public class BankAdjustmentResponse {
    private UUID id;
    private UUID bankAccountId;
    private String bankName;
    private String accountNumberMasked;
    private UUID bankStatementTransactionId;
    private UUID voucherId;
    private String voucherNumber;
    private UUID journalEntryId;
    private BankAdjustmentCategory category;
    private BankTransactionDirection direction;
    private UUID counterpartAccountId;
    private String counterpartAccountCode;
    private String counterpartAccountName;
    private LocalDate transactionDate;
    private BigDecimal amount;
    private String narration;
    private String referenceNumber;
    private BankAdjustmentStatus status;
    private UUID createdBy;
    private OffsetDateTime createdAt;
    private UUID reversedBy;
    private OffsetDateTime reversedAt;
    private String reversalReason;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getBankAccountId() { return bankAccountId; }
    public void setBankAccountId(UUID bankAccountId) { this.bankAccountId = bankAccountId; }
    public String getBankName() { return bankName; }
    public void setBankName(String bankName) { this.bankName = bankName; }
    public String getAccountNumberMasked() { return accountNumberMasked; }
    public void setAccountNumberMasked(String accountNumberMasked) { this.accountNumberMasked = accountNumberMasked; }
    public UUID getBankStatementTransactionId() { return bankStatementTransactionId; }
    public void setBankStatementTransactionId(UUID bankStatementTransactionId) { this.bankStatementTransactionId = bankStatementTransactionId; }
    public UUID getVoucherId() { return voucherId; }
    public void setVoucherId(UUID voucherId) { this.voucherId = voucherId; }
    public String getVoucherNumber() { return voucherNumber; }
    public void setVoucherNumber(String voucherNumber) { this.voucherNumber = voucherNumber; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public BankAdjustmentCategory getCategory() { return category; }
    public void setCategory(BankAdjustmentCategory category) { this.category = category; }
    public BankTransactionDirection getDirection() { return direction; }
    public void setDirection(BankTransactionDirection direction) { this.direction = direction; }
    public UUID getCounterpartAccountId() { return counterpartAccountId; }
    public void setCounterpartAccountId(UUID counterpartAccountId) { this.counterpartAccountId = counterpartAccountId; }
    public String getCounterpartAccountCode() { return counterpartAccountCode; }
    public void setCounterpartAccountCode(String counterpartAccountCode) { this.counterpartAccountCode = counterpartAccountCode; }
    public String getCounterpartAccountName() { return counterpartAccountName; }
    public void setCounterpartAccountName(String counterpartAccountName) { this.counterpartAccountName = counterpartAccountName; }
    public LocalDate getTransactionDate() { return transactionDate; }
    public void setTransactionDate(LocalDate transactionDate) { this.transactionDate = transactionDate; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getNarration() { return narration; }
    public void setNarration(String narration) { this.narration = narration; }
    public String getReferenceNumber() { return referenceNumber; }
    public void setReferenceNumber(String referenceNumber) { this.referenceNumber = referenceNumber; }
    public BankAdjustmentStatus getStatus() { return status; }
    public void setStatus(BankAdjustmentStatus status) { this.status = status; }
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
