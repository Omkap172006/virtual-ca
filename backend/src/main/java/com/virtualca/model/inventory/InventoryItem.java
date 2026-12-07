package com.virtualca.model.inventory;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "inventory_item")
public class InventoryItem {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(length = 64)
    private String sku;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "item_type", nullable = false, length = 20)
    private InventoryItemType itemType;

    @Column(name = "category_id")
    private UUID categoryId;

    @Column(name = "base_unit_id", nullable = false)
    private UUID baseUnitId;

    @Column(name = "hsn_sac_code", length = 16)
    private String hsnSacCode;

    @Column(name = "default_tax_rate_id")
    private UUID defaultTaxRateId;

    @Column(name = "purchase_price", nullable = false, precision = 19, scale = 4)
    private BigDecimal purchasePrice = BigDecimal.ZERO;

    @Column(name = "selling_price", nullable = false, precision = 19, scale = 4)
    private BigDecimal sellingPrice = BigDecimal.ZERO;

    @Column(name = "reorder_level", nullable = false, precision = 19, scale = 4)
    private BigDecimal reorderLevel = BigDecimal.ZERO;

    @Column(name = "inventory_account_id")
    private UUID inventoryAccountId;

    @Column(name = "cogs_account_id")
    private UUID cogsAccountId;

    @Column(name = "sales_account_id")
    private UUID salesAccountId;

    @Column(name = "purchase_account_id")
    private UUID purchaseAccountId;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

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

    public InventoryItem() {}

    @PrePersist
    protected void onCreate() {
        if (this.id == null) this.id = UUID.randomUUID();
        OffsetDateTime now = OffsetDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = OffsetDateTime.now();
    }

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
    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { isActive = active; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public UUID getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(UUID updatedBy) { this.updatedBy = updatedBy; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
}
