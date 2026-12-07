package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstDebitAdjustmentMode;
import com.virtualca.model.gst.GstSupplyCategory;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.UUID;

public class GstDocumentLineRequest {

    @NotBlank(message = "Line description is required")
    @Size(max = 500)
    private String description;

    @Size(max = 16)
    private String hsnSacCode;

    @NotNull(message = "Quantity is required")
    @DecimalMin(value = "0.0001", message = "Quantity must be greater than zero")
    private BigDecimal quantity;

    @NotNull(message = "Unit price is required")
    @DecimalMin(value = "0.0000", message = "Unit price cannot be negative")
    private BigDecimal unitPrice;

    @DecimalMin(value = "0.0000", message = "Discount amount cannot be negative")
    private BigDecimal discountAmount = BigDecimal.ZERO;

    private UUID taxRateId;

    @DecimalMin(value = "0.0000")
    @DecimalMax(value = "100.0000")
    private BigDecimal taxRatePercent;

    @DecimalMin(value = "0.0000")
    @DecimalMax(value = "100.0000")
    private BigDecimal cessPercent;

    @NotNull(message = "Account ID is required")
    private UUID accountId;

    private Boolean itcEligible = Boolean.TRUE;

    private GstSupplyCategory supplyCategory = GstSupplyCategory.TAXABLE;

    private UUID itemId;
    private UUID warehouseId;
    private UUID unitId;
    private UUID originalDocumentLineId;
    private GstDebitAdjustmentMode debitAdjustmentMode;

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
    public BigDecimal getTaxRatePercent() { return taxRatePercent; }
    public void setTaxRatePercent(BigDecimal taxRatePercent) { this.taxRatePercent = taxRatePercent; }
    public BigDecimal getCessPercent() { return cessPercent; }
    public void setCessPercent(BigDecimal cessPercent) { this.cessPercent = cessPercent; }
    public UUID getAccountId() { return accountId; }
    public void setAccountId(UUID accountId) { this.accountId = accountId; }
    public Boolean getItcEligible() { return itcEligible; }
    public void setItcEligible(Boolean itcEligible) { this.itcEligible = itcEligible; }
    public GstSupplyCategory getSupplyCategory() { return supplyCategory; }
    public void setSupplyCategory(GstSupplyCategory supplyCategory) { this.supplyCategory = supplyCategory; }
    public UUID getItemId() { return itemId; }
    public void setItemId(UUID itemId) { this.itemId = itemId; }
    public UUID getWarehouseId() { return warehouseId; }
    public void setWarehouseId(UUID warehouseId) { this.warehouseId = warehouseId; }
    public UUID getUnitId() { return unitId; }
    public void setUnitId(UUID unitId) { this.unitId = unitId; }
    public UUID getOriginalDocumentLineId() { return originalDocumentLineId; }
    public void setOriginalDocumentLineId(UUID originalDocumentLineId) { this.originalDocumentLineId = originalDocumentLineId; }
    public GstDebitAdjustmentMode getDebitAdjustmentMode() { return debitAdjustmentMode; }
    public void setDebitAdjustmentMode(GstDebitAdjustmentMode debitAdjustmentMode) { this.debitAdjustmentMode = debitAdjustmentMode; }
}
