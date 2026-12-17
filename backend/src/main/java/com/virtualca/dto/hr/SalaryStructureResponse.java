package com.virtualca.dto.hr;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public class SalaryStructureResponse {
    private UUID id;
    private UUID organizationId;
    private String code;
    private String name;
    private String description;
    private boolean active;
    private List<SalaryStructureLineResponse> lines;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public List<SalaryStructureLineResponse> getLines() { return lines; }
    public void setLines(List<SalaryStructureLineResponse> lines) { this.lines = lines; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
