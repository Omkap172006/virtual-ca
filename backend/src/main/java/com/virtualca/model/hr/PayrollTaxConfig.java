package com.virtualca.model.hr;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "payroll_tax_config")
public class PayrollTaxConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "financial_year", nullable = false, length = 20)
    private String financialYear;

    @Column(name = "assessment_year", length = 20)
    private String assessmentYear;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TaxRegime regime;

    @Column(name = "config_version", nullable = false)
    private int configVersion = 1;

    @Column(name = "effective_start_date", nullable = false)
    private LocalDate effectiveStartDate;

    @Column(name = "effective_end_date", nullable = false)
    private LocalDate effectiveEndDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TaxConfigStatus status = TaxConfigStatus.DRAFT;

    @Column(name = "standard_deduction", nullable = false, precision = 19, scale = 4)
    private BigDecimal standardDeduction = BigDecimal.ZERO;

    @Column(name = "rebate_enabled", nullable = false)
    private boolean rebateEnabled = false;

    @Column(name = "rebate_income_limit", precision = 19, scale = 4)
    private BigDecimal rebateIncomeLimit;

    @Column(name = "rebate_max_amount", precision = 19, scale = 4)
    private BigDecimal rebateMaxAmount;

    @Column(name = "surcharge_enabled", nullable = false)
    private boolean surchargeEnabled = false;

    @Column(name = "marginal_relief_enabled", nullable = false)
    private boolean marginalReliefEnabled = false;

    @Column(name = "cess_rate_percent", nullable = false, precision = 7, scale = 4)
    private BigDecimal cessRatePercent = BigDecimal.ZERO;

    @Column(name = "rounding_mode", nullable = false, length = 20)
    private String roundingMode = "HALF_UP";

    @Column(name = "rounding_scale", nullable = false)
    private int roundingScale = 0;

    @Column(name = "is_sample_config", nullable = false)
    private boolean sampleConfig = false;

    @Column(name = "unsupported_rule_flag", nullable = false)
    private boolean unsupportedRuleFlag = false;

    @Column(name = "unsupported_rule_note", length = 500)
    private String unsupportedRuleNote;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @Column(name = "approved_at")
    private OffsetDateTime approvedAt;

    @Column(name = "archived_at")
    private OffsetDateTime archivedAt;

    @Version
    @Column(nullable = false)
    private long version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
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
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
}
