package com.virtualca.dto.hr;

import com.virtualca.model.hr.PayrollRunStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class EmployeeSalaryStatementResponse {

    private String organizationName;
    private String organizationGstin;
    private UUID payrollRunId;
    private UUID employeeId;
    private String employeeCode;
    private String employeeName;
    private String departmentName;
    private String designationName;
    private String periodName;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private int eligibleDays;
    private int totalPeriodDays;
    private PayrollRunStatus runStatus;
    private OffsetDateTime finalizedAt;
    private OffsetDateTime generatedAt;
    private BigDecimal grossEarnings = BigDecimal.ZERO;
    private BigDecimal totalDeductions = BigDecimal.ZERO;
    private BigDecimal employerContributions = BigDecimal.ZERO;
    private BigDecimal netSalary = BigDecimal.ZERO;
    private BigDecimal tdsDeducted = BigDecimal.ZERO;
    private List<PayrollRunItemLineResponse> earningsLines = new ArrayList<>();
    private List<PayrollRunItemLineResponse> deductionLines = new ArrayList<>();
    private List<PayrollRunItemLineResponse> employerContributionLines = new ArrayList<>();

    public String getOrganizationName() { return organizationName; }
    public void setOrganizationName(String organizationName) { this.organizationName = organizationName; }
    public String getOrganizationGstin() { return organizationGstin; }
    public void setOrganizationGstin(String organizationGstin) { this.organizationGstin = organizationGstin; }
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
    public String getPeriodName() { return periodName; }
    public void setPeriodName(String periodName) { this.periodName = periodName; }
    public LocalDate getPeriodStart() { return periodStart; }
    public void setPeriodStart(LocalDate periodStart) { this.periodStart = periodStart; }
    public LocalDate getPeriodEnd() { return periodEnd; }
    public void setPeriodEnd(LocalDate periodEnd) { this.periodEnd = periodEnd; }
    public int getEligibleDays() { return eligibleDays; }
    public void setEligibleDays(int eligibleDays) { this.eligibleDays = eligibleDays; }
    public int getTotalPeriodDays() { return totalPeriodDays; }
    public void setTotalPeriodDays(int totalPeriodDays) { this.totalPeriodDays = totalPeriodDays; }
    public PayrollRunStatus getRunStatus() { return runStatus; }
    public void setRunStatus(PayrollRunStatus runStatus) { this.runStatus = runStatus; }
    public OffsetDateTime getFinalizedAt() { return finalizedAt; }
    public void setFinalizedAt(OffsetDateTime finalizedAt) { this.finalizedAt = finalizedAt; }
    public OffsetDateTime getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(OffsetDateTime generatedAt) { this.generatedAt = generatedAt; }
    public BigDecimal getGrossEarnings() { return grossEarnings; }
    public void setGrossEarnings(BigDecimal grossEarnings) { this.grossEarnings = grossEarnings; }
    public BigDecimal getTotalDeductions() { return totalDeductions; }
    public void setTotalDeductions(BigDecimal totalDeductions) { this.totalDeductions = totalDeductions; }
    public BigDecimal getEmployerContributions() { return employerContributions; }
    public void setEmployerContributions(BigDecimal employerContributions) { this.employerContributions = employerContributions; }
    public BigDecimal getNetSalary() { return netSalary; }
    public void setNetSalary(BigDecimal netSalary) { this.netSalary = netSalary; }
    public BigDecimal getTdsDeducted() { return tdsDeducted; }
    public void setTdsDeducted(BigDecimal tdsDeducted) { this.tdsDeducted = tdsDeducted; }
    public List<PayrollRunItemLineResponse> getEarningsLines() { return earningsLines; }
    public void setEarningsLines(List<PayrollRunItemLineResponse> earningsLines) { this.earningsLines = earningsLines; }
    public List<PayrollRunItemLineResponse> getDeductionLines() { return deductionLines; }
    public void setDeductionLines(List<PayrollRunItemLineResponse> deductionLines) { this.deductionLines = deductionLines; }
    public List<PayrollRunItemLineResponse> getEmployerContributionLines() { return employerContributionLines; }
    public void setEmployerContributionLines(List<PayrollRunItemLineResponse> employerContributionLines) { this.employerContributionLines = employerContributionLines; }
}
