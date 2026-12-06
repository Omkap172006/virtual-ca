package com.virtualca.model.gst;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "gst_itc_entry")
public class GstItcEntry {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "return_period_id", nullable = false)
    private UUID returnPeriodId;

    @Column(name = "source_document_id", nullable = false)
    private UUID sourceDocumentId;

    @Column(name = "source_document_line_id", nullable = false)
    private UUID sourceDocumentLineId;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, length = 30)
    private GstItcEntryType entryType;

    @Column(name = "accounting_itc_eligible", nullable = false)
    private boolean accountingItcEligible = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "statutory_status", nullable = false, length = 30)
    private GstItcStatutoryStatus statutoryStatus = GstItcStatutoryStatus.PENDING_REVIEW;

    @Enumerated(EnumType.STRING)
    @Column(name = "gstr2b_match_status", nullable = false, length = 30)
    private Gstr2bMatchStatus gstr2bMatchStatus = Gstr2bMatchStatus.UNMATCHED;

    @Column(name = "reverse_charge", nullable = false)
    private boolean reverseCharge = false;

    @Column(name = "cgst_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal cgstAmount = BigDecimal.ZERO;

    @Column(name = "sgst_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal sgstAmount = BigDecimal.ZERO;

    @Column(name = "igst_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal igstAmount = BigDecimal.ZERO;

    @Column(name = "cess_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal cessAmount = BigDecimal.ZERO;

    @Column(name = "reversed_cgst_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal reversedCgstAmount = BigDecimal.ZERO;

    @Column(name = "reversed_sgst_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal reversedSgstAmount = BigDecimal.ZERO;

    @Column(name = "reversed_igst_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal reversedIgstAmount = BigDecimal.ZERO;

    @Column(name = "reversed_cess_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal reversedCessAmount = BigDecimal.ZERO;

    @Column(name = "reclaimed_cgst_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal reclaimedCgstAmount = BigDecimal.ZERO;

    @Column(name = "reclaimed_sgst_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal reclaimedSgstAmount = BigDecimal.ZERO;

    @Column(name = "reclaimed_igst_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal reclaimedIgstAmount = BigDecimal.ZERO;

    @Column(name = "reclaimed_cess_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal reclaimedCessAmount = BigDecimal.ZERO;

    @Column(name = "ineligible_reason", length = 50)
    private String ineligibleReason;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Version
    @Column(nullable = false)
    private long version = 0L;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public GstItcEntry() {}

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
    public UUID getReturnPeriodId() { return returnPeriodId; }
    public void setReturnPeriodId(UUID returnPeriodId) { this.returnPeriodId = returnPeriodId; }
    public UUID getSourceDocumentId() { return sourceDocumentId; }
    public void setSourceDocumentId(UUID sourceDocumentId) { this.sourceDocumentId = sourceDocumentId; }
    public UUID getSourceDocumentLineId() { return sourceDocumentLineId; }
    public void setSourceDocumentLineId(UUID sourceDocumentLineId) { this.sourceDocumentLineId = sourceDocumentLineId; }
    public GstItcEntryType getEntryType() { return entryType; }
    public void setEntryType(GstItcEntryType entryType) { this.entryType = entryType; }
    public boolean isAccountingItcEligible() { return accountingItcEligible; }
    public void setAccountingItcEligible(boolean accountingItcEligible) { this.accountingItcEligible = accountingItcEligible; }
    public GstItcStatutoryStatus getStatutoryStatus() { return statutoryStatus; }
    public void setStatutoryStatus(GstItcStatutoryStatus statutoryStatus) { this.statutoryStatus = statutoryStatus; }
    public Gstr2bMatchStatus getGstr2bMatchStatus() { return gstr2bMatchStatus; }
    public void setGstr2bMatchStatus(Gstr2bMatchStatus gstr2bMatchStatus) { this.gstr2bMatchStatus = gstr2bMatchStatus; }
    public boolean isReverseCharge() { return reverseCharge; }
    public void setReverseCharge(boolean reverseCharge) { this.reverseCharge = reverseCharge; }
    public BigDecimal getCgstAmount() { return cgstAmount; }
    public void setCgstAmount(BigDecimal cgstAmount) { this.cgstAmount = cgstAmount; }
    public BigDecimal getSgstAmount() { return sgstAmount; }
    public void setSgstAmount(BigDecimal sgstAmount) { this.sgstAmount = sgstAmount; }
    public BigDecimal getIgstAmount() { return igstAmount; }
    public void setIgstAmount(BigDecimal igstAmount) { this.igstAmount = igstAmount; }
    public BigDecimal getCessAmount() { return cessAmount; }
    public void setCessAmount(BigDecimal cessAmount) { this.cessAmount = cessAmount; }
    public BigDecimal getReversedCgstAmount() { return reversedCgstAmount; }
    public void setReversedCgstAmount(BigDecimal reversedCgstAmount) { this.reversedCgstAmount = reversedCgstAmount; }
    public BigDecimal getReversedSgstAmount() { return reversedSgstAmount; }
    public void setReversedSgstAmount(BigDecimal reversedSgstAmount) { this.reversedSgstAmount = reversedSgstAmount; }
    public BigDecimal getReversedIgstAmount() { return reversedIgstAmount; }
    public void setReversedIgstAmount(BigDecimal reversedIgstAmount) { this.reversedIgstAmount = reversedIgstAmount; }
    public BigDecimal getReversedCessAmount() { return reversedCessAmount; }
    public void setReversedCessAmount(BigDecimal reversedCessAmount) { this.reversedCessAmount = reversedCessAmount; }
    public BigDecimal getReclaimedCgstAmount() { return reclaimedCgstAmount; }
    public void setReclaimedCgstAmount(BigDecimal reclaimedCgstAmount) { this.reclaimedCgstAmount = reclaimedCgstAmount; }
    public BigDecimal getReclaimedSgstAmount() { return reclaimedSgstAmount; }
    public void setReclaimedSgstAmount(BigDecimal reclaimedSgstAmount) { this.reclaimedSgstAmount = reclaimedSgstAmount; }
    public BigDecimal getReclaimedIgstAmount() { return reclaimedIgstAmount; }
    public void setReclaimedIgstAmount(BigDecimal reclaimedIgstAmount) { this.reclaimedIgstAmount = reclaimedIgstAmount; }
    public BigDecimal getReclaimedCessAmount() { return reclaimedCessAmount; }
    public void setReclaimedCessAmount(BigDecimal reclaimedCessAmount) { this.reclaimedCessAmount = reclaimedCessAmount; }
    public String getIneligibleReason() { return ineligibleReason; }
    public void setIneligibleReason(String ineligibleReason) { this.ineligibleReason = ineligibleReason; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public UUID getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(UUID updatedBy) { this.updatedBy = updatedBy; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
