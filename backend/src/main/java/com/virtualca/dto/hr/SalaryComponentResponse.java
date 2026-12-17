package com.virtualca.dto.hr;

import com.virtualca.model.hr.SalaryCalculationMethod;
import com.virtualca.model.hr.SalaryComponentCategory;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public class SalaryComponentResponse {
    private UUID id;
    private UUID organizationId;
    private String code;
    private String name;
    private String description;
    private SalaryComponentCategory category;
    private SalaryCalculationMethod calculationMethod;
    private BigDecimal defaultAmount;
    private BigDecimal defaultPercentage;
    private boolean taxable;
    private boolean active;
    private UUID glAccountId;
    private String glAccountCode;
    private String glAccountName;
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
    public SalaryComponentCategory getCategory() { return category; }
    public void setCategory(SalaryComponentCategory category) { this.category = category; }
    public SalaryCalculationMethod getCalculationMethod() { return calculationMethod; }
    public void setCalculationMethod(SalaryCalculationMethod calculationMethod) { this.calculationMethod = calculationMethod; }
    public BigDecimal getDefaultAmount() { return defaultAmount; }
    public void setDefaultAmount(BigDecimal defaultAmount) { this.defaultAmount = defaultAmount; }
    public BigDecimal getDefaultPercentage() { return defaultPercentage; }
    public void setDefaultPercentage(BigDecimal defaultPercentage) { this.defaultPercentage = defaultPercentage; }
    public boolean isTaxable() { return taxable; }
    public void setTaxable(boolean taxable) { this.taxable = taxable; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public UUID getGlAccountId() { return glAccountId; }
    public void setGlAccountId(UUID glAccountId) { this.glAccountId = glAccountId; }
    public String getGlAccountCode() { return glAccountCode; }
    public void setGlAccountCode(String glAccountCode) { this.glAccountCode = glAccountCode; }
    public String getGlAccountName() { return glAccountName; }
    public void setGlAccountName(String glAccountName) { this.glAccountName = glAccountName; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
