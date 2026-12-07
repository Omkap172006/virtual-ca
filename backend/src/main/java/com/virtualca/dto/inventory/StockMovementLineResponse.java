package com.virtualca.dto.inventory;

import com.virtualca.model.inventory.InventoryMovementDirection;

import java.math.BigDecimal;
import java.util.UUID;

public class StockMovementLineResponse {

    private UUID id;
    private int lineNumber;
    private UUID itemId;
    private String itemSku;
    private String itemName;
    private String baseUnitCode;
    private UUID warehouseId;
    private String warehouseCode;
    private String warehouseName;
    private InventoryMovementDirection direction;
    private BigDecimal quantity;
    private BigDecimal unitCost;
    private BigDecimal totalValue;
    private UUID sourceLineId;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public int getLineNumber() { return lineNumber; }
    public void setLineNumber(int lineNumber) { this.lineNumber = lineNumber; }
    public UUID getItemId() { return itemId; }
    public void setItemId(UUID itemId) { this.itemId = itemId; }
    public String getItemSku() { return itemSku; }
    public void setItemSku(String itemSku) { this.itemSku = itemSku; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getBaseUnitCode() { return baseUnitCode; }
    public void setBaseUnitCode(String baseUnitCode) { this.baseUnitCode = baseUnitCode; }
    public UUID getWarehouseId() { return warehouseId; }
    public void setWarehouseId(UUID warehouseId) { this.warehouseId = warehouseId; }
    public String getWarehouseCode() { return warehouseCode; }
    public void setWarehouseCode(String warehouseCode) { this.warehouseCode = warehouseCode; }
    public String getWarehouseName() { return warehouseName; }
    public void setWarehouseName(String warehouseName) { this.warehouseName = warehouseName; }
    public InventoryMovementDirection getDirection() { return direction; }
    public void setDirection(InventoryMovementDirection direction) { this.direction = direction; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }
    public BigDecimal getTotalValue() { return totalValue; }
    public void setTotalValue(BigDecimal totalValue) { this.totalValue = totalValue; }
    public UUID getSourceLineId() { return sourceLineId; }
    public void setSourceLineId(UUID sourceLineId) { this.sourceLineId = sourceLineId; }
}
