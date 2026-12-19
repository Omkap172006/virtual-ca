package com.virtualca.dto.accounting;

import java.math.BigDecimal;
import java.util.UUID;

public class JournalEntryLineResponse {

    private UUID id;
    private UUID accountId;
    private String accountCode;
    private String accountName;
    private int lineNumber;
    private BigDecimal debitAmount;
    private BigDecimal creditAmount;
    private String description;
    private UUID costCentreId;
    private String costCentreCode;
    private String costCentreName;
    private Boolean costCentreActive;

    public JournalEntryLineResponse() {}

    public JournalEntryLineResponse(UUID id, UUID accountId, String accountCode, String accountName,
                                    int lineNumber, BigDecimal debitAmount, BigDecimal creditAmount, String description) {
        this.id = id;
        this.accountId = accountId;
        this.accountCode = accountCode;
        this.accountName = accountName;
        this.lineNumber = lineNumber;
        this.debitAmount = debitAmount;
        this.creditAmount = creditAmount;
        this.description = description;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getAccountId() { return accountId; }
    public void setAccountId(UUID accountId) { this.accountId = accountId; }
    public String getAccountCode() { return accountCode; }
    public void setAccountCode(String accountCode) { this.accountCode = accountCode; }
    public String getAccountName() { return accountName; }
    public void setAccountName(String accountName) { this.accountName = accountName; }
    public int getLineNumber() { return lineNumber; }
    public void setLineNumber(int lineNumber) { this.lineNumber = lineNumber; }
    public BigDecimal getDebitAmount() { return debitAmount; }
    public void setDebitAmount(BigDecimal debitAmount) { this.debitAmount = debitAmount; }
    public BigDecimal getCreditAmount() { return creditAmount; }
    public void setCreditAmount(BigDecimal creditAmount) { this.creditAmount = creditAmount; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public UUID getCostCentreId() { return costCentreId; }
    public void setCostCentreId(UUID costCentreId) { this.costCentreId = costCentreId; }
    public String getCostCentreCode() { return costCentreCode; }
    public void setCostCentreCode(String costCentreCode) { this.costCentreCode = costCentreCode; }
    public String getCostCentreName() { return costCentreName; }
    public void setCostCentreName(String costCentreName) { this.costCentreName = costCentreName; }
    public Boolean getCostCentreActive() { return costCentreActive; }
    public void setCostCentreActive(Boolean costCentreActive) { this.costCentreActive = costCentreActive; }
}

