package com.virtualca.dto.accounting.fixedassets;

import com.virtualca.model.accounting.DepreciationMethod;

import java.math.BigDecimal;
import java.util.UUID;

public class FixedAssetCategoryRequest {
    private String code;
    private String name;
    private String description;
    private DepreciationMethod defaultMethod = DepreciationMethod.SLM;
    private Integer defaultUsefulLifeMonths;
    private BigDecimal defaultResidualPercent = new BigDecimal("5.0000");
    private UUID assetAccountId;
    private UUID accumDeprAccountId;
    private UUID deprExpenseAccountId;
    private UUID disposalGainLossAccountId;
    private Boolean isActive;
    private Long version;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public DepreciationMethod getDefaultMethod() { return defaultMethod; }
    public void setDefaultMethod(DepreciationMethod defaultMethod) { this.defaultMethod = defaultMethod; }
    public Integer getDefaultUsefulLifeMonths() { return defaultUsefulLifeMonths; }
    public void setDefaultUsefulLifeMonths(Integer defaultUsefulLifeMonths) { this.defaultUsefulLifeMonths = defaultUsefulLifeMonths; }
    public BigDecimal getDefaultResidualPercent() { return defaultResidualPercent; }
    public void setDefaultResidualPercent(BigDecimal defaultResidualPercent) { this.defaultResidualPercent = defaultResidualPercent; }
    public UUID getAssetAccountId() { return assetAccountId; }
    public void setAssetAccountId(UUID assetAccountId) { this.assetAccountId = assetAccountId; }
    public UUID getAccumDeprAccountId() { return accumDeprAccountId; }
    public void setAccumDeprAccountId(UUID accumDeprAccountId) { this.accumDeprAccountId = accumDeprAccountId; }
    public UUID getDeprExpenseAccountId() { return deprExpenseAccountId; }
    public void setDeprExpenseAccountId(UUID deprExpenseAccountId) { this.deprExpenseAccountId = deprExpenseAccountId; }
    public UUID getDisposalGainLossAccountId() { return disposalGainLossAccountId; }
    public void setDisposalGainLossAccountId(UUID disposalGainLossAccountId) { this.disposalGainLossAccountId = disposalGainLossAccountId; }
    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean active) { isActive = active; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}
