package com.virtualca.dto.hr;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public class PayrollTdsEstimateRequest {

    @NotNull(message = "Employee ID is required")
    private UUID employeeId;

    @NotBlank(message = "Financial year is required")
    private String financialYear;

    private UUID payrollPeriodId;
    private UUID payrollRunId;

    @Min(value = 1, message = "Remaining periods must be at least 1")
    private Integer remainingPeriods;

    private UUID recalculationOfId;

    public UUID getEmployeeId() { return employeeId; }
    public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
    public String getFinancialYear() { return financialYear; }
    public void setFinancialYear(String financialYear) { this.financialYear = financialYear; }
    public UUID getPayrollPeriodId() { return payrollPeriodId; }
    public void setPayrollPeriodId(UUID payrollPeriodId) { this.payrollPeriodId = payrollPeriodId; }
    public UUID getPayrollRunId() { return payrollRunId; }
    public void setPayrollRunId(UUID payrollRunId) { this.payrollRunId = payrollRunId; }
    public Integer getRemainingPeriods() { return remainingPeriods; }
    public void setRemainingPeriods(Integer remainingPeriods) { this.remainingPeriods = remainingPeriods; }
    public UUID getRecalculationOfId() { return recalculationOfId; }
    public void setRecalculationOfId(UUID recalculationOfId) { this.recalculationOfId = recalculationOfId; }
}
