package com.virtualca.model.accounting;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "chart_of_accounts", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"organization_id", "account_code"})
})
public class ChartOfAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "account_code", nullable = false, length = 50)
    private String accountCode;

    @Column(name = "account_name", nullable = false)
    private String accountName;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_type", nullable = false, length = 50)
    private AccountType accountType;

    @Column(name = "account_subtype", length = 100)
    private String accountSubtype;

    @Column(name = "parent_account_id")
    private UUID parentAccountId;

    @Column(length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "normal_balance", nullable = false, length = 10)
    private NormalBalance normalBalance;

    @Column(name = "opening_balance", nullable = false, precision = 19, scale = 4)
    private BigDecimal openingBalance = BigDecimal.ZERO;

    @Column(name = "current_balance", nullable = false, precision = 19, scale = 4)
    private BigDecimal currentBalance = BigDecimal.ZERO;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "is_system_account", nullable = false)
    private boolean isSystemAccount = false;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    public ChartOfAccount() {}

    public ChartOfAccount(UUID id, UUID organizationId, String accountCode, String accountName,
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
        this.openingBalance = openingBalance != null ? openingBalance : BigDecimal.ZERO;
        this.currentBalance = currentBalance != null ? currentBalance : BigDecimal.ZERO;
        this.isActive = isActive;
        this.isSystemAccount = isSystemAccount;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private UUID id;
        private UUID organizationId;
        private String accountCode;
        private String accountName;
        private AccountType accountType;
        private String accountSubtype;
        private UUID parentAccountId;
        private String description;
        private NormalBalance normalBalance;
        private BigDecimal openingBalance = BigDecimal.ZERO;
        private BigDecimal currentBalance = BigDecimal.ZERO;
        private boolean isActive = true;
        private boolean isSystemAccount = false;
        private OffsetDateTime createdAt;
        private OffsetDateTime updatedAt;

        public Builder id(UUID id) { this.id = id; return this; }
        public Builder organizationId(UUID organizationId) { this.organizationId = organizationId; return this; }
        public Builder accountCode(String accountCode) { this.accountCode = accountCode; return this; }
        public Builder accountName(String accountName) { this.accountName = accountName; return this; }
        public Builder accountType(AccountType accountType) { this.accountType = accountType; return this; }
        public Builder accountSubtype(String accountSubtype) { this.accountSubtype = accountSubtype; return this; }
        public Builder parentAccountId(UUID parentAccountId) { this.parentAccountId = parentAccountId; return this; }
        public Builder description(String description) { this.description = description; return this; }
        public Builder normalBalance(NormalBalance normalBalance) { this.normalBalance = normalBalance; return this; }
        public Builder openingBalance(BigDecimal openingBalance) { this.openingBalance = openingBalance; return this; }
        public Builder currentBalance(BigDecimal currentBalance) { this.currentBalance = currentBalance; return this; }
        public Builder isActive(boolean isActive) { this.isActive = isActive; return this; }
        public Builder isSystemAccount(boolean isSystemAccount) { this.isSystemAccount = isSystemAccount; return this; }
        public Builder createdAt(OffsetDateTime createdAt) { this.createdAt = createdAt; return this; }
        public Builder updatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; return this; }

        public ChartOfAccount build() {
            return new ChartOfAccount(id, organizationId, accountCode, accountName, accountType, accountSubtype,
                    parentAccountId, description, normalBalance, openingBalance, currentBalance, isActive, isSystemAccount, createdAt, updatedAt);
        }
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

