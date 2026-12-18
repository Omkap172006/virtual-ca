package com.virtualca.dto.hr;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

public class PayrollReportSummaryResponse {

    private String financialYear;
    private int totalRuns;
    private int draftOrCalculatedRuns;
    private int approvedRuns;
    private int finalizedRuns;
    private int cancelledRuns;
    private BigDecimal totalGrossEarnings = BigDecimal.ZERO;
    private BigDecimal totalEmployeeDeductions = BigDecimal.ZERO;
    private BigDecimal totalEmployerContributions = BigDecimal.ZERO;
    private BigDecimal totalNetPayable = BigDecimal.ZERO;
    private BigDecimal totalAccruedNetPayable = BigDecimal.ZERO;
    private BigDecimal totalPostedPayments = BigDecimal.ZERO;
    private BigDecimal totalReversedPayments = BigDecimal.ZERO;
    private BigDecimal outstandingSalaryPayable = BigDecimal.ZERO;
    private BigDecimal totalEstimatedAnnualTds = BigDecimal.ZERO;
    private BigDecimal totalActualTdsDeducted = BigDecimal.ZERO;
    private Map<String, Long> regimeDistribution = new LinkedHashMap<>();
    private long activeEmployees;
    private long joiningsInPeriod;
    private long exitsInPeriod;

    public String getFinancialYear() { return financialYear; }
    public void setFinancialYear(String financialYear) { this.financialYear = financialYear; }
    public int getTotalRuns() { return totalRuns; }
    public void setTotalRuns(int totalRuns) { this.totalRuns = totalRuns; }
    public int getDraftOrCalculatedRuns() { return draftOrCalculatedRuns; }
    public void setDraftOrCalculatedRuns(int draftOrCalculatedRuns) { this.draftOrCalculatedRuns = draftOrCalculatedRuns; }
    public int getApprovedRuns() { return approvedRuns; }
    public void setApprovedRuns(int approvedRuns) { this.approvedRuns = approvedRuns; }
    public int getFinalizedRuns() { return finalizedRuns; }
    public void setFinalizedRuns(int finalizedRuns) { this.finalizedRuns = finalizedRuns; }
    public int getCancelledRuns() { return cancelledRuns; }
    public void setCancelledRuns(int cancelledRuns) { this.cancelledRuns = cancelledRuns; }
    public BigDecimal getTotalGrossEarnings() { return totalGrossEarnings; }
    public void setTotalGrossEarnings(BigDecimal totalGrossEarnings) { this.totalGrossEarnings = totalGrossEarnings; }
    public BigDecimal getTotalEmployeeDeductions() { return totalEmployeeDeductions; }
    public void setTotalEmployeeDeductions(BigDecimal totalEmployeeDeductions) { this.totalEmployeeDeductions = totalEmployeeDeductions; }
    public BigDecimal getTotalEmployerContributions() { return totalEmployerContributions; }
    public void setTotalEmployerContributions(BigDecimal totalEmployerContributions) { this.totalEmployerContributions = totalEmployerContributions; }
    public BigDecimal getTotalNetPayable() { return totalNetPayable; }
    public void setTotalNetPayable(BigDecimal totalNetPayable) { this.totalNetPayable = totalNetPayable; }
    public BigDecimal getTotalAccruedNetPayable() { return totalAccruedNetPayable; }
    public void setTotalAccruedNetPayable(BigDecimal totalAccruedNetPayable) { this.totalAccruedNetPayable = totalAccruedNetPayable; }
    public BigDecimal getTotalPostedPayments() { return totalPostedPayments; }
    public void setTotalPostedPayments(BigDecimal totalPostedPayments) { this.totalPostedPayments = totalPostedPayments; }
    public BigDecimal getTotalReversedPayments() { return totalReversedPayments; }
    public void setTotalReversedPayments(BigDecimal totalReversedPayments) { this.totalReversedPayments = totalReversedPayments; }
    public BigDecimal getOutstandingSalaryPayable() { return outstandingSalaryPayable; }
    public void setOutstandingSalaryPayable(BigDecimal outstandingSalaryPayable) { this.outstandingSalaryPayable = outstandingSalaryPayable; }
    public BigDecimal getTotalEstimatedAnnualTds() { return totalEstimatedAnnualTds; }
    public void setTotalEstimatedAnnualTds(BigDecimal totalEstimatedAnnualTds) { this.totalEstimatedAnnualTds = totalEstimatedAnnualTds; }
    public BigDecimal getTotalActualTdsDeducted() { return totalActualTdsDeducted; }
    public void setTotalActualTdsDeducted(BigDecimal totalActualTdsDeducted) { this.totalActualTdsDeducted = totalActualTdsDeducted; }
    public Map<String, Long> getRegimeDistribution() { return regimeDistribution; }
    public void setRegimeDistribution(Map<String, Long> regimeDistribution) { this.regimeDistribution = regimeDistribution; }
    public long getActiveEmployees() { return activeEmployees; }
    public void setActiveEmployees(long activeEmployees) { this.activeEmployees = activeEmployees; }
    public long getJoiningsInPeriod() { return joiningsInPeriod; }
    public void setJoiningsInPeriod(long joiningsInPeriod) { this.joiningsInPeriod = joiningsInPeriod; }
    public long getExitsInPeriod() { return exitsInPeriod; }
    public void setExitsInPeriod(long exitsInPeriod) { this.exitsInPeriod = exitsInPeriod; }
}
