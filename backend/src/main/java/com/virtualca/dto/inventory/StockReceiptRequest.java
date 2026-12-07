package com.virtualca.dto.inventory;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public class StockReceiptRequest {

    @NotNull(message = "Movement date is required")
    private LocalDate movementDate;

    @Size(max = 40)
    private String sourceType;

    private UUID sourceId;

    @Size(max = 500)
    private String notes;

    private boolean autoPost = false;

    @NotEmpty(message = "At least one receipt line is required")
    @Valid
    private List<Line> lines;

    public static class Line {
        @NotNull(message = "Item is required")
        private UUID itemId;

        @NotNull(message = "Warehouse is required")
        private UUID warehouseId;

        @NotNull(message = "Unit is required")
        private UUID unitId;

        @NotNull(message = "Quantity is required")
        @DecimalMin(value = "0.0001", message = "Quantity must be positive")
        private BigDecimal quantity;

        @NotNull(message = "Unit cost is required")
        @DecimalMin(value = "0.0000", message = "Unit cost must be non-negative")
        private BigDecimal unitCost;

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
    }

    public LocalDate getMovementDate() { return movementDate; }
    public void setMovementDate(LocalDate movementDate) { this.movementDate = movementDate; }
    public String getSourceType() { return sourceType; }
    public void setSourceType(String sourceType) { this.sourceType = sourceType; }
    public UUID getSourceId() { return sourceId; }
    public void setSourceId(UUID sourceId) { this.sourceId = sourceId; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public boolean isAutoPost() { return autoPost; }
    public void setAutoPost(boolean autoPost) { this.autoPost = autoPost; }
    public List<Line> getLines() { return lines; }
    public void setLines(List<Line> lines) { this.lines = lines; }
}
