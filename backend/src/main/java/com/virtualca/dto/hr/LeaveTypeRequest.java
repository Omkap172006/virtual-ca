package com.virtualca.dto.hr;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public class LeaveTypeRequest {

    @NotBlank(message = "Leave type code is required")
    @Size(max = 50)
    private String code;

    @NotBlank(message = "Leave type name is required")
    @Size(max = 150)
    private String name;

    @Size(max = 500)
    private String description;

    private boolean paid = true;
    private boolean allowHalfDay = true;
    private boolean requiresApproval = true;
    private boolean carryForwardAllowed = false;

    @DecimalMin(value = "0.00", message = "Max carry-forward days cannot be negative")
    private BigDecimal maxCarryForwardDays;

    private boolean encashable = false;
    private boolean allowNegativeBalance = false;
    private boolean active = true;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public boolean isPaid() { return paid; }
    public void setPaid(boolean paid) { this.paid = paid; }
    public boolean isAllowHalfDay() { return allowHalfDay; }
    public void setAllowHalfDay(boolean allowHalfDay) { this.allowHalfDay = allowHalfDay; }
    public boolean isRequiresApproval() { return requiresApproval; }
    public void setRequiresApproval(boolean requiresApproval) { this.requiresApproval = requiresApproval; }
    public boolean isCarryForwardAllowed() { return carryForwardAllowed; }
    public void setCarryForwardAllowed(boolean carryForwardAllowed) { this.carryForwardAllowed = carryForwardAllowed; }
    public BigDecimal getMaxCarryForwardDays() { return maxCarryForwardDays; }
    public void setMaxCarryForwardDays(BigDecimal maxCarryForwardDays) { this.maxCarryForwardDays = maxCarryForwardDays; }
    public boolean isEncashable() { return encashable; }
    public void setEncashable(boolean encashable) { this.encashable = encashable; }
    public boolean isAllowNegativeBalance() { return allowNegativeBalance; }
    public void setAllowNegativeBalance(boolean allowNegativeBalance) { this.allowNegativeBalance = allowNegativeBalance; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
