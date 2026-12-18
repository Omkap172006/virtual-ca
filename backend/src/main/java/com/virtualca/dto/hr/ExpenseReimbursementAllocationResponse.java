package com.virtualca.dto.hr;

import com.virtualca.model.hr.ExpenseReimbursementStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public class ExpenseReimbursementAllocationResponse {

    private UUID id;
    private UUID organizationId;
    private UUID expenseClaimId;
    private String claimNumber;
    private UUID employeeId;
    private String employeeCode;
    private String employeeName;
    private UUID expenseAccountingRecordId;
    private UUID paymentVoucherId;
    private String paymentVoucherNumber;
    private UUID paymentAccountId;
    private String paymentAccountCode;
    private String paymentAccountName;
    private BigDecimal paymentAmount;
    private LocalDate paymentDate;
    private String paymentReference;
    private ExpenseReimbursementStatus status;
    private UUID reversalVoucherId;
    private UUID reversalJournalEntryId;
    private UUID reversedBy;
    private OffsetDateTime reversedAt;
    private String reversalReason;
    private OffsetDateTime createdAt;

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
    public UUID getExpenseAccountingRecordId() { return expenseAccountingRecordId; }
    public void setExpenseAccountingRecordId(UUID expenseAccountingRecordId) { this.expenseAccountingRecordId = expenseAccountingRecordId; }
    public UUID getPaymentVoucherId() { return paymentVoucherId; }
    public void setPaymentVoucherId(UUID paymentVoucherId) { this.paymentVoucherId = paymentVoucherId; }
    public String getPaymentVoucherNumber() { return paymentVoucherNumber; }
    public void setPaymentVoucherNumber(String paymentVoucherNumber) { this.paymentVoucherNumber = paymentVoucherNumber; }
    public UUID getPaymentAccountId() { return paymentAccountId; }
    public void setPaymentAccountId(UUID paymentAccountId) { this.paymentAccountId = paymentAccountId; }
    public String getPaymentAccountCode() { return paymentAccountCode; }
    public void setPaymentAccountCode(String paymentAccountCode) { this.paymentAccountCode = paymentAccountCode; }
    public String getPaymentAccountName() { return paymentAccountName; }
    public void setPaymentAccountName(String paymentAccountName) { this.paymentAccountName = paymentAccountName; }
    public BigDecimal getPaymentAmount() { return paymentAmount; }
    public void setPaymentAmount(BigDecimal paymentAmount) { this.paymentAmount = paymentAmount; }
    public LocalDate getPaymentDate() { return paymentDate; }
    public void setPaymentDate(LocalDate paymentDate) { this.paymentDate = paymentDate; }
    public String getPaymentReference() { return paymentReference; }
    public void setPaymentReference(String paymentReference) { this.paymentReference = paymentReference; }
    public ExpenseReimbursementStatus getStatus() { return status; }
    public void setStatus(ExpenseReimbursementStatus status) { this.status = status; }
    public UUID getReversalVoucherId() { return reversalVoucherId; }
    public void setReversalVoucherId(UUID reversalVoucherId) { this.reversalVoucherId = reversalVoucherId; }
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
}
