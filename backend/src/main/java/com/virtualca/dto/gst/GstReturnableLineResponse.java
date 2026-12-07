package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstSupplyCategory;

import java.math.BigDecimal;
import java.util.UUID;

public class GstReturnableLineResponse {

    private UUID originalDocumentLineId;
    private int lineNumber;
    private String description;
    private String hsnSacCode;
    private UUID itemId;
    private String itemSku;
    private String itemName;
    private String itemType;
    private UUID warehouseId;
    private String warehouseCode;
    private UUID unitId;
    private String unitCode;
    private BigDecimal originalQuantity;
    private BigDecimal returnedQuantity;
    private BigDecimal remainingReturnableQuantity;
    private BigDecimal unitPrice;
    private BigDecimal discount;
    private UUID taxRateId;
    private BigDecimal taxRatePercent;
    private BigDecimal cessPercent;
    private UUID accountId;
    private boolean itcEligible;
    private GstSupplyCategory supplyCategory;
    private BigDecimal originalIssueUnitCost;

    public UUID getOriginalDocumentLineId() { return originalDocumentLineId; }
    public void setOriginalDocumentLineId(UUID originalDocumentLineId) { this.originalDocumentLineId = originalDocumentLineId; }
    public int getLineNumber() { return lineNumber; }
    public void setLineNumber(int lineNumber) { this.lineNumber = lineNumber; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getHsnSacCode() { return hsnSacCode; }
    public void setHsnSacCode(String hsnSacCode) { this.hsnSacCode = hsnSacCode; }
    public UUID getItemId() { return itemId; }
    public void setItemId(UUID itemId) { this.itemId = itemId; }
    public String getItemSku() { return itemSku; }
    public void setItemSku(String itemSku) { this.itemSku = itemSku; }
    public String getItemName() { return itemName; }
    public void setItemName(String itemName) { this.itemName = itemName; }
    public String getItemType() { return itemType; }
    public void setItemType(String itemType) { this.itemType = itemType; }
    public UUID getWarehouseId() { return warehouseId; }
    public void setWarehouseId(UUID warehouseId) { this.warehouseId = warehouseId; }
    public String getWarehouseCode() { return warehouseCode; }
    public void setWarehouseCode(String warehouseCode) { this.warehouseCode = warehouseCode; }
    public UUID getUnitId() { return unitId; }
    public void setUnitId(UUID unitId) { this.unitId = unitId; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public BigDecimal getOriginalQuantity() { return originalQuantity; }
    public void setOriginalQuantity(BigDecimal originalQuantity) { this.originalQuantity = originalQuantity; }
    public BigDecimal getReturnedQuantity() { return returnedQuantity; }
    public void setReturnedQuantity(BigDecimal returnedQuantity) { this.returnedQuantity = returnedQuantity; }
    public BigDecimal getRemainingReturnableQuantity() { return remainingReturnableQuantity; }
    public void setRemainingReturnableQuantity(BigDecimal remainingReturnableQuantity) { this.remainingReturnableQuantity = remainingReturnableQuantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public BigDecimal getDiscount() { return discount; }
    public void setDiscount(BigDecimal discount) { this.discount = discount; }
    public UUID getTaxRateId() { return taxRateId; }
    public void setTaxRateId(UUID taxRateId) { this.taxRateId = taxRateId; }
    public BigDecimal getTaxRatePercent() { return taxRatePercent; }
    public void setTaxRatePercent(BigDecimal taxRatePercent) { this.taxRatePercent = taxRatePercent; }
    public BigDecimal getCessPercent() { return cessPercent; }
    public void setCessPercent(BigDecimal cessPercent) { this.cessPercent = cessPercent; }
    public UUID getAccountId() { return accountId; }
    public void setAccountId(UUID accountId) { this.accountId = accountId; }
    public boolean isItcEligible() { return itcEligible; }
    public void setItcEligible(boolean itcEligible) { this.itcEligible = itcEligible; }
    public GstSupplyCategory getSupplyCategory() { return supplyCategory; }
    public void setSupplyCategory(GstSupplyCategory supplyCategory) { this.supplyCategory = supplyCategory; }
    public BigDecimal getOriginalIssueUnitCost() { return originalIssueUnitCost; }
    public void setOriginalIssueUnitCost(BigDecimal originalIssueUnitCost) { this.originalIssueUnitCost = originalIssueUnitCost; }
}
