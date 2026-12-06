package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstItcEntryType;
import com.virtualca.model.gst.Gstr2bMatchStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public class GstItcAdjustmentRequest {

    @NotNull(message = "Return period ID is required")
    private UUID returnPeriodId;

    private UUID itcEntryId;
    private UUID sourceDocumentId;
    private UUID sourceDocumentLineId;

    @NotNull(message = "Entry type is required")
    private GstItcEntryType entryType;

    private BigDecimal cgstAmount = BigDecimal.ZERO;
    private BigDecimal sgstAmount = BigDecimal.ZERO;
    private BigDecimal igstAmount = BigDecimal.ZERO;
    private BigDecimal cessAmount = BigDecimal.ZERO;

    private Gstr2bMatchStatus gstr2bMatchStatus;

    @NotBlank(message = "Reason is required")
    private String reason;

    private String notes;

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
}
