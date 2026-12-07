package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstDebitAdjustmentMode;
import com.virtualca.model.gst.GstSupplyCategory;
import java.math.BigDecimal;
import java.util.UUID;

public class GstDocumentLineResponse {

    private UUID id;
    private int lineNumber;
    private String description;
    private String hsnSacCode;
    private BigDecimal quantity;
    private BigDecimal unitPrice;
    private BigDecimal discountAmount;
    private UUID taxRateId;
    private String taxRateName;
    private BigDecimal taxRatePercent;
    private BigDecimal cessPercent;
    private BigDecimal taxableValue;
    private BigDecimal cgstAmount;
    private BigDecimal sgstAmount;
    private BigDecimal igstAmount;
    private BigDecimal cessAmount;
    private BigDecimal lineTotal;
    private UUID accountId;
    private boolean itcEligible;
    private GstSupplyCategory supplyCategory;
    private UUID itemId;
    private String itemSku;
    private String itemName;
    private UUID warehouseId;
    private String warehouseCode;
    private UUID unitId;
    private String unitCode;
    private UUID originalDocumentLineId;
    private GstDebitAdjustmentMode debitAdjustmentMode;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public int getLineNumber() { return lineNumber; }
    public void setLineNumber(int lineNumber) { this.lineNumber = lineNumber; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getHsnSacCode() { return hsnSacCode; }
    public void setHsnSacCode(String hsnSacCode) { this.hsnSacCode = hsnSacCode; }
    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = discountAmount; }
    public UUID getTaxRateId() { return taxRateId; }
    public void setTaxRateId(UUID taxRateId) { this.taxRateId = taxRateId; }
    public String getTaxRateName() { return taxRateName; }
    public void setTaxRateName(String taxRateName) { this.taxRateName = taxRateName; }
    public BigDecimal getTaxRatePercent() { return taxRatePercent; }
    public void setTaxRatePercent(BigDecimal taxRatePercent) { this.taxRatePercent = taxRatePercent; }
    public BigDecimal getCessPercent() { return cessPercent; }
    public void setCessPercent(BigDecimal cessPercent) { this.cessPercent = cessPercent; }
    public BigDecimal getTaxableValue() { return taxableValue; }
    public void setTaxableValue(BigDecimal taxableValue) { this.taxableValue = taxableValue; }
    public BigDecimal getCgstAmount() { return cgstAmount; }
    public void setCgstAmount(BigDecimal cgstAmount) { this.cgstAmount = cgstAmount; }
    public BigDecimal getSgstAmount() { return sgstAmount; }
    public void setSgstAmount(BigDecimal sgstAmount) { this.sgstAmount = sgstAmount; }
    public BigDecimal getIgstAmount() { return igstAmount; }
    public void setIgstAmount(BigDecimal igstAmount) { this.igstAmount = igstAmount; }
    public BigDecimal getCessAmount() { return cessAmount; }
    public void setCessAmount(BigDecimal cessAmount) { this.cessAmount = cessAmount; }
    public BigDecimal getLineTotal() { return lineTotal; }
    public void setLineTotal(BigDecimal lineTotal) { this.lineTotal = lineTotal; }
    public UUID getAccountId() { return accountId; }
    public void setAccountId(UUID accountId) { this.accountId = accountId; }
    public boolean isItcEligible() { return itcEligible; }
    public void setItcEligible(boolean itcEligible) { this.itcEligible = itcEligible; }
    public GstSupplyCategory getSupplyCategory() { return supplyCategory; }
    public void setSupplyCategory(GstSupplyCategory supplyCategory) { this.supplyCategory = supplyCategory; }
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
    public UUID getUnitId() { return unitId; }
    public void setUnitId(UUID unitId) { this.unitId = unitId; }
    public String getUnitCode() { return unitCode; }
    public void setUnitCode(String unitCode) { this.unitCode = unitCode; }
    public UUID getOriginalDocumentLineId() { return originalDocumentLineId; }
    public void setOriginalDocumentLineId(UUID originalDocumentLineId) { this.originalDocumentLineId = originalDocumentLineId; }
    public GstDebitAdjustmentMode getDebitAdjustmentMode() { return debitAdjustmentMode; }
    public void setDebitAdjustmentMode(GstDebitAdjustmentMode debitAdjustmentMode) { this.debitAdjustmentMode = debitAdjustmentMode; }
}
