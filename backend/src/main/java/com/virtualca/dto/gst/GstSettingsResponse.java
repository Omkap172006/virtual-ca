package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstFilingFrequency;
import com.virtualca.model.gst.GstRegistrationType;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public class GstSettingsResponse {

    private UUID id;
    private UUID organizationId;
    private String gstin;
    private String legalName;
    private String tradeName;
    private String stateCode;
    private String addressLine1;
    private String addressLine2;
    private String city;
    private String pincode;
    private GstRegistrationType registrationType;
    private LocalDate effectiveFrom;
    private GstFilingFrequency filingFrequency;
    private UUID outputCgstAccountId;
    private UUID outputSgstAccountId;
    private UUID outputIgstAccountId;
    private UUID outputCessAccountId;
    private UUID inputCgstAccountId;
    private UUID inputSgstAccountId;
    private UUID inputIgstAccountId;
    private UUID inputCessAccountId;
    private boolean isActive;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public String getGstin() { return gstin; }
    public void setGstin(String gstin) { this.gstin = gstin; }
    public String getLegalName() { return legalName; }
    public void setLegalName(String legalName) { this.legalName = legalName; }
    public String getTradeName() { return tradeName; }
    public void setTradeName(String tradeName) { this.tradeName = tradeName; }
    public String getStateCode() { return stateCode; }
    public void setStateCode(String stateCode) { this.stateCode = stateCode; }
    public String getAddressLine1() { return addressLine1; }
    public void setAddressLine1(String addressLine1) { this.addressLine1 = addressLine1; }
    public String getAddressLine2() { return addressLine2; }
    public void setAddressLine2(String addressLine2) { this.addressLine2 = addressLine2; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getPincode() { return pincode; }
    public void setPincode(String pincode) { this.pincode = pincode; }
    public GstRegistrationType getRegistrationType() { return registrationType; }
    public void setRegistrationType(GstRegistrationType registrationType) { this.registrationType = registrationType; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public GstFilingFrequency getFilingFrequency() { return filingFrequency; }
    public void setFilingFrequency(GstFilingFrequency filingFrequency) { this.filingFrequency = filingFrequency; }
    public UUID getOutputCgstAccountId() { return outputCgstAccountId; }
    public void setOutputCgstAccountId(UUID outputCgstAccountId) { this.outputCgstAccountId = outputCgstAccountId; }
    public UUID getOutputSgstAccountId() { return outputSgstAccountId; }
    public void setOutputSgstAccountId(UUID outputSgstAccountId) { this.outputSgstAccountId = outputSgstAccountId; }
    public UUID getOutputIgstAccountId() { return outputIgstAccountId; }
    public void setOutputIgstAccountId(UUID outputIgstAccountId) { this.outputIgstAccountId = outputIgstAccountId; }
    public UUID getOutputCessAccountId() { return outputCessAccountId; }
    public void setOutputCessAccountId(UUID outputCessAccountId) { this.outputCessAccountId = outputCessAccountId; }
    public UUID getInputCgstAccountId() { return inputCgstAccountId; }
    public void setInputCgstAccountId(UUID inputCgstAccountId) { this.inputCgstAccountId = inputCgstAccountId; }
    public UUID getInputSgstAccountId() { return inputSgstAccountId; }
    public void setInputSgstAccountId(UUID inputSgstAccountId) { this.inputSgstAccountId = inputSgstAccountId; }
    public UUID getInputIgstAccountId() { return inputIgstAccountId; }
    public void setInputIgstAccountId(UUID inputIgstAccountId) { this.inputIgstAccountId = inputIgstAccountId; }
    public UUID getInputCessAccountId() { return inputCessAccountId; }
    public void setInputCessAccountId(UUID inputCessAccountId) { this.inputCessAccountId = inputCessAccountId; }
    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { isActive = active; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
