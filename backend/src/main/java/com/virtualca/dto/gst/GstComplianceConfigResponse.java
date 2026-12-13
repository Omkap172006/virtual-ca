package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstComplianceEnvironment;

import java.time.OffsetDateTime;
import java.util.UUID;

public class GstComplianceConfigResponse {

    private UUID id;
    private UUID organizationId;
    private String gstin;
    private GstComplianceEnvironment environment;
    private String providerCode;
    private String clientId;
    private boolean hasClientSecret;
    private String maskedApiUsername;
    private boolean hasApiPassword;
    private boolean hasCredentials;
    private boolean einvoiceEnabled;
    private boolean ewayBillEnabled;
    private boolean active;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public String getGstin() { return gstin; }
    public void setGstin(String gstin) { this.gstin = gstin; }
    public GstComplianceEnvironment getEnvironment() { return environment; }
    public void setEnvironment(GstComplianceEnvironment environment) { this.environment = environment; }
    public String getProviderCode() { return providerCode; }
    public void setProviderCode(String providerCode) { this.providerCode = providerCode; }
    public String getClientId() { return clientId; }
    public void setClientId(String clientId) { this.clientId = clientId; }
    public boolean isHasClientSecret() { return hasClientSecret; }
    public void setHasClientSecret(boolean hasClientSecret) { this.hasClientSecret = hasClientSecret; }
    public String getMaskedApiUsername() { return maskedApiUsername; }
    public void setMaskedApiUsername(String maskedApiUsername) { this.maskedApiUsername = maskedApiUsername; }
    public boolean isHasApiPassword() { return hasApiPassword; }
    public void setHasApiPassword(boolean hasApiPassword) { this.hasApiPassword = hasApiPassword; }
    public boolean isHasCredentials() { return hasCredentials; }
    public void setHasCredentials(boolean hasCredentials) { this.hasCredentials = hasCredentials; }
    public boolean isEinvoiceEnabled() { return einvoiceEnabled; }
    public void setEinvoiceEnabled(boolean einvoiceEnabled) { this.einvoiceEnabled = einvoiceEnabled; }
    public boolean isEwayBillEnabled() { return ewayBillEnabled; }
    public void setEwayBillEnabled(boolean ewayBillEnabled) { this.ewayBillEnabled = ewayBillEnabled; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
