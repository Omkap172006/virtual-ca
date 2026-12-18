package com.virtualca.dto.hr;

import com.virtualca.model.hr.ExpenseAccountingStatus;
import com.virtualca.model.hr.ExpenseClaimStatus;

import java.math.BigDecimal;
import java.util.UUID;

public class ExpenseReconciliationMismatchRow {

    private UUID claimId;
    private String claimNumber;
    private ExpenseClaimStatus claimStatus;
    private ExpenseAccountingStatus accountingStatus;
    private BigDecimal claimTotal = BigDecimal.ZERO;
    private BigDecimal accruedAmount = BigDecimal.ZERO;
    private BigDecimal paidAmount = BigDecimal.ZERO;
    private BigDecimal outstandingAmount = BigDecimal.ZERO;
    private String issueType;
    private String issueDescription;

    public UUID getClaimId() { return claimId; }
    public void setClaimId(UUID claimId) { this.claimId = claimId; }
    public String getClaimNumber() { return claimNumber; }
    public void setClaimNumber(String claimNumber) { this.claimNumber = claimNumber; }
    public ExpenseClaimStatus getClaimStatus() { return claimStatus; }
    public void setClaimStatus(ExpenseClaimStatus claimStatus) { this.claimStatus = claimStatus; }
    public ExpenseAccountingStatus getAccountingStatus() { return accountingStatus; }
    public void setAccountingStatus(ExpenseAccountingStatus accountingStatus) { this.accountingStatus = accountingStatus; }
    public BigDecimal getClaimTotal() { return claimTotal; }
    public void setClaimTotal(BigDecimal claimTotal) { this.claimTotal = claimTotal; }
    public BigDecimal getAccruedAmount() { return accruedAmount; }
    public void setAccruedAmount(BigDecimal accruedAmount) { this.accruedAmount = accruedAmount; }
    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }
    public BigDecimal getOutstandingAmount() { return outstandingAmount; }
    public void setOutstandingAmount(BigDecimal outstandingAmount) { this.outstandingAmount = outstandingAmount; }
    public String getIssueType() { return issueType; }
    public void setIssueType(String issueType) { this.issueType = issueType; }
    public String getIssueDescription() { return issueDescription; }
    public void setIssueDescription(String issueDescription) { this.issueDescription = issueDescription; }
}
