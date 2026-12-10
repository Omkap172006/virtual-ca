package com.virtualca.dto.accounting.fixedassets;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class FixedAssetMovementReportItem {

    private String movementType;
    private LocalDate transactionDate;
    private UUID assetId;
    private String assetCode;
    private String assetName;
    private BigDecimal amount;
    private String status;
    private UUID journalEntryId;
    private String journalEntryNumber;
    private String description;

    public String getMovementType() { return movementType; }
    public void setMovementType(String movementType) { this.movementType = movementType; }
    public LocalDate getTransactionDate() { return transactionDate; }
    public void setTransactionDate(LocalDate transactionDate) { this.transactionDate = transactionDate; }
    public UUID getAssetId() { return assetId; }
    public void setAssetId(UUID assetId) { this.assetId = assetId; }
    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String assetCode) { this.assetCode = assetCode; }
    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public String getJournalEntryNumber() { return journalEntryNumber; }
    public void setJournalEntryNumber(String journalEntryNumber) { this.journalEntryNumber = journalEntryNumber; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
