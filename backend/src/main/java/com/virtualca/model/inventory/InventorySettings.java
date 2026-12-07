package com.virtualca.model.inventory;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "inventory_settings")
public class InventorySettings {

    @Id
    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "costing_method", nullable = false, length = 30)
    private InventoryCostingMethod costingMethod = InventoryCostingMethod.WEIGHTED_AVERAGE;

    @Column(name = "allow_negative_stock", nullable = false)
    private boolean allowNegativeStock = false;

    @Column(name = "default_inventory_account_id")
    private UUID defaultInventoryAccountId;

    @Column(name = "default_cogs_account_id")
    private UUID defaultCogsAccountId;

    @Column(name = "default_adjustment_account_id")
    private UUID defaultAdjustmentAccountId;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Version
    @Column(nullable = false)
    private long version = 0L;

    public InventorySettings() {}

    @PrePersist
    protected void onCreate() {
        OffsetDateTime now = OffsetDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = OffsetDateTime.now();
    }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public InventoryCostingMethod getCostingMethod() { return costingMethod; }
    public void setCostingMethod(InventoryCostingMethod costingMethod) { this.costingMethod = costingMethod; }
    public boolean isAllowNegativeStock() { return allowNegativeStock; }
    public void setAllowNegativeStock(boolean allowNegativeStock) { this.allowNegativeStock = allowNegativeStock; }
    public UUID getDefaultInventoryAccountId() { return defaultInventoryAccountId; }
    public void setDefaultInventoryAccountId(UUID defaultInventoryAccountId) { this.defaultInventoryAccountId = defaultInventoryAccountId; }
    public UUID getDefaultCogsAccountId() { return defaultCogsAccountId; }
    public void setDefaultCogsAccountId(UUID defaultCogsAccountId) { this.defaultCogsAccountId = defaultCogsAccountId; }
    public UUID getDefaultAdjustmentAccountId() { return defaultAdjustmentAccountId; }
    public void setDefaultAdjustmentAccountId(UUID defaultAdjustmentAccountId) { this.defaultAdjustmentAccountId = defaultAdjustmentAccountId; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public UUID getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(UUID updatedBy) { this.updatedBy = updatedBy; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
}
