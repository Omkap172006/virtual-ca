package com.virtualca.dto.accounting;

import java.math.BigDecimal;
import java.util.UUID;

public class AccountBalanceSummary {

    private UUID accountId;
    private String accountCode;
    private String accountName;
    private String accountType;
    private BigDecimal currentBalance = BigDecimal.ZERO;

    public AccountBalanceSummary() {}

    public AccountBalanceSummary(UUID accountId, String accountCode, String accountName, String accountType, BigDecimal currentBalance) {
        this.accountId = accountId;
        this.accountCode = accountCode;
        this.accountName = accountName;
        this.accountType = accountType;
        this.currentBalance = currentBalance != null ? currentBalance : BigDecimal.ZERO;
    }

    public UUID getAccountId() { return accountId; }
    public void setAccountId(UUID accountId) { this.accountId = accountId; }
    public String getAccountCode() { return accountCode; }
    public void setAccountCode(String accountCode) { this.accountCode = accountCode; }
    public String getAccountName() { return accountName; }
    public void setAccountName(String accountName) { this.accountName = accountName; }
    public String getAccountType() { return accountType; }
    public void setAccountType(String accountType) { this.accountType = accountType; }
    public BigDecimal getCurrentBalance() { return currentBalance; }
    public void setCurrentBalance(BigDecimal currentBalance) { this.currentBalance = currentBalance; }
}

