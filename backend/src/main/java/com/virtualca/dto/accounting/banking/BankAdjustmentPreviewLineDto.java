package com.virtualca.dto.accounting.banking;

import java.math.BigDecimal;
import java.util.UUID;

public class BankAdjustmentPreviewLineDto {
    private UUID accountId;
    private String accountCode;
    private String accountName;
    private BigDecimal debitAmount;
    private BigDecimal creditAmount;
    private String description;

    public BankAdjustmentPreviewLineDto() {}

    public BankAdjustmentPreviewLineDto(UUID accountId, String accountCode, String accountName,
                                        BigDecimal debitAmount, BigDecimal creditAmount, String description) {
        this.accountId = accountId;
        this.accountCode = accountCode;
        this.accountName = accountName;
        this.debitAmount = debitAmount;
        this.creditAmount = creditAmount;
        this.description = description;
    }

    public UUID getAccountId() { return accountId; }
    public void setAccountId(UUID accountId) { this.accountId = accountId; }
    public String getAccountCode() { return accountCode; }
    public void setAccountCode(String accountCode) { this.accountCode = accountCode; }
    public String getAccountName() { return accountName; }
    public void setAccountName(String accountName) { this.accountName = accountName; }
    public BigDecimal getDebitAmount() { return debitAmount; }
    public void setDebitAmount(BigDecimal debitAmount) { this.debitAmount = debitAmount; }
    public BigDecimal getCreditAmount() { return creditAmount; }
    public void setCreditAmount(BigDecimal creditAmount) { this.creditAmount = creditAmount; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
