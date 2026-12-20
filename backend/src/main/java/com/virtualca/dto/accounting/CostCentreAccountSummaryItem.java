package com.virtualca.dto.accounting;

import java.math.BigDecimal;
import java.util.UUID;

public class CostCentreAccountSummaryItem {

    private UUID costCentreId;
    private String costCentreCode;
    private String costCentreName;
    private boolean unallocated;
    private boolean costCentreActive;
    private UUID accountId;
    private String accountCode;
    private String accountName;
    private String accountType;
    private BigDecimal debitTotal;
    private BigDecimal creditTotal;
    private BigDecimal netBalance;

    public UUID getCostCentreId() { return costCentreId; }
    public void setCostCentreId(UUID costCentreId) { this.costCentreId = costCentreId; }
    public String getCostCentreCode() { return costCentreCode; }
    public void setCostCentreCode(String costCentreCode) { this.costCentreCode = costCentreCode; }
    public String getCostCentreName() { return costCentreName; }
    public void setCostCentreName(String costCentreName) { this.costCentreName = costCentreName; }
    public boolean isUnallocated() { return unallocated; }
    public void setUnallocated(boolean unallocated) { this.unallocated = unallocated; }
    public boolean isCostCentreActive() { return costCentreActive; }
    public void setCostCentreActive(boolean costCentreActive) { this.costCentreActive = costCentreActive; }
    public UUID getAccountId() { return accountId; }
    public void setAccountId(UUID accountId) { this.accountId = accountId; }
    public String getAccountCode() { return accountCode; }
    public void setAccountCode(String accountCode) { this.accountCode = accountCode; }
    public String getAccountName() { return accountName; }
    public void setAccountName(String accountName) { this.accountName = accountName; }
    public String getAccountType() { return accountType; }
    public void setAccountType(String accountType) { this.accountType = accountType; }
    public BigDecimal getDebitTotal() { return debitTotal; }
    public void setDebitTotal(BigDecimal debitTotal) { this.debitTotal = debitTotal; }
    public BigDecimal getCreditTotal() { return creditTotal; }
    public void setCreditTotal(BigDecimal creditTotal) { this.creditTotal = creditTotal; }
    public BigDecimal getNetBalance() { return netBalance; }
    public void setNetBalance(BigDecimal netBalance) { this.netBalance = netBalance; }
}
