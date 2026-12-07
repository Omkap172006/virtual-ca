package com.virtualca.dto.inventory;

import com.virtualca.model.inventory.InventoryOpeningStockStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public class InventoryOpeningStockResponse {

    private UUID id;
    private UUID organizationId;
    private String referenceNumber;
    private UUID itemId;
    private String itemSku;
    private String itemName;
    private UUID warehouseId;
    private String warehouseCode;
    private String warehouseName;
    private UUID unitId;
    private String unitCode;
    private String baseUnitCode;
    private BigDecimal enteredQuantity;
    private BigDecimal baseQuantity;
    private BigDecimal unitCost;
    private BigDecimal totalValue;
    private LocalDate openingDate;
    private UUID financialYearId;
    private UUID accountingPeriodId;
    private UUID equityAccountId;
    private InventoryOpeningStockStatus status;
    private UUID stockMovementId;
    private UUID reversalMovementId;
    private UUID journalEntryId;
    private UUID reversalJournalEntryId;
    private String notes;
    private OffsetDateTime postedAt;
    private OffsetDateTime reversedAt;
    private String reversalReason;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
    private long version;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public String getReferenceNumber() { return referenceNumber; }
    public void setReferenceNumber(String referenceNumber) { this.referenceNumber = referenceNumber; }
    public UUID getItemId() { return itemId; }
    public void setItemId(UUID itemId) { this.itemId = itemId; }
    public String getItemSku() { return itemSku; }
    public void setItemSku(String itemSku) { this.itemSku = itemSku; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public UUID getWarehouseId() { return warehouseId; }
    public void setWarehouseId(UUID warehouseId) { this.warehouseId = warehouseId; }
    public String getWarehouseCode() { return warehouseCode; }
    public void setWarehouseCode(String warehouseCode) { this.warehouseCode = warehouseCode; }
    public String getWarehouseName() { return warehouseName; }
    public void setWarehouseName(String warehouseName) { this.warehouseName = warehouseName; }
    public UUID getUnitId() { return unitId; }
    public void setUnitId(UUID unitId) { this.unitId = unitId; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public String getBaseUnitCode() { return baseUnitCode; }
    public void setBaseUnitCode(String baseUnitCode) { this.baseUnitCode = baseUnitCode; }
    public BigDecimal getEnteredQuantity() { return enteredQuantity; }
    public void setEnteredQuantity(BigDecimal enteredQuantity) { this.enteredQuantity = enteredQuantity; }
    public BigDecimal getBaseQuantity() { return baseQuantity; }
    public void setBaseQuantity(BigDecimal baseQuantity) { this.baseQuantity = baseQuantity; }
    public BigDecimal getUnitCost() { return unitCost; }
    public void setUnitCost(BigDecimal unitCost) { this.unitCost = unitCost; }
    public BigDecimal getTotalValue() { return totalValue; }
    public void setTotalValue(BigDecimal totalValue) { this.totalValue = totalValue; }
    public LocalDate getOpeningDate() { return openingDate; }
    public void setOpeningDate(LocalDate openingDate) { this.openingDate = openingDate; }
    public UUID getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(UUID financialYearId) { this.financialYearId = financialYearId; }
    public UUID getAccountingPeriodId() { return accountingPeriodId; }
    public void setAccountingPeriodId(UUID accountingPeriodId) { this.accountingPeriodId = accountingPeriodId; }
    public UUID getEquityAccountId() { return equityAccountId; }
    public void setEquityAccountId(UUID equityAccountId) { this.equityAccountId = equityAccountId; }
    public InventoryOpeningStockStatus getStatus() { return status; }
    public void setStatus(InventoryOpeningStockStatus status) { this.status = status; }
    public UUID getStockMovementId() { return stockMovementId; }
    public void setStockMovementId(UUID stockMovementId) { this.stockMovementId = stockMovementId; }
    public UUID getReversalMovementId() { return reversalMovementId; }
    public void setReversalMovementId(UUID reversalMovementId) { this.reversalMovementId = reversalMovementId; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public UUID getReversalJournalEntryId() { return reversalJournalEntryId; }
    public void setReversalJournalEntryId(UUID reversalJournalEntryId) { this.reversalJournalEntryId = reversalJournalEntryId; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public OffsetDateTime getPostedAt() { return postedAt; }
    public void setPostedAt(OffsetDateTime postedAt) { this.postedAt = postedAt; }
    public OffsetDateTime getReversedAt() { return reversedAt; }
    public void setReversedAt(OffsetDateTime reversedAt) { this.reversedAt = reversedAt; }
    public String getReversalReason() { return reversalReason; }
    public void setReversalReason(String reversalReason) { this.reversalReason = reversalReason; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
}
