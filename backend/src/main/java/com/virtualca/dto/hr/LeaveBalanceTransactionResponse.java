package com.virtualca.dto.hr;

import com.virtualca.model.hr.LeaveTransactionType;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public class LeaveBalanceTransactionResponse {

    private UUID id;
    private UUID leaveBalanceId;
    private UUID employeeId;
    private UUID leaveTypeId;
    private int leaveYear;
    private LeaveTransactionType transactionType;
    private BigDecimal days;
    private String referenceType;
    private String referenceId;
    private String remarks;
    private UUID createdBy;
    private OffsetDateTime createdAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getLeaveBalanceId() { return leaveBalanceId; }
    public void setLeaveBalanceId(UUID leaveBalanceId) { this.leaveBalanceId = leaveBalanceId; }
    public UUID getEmployeeId() { return employeeId; }
    public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
    public UUID getLeaveTypeId() { return leaveTypeId; }
    public void setLeaveTypeId(UUID leaveTypeId) { this.leaveTypeId = leaveTypeId; }
    public int getLeaveYear() { return leaveYear; }
    public void setLeaveYear(int leaveYear) { this.leaveYear = leaveYear; }
    public LeaveTransactionType getTransactionType() { return transactionType; }
    public void setTransactionType(LeaveTransactionType transactionType) { this.transactionType = transactionType; }
    public BigDecimal getDays() { return days; }
    public void setDays(BigDecimal days) { this.days = days; }
    public String getReferenceType() { return referenceType; }
    public void setReferenceType(String referenceType) { this.referenceType = referenceType; }
    public String getReferenceId() { return referenceId; }
    public void setReferenceId(String referenceId) { this.referenceId = referenceId; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
}
