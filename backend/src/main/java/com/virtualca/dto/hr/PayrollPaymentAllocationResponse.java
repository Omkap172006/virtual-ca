package com.virtualca.dto.hr;

import com.virtualca.model.hr.PayrollPaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public class PayrollPaymentAllocationResponse {

    private UUID id;
    private UUID organizationId;
    private UUID payrollRunId;
    private UUID payrollRunItemId;
    private UUID employeeId;
    private String employeeCode;
    private String employeeName;
    private UUID payrollAccountingRecordId;
    private UUID paymentVoucherId;
    private String paymentVoucherNumber;
    private UUID paymentAccountId;
    private String paymentAccountCode;
    private String paymentAccountName;
    private BigDecimal paymentAmount;
    private LocalDate paymentDate;
    private String paymentReference;
    private PayrollPaymentStatus status;
    private UUID reversalVoucherId;
    private UUID reversalJournalEntryId;
    private UUID reversedBy;
    private OffsetDateTime reversedAt;
    private String reversalReason;
    private UUID createdBy;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getPayrollRunId() { return payrollRunId; }
    public void setPayrollRunId(UUID payrollRunId) { this.payrollRunId = payrollRunId; }
    public UUID getPayrollRunItemId() { return payrollRunItemId; }
    public void setPayrollRunItemId(UUID payrollRunItemId) { this.payrollRunItemId = payrollRunItemId; }
    public UUID getEmployeeId() { return employeeId; }
    public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
    public String getEmployeeCode() { return employeeCode; }
    public void setEmployeeCode(String employeeCode) { this.employeeCode = employeeCode; }
    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
    public UUID getPayrollAccountingRecordId() { return payrollAccountingRecordId; }
    public void setPayrollAccountingRecordId(UUID payrollAccountingRecordId) { this.payrollAccountingRecordId = payrollAccountingRecordId; }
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
    public PayrollPaymentStatus getStatus() { return status; }
    public void setStatus(PayrollPaymentStatus status) { this.status = status; }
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
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
