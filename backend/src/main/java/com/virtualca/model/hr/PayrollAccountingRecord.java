package com.virtualca.model.hr;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "payroll_accounting_record")
public class PayrollAccountingRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "payroll_run_id", nullable = false)
    private UUID payrollRunId;

    @Column(name = "journal_entry_id", nullable = false)
    private UUID journalEntryId;

    @Column(name = "accounting_period_id")
    private UUID accountingPeriodId;

    @Column(name = "posting_date", nullable = false)
    private LocalDate postingDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "posting_status", nullable = false, length = 20)
    private PayrollAccountingStatus postingStatus = PayrollAccountingStatus.POSTED;

    @Column(name = "net_salary_payable_account_id", nullable = false)
    private UUID netSalaryPayableAccountId;

    @Column(name = "employer_contrib_expense_account_id")
    private UUID employerContribExpenseAccountId;

    @Column(name = "employer_contrib_payable_account_id")
    private UUID employerContribPayableAccountId;

    @Column(name = "total_salary_expense", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalSalaryExpense = BigDecimal.ZERO;

    @Column(name = "total_employer_contrib_expense", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalEmployerContribExpense = BigDecimal.ZERO;

    @Column(name = "total_net_salary_payable", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalNetSalaryPayable = BigDecimal.ZERO;

    @Column(name = "total_employee_deduction_liability", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalEmployeeDeductionLiability = BigDecimal.ZERO;

    @Column(name = "total_employer_contrib_payable", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalEmployerContribPayable = BigDecimal.ZERO;

    @Column(name = "total_debit", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalDebit = BigDecimal.ZERO;

    @Column(name = "total_credit", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalCredit = BigDecimal.ZERO;

    @Column(name = "posted_by")
    private UUID postedBy;

    @Column(name = "posted_at", nullable = false)
    private OffsetDateTime postedAt = OffsetDateTime.now();

    @Column(name = "reversal_journal_entry_id")
    private UUID reversalJournalEntryId;

    @Column(name = "reversed_by")
    private UUID reversedBy;

    @Column(name = "reversed_at")
    private OffsetDateTime reversedAt;

    @Column(name = "reversal_reason", length = 500)
    private String reversalReason;

    @Version
    @Column(nullable = false)
    private long version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getPayrollRunId() { return payrollRunId; }
    public void setPayrollRunId(UUID payrollRunId) { this.payrollRunId = payrollRunId; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public UUID getAccountingPeriodId() { return accountingPeriodId; }
    public void setAccountingPeriodId(UUID accountingPeriodId) { this.accountingPeriodId = accountingPeriodId; }
    public LocalDate getPostingDate() { return postingDate; }
    public void setPostingDate(LocalDate postingDate) { this.postingDate = postingDate; }
    public PayrollAccountingStatus getPostingStatus() { return postingStatus; }
    public void setPostingStatus(PayrollAccountingStatus postingStatus) { this.postingStatus = postingStatus; }
    public UUID getNetSalaryPayableAccountId() { return netSalaryPayableAccountId; }
    public void setNetSalaryPayableAccountId(UUID netSalaryPayableAccountId) { this.netSalaryPayableAccountId = netSalaryPayableAccountId; }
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
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
}
