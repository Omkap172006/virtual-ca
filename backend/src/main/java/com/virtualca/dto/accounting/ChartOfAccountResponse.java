package com.virtualca.dto.accounting;

import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.NormalBalance;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public class ChartOfAccountResponse {

    private UUID id;
    private UUID organizationId;
    private String accountCode;
    private String accountName;
    private AccountType accountType;
    private String accountSubtype;
    private UUID parentAccountId;
    private String description;
    private NormalBalance normalBalance;
    private BigDecimal openingBalance;
    private BigDecimal currentBalance;
    private boolean isActive;
    private boolean isSystemAccount;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public ChartOfAccountResponse() {}

    public ChartOfAccountResponse(UUID id, UUID organizationId, String accountCode, String accountName,
                                  AccountType accountType, String accountSubtype, UUID parentAccountId,
                                  String description, NormalBalance normalBalance, BigDecimal openingBalance,
                                  BigDecimal currentBalance, boolean isActive, boolean isSystemAccount,
                                  OffsetDateTime createdAt, OffsetDateTime updatedAt) {
        this.id = id;
        this.organizationId = organizationId;
        this.accountCode = accountCode;
        this.accountName = accountName;
        this.accountType = accountType;
        this.accountSubtype = accountSubtype;
        this.parentAccountId = parentAccountId;
        this.description = description;
        this.normalBalance = normalBalance;
        this.openingBalance = openingBalance;
        this.currentBalance = currentBalance;
        this.isActive = isActive;
        this.isSystemAccount = isSystemAccount;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public String getAccountCode() { return accountCode; }
    public void setAccountCode(String accountCode) { this.accountCode = accountCode; }
    public String getAccountName() { return accountName; }
    public void setAccountName(String accountName) { this.accountName = accountName; }
    public AccountType getAccountType() { return accountType; }
    public void setAccountType(AccountType accountType) { this.accountType = accountType; }
    public String getAccountSubtype() { return accountSubtype; }
    public void setAccountSubtype(String accountSubtype) { this.accountSubtype = accountSubtype; }
    public UUID getParentAccountId() { return parentAccountId; }
    public void setParentAccountId(UUID parentAccountId) { this.parentAccountId = parentAccountId; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public NormalBalance getNormalBalance() { return normalBalance; }
    public void setNormalBalance(NormalBalance normalBalance) { this.normalBalance = normalBalance; }
    public BigDecimal getOpeningBalance() { return openingBalance; }
    public void setOpeningBalance(BigDecimal openingBalance) { this.openingBalance = openingBalance; }
    public BigDecimal getCurrentBalance() { return currentBalance; }
    public void setCurrentBalance(BigDecimal currentBalance) { this.currentBalance = currentBalance; }
    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { isActive = active; }
    public boolean isSystemAccount() { return isSystemAccount; }
    public void setSystemAccount(boolean systemAccount) { isSystemAccount = systemAccount; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}

