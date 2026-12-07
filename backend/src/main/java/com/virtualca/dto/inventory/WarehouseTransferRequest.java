package com.virtualca.dto.inventory;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public class WarehouseTransferRequest {

    @NotNull(message = "Source warehouse is required")
    private UUID sourceWarehouseId;

    @NotNull(message = "Target warehouse is required")
    private UUID targetWarehouseId;

    @NotNull(message = "Movement date is required")
    private LocalDate movementDate;

    @Size(max = 500)
    private String notes;

    private boolean autoPost = false;

    @NotEmpty(message = "At least one transfer line is required")
    @Valid
    private List<Line> lines;

    public static class Line {
        @NotNull(message = "Item is required")
        private UUID itemId;

        @NotNull(message = "Unit is required")
        private UUID unitId;

        @NotNull(message = "Quantity is required")
        @DecimalMin(value = "0.0001", message = "Quantity must be positive")
        private BigDecimal quantity;

        public UUID getItemId() { return itemId; }
        public void setItemId(UUID itemId) { this.itemId = itemId; }
        public UUID getUnitId() { return unitId; }
        public void setUnitId(UUID unitId) { this.unitId = unitId; }
        public BigDecimal getQuantity() { return quantity; }
        public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    }

    public UUID getSourceWarehouseId() { return sourceWarehouseId; }
    public void setSourceWarehouseId(UUID sourceWarehouseId) { this.sourceWarehouseId = sourceWarehouseId; }
    public UUID getTargetWarehouseId() { return targetWarehouseId; }
    public void setTargetWarehouseId(UUID targetWarehouseId) { this.targetWarehouseId = targetWarehouseId; }
    public LocalDate getMovementDate() { return movementDate; }
    public void setMovementDate(LocalDate movementDate) { this.movementDate = movementDate; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public boolean isAutoPost() { return autoPost; }
    public void setAutoPost(boolean autoPost) { this.autoPost = autoPost; }
    public List<Line> getLines() { return lines; }
    public void setLines(List<Line> lines) { this.lines = lines; }
}
