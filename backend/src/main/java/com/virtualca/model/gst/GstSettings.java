package com.virtualca.model.gst;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "gst_settings")
public class GstSettings {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false, unique = true)
    private UUID organizationId;

    @Column(nullable = false, length = 15)
    private String gstin;

    @Column(name = "legal_name", nullable = false)
    private String legalName;

    @Column(name = "trade_name")
    private String tradeName;

    @Column(name = "state_code", nullable = false, length = 2)
    private String stateCode;

    @Column(name = "address_line1", length = 255)
    private String addressLine1;

    @Column(name = "address_line2", length = 255)
    private String addressLine2;

    @Column(length = 100)
    private String city;

    @Column(length = 6)
    private String pincode;

    @Enumerated(EnumType.STRING)
    @Column(name = "registration_type", nullable = false, length = 30)
    private GstRegistrationType registrationType;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Enumerated(EnumType.STRING)
    @Column(name = "filing_frequency", nullable = false, length = 20)
    private GstFilingFrequency filingFrequency = GstFilingFrequency.MONTHLY;

    @Column(name = "output_cgst_account_id")
    private UUID outputCgstAccountId;

    @Column(name = "output_sgst_account_id")
    private UUID outputSgstAccountId;

    @Column(name = "output_igst_account_id")
    private UUID outputIgstAccountId;

    @Column(name = "output_cess_account_id")
    private UUID outputCessAccountId;

    @Column(name = "input_cgst_account_id")
    private UUID inputCgstAccountId;

    @Column(name = "input_sgst_account_id")
    private UUID inputSgstAccountId;

    @Column(name = "input_igst_account_id")
    private UUID inputIgstAccountId;

    @Column(name = "input_cess_account_id")
    private UUID inputCessAccountId;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public GstSettings() {}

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
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public UUID getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(UUID updatedBy) { this.updatedBy = updatedBy; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
