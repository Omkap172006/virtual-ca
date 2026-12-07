package com.virtualca.dto.inventory;

import com.virtualca.model.inventory.InventoryItemType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

public class InventoryItemRequest {

    @Size(max = 64, message = "SKU must not exceed 64 characters")
    private String sku;

    @NotBlank(message = "Item name is required")
    @Size(max = 255, message = "Item name must not exceed 255 characters")
    private String name;

    @Size(max = 1000, message = "Description must not exceed 1000 characters")
    private String description;

    @NotNull(message = "Item type is required")
    private InventoryItemType itemType;

    private UUID categoryId;

    @NotNull(message = "Base unit is required")
    private UUID baseUnitId;

    @Size(max = 16, message = "HSN/SAC code must not exceed 16 characters")
    private String hsnSacCode;

    private UUID defaultTaxRateId;

    @NotNull(message = "Purchase price is required")
    @DecimalMin(value = "0.0000", message = "Purchase price must be non-negative")
    private BigDecimal purchasePrice = BigDecimal.ZERO;

    @NotNull(message = "Selling price is required")
    @DecimalMin(value = "0.0000", message = "Selling price must be non-negative")
    private BigDecimal sellingPrice = BigDecimal.ZERO;

    @NotNull(message = "Reorder level is required")
    @DecimalMin(value = "0.0000", message = "Reorder level must be non-negative")
    private BigDecimal reorderLevel = BigDecimal.ZERO;

    private UUID inventoryAccountId;
    private UUID cogsAccountId;
    private UUID salesAccountId;
    private UUID purchaseAccountId;

    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public InventoryItemType getItemType() { return itemType; }
    public void setItemType(InventoryItemType itemType) { this.itemType = itemType; }
    public UUID getCategoryId() { return categoryId; }
    public void setCategoryId(UUID categoryId) { this.categoryId = categoryId; }
    public UUID getBaseUnitId() { return baseUnitId; }
    public void setBaseUnitId(UUID baseUnitId) { this.baseUnitId = baseUnitId; }
    public String getHsnSacCode() { return hsnSacCode; }
    public void setHsnSacCode(String hsnSacCode) { this.hsnSacCode = hsnSacCode; }
    public UUID getDefaultTaxRateId() { return defaultTaxRateId; }
    public void setDefaultTaxRateId(UUID defaultTaxRateId) { this.defaultTaxRateId = defaultTaxRateId; }
    public BigDecimal getPurchasePrice() { return purchasePrice; }
    public void setPurchasePrice(BigDecimal purchasePrice) { this.purchasePrice = purchasePrice; }
    public BigDecimal getSellingPrice() { return sellingPrice; }
    public void setSellingPrice(BigDecimal sellingPrice) { this.sellingPrice = sellingPrice; }
    public BigDecimal getReorderLevel() { return reorderLevel; }
    public void setReorderLevel(BigDecimal reorderLevel) { this.reorderLevel = reorderLevel; }
    public UUID getInventoryAccountId() { return inventoryAccountId; }
    public void setInventoryAccountId(UUID inventoryAccountId) { this.inventoryAccountId = inventoryAccountId; }
    public UUID getCogsAccountId() { return cogsAccountId; }
    public void setCogsAccountId(UUID cogsAccountId) { this.cogsAccountId = cogsAccountId; }
    public UUID getSalesAccountId() { return salesAccountId; }
    public void setSalesAccountId(UUID salesAccountId) { this.salesAccountId = salesAccountId; }
    public UUID getPurchaseAccountId() { return purchaseAccountId; }
    public void setPurchaseAccountId(UUID purchaseAccountId) { this.purchaseAccountId = purchaseAccountId; }
}
