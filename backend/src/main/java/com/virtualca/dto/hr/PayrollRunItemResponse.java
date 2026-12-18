package com.virtualca.dto.hr;

import com.virtualca.model.hr.PayrollItemCalculationStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public class PayrollRunItemResponse {
    private UUID id;
    private UUID payrollRunId;
    private UUID employeeId;
    private String employeeCode;
    private String employeeName;
    private UUID primaryAssignmentId;
    private UUID salaryStructureId;
    private String structureCode;
    private int eligibleDays;
    private int totalPeriodDays;
    private BigDecimal grossBeforeLop;
    private BigDecimal lopDays;
    private BigDecimal lopAmount;
    private BigDecimal totalEarnings;
    private BigDecimal totalDeductions;
    private BigDecimal totalEmployerContributions;
    private BigDecimal netPayable;
    private BigDecimal taxableEarnings;
    private PayrollItemCalculationStatus calculationStatus;
    private String errorMessage;
    private List<PayrollRunItemLineResponse> lines;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getPayrollRunId() { return payrollRunId; }
    public void setPayrollRunId(UUID payrollRunId) { this.payrollRunId = payrollRunId; }
    public UUID getEmployeeId() { return employeeId; }
    public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
    public String getEmployeeCode() { return employeeCode; }
    public void setEmployeeCode(String employeeCode) { this.employeeCode = employeeCode; }
    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
    public UUID getPrimaryAssignmentId() { return primaryAssignmentId; }
    public void setPrimaryAssignmentId(UUID primaryAssignmentId) { this.primaryAssignmentId = primaryAssignmentId; }
    public UUID getSalaryStructureId() { return salaryStructureId; }
    public void setSalaryStructureId(UUID salaryStructureId) { this.salaryStructureId = salaryStructureId; }
    public String getStructureCode() { return structureCode; }
    public void setStructureCode(String structureCode) { this.structureCode = structureCode; }
    public int getEligibleDays() { return eligibleDays; }
    public void setEligibleDays(int eligibleDays) { this.eligibleDays = eligibleDays; }
    public int getTotalPeriodDays() { return totalPeriodDays; }
    public void setTotalPeriodDays(int totalPeriodDays) { this.totalPeriodDays = totalPeriodDays; }
    public BigDecimal getGrossBeforeLop() { return grossBeforeLop; }
    public void setGrossBeforeLop(BigDecimal grossBeforeLop) { this.grossBeforeLop = grossBeforeLop; }
    public BigDecimal getLopDays() { return lopDays; }
    public void setLopDays(BigDecimal lopDays) { this.lopDays = lopDays; }
    public BigDecimal getLopAmount() { return lopAmount; }
    public void setLopAmount(BigDecimal lopAmount) { this.lopAmount = lopAmount; }
    public BigDecimal getTotalEarnings() { return totalEarnings; }
    public void setTotalEarnings(BigDecimal totalEarnings) { this.totalEarnings = totalEarnings; }
    public BigDecimal getTotalDeductions() { return totalDeductions; }
    public void setTotalDeductions(BigDecimal totalDeductions) { this.totalDeductions = totalDeductions; }
    public BigDecimal getTotalEmployerContributions() { return totalEmployerContributions; }
    public void setTotalEmployerContributions(BigDecimal totalEmployerContributions) { this.totalEmployerContributions = totalEmployerContributions; }
    public BigDecimal getNetPayable() { return netPayable; }
    public void setNetPayable(BigDecimal netPayable) { this.netPayable = netPayable; }
    public BigDecimal getTaxableEarnings() { return taxableEarnings; }
    public void setTaxableEarnings(BigDecimal taxableEarnings) { this.taxableEarnings = taxableEarnings; }
    public PayrollItemCalculationStatus getCalculationStatus() { return calculationStatus; }
    public void setCalculationStatus(PayrollItemCalculationStatus calculationStatus) { this.calculationStatus = calculationStatus; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public List<PayrollRunItemLineResponse> getLines() { return lines; }
    public void setLines(List<PayrollRunItemLineResponse> lines) { this.lines = lines; }
}
