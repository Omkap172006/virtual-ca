package com.virtualca.dto.hr;

import com.virtualca.model.hr.TaxDeclarationCategoryType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public class EmployeeTaxDeclarationRequest {

    @NotNull(message = "Employee ID is required")
    private UUID employeeId;

    @NotBlank(message = "Financial year is required")
    private String financialYear;

    @NotBlank(message = "Category code is required")
    @Size(max = 50)
    private String categoryCode;

    @NotNull(message = "Category type is required")
    private TaxDeclarationCategoryType categoryType;

    @NotNull(message = "Declared amount is required")
    @DecimalMin(value = "0.0", message = "Declared amount cannot be negative")
    private BigDecimal declaredAmount;

    @DecimalMin(value = "0.0", message = "Previous employer TDS cannot be negative")
    private BigDecimal previousEmployerTds;

    @Size(max = 500)
    private String description;

    public UUID getEmployeeId() { return employeeId; }
    public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
    public String getFinancialYear() { return financialYear; }
    public void setFinancialYear(String financialYear) { this.financialYear = financialYear; }
    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
    public TaxDeclarationCategoryType getCategoryType() { return categoryType; }
    public void setCategoryType(TaxDeclarationCategoryType categoryType) { this.categoryType = categoryType; }
    public BigDecimal getDeclaredAmount() { return declaredAmount; }
    public void setDeclaredAmount(BigDecimal declaredAmount) { this.declaredAmount = declaredAmount; }
    public BigDecimal getPreviousEmployerTds() { return previousEmployerTds; }
    public void setPreviousEmployerTds(BigDecimal previousEmployerTds) { this.previousEmployerTds = previousEmployerTds; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
