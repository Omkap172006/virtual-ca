package com.virtualca.dto.hr;

import com.virtualca.model.hr.SalaryCalculationMethod;
import com.virtualca.model.hr.SalaryComponentCategory;

import java.math.BigDecimal;
import java.util.UUID;

public class EmployeeSalaryAssignmentLineResponse {
    private UUID id;
    private UUID salaryComponentId;
    private String componentCode;
    private String componentName;
    private SalaryComponentCategory category;
    private SalaryCalculationMethod calculationMethod;
    private boolean taxable;
    private BigDecimal amount;
    private BigDecimal percentage;
    private int displayOrder;
    private UUID glAccountId;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getSalaryComponentId() { return salaryComponentId; }
    public void setSalaryComponentId(UUID salaryComponentId) { this.salaryComponentId = salaryComponentId; }
    public String getComponentCode() { return componentCode; }
    public void setComponentCode(String componentCode) { this.componentCode = componentCode; }
    public String getComponentName() { return componentName; }
    public void setComponentName(String componentName) { this.componentName = componentName; }
    public SalaryComponentCategory getCategory() { return category; }
    public void setCategory(SalaryComponentCategory category) { this.category = category; }
    public SalaryCalculationMethod getCalculationMethod() { return calculationMethod; }
    public void setCalculationMethod(SalaryCalculationMethod calculationMethod) { this.calculationMethod = calculationMethod; }
    public boolean isTaxable() { return taxable; }
    public void setTaxable(boolean taxable) { this.taxable = taxable; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public BigDecimal getPercentage() { return percentage; }
    public void setPercentage(BigDecimal percentage) { this.percentage = percentage; }
    public int getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(int displayOrder) { this.displayOrder = displayOrder; }
    public UUID getGlAccountId() { return glAccountId; }
    public void setGlAccountId(UUID glAccountId) { this.glAccountId = glAccountId; }
}
