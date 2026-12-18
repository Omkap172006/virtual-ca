package com.virtualca.dto.hr;

import com.virtualca.model.hr.TaxConfigStatus;
import com.virtualca.model.hr.TaxRegime;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class PayrollTaxConfigResponse {

    private UUID id;
    private UUID organizationId;
    private String financialYear;
    private String assessmentYear;
    private TaxRegime regime;
    private int configVersion;
    private LocalDate effectiveStartDate;
    private LocalDate effectiveEndDate;
    private TaxConfigStatus status;
    private BigDecimal standardDeduction;
    private boolean rebateEnabled;
    private BigDecimal rebateIncomeLimit;
    private BigDecimal rebateMaxAmount;
    private boolean surchargeEnabled;
    private boolean marginalReliefEnabled;
    private BigDecimal cessRatePercent;
    private String roundingMode;
    private int roundingScale;
    private boolean sampleConfig;
    private boolean unsupportedRuleFlag;
    private String unsupportedRuleNote;
    private UUID createdBy;
    private UUID approvedBy;
    private OffsetDateTime approvedAt;
    private OffsetDateTime archivedAt;
    private List<TaxSlabDto> slabs = new ArrayList<>();
    private List<TaxRuleDto> rules = new ArrayList<>();
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public String getFinancialYear() { return financialYear; }
    public void setFinancialYear(String financialYear) { this.financialYear = financialYear; }
    public String getAssessmentYear() { return assessmentYear; }
    public void setAssessmentYear(String assessmentYear) { this.assessmentYear = assessmentYear; }
    public TaxRegime getRegime() { return regime; }
    public void setRegime(TaxRegime regime) { this.regime = regime; }
    public int getConfigVersion() { return configVersion; }
    public void setConfigVersion(int configVersion) { this.configVersion = configVersion; }
    public LocalDate getEffectiveStartDate() { return effectiveStartDate; }
    public void setEffectiveStartDate(LocalDate effectiveStartDate) { this.effectiveStartDate = effectiveStartDate; }
    public LocalDate getEffectiveEndDate() { return effectiveEndDate; }
    public void setEffectiveEndDate(LocalDate effectiveEndDate) { this.effectiveEndDate = effectiveEndDate; }
    public TaxConfigStatus getStatus() { return status; }
    public void setStatus(TaxConfigStatus status) { this.status = status; }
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
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public UUID getApprovedBy() { return approvedBy; }
    public void setApprovedBy(UUID approvedBy) { this.approvedBy = approvedBy; }
    public OffsetDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(OffsetDateTime approvedAt) { this.approvedAt = approvedAt; }
    public OffsetDateTime getArchivedAt() { return archivedAt; }
    public void setArchivedAt(OffsetDateTime archivedAt) { this.archivedAt = archivedAt; }
    public List<TaxSlabDto> getSlabs() { return slabs; }
    public void setSlabs(List<TaxSlabDto> slabs) { this.slabs = slabs; }
    public List<TaxRuleDto> getRules() { return rules; }
    public void setRules(List<TaxRuleDto> rules) { this.rules = rules; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
