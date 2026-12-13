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

    @Size(max = 255)
    private String dispatchFromAddressLine1;
    @Size(max = 255)
    private String dispatchFromAddressLine2;
    @Size(max = 100)
    private String dispatchFromCity;
    @Size(max = 6)
    private String dispatchFromPincode;
    @Size(max = 2)
    private String dispatchFromStateCode;

    @Size(max = 255)
    private String shipToAddressLine1;
    @Size(max = 255)
    private String shipToAddressLine2;
    @Size(max = 100)
    private String shipToCity;
    @Size(max = 6)
    private String shipToPincode;
    @Size(max = 2)
    private String shipToStateCode;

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
    public List<GstDocumentLineRequest> getLines() { return lines; }
    public void setLines(List<GstDocumentLineRequest> lines) { this.lines = lines; }
}
