package com.virtualca.dto.hr;

import com.virtualca.model.hr.SalaryComponentCategory;

import java.math.BigDecimal;

public class PayrollComponentSummaryRow {

    private String componentCode;
    private String componentName;
    private SalaryComponentCategory category;
    private BigDecimal totalAmount = BigDecimal.ZERO;

    public String getComponentCode() { return componentCode; }
    public void setComponentCode(String componentCode) { this.componentCode = componentCode; }
    public String getComponentName() { return componentName; }
    public void setComponentName(String componentName) { this.componentName = componentName; }
    public SalaryComponentCategory getCategory() { return category; }
    public void setCategory(SalaryComponentCategory category) { this.category = category; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
}
