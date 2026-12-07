package com.virtualca.dto.inventory;

import com.virtualca.model.inventory.InventoryCostingMethod;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public class InventorySettingsRequest {

    @NotNull(message = "Costing method is required")
    private InventoryCostingMethod costingMethod;

    private boolean allowNegativeStock = false;
    private UUID defaultInventoryAccountId;
    private UUID defaultCogsAccountId;
    private UUID defaultAdjustmentAccountId;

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
}
