package com.virtualca.dto.inventory;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class InventoryOpeningStockRequest {

    @Size(max = 64, message = "Reference number must not exceed 64 characters")
    private String referenceNumber;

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
    private BigDecimal unitCost = BigDecimal.ZERO;

    @NotNull(message = "Opening date is required")
    private LocalDate openingDate;

    @NotNull(message = "Equity account is required")
    private UUID equityAccountId;

    @Size(max = 500, message = "Notes must not exceed 500 characters")
    private String notes;

    public String getReferenceNumber() { return referenceNumber; }
    public void setReferenceNumber(String referenceNumber) { this.referenceNumber = referenceNumber; }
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
    public LocalDate getOpeningDate() { return openingDate; }
    public void setOpeningDate(LocalDate openingDate) { this.openingDate = openingDate; }
    public UUID getEquityAccountId() { return equityAccountId; }
    public void setEquityAccountId(UUID equityAccountId) { this.equityAccountId = equityAccountId; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
