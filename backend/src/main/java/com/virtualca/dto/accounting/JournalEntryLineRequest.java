package com.virtualca.dto.accounting;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public class JournalEntryLineRequest {

    @NotNull(message = "Account ID is required")
    private UUID accountId;

    private BigDecimal debitAmount = BigDecimal.ZERO;
    private BigDecimal creditAmount = BigDecimal.ZERO;

    @Size(max = 500)
    private String description;

    private UUID costCentreId;

    public JournalEntryLineRequest() {}

    public JournalEntryLineRequest(UUID accountId, BigDecimal debitAmount, BigDecimal creditAmount, String description) {
        this.accountId = accountId;
        this.debitAmount = debitAmount != null ? debitAmount : BigDecimal.ZERO;
        this.creditAmount = creditAmount != null ? creditAmount : BigDecimal.ZERO;
        this.description = description;
    }

    public UUID getAccountId() { return accountId; }
    public void setAccountId(UUID accountId) { this.accountId = accountId; }
    public BigDecimal getDebitAmount() { return debitAmount; }
    public void setDebitAmount(BigDecimal debitAmount) { this.debitAmount = debitAmount; }
    public BigDecimal getCreditAmount() { return creditAmount; }
    public void setCreditAmount(BigDecimal creditAmount) { this.creditAmount = creditAmount; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public UUID getCostCentreId() { return costCentreId; }
    public void setCostCentreId(UUID costCentreId) { this.costCentreId = costCentreId; }
}

