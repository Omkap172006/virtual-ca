package com.virtualca.dto.inventory;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class StockAdjustmentRequest {

    public enum AdjustmentDirection {
        GAIN,
        LOSS
    }

    @NotNull(message = "Adjustment direction (GAIN/LOSS) is required")
    private AdjustmentDirection adjustmentType;

    @NotNull(message = "Item is required")
    private UUID itemId;

    @NotNull(message = "Warehouse is required")
    private UUID warehouseId;

    @NotNull(message = "Unit is required")
    private UUID unitId;

    @NotNull(message = "Quantity is required")
    @DecimalMin(value = "0.0001", message = "Quantity must be positive")
    private BigDecimal quantity;

    @DecimalMin(value = "0.0000", message = "Unit cost must be non-negative")
    private BigDecimal unitCost;

    @NotNull(message = "Adjustment account is required")
    private UUID adjustmentAccountId;

    @NotNull(message = "Movement date is required")
    private LocalDate movementDate;

    @NotBlank(message = "Adjustment reason is required in notes")
    @Size(max = 500)
    private String notes;

    private boolean autoPost = false;

    public AdjustmentDirection getAdjustmentType() { return adjustmentType; }
    public void setAdjustmentType(AdjustmentDirection adjustmentType) { this.adjustmentType = adjustmentType; }
    public UUID getItemId() { return itemId; }
    public void setItemId(UUID itemId) { this.itemId = itemId; }
    public UUID getWarehouseId() { return warehouseId; }
    public void setWarehouseId(UUID warehouseId) { this.warehouseId = warehouseId; }
    public UUID getUnitId() { return unitId; }
    public void setUnitId(UUID unitId) { this.unitId = unitId; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }
    public UUID getAdjustmentAccountId() { return adjustmentAccountId; }
    public void setAdjustmentAccountId(UUID adjustmentAccountId) { this.adjustmentAccountId = adjustmentAccountId; }
    public LocalDate getMovementDate() { return movementDate; }
    public void setMovementDate(LocalDate movementDate) { this.movementDate = movementDate; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public boolean isAutoPost() { return autoPost; }
    public void setAutoPost(boolean autoPost) { this.autoPost = autoPost; }
}
