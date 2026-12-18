package com.virtualca.dto.hr;

import com.virtualca.model.hr.SalaryCalculationMethod;
import com.virtualca.model.hr.SalaryComponentCategory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class PayrollRunItemLineResponse {
    private UUID id;
    private UUID assignmentId;
    private LocalDate segmentStart;
    private LocalDate segmentEnd;
    private int segmentDays;
    private UUID salaryComponentId;
    private String componentCode;
    private String componentName;
    private SalaryComponentCategory category;
    private SalaryCalculationMethod calculationMethod;
    private boolean taxable;
    private BigDecimal configuredAmount;
    private BigDecimal configuredPercentage;
    private BigDecimal calculatedAmount;
    private UUID glAccountId;
    private int displayOrder;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getAssignmentId() { return assignmentId; }
    public void setAssignmentId(UUID assignmentId) { this.assignmentId = assignmentId; }
    public LocalDate getSegmentStart() { return segmentStart; }
    public void setSegmentStart(LocalDate segmentStart) { this.segmentStart = segmentStart; }
    public LocalDate getSegmentEnd() { return segmentEnd; }
    public void setSegmentEnd(LocalDate segmentEnd) { this.segmentEnd = segmentEnd; }
    public int getSegmentDays() { return segmentDays; }
    public void setSegmentDays(int segmentDays) { this.segmentDays = segmentDays; }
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
    public BigDecimal getConfiguredAmount() { return configuredAmount; }
    public void setConfiguredAmount(BigDecimal configuredAmount) { this.configuredAmount = configuredAmount; }
    public BigDecimal getConfiguredPercentage() { return configuredPercentage; }
    public void setConfiguredPercentage(BigDecimal configuredPercentage) { this.configuredPercentage = configuredPercentage; }
    public BigDecimal getCalculatedAmount() { return calculatedAmount; }
    public void setCalculatedAmount(BigDecimal calculatedAmount) { this.calculatedAmount = calculatedAmount; }
    public UUID getGlAccountId() { return glAccountId; }
    public void setGlAccountId(UUID glAccountId) { this.glAccountId = glAccountId; }
    public int getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(int displayOrder) { this.displayOrder = displayOrder; }
}
