package com.virtualca.dto.hr;

import com.virtualca.model.hr.PayrollItemCalculationStatus;
import com.virtualca.model.hr.PayrollRunStatus;

import java.math.BigDecimal;
import java.util.UUID;

public class PayrollRegisterRowResponse {

    private UUID payrollRunItemId;
    private UUID payrollRunId;
    private UUID employeeId;
    private String employeeCode;
    private String employeeName;
    private String departmentName;
    private String designationName;
    private String structureCode;
    private int eligibleDays;
    private int totalPeriodDays;
    private BigDecimal totalEarnings;
    private BigDecimal totalDeductions;
    private BigDecimal employerContributions;
    private BigDecimal netPayable;
    private BigDecimal actualTdsDeducted;
    private PayrollItemCalculationStatus calculationStatus;
    private PayrollRunStatus runStatus;

    public UUID getPayrollRunItemId() { return payrollRunItemId; }
    public void setPayrollRunItemId(UUID payrollRunItemId) { this.payrollRunItemId = payrollRunItemId; }
    public UUID getPayrollRunId() { return payrollRunId; }
    public void setPayrollRunId(UUID payrollRunId) { this.payrollRunId = payrollRunId; }
    public UUID getEmployeeId() { return employeeId; }
    public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
    public String getEmployeeCode() { return employeeCode; }
    public void setEmployeeCode(String employeeCode) { this.employeeCode = employeeCode; }
    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
    public String getDesignationName() { return designationName; }
    public void setDesignationName(String designationName) { this.designationName = designationName; }
    public String getStructureCode() { return structureCode; }
    public void setStructureCode(String structureCode) { this.structureCode = structureCode; }
    public int getEligibleDays() { return eligibleDays; }
    public void setEligibleDays(int eligibleDays) { this.eligibleDays = eligibleDays; }
    public int getTotalPeriodDays() { return totalPeriodDays; }
    public void setTotalPeriodDays(int totalPeriodDays) { this.totalPeriodDays = totalPeriodDays; }
    public BigDecimal getTotalEarnings() { return totalEarnings; }
    public void setTotalEarnings(BigDecimal totalEarnings) { this.totalEarnings = totalEarnings; }
    public BigDecimal getTotalDeductions() { return totalDeductions; }
    public void setTotalDeductions(BigDecimal totalDeductions) { this.totalDeductions = totalDeductions; }
    public BigDecimal getEmployerContributions() { return employerContributions; }
    public void setEmployerContributions(BigDecimal employerContributions) { this.employerContributions = employerContributions; }
    public BigDecimal getNetPayable() { return netPayable; }
    public void setNetPayable(BigDecimal netPayable) { this.netPayable = netPayable; }
    public BigDecimal getActualTdsDeducted() { return actualTdsDeducted; }
    public void setActualTdsDeducted(BigDecimal actualTdsDeducted) { this.actualTdsDeducted = actualTdsDeducted; }
    public PayrollItemCalculationStatus getCalculationStatus() { return calculationStatus; }
    public void setCalculationStatus(PayrollItemCalculationStatus calculationStatus) { this.calculationStatus = calculationStatus; }
    public PayrollRunStatus getRunStatus() { return runStatus; }
    public void setRunStatus(PayrollRunStatus runStatus) { this.runStatus = runStatus; }
}
