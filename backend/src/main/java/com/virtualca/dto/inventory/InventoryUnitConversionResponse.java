package com.virtualca.dto.inventory;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public class InventoryUnitConversionResponse {

    private UUID id;
    private UUID organizationId;
    private UUID fromUnitId;
    private String fromUnitCode;
    private String fromUnitName;
    private UUID toUnitId;
    private String toUnitCode;
    private String toUnitName;
    private BigDecimal conversionFactor;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
    private long version;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getFromUnitId() { return fromUnitId; }
    public void setFromUnitId(UUID fromUnitId) { this.fromUnitId = fromUnitId; }
    public String getFromUnitCode() { return fromUnitCode; }
    public void setFromUnitCode(String fromUnitCode) { this.fromUnitCode = fromUnitCode; }
    public String getFromUnitName() { return fromUnitName; }
    public void setFromUnitName(String fromUnitName) { this.fromUnitName = fromUnitName; }
    public UUID getToUnitId() { return toUnitId; }
    public void setToUnitId(UUID toUnitId) { this.toUnitId = toUnitId; }
    public String getToUnitCode() { return toUnitCode; }
    public void setToUnitCode(String toUnitCode) { this.toUnitCode = toUnitCode; }
    public String getToUnitName() { return toUnitName; }
    public void setToUnitName(String toUnitName) { this.toUnitName = toUnitName; }
    public BigDecimal getConversionFactor() { return conversionFactor; }
    public void setConversionFactor(BigDecimal conversionFactor) { this.conversionFactor = conversionFactor; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
}
