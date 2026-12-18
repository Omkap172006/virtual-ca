package com.virtualca.dto.hr;

import com.virtualca.model.hr.PayrollItemCalculationStatus;
import com.virtualca.model.hr.TaxRegime;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public class PayrollTdsCalculationResponse {

    private UUID id;
    private UUID organizationId;
    private UUID employeeId;
    private String employeeCode;
    private String employeeName;
    private String financialYear;
    private UUID payrollPeriodId;
    private UUID payrollRunId;
    private TaxRegime regime;
    private UUID taxConfigId;
    private int configVersion;
    private BigDecimal projectedAnnualGross;
    private BigDecimal projectedTaxableSalary;
    private BigDecimal eligibleDeductions;
    private BigDecimal exemptions;
    private BigDecimal taxableIncome;
    private BigDecimal taxBeforeRebate;
    private BigDecimal rebateAmount;
    private BigDecimal surchargeAmount;
    private BigDecimal marginalReliefAmount;
    private BigDecimal cessAmount;
    private BigDecimal annualEstimatedTax;
    private BigDecimal tdsAlreadyDeducted;
    private BigDecimal remainingEstimatedTax;
    private int remainingPeriods;
    private BigDecimal suggestedMonthlyTds;
    private PayrollItemCalculationStatus calculationStatus;
    private String errorMessage;
    private String inputSnapshotJson;
    private String outputSnapshotJson;
    private UUID recalculationOfId;
    private UUID calculatedBy;
    private OffsetDateTime calculatedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getEmployeeId() { return employeeId; }
    public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
    public String getEmployeeCode() { return employeeCode; }
    public void setEmployeeCode(String employeeCode) { this.employeeCode = employeeCode; }
    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
    public String getFinancialYear() { return financialYear; }
    public void setFinancialYear(String financialYear) { this.financialYear = financialYear; }
    public UUID getPayrollPeriodId() { return payrollPeriodId; }
    public void setPayrollPeriodId(UUID payrollPeriodId) { this.payrollPeriodId = payrollPeriodId; }
    public UUID getPayrollRunId() { return payrollRunId; }
    public void setPayrollRunId(UUID payrollRunId) { this.payrollRunId = payrollRunId; }
    public TaxRegime getRegime() { return regime; }
    public void setRegime(TaxRegime regime) { this.regime = regime; }
    public UUID getTaxConfigId() { return taxConfigId; }
    public void setTaxConfigId(UUID taxConfigId) { this.taxConfigId = taxConfigId; }
    public int getConfigVersion() { return configVersion; }
    public void setConfigVersion(int configVersion) { this.configVersion = configVersion; }
    public BigDecimal getProjectedAnnualGross() { return projectedAnnualGross; }
    public void setProjectedAnnualGross(BigDecimal projectedAnnualGross) { this.projectedAnnualGross = projectedAnnualGross; }
    public BigDecimal getProjectedTaxableSalary() { return projectedTaxableSalary; }
    public void setProjectedTaxableSalary(BigDecimal projectedTaxableSalary) { this.projectedTaxableSalary = projectedTaxableSalary; }
    public BigDecimal getEligibleDeductions() { return eligibleDeductions; }
    public void setEligibleDeductions(BigDecimal eligibleDeductions) { this.eligibleDeductions = eligibleDeductions; }
    public BigDecimal getExemptions() { return exemptions; }
    public void setExemptions(BigDecimal exemptions) { this.exemptions = exemptions; }
    public BigDecimal getTaxableIncome() { return taxableIncome; }
    public void setTaxableIncome(BigDecimal taxableIncome) { this.taxableIncome = taxableIncome; }
    public BigDecimal getTaxBeforeRebate() { return taxBeforeRebate; }
    public void setTaxBeforeRebate(BigDecimal taxBeforeRebate) { this.taxBeforeRebate = taxBeforeRebate; }
    public BigDecimal getRebateAmount() { return rebateAmount; }
    public void setRebateAmount(BigDecimal rebateAmount) { this.rebateAmount = rebateAmount; }
    public BigDecimal getSurchargeAmount() { return surchargeAmount; }
    public void setSurchargeAmount(BigDecimal surchargeAmount) { this.surchargeAmount = surchargeAmount; }
    public BigDecimal getMarginalReliefAmount() { return marginalReliefAmount; }
    public void setMarginalReliefAmount(BigDecimal marginalReliefAmount) { this.marginalReliefAmount = marginalReliefAmount; }
    public BigDecimal getCessAmount() { return cessAmount; }
    public void setCessAmount(BigDecimal cessAmount) { this.cessAmount = cessAmount; }
    public BigDecimal getAnnualEstimatedTax() { return annualEstimatedTax; }
    public void setAnnualEstimatedTax(BigDecimal annualEstimatedTax) { this.annualEstimatedTax = annualEstimatedTax; }
    public BigDecimal getTdsAlreadyDeducted() { return tdsAlreadyDeducted; }
    public void setTdsAlreadyDeducted(BigDecimal tdsAlreadyDeducted) { this.tdsAlreadyDeducted = tdsAlreadyDeducted; }
    public BigDecimal getRemainingEstimatedTax() { return remainingEstimatedTax; }
    public void setRemainingEstimatedTax(BigDecimal remainingEstimatedTax) { this.remainingEstimatedTax = remainingEstimatedTax; }
    public int getRemainingPeriods() { return remainingPeriods; }
    public void setRemainingPeriods(int remainingPeriods) { this.remainingPeriods = remainingPeriods; }
    public BigDecimal getSuggestedMonthlyTds() { return suggestedMonthlyTds; }
    public void setSuggestedMonthlyTds(BigDecimal suggestedMonthlyTds) { this.suggestedMonthlyTds = suggestedMonthlyTds; }
    public PayrollItemCalculationStatus getCalculationStatus() { return calculationStatus; }
    public void setCalculationStatus(PayrollItemCalculationStatus calculationStatus) { this.calculationStatus = calculationStatus; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getInputSnapshotJson() { return inputSnapshotJson; }
    public void setInputSnapshotJson(String inputSnapshotJson) { this.inputSnapshotJson = inputSnapshotJson; }
    public String getOutputSnapshotJson() { return outputSnapshotJson; }
    public void setOutputSnapshotJson(String outputSnapshotJson) { this.outputSnapshotJson = outputSnapshotJson; }
    public UUID getRecalculationOfId() { return recalculationOfId; }
    public void setRecalculationOfId(UUID recalculationOfId) { this.recalculationOfId = recalculationOfId; }
    public UUID getCalculatedBy() { return calculatedBy; }
    public void setCalculatedBy(UUID calculatedBy) { this.calculatedBy = calculatedBy; }
    public OffsetDateTime getCalculatedAt() { return calculatedAt; }
    public void setCalculatedAt(OffsetDateTime calculatedAt) { this.calculatedAt = calculatedAt; }
}
