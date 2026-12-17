package com.virtualca.dto.hr;

import com.virtualca.model.hr.SalaryCalculationMethod;
import com.virtualca.model.hr.SalaryComponentCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public class SalaryComponentRequest {

    @NotBlank(message = "Component code is required")
    @Size(max = 50)
    private String code;

    @NotBlank(message = "Component name is required")
    @Size(max = 150)
    private String name;

    @Size(max = 500)
    private String description;

    @NotNull(message = "Category is required")
    private SalaryComponentCategory category;

    @NotNull(message = "Calculation method is required")
    private SalaryCalculationMethod calculationMethod;

    private BigDecimal defaultAmount;
    private BigDecimal defaultPercentage;
    private Boolean taxable;
    private Boolean active;
    private UUID glAccountId;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public SalaryComponentCategory getCategory() { return category; }
    public void setCategory(SalaryComponentCategory category) { this.category = category; }
    public SalaryCalculationMethod getCalculationMethod() { return calculationMethod; }
    public void setCalculationMethod(SalaryCalculationMethod calculationMethod) { this.calculationMethod = calculationMethod; }
    public BigDecimal getDefaultAmount() { return defaultAmount; }
    public void setDefaultAmount(BigDecimal defaultAmount) { this.defaultAmount = defaultAmount; }
    public BigDecimal getDefaultPercentage() { return defaultPercentage; }
    public void setDefaultPercentage(BigDecimal defaultPercentage) { this.defaultPercentage = defaultPercentage; }
    public Boolean getTaxable() { return taxable; }
    public void setTaxable(Boolean taxable) { this.taxable = taxable; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
    public UUID getGlAccountId() { return glAccountId; }
    public void setGlAccountId(UUID glAccountId) { this.glAccountId = glAccountId; }
}
