package com.virtualca.model.hr;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "payroll_tds_calculation")
public class PayrollTdsCalculation {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "employee_id", nullable = false)
    private UUID employeeId;

    @Column(name = "financial_year", nullable = false, length = 20)
    private String financialYear;

    @Column(name = "payroll_period_id")
    private UUID payrollPeriodId;

    @Column(name = "payroll_run_id")
    private UUID payrollRunId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TaxRegime regime;

    @Column(name = "tax_config_id", nullable = false)
    private UUID taxConfigId;

    @Column(name = "config_version", nullable = false)
    private int configVersion;

    @Column(name = "projected_annual_gross", nullable = false, precision = 19, scale = 4)
    private BigDecimal projectedAnnualGross = BigDecimal.ZERO;

    @Column(name = "projected_taxable_salary", nullable = false, precision = 19, scale = 4)
    private BigDecimal projectedTaxableSalary = BigDecimal.ZERO;

    @Column(name = "eligible_deductions", nullable = false, precision = 19, scale = 4)
    private BigDecimal eligibleDeductions = BigDecimal.ZERO;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal exemptions = BigDecimal.ZERO;

    @Column(name = "taxable_income", nullable = false, precision = 19, scale = 4)
    private BigDecimal taxableIncome = BigDecimal.ZERO;

    @Column(name = "tax_before_rebate", nullable = false, precision = 19, scale = 4)
    private BigDecimal taxBeforeRebate = BigDecimal.ZERO;

    @Column(name = "rebate_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal rebateAmount = BigDecimal.ZERO;

    @Column(name = "surcharge_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal surchargeAmount = BigDecimal.ZERO;

    @Column(name = "marginal_relief_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal marginalReliefAmount = BigDecimal.ZERO;

    @Column(name = "cess_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal cessAmount = BigDecimal.ZERO;

    @Column(name = "annual_estimated_tax", nullable = false, precision = 19, scale = 4)
    private BigDecimal annualEstimatedTax = BigDecimal.ZERO;

    @Column(name = "tds_already_deducted", nullable = false, precision = 19, scale = 4)
    private BigDecimal tdsAlreadyDeducted = BigDecimal.ZERO;

    @Column(name = "remaining_estimated_tax", nullable = false, precision = 19, scale = 4)
    private BigDecimal remainingEstimatedTax = BigDecimal.ZERO;

    @Column(name = "remaining_periods", nullable = false)
    private int remainingPeriods = 1;

    @Column(name = "suggested_monthly_tds", nullable = false, precision = 19, scale = 4)
    private BigDecimal suggestedMonthlyTds = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "calculation_status", nullable = false, length = 20)
    private PayrollItemCalculationStatus calculationStatus = PayrollItemCalculationStatus.CALCULATED;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "input_snapshot_json", nullable = false, columnDefinition = "TEXT")
    private String inputSnapshotJson;

    @Column(name = "output_snapshot_json", nullable = false, columnDefinition = "TEXT")
    private String outputSnapshotJson;

    @Column(name = "recalculation_of_id")
    private UUID recalculationOfId;

    @Column(name = "calculated_by")
    private UUID calculatedBy;

    @Column(name = "calculated_at", nullable = false)
    private OffsetDateTime calculatedAt = OffsetDateTime.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getEmployeeId() { return employeeId; }
    public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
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
