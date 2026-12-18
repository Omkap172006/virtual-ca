package com.virtualca.dto.hr;

import com.virtualca.model.hr.TaxRegime;

import java.math.BigDecimal;
import java.util.UUID;

public class PayrollTdsReportRow {

    private UUID employeeId;
    private String employeeCode;
    private String employeeName;
    private String financialYear;
    private TaxRegime regime;
    private BigDecimal projectedAnnualGross = BigDecimal.ZERO;
    private BigDecimal taxableIncome = BigDecimal.ZERO;
    private BigDecimal annualEstimatedTax = BigDecimal.ZERO;
    private BigDecimal tdsAlreadyDeducted = BigDecimal.ZERO;
    private BigDecimal suggestedMonthlyTds = BigDecimal.ZERO;
    private BigDecimal actualRunTdsDeducted = BigDecimal.ZERO;
    private BigDecimal remainingEstimatedTax = BigDecimal.ZERO;

    public UUID getEmployeeId() { return employeeId; }
    public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
    public String getEmployeeCode() { return employeeCode; }
    public void setEmployeeCode(String employeeCode) { this.employeeCode = employeeCode; }
    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
    public String getFinancialYear() { return financialYear; }
    public void setFinancialYear(String financialYear) { this.financialYear = financialYear; }
    public TaxRegime getRegime() { return regime; }
    public void setRegime(TaxRegime regime) { this.regime = regime; }
    public BigDecimal getProjectedAnnualGross() { return projectedAnnualGross; }
    public void setProjectedAnnualGross(BigDecimal projectedAnnualGross) { this.projectedAnnualGross = projectedAnnualGross; }
    public BigDecimal getTaxableIncome() { return taxableIncome; }
    public void setTaxableIncome(BigDecimal taxableIncome) { this.taxableIncome = taxableIncome; }
    public BigDecimal getAnnualEstimatedTax() { return annualEstimatedTax; }
    public void setAnnualEstimatedTax(BigDecimal annualEstimatedTax) { this.annualEstimatedTax = annualEstimatedTax; }
    public BigDecimal getTdsAlreadyDeducted() { return tdsAlreadyDeducted; }
    public void setTdsAlreadyDeducted(BigDecimal tdsAlreadyDeducted) { this.tdsAlreadyDeducted = tdsAlreadyDeducted; }
    public BigDecimal getSuggestedMonthlyTds() { return suggestedMonthlyTds; }
    public void setSuggestedMonthlyTds(BigDecimal suggestedMonthlyTds) { this.suggestedMonthlyTds = suggestedMonthlyTds; }
    public BigDecimal getActualRunTdsDeducted() { return actualRunTdsDeducted; }
    public void setActualRunTdsDeducted(BigDecimal actualRunTdsDeducted) { this.actualRunTdsDeducted = actualRunTdsDeducted; }
    public BigDecimal getRemainingEstimatedTax() { return remainingEstimatedTax; }
    public void setRemainingEstimatedTax(BigDecimal remainingEstimatedTax) { this.remainingEstimatedTax = remainingEstimatedTax; }
}
