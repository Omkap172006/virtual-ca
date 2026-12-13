package com.virtualca.model.gst;

import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "gst_document")
public class GstDocument {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 30)
    private GstDocumentType documentType;

    @Column(name = "document_number", nullable = false, length = 50)
    private String documentNumber;

    @Column(name = "document_date", nullable = false)
    private LocalDate documentDate;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "party_type", nullable = false, length = 20)
    private GstPartyType partyType;

    @Column(name = "party_id", nullable = false)
    private UUID partyId;

    @Column(name = "party_name", nullable = false)
    private String partyName;

    @Column(name = "party_gstin", length = 15)
    private String partyGstin;

    @Column(name = "supplier_state_code", nullable = false, length = 2)
    private String supplierStateCode;

    @Column(name = "place_of_supply_state_code", nullable = false, length = 2)
    private String placeOfSupplyStateCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "supply_type", nullable = false, length = 20)
    private GstSupplyType supplyType;

    @Column(name = "reverse_charge", nullable = false)
    private boolean reverseCharge = false;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GstDocumentStatus status = GstDocumentStatus.DRAFT;

    @Column(name = "original_document_id")
    private UUID originalDocumentId;

    @Column(name = "reversal_of_document_id")
    private UUID reversalOfDocumentId;

    @Column(name = "reversed_by_document_id")
    private UUID reversedByDocumentId;

    @Column(name = "financial_year_id")
    private UUID financialYearId;

    @Column(name = "accounting_period_id")
    private UUID accountingPeriodId;

    @Column(name = "journal_entry_id")
    private UUID journalEntryId;

    @Column(name = "subtotal_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal subtotalAmount = BigDecimal.ZERO;

    @Column(name = "discount_total", nullable = false, precision = 19, scale = 4)
    private BigDecimal discountTotal = BigDecimal.ZERO;

    @Column(name = "taxable_total", nullable = false, precision = 19, scale = 4)
    private BigDecimal taxableTotal = BigDecimal.ZERO;

    @Column(name = "cgst_total", nullable = false, precision = 19, scale = 4)
    private BigDecimal cgstTotal = BigDecimal.ZERO;

    @Column(name = "sgst_total", nullable = false, precision = 19, scale = 4)
    private BigDecimal sgstTotal = BigDecimal.ZERO;

    @Column(name = "igst_total", nullable = false, precision = 19, scale = 4)
    private BigDecimal igstTotal = BigDecimal.ZERO;

    @Column(name = "cess_total", nullable = false, precision = 19, scale = 4)
    private BigDecimal cessTotal = BigDecimal.ZERO;

    @Column(name = "round_off_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal roundOffAmount = BigDecimal.ZERO;

    @Column(name = "grand_total", nullable = false, precision = 19, scale = 4)
    private BigDecimal grandTotal = BigDecimal.ZERO;

    @Column(name = "paid_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal paidAmount = BigDecimal.ZERO;

    @Column(name = "outstanding_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal outstandingAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "settlement_status", nullable = false, length = 20)
    private GstSettlementStatus settlementStatus = GstSettlementStatus.UNPAID;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "dispatch_from_address_line1", length = 255)
    private String dispatchFromAddressLine1;

    @Column(name = "dispatch_from_address_line2", length = 255)
    private String dispatchFromAddressLine2;

    @Column(name = "dispatch_from_city", length = 100)
    private String dispatchFromCity;

    @Column(name = "dispatch_from_pincode", length = 6)
    private String dispatchFromPincode;

    @Column(name = "dispatch_from_state_code", length = 2)
    private String dispatchFromStateCode;

    @Column(name = "ship_to_address_line1", length = 255)
    private String shipToAddressLine1;

    @Column(name = "ship_to_address_line2", length = 255)
    private String shipToAddressLine2;

    @Column(name = "ship_to_city", length = 100)
    private String shipToCity;

    @Column(name = "ship_to_pincode", length = 6)
    private String shipToPincode;

    @Column(name = "ship_to_state_code", length = 2)
    private String shipToStateCode;

    @Version
    @Column(nullable = false)
    private long version = 0L;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "posted_by")
    private UUID postedBy;

    @Column(name = "posted_at")
    private OffsetDateTime postedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @OneToMany(mappedBy = "document", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("lineNumber ASC")
    @BatchSize(size = 25)
    private List<GstDocumentLine> lines = new ArrayList<>();

    public GstDocument() {}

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

    public void addLine(GstDocumentLine line) {
        lines.add(line);
        line.setDocument(this);
    }

    public void clearLines() {
        lines.forEach(l -> l.setDocument(null));
        lines.clear();
    }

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
    public BigDecimal getPaidAmount() { return paidAmount != null ? paidAmount : BigDecimal.ZERO; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount != null ? paidAmount : BigDecimal.ZERO; }
    public BigDecimal getOutstandingAmount() { return outstandingAmount != null ? outstandingAmount : BigDecimal.ZERO; }
    public void setOutstandingAmount(BigDecimal outstandingAmount) { this.outstandingAmount = outstandingAmount != null ? outstandingAmount : BigDecimal.ZERO; }
    public GstSettlementStatus getSettlementStatus() { return settlementStatus != null ? settlementStatus : GstSettlementStatus.UNPAID; }
    public void setSettlementStatus(GstSettlementStatus settlementStatus) { this.settlementStatus = settlementStatus != null ? settlementStatus : GstSettlementStatus.UNPAID; }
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
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public UUID getPostedBy() { return postedBy; }
    public void setPostedBy(UUID postedBy) { this.postedBy = postedBy; }
    public OffsetDateTime getPostedAt() { return postedAt; }
    public void setPostedAt(OffsetDateTime postedAt) { this.postedAt = postedAt; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
    public List<GstDocumentLine> getLines() { return lines; }
    public void setLines(List<GstDocumentLine> lines) { this.lines = lines; }
}
