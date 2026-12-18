package com.virtualca.dto.hr;

import com.virtualca.model.hr.ExpenseAccountingStatus;
import com.virtualca.model.hr.ExpenseClaimStatus;

import java.math.BigDecimal;
import java.util.UUID;

public class ExpenseReconciliationSummaryResponse {

    private UUID expenseClaimId;
    private String claimNumber;
    private ExpenseClaimStatus claimStatus;
    private ExpenseAccountingStatus accountingStatus;
    private BigDecimal accruedAmount;
    private BigDecimal totalPaidAmount;
    private BigDecimal outstandingPayable;

    public UUID getExpenseClaimId() { return expenseClaimId; }
    public void setExpenseClaimId(UUID expenseClaimId) { this.expenseClaimId = expenseClaimId; }
    public String getClaimNumber() { return claimNumber; }
    public void setClaimNumber(String claimNumber) { this.claimNumber = claimNumber; }
    public ExpenseClaimStatus getClaimStatus() { return claimStatus; }
    public void setClaimStatus(ExpenseClaimStatus claimStatus) { this.claimStatus = claimStatus; }
    public ExpenseAccountingStatus getAccountingStatus() { return accountingStatus; }
    public void setAccountingStatus(ExpenseAccountingStatus accountingStatus) { this.accountingStatus = accountingStatus; }
    public BigDecimal getAccruedAmount() { return accruedAmount; }
    public void setAccruedAmount(BigDecimal accruedAmount) { this.accruedAmount = accruedAmount; }
    public BigDecimal getTotalPaidAmount() { return totalPaidAmount; }
    public void setTotalPaidAmount(BigDecimal totalPaidAmount) { this.totalPaidAmount = totalPaidAmount; }
    public BigDecimal getOutstandingPayable() { return outstandingPayable; }
    public void setOutstandingPayable(BigDecimal outstandingPayable) { this.outstandingPayable = outstandingPayable; }
}
