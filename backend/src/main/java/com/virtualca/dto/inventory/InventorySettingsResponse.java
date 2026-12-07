package com.virtualca.dto.inventory;

import com.virtualca.model.inventory.InventoryCostingMethod;
import java.time.OffsetDateTime;
import java.util.UUID;

public class InventorySettingsResponse {

    private UUID organizationId;
    private InventoryCostingMethod costingMethod;
    private boolean allowNegativeStock;
    private boolean costingMethodLocked;
    private UUID defaultInventoryAccountId;
    private UUID defaultCogsAccountId;
    private UUID defaultAdjustmentAccountId;
    private OffsetDateTime updatedAt;
    private long version;

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public InventoryCostingMethod getCostingMethod() { return costingMethod; }
    public void setCostingMethod(InventoryCostingMethod costingMethod) { this.costingMethod = costingMethod; }
    public boolean isAllowNegativeStock() { return allowNegativeStock; }
    public void setAllowNegativeStock(boolean allowNegativeStock) { this.allowNegativeStock = allowNegativeStock; }
    public boolean isCostingMethodLocked() { return costingMethodLocked; }
    public void setCostingMethodLocked(boolean costingMethodLocked) { this.costingMethodLocked = costingMethodLocked; }
    public UUID getDefaultInventoryAccountId() { return defaultInventoryAccountId; }
    public void setDefaultInventoryAccountId(UUID defaultInventoryAccountId) { this.defaultInventoryAccountId = defaultInventoryAccountId; }
    public UUID getDefaultCogsAccountId() { return defaultCogsAccountId; }
    public void setDefaultCogsAccountId(UUID defaultCogsAccountId) { this.defaultCogsAccountId = defaultCogsAccountId; }
    public UUID getDefaultAdjustmentAccountId() { return defaultAdjustmentAccountId; }
    public void setDefaultAdjustmentAccountId(UUID defaultAdjustmentAccountId) { this.defaultAdjustmentAccountId = defaultAdjustmentAccountId; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
}
