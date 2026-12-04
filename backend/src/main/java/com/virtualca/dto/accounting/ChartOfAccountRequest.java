package com.virtualca.dto.accounting;

import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.NormalBalance;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public class ChartOfAccountRequest {

    @NotBlank(message = "Account code is required")
    @Size(max = 50)
    private String accountCode;

    @NotBlank(message = "Account name is required")
    @Size(max = 255)
    private String accountName;

    @NotNull(message = "Account type is required")
    private AccountType accountType;

    private String accountSubtype;
    private UUID parentAccountId;

    @Size(max = 500)
    private String description;

    private NormalBalance normalBalance;
    private BigDecimal openingBalance = BigDecimal.ZERO;

    public ChartOfAccountRequest() {}

    public ChartOfAccountRequest(String accountCode, String accountName, AccountType accountType,
                                 String accountSubtype, NormalBalance normalBalance, String description) {
        this.accountCode = accountCode;
        this.accountName = accountName;
        this.accountType = accountType;
        this.accountSubtype = accountSubtype;
        this.normalBalance = normalBalance;
        this.description = description;
    }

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
}

