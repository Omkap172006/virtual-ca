package com.virtualca.dto.hr;

import com.virtualca.model.hr.EmploymentType;
import com.virtualca.model.hr.LeaveAccrualFrequency;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public class LeavePolicyResponse {

    private UUID id;
    private UUID organizationId;
    private UUID leaveTypeId;
    private String leaveTypeCode;
    private String leaveTypeName;
    private String policyName;
    private LocalDate effectiveFrom;
    private LocalDate effectiveTo;
    private BigDecimal annualEntitlementDays;
    private LeaveAccrualFrequency accrualFrequency;
    private BigDecimal maxConsecutiveDays;
    private EmploymentType employmentType;
    private UUID departmentId;
    private String departmentName;
    private boolean carryForwardAllowed;
    private BigDecimal maxCarryForwardDays;
    private boolean active;
    private long version;
    private OffsetDateTime createdAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getLeaveTypeId() { return leaveTypeId; }
    public void setLeaveTypeId(UUID leaveTypeId) { this.leaveTypeId = leaveTypeId; }
    public String getLeaveTypeCode() { return leaveTypeCode; }
    public void setLeaveTypeCode(String leaveTypeCode) { this.leaveTypeCode = leaveTypeCode; }
    public String getLeaveTypeName() { return leaveTypeName; }
    public void setLeaveTypeName(String leaveTypeName) { this.leaveTypeName = leaveTypeName; }
    public String getPolicyName() { return policyName; }
    public void setPolicyName(String policyName) { this.policyName = policyName; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public LocalDate getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }
    public BigDecimal getAnnualEntitlementDays() { return annualEntitlementDays; }
    public void setAnnualEntitlementDays(BigDecimal annualEntitlementDays) { this.annualEntitlementDays = annualEntitlementDays; }
    public LeaveAccrualFrequency getAccrualFrequency() { return accrualFrequency; }
    public void setAccrualFrequency(LeaveAccrualFrequency accrualFrequency) { this.accrualFrequency = accrualFrequency; }
    public BigDecimal getMaxConsecutiveDays() { return maxConsecutiveDays; }
    public void setMaxConsecutiveDays(BigDecimal maxConsecutiveDays) { this.maxConsecutiveDays = maxConsecutiveDays; }
    public EmploymentType getEmploymentType() { return employmentType; }
    public void setEmploymentType(EmploymentType employmentType) { this.employmentType = employmentType; }
    public UUID getDepartmentId() { return departmentId; }
    public void setDepartmentId(UUID departmentId) { this.departmentId = departmentId; }
    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
    public boolean isCarryForwardAllowed() { return carryForwardAllowed; }
    public void setCarryForwardAllowed(boolean carryForwardAllowed) { this.carryForwardAllowed = carryForwardAllowed; }
    public BigDecimal getMaxCarryForwardDays() { return maxCarryForwardDays; }
    public void setMaxCarryForwardDays(BigDecimal maxCarryForwardDays) { this.maxCarryForwardDays = maxCarryForwardDays; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
}
