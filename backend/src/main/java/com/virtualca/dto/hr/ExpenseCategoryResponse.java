package com.virtualca.dto.hr;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public class ExpenseCategoryResponse {

    private UUID id;
    private UUID organizationId;
    private String code;
    private String name;
    private String description;
    private UUID glAccountId;
    private String glAccountCode;
    private String glAccountName;
    private BigDecimal perClaimLimit;
    private BigDecimal monthlyLimit;
    private boolean active;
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
    public UUID getGlAccountId() { return glAccountId; }
    public void setGlAccountId(UUID glAccountId) { this.glAccountId = glAccountId; }
    public String getGlAccountCode() { return glAccountCode; }
    public void setGlAccountCode(String glAccountCode) { this.glAccountCode = glAccountCode; }
    public String getGlAccountName() { return glAccountName; }
    public void setGlAccountName(String glAccountName) { this.glAccountName = glAccountName; }
    public BigDecimal getPerClaimLimit() { return perClaimLimit; }
    public void setPerClaimLimit(BigDecimal perClaimLimit) { this.perClaimLimit = perClaimLimit; }
    public BigDecimal getMonthlyLimit() { return monthlyLimit; }
    public void setMonthlyLimit(BigDecimal monthlyLimit) { this.monthlyLimit = monthlyLimit; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
