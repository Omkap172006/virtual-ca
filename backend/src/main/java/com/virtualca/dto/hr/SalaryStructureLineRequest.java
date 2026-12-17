package com.virtualca.dto.hr;

import com.virtualca.model.hr.SalaryCalculationMethod;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public class SalaryStructureLineRequest {

    @NotNull(message = "Salary component ID is required")
    private UUID salaryComponentId;

    @NotNull(message = "Calculation method is required")
    private SalaryCalculationMethod calculationMethod;

    private BigDecimal amount;
    private BigDecimal percentage;
    private Integer displayOrder;

    public UUID getSalaryComponentId() { return salaryComponentId; }
    public void setSalaryComponentId(UUID salaryComponentId) { this.salaryComponentId = salaryComponentId; }
    public SalaryCalculationMethod getCalculationMethod() { return calculationMethod; }
    public void setCalculationMethod(SalaryCalculationMethod calculationMethod) { this.calculationMethod = calculationMethod; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public BigDecimal getPercentage() { return percentage; }
    public void setPercentage(BigDecimal percentage) { this.percentage = percentage; }
    public Integer getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(Integer displayOrder) { this.displayOrder = displayOrder; }
}
