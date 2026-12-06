package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstDocumentType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class GstDocumentRequest {

    @NotNull(message = "Document type is required")
    private GstDocumentType documentType;

    @NotNull(message = "Document date is required")
    private LocalDate documentDate;

    private LocalDate dueDate;

    @NotNull(message = "Party ID is required")
    private UUID partyId;

    @Size(max = 2)
    private String supplierStateCode;

    @Size(max = 2)
    private String placeOfSupplyStateCode;

    private boolean reverseCharge = false;

    private UUID originalDocumentId;

    private String notes;

    @NotEmpty(message = "At least one line item is required")
    @Valid
    private List<GstDocumentLineRequest> lines = new ArrayList<>();

    public GstDocumentType getDocumentType() { return documentType; }
    public void setDocumentType(GstDocumentType documentType) { this.documentType = documentType; }
    public LocalDate getDocumentDate() { return documentDate; }
    public void setDocumentDate(LocalDate documentDate) { this.documentDate = documentDate; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public UUID getPartyId() { return partyId; }
    public void setPartyId(UUID partyId) { this.partyId = partyId; }
    public String getSupplierStateCode() { return supplierStateCode; }
    public void setSupplierStateCode(String supplierStateCode) { this.supplierStateCode = supplierStateCode; }
    public String getPlaceOfSupplyStateCode() { return placeOfSupplyStateCode; }
    public void setPlaceOfSupplyStateCode(String placeOfSupplyStateCode) { this.placeOfSupplyStateCode = placeOfSupplyStateCode; }
    public boolean isReverseCharge() { return reverseCharge; }
    public void setReverseCharge(boolean reverseCharge) { this.reverseCharge = reverseCharge; }
    public UUID getOriginalDocumentId() { return originalDocumentId; }
    public void setOriginalDocumentId(UUID originalDocumentId) { this.originalDocumentId = originalDocumentId; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public List<GstDocumentLineRequest> getLines() { return lines; }
    public void setLines(List<GstDocumentLineRequest> lines) { this.lines = lines; }
}
