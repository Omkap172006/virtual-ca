package com.virtualca.dto.hr;

import com.virtualca.model.hr.EmploymentType;
import com.virtualca.model.hr.LeaveAccrualFrequency;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class LeavePolicyRequest {

    @NotNull(message = "Leave type ID is required")
    private UUID leaveTypeId;

    @NotBlank(message = "Policy name is required")
    @Size(max = 150)
    private String policyName;

    @NotNull(message = "Effective from date is required")
    private LocalDate effectiveFrom;

    private LocalDate effectiveTo;

    @NotNull(message = "Annual entitlement is required")
    @DecimalMin(value = "0.00", message = "Annual entitlement cannot be negative")
    private BigDecimal annualEntitlementDays;

    @NotNull(message = "Accrual frequency is required")
    private LeaveAccrualFrequency accrualFrequency = LeaveAccrualFrequency.ANNUAL;

    @DecimalMin(value = "0.50", message = "Max consecutive days must be positive")
    private BigDecimal maxConsecutiveDays;

    private EmploymentType employmentType;
    private UUID departmentId;
    private boolean carryForwardAllowed = false;

    @DecimalMin(value = "0.00", message = "Max carry-forward days cannot be negative")
    private BigDecimal maxCarryForwardDays;

    private boolean active = true;

    public UUID getLeaveTypeId() { return leaveTypeId; }
    public void setLeaveTypeId(UUID leaveTypeId) { this.leaveTypeId = leaveTypeId; }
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
    public boolean isCarryForwardAllowed() { return carryForwardAllowed; }
    public void setCarryForwardAllowed(boolean carryForwardAllowed) { this.carryForwardAllowed = carryForwardAllowed; }
    public BigDecimal getMaxCarryForwardDays() { return maxCarryForwardDays; }
    public void setMaxCarryForwardDays(BigDecimal maxCarryForwardDays) { this.maxCarryForwardDays = maxCarryForwardDays; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
