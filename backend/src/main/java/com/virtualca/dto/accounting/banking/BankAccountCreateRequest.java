package com.virtualca.dto.accounting.banking;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.virtualca.model.accounting.BankAccountType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class BankAccountCreateRequest {

    @NotNull(message = "Ledger account ID is required")
    private UUID ledgerAccountId;

    @NotBlank(message = "Account holder name is required")
    @Size(max = 255)
    private String accountHolderName;

    @NotBlank(message = "Bank name is required")
    @Size(max = 255)
    private String bankName;

    @Size(max = 255)
    private String branchName;

    @NotBlank(message = "Account number is required")
    @Size(min = 4, max = 32, message = "Account number must be between 4 and 32 characters")
    private String accountNumber;

    @Size(max = 11)
    private String ifscCode;

    private BankAccountType accountType = BankAccountType.CURRENT;

    @Size(max = 10)
    private String currency = "INR";

    private BigDecimal openingBalance = BigDecimal.ZERO;

    private LocalDate openingBalanceDate;

    @JsonProperty("isDefault")
    private boolean isDefault = false;

    public UUID getLedgerAccountId() { return ledgerAccountId; }
    public void setLedgerAccountId(UUID ledgerAccountId) { this.ledgerAccountId = ledgerAccountId; }
    public String getAccountHolderName() { return accountHolderName; }
    public void setAccountHolderName(String accountHolderName) { this.accountHolderName = accountHolderName; }
    public String getBankName() { return bankName; }
    public void setBankName(String bankName) { this.bankName = bankName; }
    public String getBranchName() { return branchName; }
    public void setBranchName(String branchName) { this.branchName = branchName; }
    public String getAccountNumber() { return accountNumber; }
    public void setAccountNumber(String accountNumber) { this.accountNumber = accountNumber; }
    public String getIfscCode() { return ifscCode; }
    public void setIfscCode(String ifscCode) { this.ifscCode = ifscCode; }
    public BankAccountType getAccountType() { return accountType; }
    public void setAccountType(BankAccountType accountType) { this.accountType = accountType; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public BigDecimal getOpeningBalance() { return openingBalance; }
    public void setOpeningBalance(BigDecimal openingBalance) { this.openingBalance = openingBalance; }
    public LocalDate getOpeningBalanceDate() { return openingBalanceDate; }
    public void setOpeningBalanceDate(LocalDate openingBalanceDate) { this.openingBalanceDate = openingBalanceDate; }
    @JsonProperty("isDefault")
    public boolean isDefault() { return isDefault; }
    @JsonProperty("isDefault")
    public void setDefault(boolean aDefault) { isDefault = aDefault; }
}
