package com.virtualca.model.gst;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "gst_document_line")
public class GstDocumentLine {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id", nullable = false)
    private GstDocument document;

    @Column(name = "line_number", nullable = false)
    private int lineNumber;

    @Column(nullable = false, length = 500)
    private String description;

    @Column(name = "hsn_sac_code", length = 16)
    private String hsnSacCode;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal quantity;

    @Column(name = "unit_price", nullable = false, precision = 19, scale = 4)
    private BigDecimal unitPrice;

    @Column(name = "discount_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(name = "tax_rate_id")
    private UUID taxRateId;

    @Column(name = "tax_rate_name", length = 100)
    private String taxRateName;

    @Column(name = "tax_rate_percent", nullable = false, precision = 7, scale = 4)
    private BigDecimal taxRatePercent = BigDecimal.ZERO;

    @Column(name = "cess_percent", nullable = false, precision = 7, scale = 4)
    private BigDecimal cessPercent = BigDecimal.ZERO;

    @Column(name = "taxable_value", nullable = false, precision = 19, scale = 4)
    private BigDecimal taxableValue = BigDecimal.ZERO;

    @Column(name = "cgst_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal cgstAmount = BigDecimal.ZERO;

    @Column(name = "sgst_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal sgstAmount = BigDecimal.ZERO;

    @Column(name = "igst_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal igstAmount = BigDecimal.ZERO;

    @Column(name = "cess_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal cessAmount = BigDecimal.ZERO;

    @Column(name = "line_total", nullable = false, precision = 19, scale = 4)
    private BigDecimal lineTotal = BigDecimal.ZERO;

    @Column(name = "account_id", nullable = false)
    private UUID accountId;

    @Column(name = "itc_eligible", nullable = false)
    private boolean itcEligible = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "supply_category", nullable = false, length = 30)
    private GstSupplyCategory supplyCategory = GstSupplyCategory.TAXABLE;

    @Column(name = "itc_ineligible_reason", length = 50)
    private String itcIneligibleReason;

    @Column(name = "item_id")
    private UUID itemId;

    @Column(name = "warehouse_id")
    private UUID warehouseId;

    @Column(name = "unit_id")
    private UUID unitId;

    @Column(name = "original_document_line_id")
    private UUID originalDocumentLineId;

    @Enumerated(EnumType.STRING)
    @Column(name = "debit_adjustment_mode", length = 30)
    private GstDebitAdjustmentMode debitAdjustmentMode;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    public GstDocumentLine() {}

    @PrePersist
    protected void onCreate() {
        if (this.id == null) this.id = UUID.randomUUID();
        this.createdAt = OffsetDateTime.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public GstDocument getDocument() { return document; }
    public void setDocument(GstDocument document) { this.document = document; }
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
    public String getItcIneligibleReason() { return itcIneligibleReason; }
    public void setItcIneligibleReason(String itcIneligibleReason) { this.itcIneligibleReason = itcIneligibleReason; }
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
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
}
