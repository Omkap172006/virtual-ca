package com.virtualca.dto.hr;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public class LeaveBalanceResponse {

    private UUID id;
    private UUID organizationId;
    private UUID employeeId;
    private String employeeCode;
    private String employeeName;
    private UUID leaveTypeId;
    private String leaveTypeCode;
    private String leaveTypeName;
    private boolean paid;
    private boolean allowNegativeBalance;
    private int leaveYear;
    private BigDecimal openingBalance;
    private BigDecimal accruedDays;
    private BigDecimal usedDays;
    private BigDecimal pendingDays;
    private BigDecimal lapsedDays;
    private BigDecimal closingBalance;
    private BigDecimal availableDays;
    private long version;
    private OffsetDateTime updatedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getEmployeeId() { return employeeId; }
    public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
    public String getEmployeeCode() { return employeeCode; }
    public void setEmployeeCode(String employeeCode) { this.employeeCode = employeeCode; }
    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
    public UUID getLeaveTypeId() { return leaveTypeId; }
    public void setLeaveTypeId(UUID leaveTypeId) { this.leaveTypeId = leaveTypeId; }
    public String getLeaveTypeCode() { return leaveTypeCode; }
    public void setLeaveTypeCode(String leaveTypeCode) { this.leaveTypeCode = leaveTypeCode; }
    public String getLeaveTypeName() { return leaveTypeName; }
    public void setLeaveTypeName(String leaveTypeName) { this.leaveTypeName = leaveTypeName; }
    public boolean isPaid() { return paid; }
    public void setPaid(boolean paid) { this.paid = paid; }
    public boolean isAllowNegativeBalance() { return allowNegativeBalance; }
    public void setAllowNegativeBalance(boolean allowNegativeBalance) { this.allowNegativeBalance = allowNegativeBalance; }
    public int getLeaveYear() { return leaveYear; }
    public void setLeaveYear(int leaveYear) { this.leaveYear = leaveYear; }
    public BigDecimal getOpeningBalance() { return openingBalance; }
    public void setOpeningBalance(BigDecimal openingBalance) { this.openingBalance = openingBalance; }
    public BigDecimal getAccruedDays() { return accruedDays; }
    public void setAccruedDays(BigDecimal accruedDays) { this.accruedDays = accruedDays; }
    public BigDecimal getUsedDays() { return usedDays; }
    public void setUsedDays(BigDecimal usedDays) { this.usedDays = usedDays; }
    public BigDecimal getPendingDays() { return pendingDays; }
    public void setPendingDays(BigDecimal pendingDays) { this.pendingDays = pendingDays; }
    public BigDecimal getLapsedDays() { return lapsedDays; }
    public void setLapsedDays(BigDecimal lapsedDays) { this.lapsedDays = lapsedDays; }
    public BigDecimal getClosingBalance() { return closingBalance; }
    public void setClosingBalance(BigDecimal closingBalance) { this.closingBalance = closingBalance; }
    public BigDecimal getAvailableDays() { return availableDays; }
    public void setAvailableDays(BigDecimal availableDays) { this.availableDays = availableDays; }
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
