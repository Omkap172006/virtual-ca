package com.virtualca.dto.hr;

import com.virtualca.model.hr.TaxRuleType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public class TaxRuleDto {

    private UUID id;

    @NotNull(message = "Rule type is required")
    private TaxRuleType ruleType;

    @NotBlank(message = "Category code is required")
    private String categoryCode;

    private String categoryName;
    private BigDecimal thresholdFrom;
    private BigDecimal thresholdTo;
    private BigDecimal ratePercent;
    private BigDecimal maxLimitAmount;
    private boolean requiresApproval = true;
    private int displayOrder = 1;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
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
