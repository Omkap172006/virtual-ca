package com.virtualca.dto.inventory;

import com.virtualca.model.inventory.InventoryItemType;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public class InventoryItemResponse {

    private UUID id;
    private UUID organizationId;
    private String sku;
    private String name;
    private String description;
    private InventoryItemType itemType;
    private UUID categoryId;
    private String categoryName;
    private UUID baseUnitId;
    private String baseUnitCode;
    private String baseUnitName;
    private String hsnSacCode;
    private UUID defaultTaxRateId;
    private String defaultTaxRateName;
    private BigDecimal purchasePrice;
    private BigDecimal sellingPrice;
    private BigDecimal reorderLevel;
    private UUID inventoryAccountId;
    private UUID cogsAccountId;
    private UUID salesAccountId;
    private UUID purchaseAccountId;
    private boolean active;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
    private long version;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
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
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    public UUID getBaseUnitId() { return baseUnitId; }
    public void setBaseUnitId(UUID baseUnitId) { this.baseUnitId = baseUnitId; }
    public String getBaseUnitCode() { return baseUnitCode; }
    public void setBaseUnitCode(String baseUnitCode) { this.baseUnitCode = baseUnitCode; }
    public String getBaseUnitName() { return baseUnitName; }
    public void setBaseUnitName(String baseUnitName) { this.baseUnitName = baseUnitName; }
    public String getHsnSacCode() { return hsnSacCode; }
    public void setHsnSacCode(String hsnSacCode) { this.hsnSacCode = hsnSacCode; }
    public UUID getDefaultTaxRateId() { return defaultTaxRateId; }
    public void setDefaultTaxRateId(UUID defaultTaxRateId) { this.defaultTaxRateId = defaultTaxRateId; }
    public String getDefaultTaxRateName() { return defaultTaxRateName; }
    public void setDefaultTaxRateName(String defaultTaxRateName) { this.defaultTaxRateName = defaultTaxRateName; }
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
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
}
