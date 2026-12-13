package com.virtualca.model.gst;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "gst_compliance_config")
public class GstComplianceConfig {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(nullable = false, length = 15)
    private String gstin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GstComplianceEnvironment environment;

    @Column(name = "provider_code", nullable = false, length = 50)
    private String providerCode;

    @Column(name = "client_id", length = 255)
    private String clientId;

    @Column(name = "client_secret_enc", columnDefinition = "TEXT")
    private String clientSecretEnc;

    @Column(name = "api_username_enc", columnDefinition = "TEXT")
    private String apiUsernameEnc;

    @Column(name = "api_password_enc", columnDefinition = "TEXT")
    private String apiPasswordEnc;

    @Column(name = "einvoice_enabled", nullable = false)
    private boolean einvoiceEnabled = true;

    @Column(name = "eway_bill_enabled", nullable = false)
    private boolean ewayBillEnabled = true;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public GstComplianceConfig() {}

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
    public GstComplianceEnvironment getEnvironment() { return environment; }
    public void setEnvironment(GstComplianceEnvironment environment) { this.environment = environment; }
    public String getProviderCode() { return providerCode; }
    public void setProviderCode(String providerCode) { this.providerCode = providerCode; }
    public String getClientId() { return clientId; }
    public void setClientId(String clientId) { this.clientId = clientId; }
    public String getClientSecretEnc() { return clientSecretEnc; }
    public void setClientSecretEnc(String clientSecretEnc) { this.clientSecretEnc = clientSecretEnc; }
    public String getApiUsernameEnc() { return apiUsernameEnc; }
    public void setApiUsernameEnc(String apiUsernameEnc) { this.apiUsernameEnc = apiUsernameEnc; }
    public String getApiPasswordEnc() { return apiPasswordEnc; }
    public void setApiPasswordEnc(String apiPasswordEnc) { this.apiPasswordEnc = apiPasswordEnc; }
    public boolean isEinvoiceEnabled() { return einvoiceEnabled; }
    public void setEinvoiceEnabled(boolean einvoiceEnabled) { this.einvoiceEnabled = einvoiceEnabled; }
    public boolean isEwayBillEnabled() { return ewayBillEnabled; }
    public void setEwayBillEnabled(boolean ewayBillEnabled) { this.ewayBillEnabled = ewayBillEnabled; }
    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { isActive = active; }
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
