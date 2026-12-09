package com.virtualca.dto.accounting.banking;

import com.virtualca.model.accounting.BankAdjustmentCategory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class BankAdjustmentCreateRequest {
    private BankAdjustmentCategory category;
    private UUID counterpartAccountId;
    private LocalDate transactionDate;
    private BigDecimal amount;
    private String narration;
    private String referenceNumber;
    private String idempotencyKey;

    public BankAdjustmentCategory getCategory() { return category; }
    public void setCategory(BankAdjustmentCategory category) { this.category = category; }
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
}
