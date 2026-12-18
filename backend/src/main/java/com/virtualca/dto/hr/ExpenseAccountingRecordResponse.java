package com.virtualca.dto.hr;

import com.virtualca.model.hr.ExpenseAccountingStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public class ExpenseAccountingRecordResponse {

    private UUID id;
    private UUID organizationId;
    private UUID expenseClaimId;
    private String claimNumber;
    private UUID employeeId;
    private String employeeCode;
    private String employeeName;
    private UUID journalEntryId;
    private String journalEntryNumber;
    private UUID accountingPeriodId;
    private LocalDate postingDate;
    private UUID payableAccountId;
    private String payableAccountCode;
    private String payableAccountName;
    private BigDecimal accruedAmount;
    private ExpenseAccountingStatus accountingStatus;
    private UUID postedBy;
    private OffsetDateTime postedAt;
    private UUID reversalJournalEntryId;
    private String reversalJournalEntryNumber;
    private UUID reversedBy;
    private OffsetDateTime reversedAt;
    private String reversalReason;
    private BigDecimal paidAmount;
    private BigDecimal outstandingAmount;
    private boolean canReverse;
    private long version;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getExpenseClaimId() { return expenseClaimId; }
    public void setExpenseClaimId(UUID expenseClaimId) { this.expenseClaimId = expenseClaimId; }
    public String getClaimNumber() { return claimNumber; }
    public void setClaimNumber(String claimNumber) { this.claimNumber = claimNumber; }
    public UUID getEmployeeId() { return employeeId; }
    public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
    public String getEmployeeCode() { return employeeCode; }
    public void setEmployeeCode(String employeeCode) { this.employeeCode = employeeCode; }
    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public String getJournalEntryNumber() { return journalEntryNumber; }
    public void setJournalEntryNumber(String journalEntryNumber) { this.journalEntryNumber = journalEntryNumber; }
    public UUID getAccountingPeriodId() { return accountingPeriodId; }
    public void setAccountingPeriodId(UUID accountingPeriodId) { this.accountingPeriodId = accountingPeriodId; }
    public LocalDate getPostingDate() { return postingDate; }
    public void setPostingDate(LocalDate postingDate) { this.postingDate = postingDate; }
    public UUID getPayableAccountId() { return payableAccountId; }
    public void setPayableAccountId(UUID payableAccountId) { this.payableAccountId = payableAccountId; }
    public String getPayableAccountCode() { return payableAccountCode; }
    public void setPayableAccountCode(String payableAccountCode) { this.payableAccountCode = payableAccountCode; }
    public String getPayableAccountName() { return payableAccountName; }
    public void setPayableAccountName(String payableAccountName) { this.payableAccountName = payableAccountName; }
    public BigDecimal getAccruedAmount() { return accruedAmount; }
    public void setAccruedAmount(BigDecimal accruedAmount) { this.accruedAmount = accruedAmount; }
    public ExpenseAccountingStatus getAccountingStatus() { return accountingStatus; }
    public void setAccountingStatus(ExpenseAccountingStatus accountingStatus) { this.accountingStatus = accountingStatus; }
    public UUID getPostedBy() { return postedBy; }
    public void setPostedBy(UUID postedBy) { this.postedBy = postedBy; }
    public OffsetDateTime getPostedAt() { return postedAt; }
    public void setPostedAt(OffsetDateTime postedAt) { this.postedAt = postedAt; }
    public UUID getReversalJournalEntryId() { return reversalJournalEntryId; }
    public void setReversalJournalEntryId(UUID reversalJournalEntryId) { this.reversalJournalEntryId = reversalJournalEntryId; }
    public String getReversalJournalEntryNumber() { return reversalJournalEntryNumber; }
    public void setReversalJournalEntryNumber(String reversalJournalEntryNumber) { this.reversalJournalEntryNumber = reversalJournalEntryNumber; }
    public UUID getReversedBy() { return reversedBy; }
    public void setReversedBy(UUID reversedBy) { this.reversedBy = reversedBy; }
    public OffsetDateTime getReversedAt() { return reversedAt; }
    public void setReversedAt(OffsetDateTime reversedAt) { this.reversedAt = reversedAt; }
    public String getReversalReason() { return reversalReason; }
    public void setReversalReason(String reversalReason) { this.reversalReason = reversalReason; }
    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }
    public BigDecimal getOutstandingAmount() { return outstandingAmount; }
    public void setOutstandingAmount(BigDecimal outstandingAmount) { this.outstandingAmount = outstandingAmount; }
    public boolean isCanReverse() { return canReverse; }
    public void setCanReverse(boolean canReverse) { this.canReverse = canReverse; }
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
}
