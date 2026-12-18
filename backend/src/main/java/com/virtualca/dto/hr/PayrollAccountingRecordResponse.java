package com.virtualca.dto.hr;

import com.virtualca.model.hr.PayrollAccountingStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public class PayrollAccountingRecordResponse {

    private UUID id;
    private UUID organizationId;
    private UUID payrollRunId;
    private String periodName;
    private int runNumber;
    private UUID journalEntryId;
    private String journalEntryNumber;
    private UUID accountingPeriodId;
    private LocalDate postingDate;
    private PayrollAccountingStatus postingStatus;
    private UUID netSalaryPayableAccountId;
    private String netSalaryPayableAccountCode;
    private String netSalaryPayableAccountName;
    private UUID employerContribExpenseAccountId;
    private UUID employerContribPayableAccountId;
    private BigDecimal totalSalaryExpense;
    private BigDecimal totalEmployerContribExpense;
    private BigDecimal totalNetSalaryPayable;
    private BigDecimal totalEmployeeDeductionLiability;
    private BigDecimal totalEmployerContribPayable;
    private BigDecimal totalDebit;
    private BigDecimal totalCredit;
    private UUID postedBy;
    private OffsetDateTime postedAt;
    private UUID reversalJournalEntryId;
    private UUID reversedBy;
    private OffsetDateTime reversedAt;
    private String reversalReason;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getPayrollRunId() { return payrollRunId; }
    public void setPayrollRunId(UUID payrollRunId) { this.payrollRunId = payrollRunId; }
    public String getPeriodName() { return periodName; }
    public void setPeriodName(String periodName) { this.periodName = periodName; }
    public int getRunNumber() { return runNumber; }
    public void setRunNumber(int runNumber) { this.runNumber = runNumber; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public String getJournalEntryNumber() { return journalEntryNumber; }
    public void setJournalEntryNumber(String journalEntryNumber) { this.journalEntryNumber = journalEntryNumber; }
    public UUID getAccountingPeriodId() { return accountingPeriodId; }
    public void setAccountingPeriodId(UUID accountingPeriodId) { this.accountingPeriodId = accountingPeriodId; }
    public LocalDate getPostingDate() { return postingDate; }
    public void setPostingDate(LocalDate postingDate) { this.postingDate = postingDate; }
    public PayrollAccountingStatus getPostingStatus() { return postingStatus; }
    public void setPostingStatus(PayrollAccountingStatus postingStatus) { this.postingStatus = postingStatus; }
    public UUID getNetSalaryPayableAccountId() { return netSalaryPayableAccountId; }
    public void setNetSalaryPayableAccountId(UUID netSalaryPayableAccountId) { this.netSalaryPayableAccountId = netSalaryPayableAccountId; }
    public String getNetSalaryPayableAccountCode() { return netSalaryPayableAccountCode; }
    public void setNetSalaryPayableAccountCode(String netSalaryPayableAccountCode) { this.netSalaryPayableAccountCode = netSalaryPayableAccountCode; }
    public String getNetSalaryPayableAccountName() { return netSalaryPayableAccountName; }
    public void setNetSalaryPayableAccountName(String netSalaryPayableAccountName) { this.netSalaryPayableAccountName = netSalaryPayableAccountName; }
    public UUID getEmployerContribExpenseAccountId() { return employerContribExpenseAccountId; }
    public void setEmployerContribExpenseAccountId(UUID employerContribExpenseAccountId) { this.employerContribExpenseAccountId = employerContribExpenseAccountId; }
    public UUID getEmployerContribPayableAccountId() { return employerContribPayableAccountId; }
    public void setEmployerContribPayableAccountId(UUID employerContribPayableAccountId) { this.employerContribPayableAccountId = employerContribPayableAccountId; }
    public BigDecimal getTotalSalaryExpense() { return totalSalaryExpense; }
    public void setTotalSalaryExpense(BigDecimal totalSalaryExpense) { this.totalSalaryExpense = totalSalaryExpense; }
    public BigDecimal getTotalEmployerContribExpense() { return totalEmployerContribExpense; }
    public void setTotalEmployerContribExpense(BigDecimal totalEmployerContribExpense) { this.totalEmployerContribExpense = totalEmployerContribExpense; }
    public BigDecimal getTotalNetSalaryPayable() { return totalNetSalaryPayable; }
    public void setTotalNetSalaryPayable(BigDecimal totalNetSalaryPayable) { this.totalNetSalaryPayable = totalNetSalaryPayable; }
    public BigDecimal getTotalEmployeeDeductionLiability() { return totalEmployeeDeductionLiability; }
    public void setTotalEmployeeDeductionLiability(BigDecimal totalEmployeeDeductionLiability) { this.totalEmployeeDeductionLiability = totalEmployeeDeductionLiability; }
    public BigDecimal getTotalEmployerContribPayable() { return totalEmployerContribPayable; }
    public void setTotalEmployerContribPayable(BigDecimal totalEmployerContribPayable) { this.totalEmployerContribPayable = totalEmployerContribPayable; }
    public BigDecimal getTotalDebit() { return totalDebit; }
    public void setTotalDebit(BigDecimal totalDebit) { this.totalDebit = totalDebit; }
    public BigDecimal getTotalCredit() { return totalCredit; }
    public void setTotalCredit(BigDecimal totalCredit) { this.totalCredit = totalCredit; }
    public UUID getPostedBy() { return postedBy; }
    public void setPostedBy(UUID postedBy) { this.postedBy = postedBy; }
    public OffsetDateTime getPostedAt() { return postedAt; }
    public void setPostedAt(OffsetDateTime postedAt) { this.postedAt = postedAt; }
    public UUID getReversalJournalEntryId() { return reversalJournalEntryId; }
    public void setReversalJournalEntryId(UUID reversalJournalEntryId) { this.reversalJournalEntryId = reversalJournalEntryId; }
    public UUID getReversedBy() { return reversedBy; }
    public void setReversedBy(UUID reversedBy) { this.reversedBy = reversedBy; }
    public OffsetDateTime getReversedAt() { return reversedAt; }
    public void setReversedAt(OffsetDateTime reversedAt) { this.reversedAt = reversedAt; }
    public String getReversalReason() { return reversalReason; }
    public void setReversalReason(String reversalReason) { this.reversalReason = reversalReason; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
