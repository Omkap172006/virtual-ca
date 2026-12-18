package com.virtualca.dto.hr;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public class ExpenseCategoryRequest {

    @NotBlank(message = "Category code is required")
    @Size(max = 50)
    private String code;

    @NotBlank(message = "Category name is required")
    @Size(max = 150)
    private String name;

    @Size(max = 500)
    private String description;

    @NotNull(message = "Expense GL account is required")
    private UUID glAccountId;

    @DecimalMin(value = "0.0", message = "Per-claim limit cannot be negative")
    private BigDecimal perClaimLimit;

    @DecimalMin(value = "0.0", message = "Monthly limit cannot be negative")
    private BigDecimal monthlyLimit;

    private boolean active = true;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public UUID getGlAccountId() { return glAccountId; }
    public void setGlAccountId(UUID glAccountId) { this.glAccountId = glAccountId; }
    public BigDecimal getPerClaimLimit() { return perClaimLimit; }
    public void setPerClaimLimit(BigDecimal perClaimLimit) { this.perClaimLimit = perClaimLimit; }
    public BigDecimal getMonthlyLimit() { return monthlyLimit; }
    public void setMonthlyLimit(BigDecimal monthlyLimit) { this.monthlyLimit = monthlyLimit; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
