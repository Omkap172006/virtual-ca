package com.virtualca.dto.hr;

import com.virtualca.model.hr.TaxRegime;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class PayrollTaxConfigRequest {

    @NotBlank(message = "Financial year is required")
    private String financialYear;

    private String assessmentYear;

    @NotNull(message = "Tax regime is required")
    private TaxRegime regime;

    @NotNull(message = "Effective start date is required")
    private LocalDate effectiveStartDate;

    @NotNull(message = "Effective end date is required")
    private LocalDate effectiveEndDate;

    @NotNull
    @DecimalMin(value = "0.0")
    private BigDecimal standardDeduction = BigDecimal.ZERO;

    private boolean rebateEnabled = false;
    private BigDecimal rebateIncomeLimit;
    private BigDecimal rebateMaxAmount;
    private boolean surchargeEnabled = false;
    private boolean marginalReliefEnabled = false;

    @NotNull
    @DecimalMin(value = "0.0")
    @DecimalMax(value = "100.0")
    private BigDecimal cessRatePercent = BigDecimal.ZERO;

    private String roundingMode = "HALF_UP";
    private int roundingScale = 0;
    private boolean sampleConfig = false;
    private boolean unsupportedRuleFlag = false;
    private String unsupportedRuleNote;

    @NotEmpty(message = "At least one tax slab is required")
    @Valid
    private List<TaxSlabDto> slabs = new ArrayList<>();

    @Valid
    private List<TaxRuleDto> rules = new ArrayList<>();

    public String getFinancialYear() { return financialYear; }
    public void setFinancialYear(String financialYear) { this.financialYear = financialYear; }
    public String getAssessmentYear() { return assessmentYear; }
    public void setAssessmentYear(String assessmentYear) { this.assessmentYear = assessmentYear; }
    public TaxRegime getRegime() { return regime; }
    public void setRegime(TaxRegime regime) { this.regime = regime; }
    public LocalDate getEffectiveStartDate() { return effectiveStartDate; }
    public void setEffectiveStartDate(LocalDate effectiveStartDate) { this.effectiveStartDate = effectiveStartDate; }
    public LocalDate getEffectiveEndDate() { return effectiveEndDate; }
    public void setEffectiveEndDate(LocalDate effectiveEndDate) { this.effectiveEndDate = effectiveEndDate; }
    public BigDecimal getStandardDeduction() { return standardDeduction; }
    public void setStandardDeduction(BigDecimal standardDeduction) { this.standardDeduction = standardDeduction; }
    public boolean isRebateEnabled() { return rebateEnabled; }
    public void setRebateEnabled(boolean rebateEnabled) { this.rebateEnabled = rebateEnabled; }
    public BigDecimal getRebateIncomeLimit() { return rebateIncomeLimit; }
    public void setRebateIncomeLimit(BigDecimal rebateIncomeLimit) { this.rebateIncomeLimit = rebateIncomeLimit; }
    public BigDecimal getRebateMaxAmount() { return rebateMaxAmount; }
    public void setRebateMaxAmount(BigDecimal rebateMaxAmount) { this.rebateMaxAmount = rebateMaxAmount; }
    public boolean isSurchargeEnabled() { return surchargeEnabled; }
    public void setSurchargeEnabled(boolean surchargeEnabled) { this.surchargeEnabled = surchargeEnabled; }
    public boolean isMarginalReliefEnabled() { return marginalReliefEnabled; }
    public void setMarginalReliefEnabled(boolean marginalReliefEnabled) { this.marginalReliefEnabled = marginalReliefEnabled; }
    public BigDecimal getCessRatePercent() { return cessRatePercent; }
    public void setCessRatePercent(BigDecimal cessRatePercent) { this.cessRatePercent = cessRatePercent; }
    public String getRoundingMode() { return roundingMode; }
    public void setRoundingMode(String roundingMode) { this.roundingMode = roundingMode; }
    public int getRoundingScale() { return roundingScale; }
    public void setRoundingScale(int roundingScale) { this.roundingScale = roundingScale; }
    public boolean isSampleConfig() { return sampleConfig; }
    public void setSampleConfig(boolean sampleConfig) { this.sampleConfig = sampleConfig; }
    public boolean isUnsupportedRuleFlag() { return unsupportedRuleFlag; }
    public void setUnsupportedRuleFlag(boolean unsupportedRuleFlag) { this.unsupportedRuleFlag = unsupportedRuleFlag; }
    public String getUnsupportedRuleNote() { return unsupportedRuleNote; }
    public void setUnsupportedRuleNote(String unsupportedRuleNote) { this.unsupportedRuleNote = unsupportedRuleNote; }
    public List<TaxSlabDto> getSlabs() { return slabs; }
    public void setSlabs(List<TaxSlabDto> slabs) { this.slabs = slabs; }
    public List<TaxRuleDto> getRules() { return rules; }
    public void setRules(List<TaxRuleDto> rules) { this.rules = rules; }
}
