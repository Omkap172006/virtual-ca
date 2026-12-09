package com.virtualca.model.accounting;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "fixed_asset_category")
public class FixedAssetCategory {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "code", nullable = false, length = 50)
    private String code;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "description", length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "default_method", nullable = false, length = 20)
    private DepreciationMethod defaultMethod = DepreciationMethod.SLM;

    @Column(name = "default_useful_life_months", nullable = false)
    private int defaultUsefulLifeMonths;

    @Column(name = "default_residual_percent", nullable = false, precision = 7, scale = 4)
    private BigDecimal defaultResidualPercent = new BigDecimal("5.0000");

    @Column(name = "asset_account_id", nullable = false)
    private UUID assetAccountId;

    @Column(name = "accum_depr_account_id", nullable = false)
    private UUID accumDeprAccountId;

    @Column(name = "depr_expense_account_id", nullable = false)
    private UUID deprExpenseAccountId;

    @Column(name = "disposal_gain_loss_account_id", nullable = false)
    private UUID disposalGainLossAccountId;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "created_by")
    private UUID createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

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
    public UUID getAccumDeprAccountId() { return accumDeprAccountId; }
    public void setAccumDeprAccountId(UUID accumDeprAccountId) { this.accumDeprAccountId = accumDeprAccountId; }
    public UUID getDeprExpenseAccountId() { return deprExpenseAccountId; }
    public void setDeprExpenseAccountId(UUID deprExpenseAccountId) { this.deprExpenseAccountId = deprExpenseAccountId; }
    public UUID getDisposalGainLossAccountId() { return disposalGainLossAccountId; }
    public void setDisposalGainLossAccountId(UUID disposalGainLossAccountId) { this.disposalGainLossAccountId = disposalGainLossAccountId; }
    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { isActive = active; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}
