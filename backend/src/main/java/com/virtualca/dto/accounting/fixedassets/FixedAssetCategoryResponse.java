package com.virtualca.dto.accounting.fixedassets;

import com.virtualca.model.accounting.DepreciationMethod;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public class FixedAssetCategoryResponse {
    private UUID id;
    private UUID organizationId;
    private String code;
    private String name;
    private String description;
    private DepreciationMethod defaultMethod;
    private int defaultUsefulLifeMonths;
    private BigDecimal defaultResidualPercent;
    private UUID assetAccountId;
    private String assetAccountName;
    private UUID accumDeprAccountId;
    private String accumDeprAccountName;
    private UUID deprExpenseAccountId;
    private String deprExpenseAccountName;
    private UUID disposalGainLossAccountId;
    private String disposalGainLossAccountName;
    private boolean isActive;
    private Long version;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public DepreciationMethod getDefaultMethod() { return defaultMethod; }
    public void setDefaultMethod(DepreciationMethod defaultMethod) { this.defaultMethod = defaultMethod; }
    public int getDefaultUsefulLifeMonths() { return defaultUsefulLifeMonths; }
    public void setDefaultUsefulLifeMonths(int defaultUsefulLifeMonths) { this.defaultUsefulLifeMonths = defaultUsefulLifeMonths; }
    public BigDecimal getDefaultResidualPercent() { return defaultResidualPercent; }
    public void setDefaultResidualPercent(BigDecimal defaultResidualPercent) { this.defaultResidualPercent = defaultResidualPercent; }
    public UUID getAssetAccountId() { return assetAccountId; }
    public void setAssetAccountId(UUID assetAccountId) { this.assetAccountId = assetAccountId; }
    public String getAssetAccountName() { return assetAccountName; }
    public void setAssetAccountName(String assetAccountName) { this.assetAccountName = assetAccountName; }
    public UUID getAccumDeprAccountId() { return accumDeprAccountId; }
    public void setAccumDeprAccountId(UUID accumDeprAccountId) { this.accumDeprAccountId = accumDeprAccountId; }
    public String getAccumDeprAccountName() { return accumDeprAccountName; }
    public void setAccumDeprAccountName(String accumDeprAccountName) { this.accumDeprAccountName = accumDeprAccountName; }
    public UUID getDeprExpenseAccountId() { return deprExpenseAccountId; }
    public void setDeprExpenseAccountId(UUID deprExpenseAccountId) { this.deprExpenseAccountId = deprExpenseAccountId; }
    public String getDeprExpenseAccountName() { return deprExpenseAccountName; }
    public void setDeprExpenseAccountName(String deprExpenseAccountName) { this.deprExpenseAccountName = deprExpenseAccountName; }
    public UUID getDisposalGainLossAccountId() { return disposalGainLossAccountId; }
    public void setDisposalGainLossAccountId(UUID disposalGainLossAccountId) { this.disposalGainLossAccountId = disposalGainLossAccountId; }
    public String getDisposalGainLossAccountName() { return disposalGainLossAccountName; }
    public void setDisposalGainLossAccountName(String disposalGainLossAccountName) { this.disposalGainLossAccountName = disposalGainLossAccountName; }
    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { isActive = active; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
