package com.virtualca.model.gst;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "gst_itc_adjustment")
public class GstItcAdjustment {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "return_period_id", nullable = false)
    private UUID returnPeriodId;

    @Column(name = "itc_entry_id")
    private UUID itcEntryId;

    @Column(name = "source_document_id")
    private UUID sourceDocumentId;

    @Column(name = "source_document_line_id")
    private UUID sourceDocumentLineId;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, length = 30)
    private GstItcEntryType entryType;

    @Column(name = "cgst_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal cgstAmount = BigDecimal.ZERO;

    @Column(name = "sgst_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal sgstAmount = BigDecimal.ZERO;

    @Column(name = "igst_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal igstAmount = BigDecimal.ZERO;

    @Column(name = "cess_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal cessAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "gstr2b_match_status", length = 30)
    private Gstr2bMatchStatus gstr2bMatchStatus;

    @Column(nullable = false, length = 255)
    private String reason;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    public GstItcAdjustment() {}

    @PrePersist
    protected void onCreate() {
        if (this.id == null) this.id = UUID.randomUUID();
        this.createdAt = OffsetDateTime.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getReturnPeriodId() { return returnPeriodId; }
    public void setReturnPeriodId(UUID returnPeriodId) { this.returnPeriodId = returnPeriodId; }
    public UUID getItcEntryId() { return itcEntryId; }
    public void setItcEntryId(UUID itcEntryId) { this.itcEntryId = itcEntryId; }
    public UUID getSourceDocumentId() { return sourceDocumentId; }
    public void setSourceDocumentId(UUID sourceDocumentId) { this.sourceDocumentId = sourceDocumentId; }
    public UUID getSourceDocumentLineId() { return sourceDocumentLineId; }
    public void setSourceDocumentLineId(UUID sourceDocumentLineId) { this.sourceDocumentLineId = sourceDocumentLineId; }
    public GstItcEntryType getEntryType() { return entryType; }
    public void setEntryType(GstItcEntryType entryType) { this.entryType = entryType; }
    public BigDecimal getCgstAmount() { return cgstAmount; }
    public void setCgstAmount(BigDecimal cgstAmount) { this.cgstAmount = cgstAmount; }
    public BigDecimal getSgstAmount() { return sgstAmount; }
    public void setSgstAmount(BigDecimal sgstAmount) { this.sgstAmount = sgstAmount; }
    public BigDecimal getIgstAmount() { return igstAmount; }
    public void setIgstAmount(BigDecimal igstAmount) { this.igstAmount = igstAmount; }
    public BigDecimal getCessAmount() { return cessAmount; }
    public void setCessAmount(BigDecimal cessAmount) { this.cessAmount = cessAmount; }
    public Gstr2bMatchStatus getGstr2bMatchStatus() { return gstr2bMatchStatus; }
    public void setGstr2bMatchStatus(Gstr2bMatchStatus gstr2bMatchStatus) { this.gstr2bMatchStatus = gstr2bMatchStatus; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
}
