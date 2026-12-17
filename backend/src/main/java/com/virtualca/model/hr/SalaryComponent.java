package com.virtualca.model.hr;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "salary_component")
public class SalaryComponent {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(nullable = false, length = 50)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private SalaryComponentCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "calculation_method", nullable = false, length = 30)
    private SalaryCalculationMethod calculationMethod;

    @Column(name = "default_amount", precision = 19, scale = 4)
    private BigDecimal defaultAmount;

    @Column(name = "default_percentage", precision = 7, scale = 4)
    private BigDecimal defaultPercentage;

    @Column(nullable = false)
    private boolean taxable = true;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "gl_account_id")
    private UUID glAccountId;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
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
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public UUID getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(UUID updatedBy) { this.updatedBy = updatedBy; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
}
