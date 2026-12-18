package com.virtualca.model.hr;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "payroll_tax_rule")
public class PayrollTaxRule {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "tax_config_id", nullable = false)
    private UUID taxConfigId;

    @Enumerated(EnumType.STRING)
    @Column(name = "rule_type", nullable = false, length = 30)
    private TaxRuleType ruleType;

    @Column(name = "category_code", nullable = false, length = 50)
    private String categoryCode;

    @Column(name = "category_name", length = 150)
    private String categoryName;

    @Column(name = "threshold_from", precision = 19, scale = 4)
    private BigDecimal thresholdFrom;

    @Column(name = "threshold_to", precision = 19, scale = 4)
    private BigDecimal thresholdTo;

    @Column(name = "rate_percent", precision = 7, scale = 4)
    private BigDecimal ratePercent;

    @Column(name = "max_limit_amount", precision = 19, scale = 4)
    private BigDecimal maxLimitAmount;

    @Column(name = "requires_approval", nullable = false)
    private boolean requiresApproval = true;

    @Column(name = "display_order", nullable = false)
    private int displayOrder = 1;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getTaxConfigId() { return taxConfigId; }
    public void setTaxConfigId(UUID taxConfigId) { this.taxConfigId = taxConfigId; }
    public TaxRuleType getRuleType() { return ruleType; }
    public void setRuleType(TaxRuleType ruleType) { this.ruleType = ruleType; }
    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    public BigDecimal getThresholdFrom() { return thresholdFrom; }
    public void setThresholdFrom(BigDecimal thresholdFrom) { this.thresholdFrom = thresholdFrom; }
    public BigDecimal getThresholdTo() { return thresholdTo; }
    public void setThresholdTo(BigDecimal thresholdTo) { this.thresholdTo = thresholdTo; }
    public BigDecimal getRatePercent() { return ratePercent; }
    public void setRatePercent(BigDecimal ratePercent) { this.ratePercent = ratePercent; }
    public BigDecimal getMaxLimitAmount() { return maxLimitAmount; }
    public void setMaxLimitAmount(BigDecimal maxLimitAmount) { this.maxLimitAmount = maxLimitAmount; }
    public boolean isRequiresApproval() { return requiresApproval; }
    public void setRequiresApproval(boolean requiresApproval) { this.requiresApproval = requiresApproval; }
    public int getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(int displayOrder) { this.displayOrder = displayOrder; }
}
