package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstDocumentStatus;
import com.virtualca.model.gst.GstDocumentType;
import com.virtualca.model.gst.GstPartyType;
import com.virtualca.model.gst.GstSettlementStatus;
import com.virtualca.model.gst.GstSupplyType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class GstDocumentResponse {

    private UUID id;
    private UUID organizationId;
    private GstDocumentType documentType;
    private String documentNumber;
    private LocalDate documentDate;
    private LocalDate dueDate;
    private GstPartyType partyType;
    private UUID partyId;
    private String partyName;
    private String partyGstin;
    private String supplierStateCode;
    private String placeOfSupplyStateCode;
    private GstSupplyType supplyType;
    private boolean reverseCharge;
    private GstDocumentStatus status;
    private UUID originalDocumentId;
    private UUID reversalOfDocumentId;
    private UUID reversedByDocumentId;
    private UUID financialYearId;
    private UUID accountingPeriodId;
    private UUID journalEntryId;
    private UUID stockMovementId;
    private UUID cogsJournalEntryId;
    private BigDecimal subtotalAmount;
    private BigDecimal discountTotal;
    private BigDecimal taxableTotal;
    private BigDecimal cgstTotal;
    private BigDecimal sgstTotal;
    private BigDecimal igstTotal;
    private BigDecimal cessTotal;
    private BigDecimal roundOffAmount;
    private BigDecimal grandTotal;
    private BigDecimal paidAmount;
    private BigDecimal outstandingAmount;
    private GstSettlementStatus settlementStatus;
    private String creditLimitWarning;
    private String notes;
    private String dispatchFromAddressLine1;
    private String dispatchFromAddressLine2;
    private String dispatchFromCity;
    private String dispatchFromPincode;
    private String dispatchFromStateCode;
    private String shipToAddressLine1;
    private String shipToAddressLine2;
    private String shipToCity;
    private String shipToPincode;
    private String shipToStateCode;
    private OffsetDateTime postedAt;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
    private List<GstDocumentLineResponse> lines = new ArrayList<>();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public GstDocumentType getDocumentType() { return documentType; }
    public void setDocumentType(GstDocumentType documentType) { this.documentType = documentType; }
    public String getDocumentNumber() { return documentNumber; }
    public void setDocumentNumber(String documentNumber) { this.documentNumber = documentNumber; }
    public LocalDate getDocumentDate() { return documentDate; }
    public void setDocumentDate(LocalDate documentDate) { this.documentDate = documentDate; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public GstPartyType getPartyType() { return partyType; }
    public void setPartyType(GstPartyType partyType) { this.partyType = partyType; }
    public UUID getPartyId() { return partyId; }
    public void setPartyId(UUID partyId) { this.partyId = partyId; }
    public String getPartyName() { return partyName; }
    public void setPartyName(String partyName) { this.partyName = partyName; }
    public String getPartyGstin() { return partyGstin; }
    public void setPartyGstin(String partyGstin) { this.partyGstin = partyGstin; }
    public String getSupplierStateCode() { return supplierStateCode; }
    public void setSupplierStateCode(String supplierStateCode) { this.supplierStateCode = supplierStateCode; }
    public String getPlaceOfSupplyStateCode() { return placeOfSupplyStateCode; }
    public void setPlaceOfSupplyStateCode(String placeOfSupplyStateCode) { this.placeOfSupplyStateCode = placeOfSupplyStateCode; }
    public GstSupplyType getSupplyType() { return supplyType; }
    public void setSupplyType(GstSupplyType supplyType) { this.supplyType = supplyType; }
    public boolean isReverseCharge() { return reverseCharge; }
    public void setReverseCharge(boolean reverseCharge) { this.reverseCharge = reverseCharge; }
    public GstDocumentStatus getStatus() { return status; }
    public void setStatus(GstDocumentStatus status) { this.status = status; }
    public UUID getOriginalDocumentId() { return originalDocumentId; }
    public void setOriginalDocumentId(UUID originalDocumentId) { this.originalDocumentId = originalDocumentId; }
    public UUID getReversalOfDocumentId() { return reversalOfDocumentId; }
    public void setReversalOfDocumentId(UUID reversalOfDocumentId) { this.reversalOfDocumentId = reversalOfDocumentId; }
    public UUID getReversedByDocumentId() { return reversedByDocumentId; }
    public void setReversedByDocumentId(UUID reversedByDocumentId) { this.reversedByDocumentId = reversedByDocumentId; }
    public UUID getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(UUID financialYearId) { this.financialYearId = financialYearId; }
    public UUID getAccountingPeriodId() { return accountingPeriodId; }
    public void setAccountingPeriodId(UUID accountingPeriodId) { this.accountingPeriodId = accountingPeriodId; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public UUID getStockMovementId() { return stockMovementId; }
    public void setStockMovementId(UUID stockMovementId) { this.stockMovementId = stockMovementId; }
    public UUID getCogsJournalEntryId() { return cogsJournalEntryId; }
    public void setCogsJournalEntryId(UUID cogsJournalEntryId) { this.cogsJournalEntryId = cogsJournalEntryId; }
    public BigDecimal getSubtotalAmount() { return subtotalAmount; }
    public void setSubtotalAmount(BigDecimal subtotalAmount) { this.subtotalAmount = subtotalAmount; }
    public BigDecimal getDiscountTotal() { return discountTotal; }
    public void setDiscountTotal(BigDecimal discountTotal) { this.discountTotal = discountTotal; }
    public BigDecimal getTaxableTotal() { return taxableTotal; }
    public void setTaxableTotal(BigDecimal taxableTotal) { this.taxableTotal = taxableTotal; }
    public BigDecimal getCgstTotal() { return cgstTotal; }
    public void setCgstTotal(BigDecimal cgstTotal) { this.cgstTotal = cgstTotal; }
    public BigDecimal getSgstTotal() { return sgstTotal; }
    public void setSgstTotal(BigDecimal sgstTotal) { this.sgstTotal = sgstTotal; }
    public BigDecimal getIgstTotal() { return igstTotal; }
    public void setIgstTotal(BigDecimal igstTotal) { this.igstTotal = igstTotal; }
    public BigDecimal getCessTotal() { return cessTotal; }
    public void setCessTotal(BigDecimal cessTotal) { this.cessTotal = cessTotal; }
    public BigDecimal getRoundOffAmount() { return roundOffAmount; }
    public void setRoundOffAmount(BigDecimal roundOffAmount) { this.roundOffAmount = roundOffAmount; }
    public BigDecimal getGrandTotal() { return grandTotal; }
    public void setGrandTotal(BigDecimal grandTotal) { this.grandTotal = grandTotal; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public String getDispatchFromAddressLine1() { return dispatchFromAddressLine1; }
    public void setDispatchFromAddressLine1(String dispatchFromAddressLine1) { this.dispatchFromAddressLine1 = dispatchFromAddressLine1; }
    public String getDispatchFromAddressLine2() { return dispatchFromAddressLine2; }
    public void setDispatchFromAddressLine2(String dispatchFromAddressLine2) { this.dispatchFromAddressLine2 = dispatchFromAddressLine2; }
    public String getDispatchFromCity() { return dispatchFromCity; }
    public void setDispatchFromCity(String dispatchFromCity) { this.dispatchFromCity = dispatchFromCity; }
    public String getDispatchFromPincode() { return dispatchFromPincode; }
    public void setDispatchFromPincode(String dispatchFromPincode) { this.dispatchFromPincode = dispatchFromPincode; }
    public String getDispatchFromStateCode() { return dispatchFromStateCode; }
    public void setDispatchFromStateCode(String dispatchFromStateCode) { this.dispatchFromStateCode = dispatchFromStateCode; }
    public String getShipToAddressLine1() { return shipToAddressLine1; }
    public void setShipToAddressLine1(String shipToAddressLine1) { this.shipToAddressLine1 = shipToAddressLine1; }
    public String getShipToAddressLine2() { return shipToAddressLine2; }
    public void setShipToAddressLine2(String shipToAddressLine2) { this.shipToAddressLine2 = shipToAddressLine2; }
    public String getShipToCity() { return shipToCity; }
    public void setShipToCity(String shipToCity) { this.shipToCity = shipToCity; }
    public String getShipToPincode() { return shipToPincode; }
    public void setShipToPincode(String shipToPincode) { this.shipToPincode = shipToPincode; }
    public String getShipToStateCode() { return shipToStateCode; }
    public void setShipToStateCode(String shipToStateCode) { this.shipToStateCode = shipToStateCode; }
    public OffsetDateTime getPostedAt() { return postedAt; }
    public void setPostedAt(OffsetDateTime postedAt) { this.postedAt = postedAt; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
    public List<GstDocumentLineResponse> getLines() { return lines; }
    public void setLines(List<GstDocumentLineResponse> lines) { this.lines = lines; }
    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }
    public BigDecimal getOutstandingAmount() { return outstandingAmount; }
    public void setOutstandingAmount(BigDecimal outstandingAmount) { this.outstandingAmount = outstandingAmount; }
    public GstSettlementStatus getSettlementStatus() { return settlementStatus; }
    public void setSettlementStatus(GstSettlementStatus settlementStatus) { this.settlementStatus = settlementStatus; }
    public String getCreditLimitWarning() { return creditLimitWarning; }
    public void setCreditLimitWarning(String creditLimitWarning) { this.creditLimitWarning = creditLimitWarning; }
}
