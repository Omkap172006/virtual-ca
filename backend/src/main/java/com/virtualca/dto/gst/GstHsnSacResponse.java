package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstCodeType;

import java.time.OffsetDateTime;
import java.util.UUID;

public class GstHsnSacResponse {

    private UUID id;
    private UUID organizationId;
    private String code;
    private GstCodeType codeType;
    private String description;
    private UUID defaultTaxRateId;
    private String defaultTaxRateName;
    private boolean isActive;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public GstCodeType getCodeType() { return codeType; }
    public void setCodeType(GstCodeType codeType) { this.codeType = codeType; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public UUID getDefaultTaxRateId() { return defaultTaxRateId; }
    public void setDefaultTaxRateId(UUID defaultTaxRateId) { this.defaultTaxRateId = defaultTaxRateId; }
    public String getDefaultTaxRateName() { return defaultTaxRateName; }
    public void setDefaultTaxRateName(String defaultTaxRateName) { this.defaultTaxRateName = defaultTaxRateName; }
    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { isActive = active; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
