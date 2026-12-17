package com.virtualca.model.hr;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "salary_structure_line")
public class SalaryStructureLine {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "salary_structure_id", nullable = false)
    private UUID salaryStructureId;

    @Column(name = "salary_component_id", nullable = false)
    private UUID salaryComponentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "calculation_method", nullable = false, length = 30)
    private SalaryCalculationMethod calculationMethod;

    @Column(precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(precision = 7, scale = 4)
    private BigDecimal percentage;

    @Column(name = "display_order", nullable = false)
    private int displayOrder = 1;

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
    public UUID getSalaryStructureId() { return salaryStructureId; }
    public void setSalaryStructureId(UUID salaryStructureId) { this.salaryStructureId = salaryStructureId; }
    public UUID getSalaryComponentId() { return salaryComponentId; }
    public void setSalaryComponentId(UUID salaryComponentId) { this.salaryComponentId = salaryComponentId; }
    public SalaryCalculationMethod getCalculationMethod() { return calculationMethod; }
    public void setCalculationMethod(SalaryCalculationMethod calculationMethod) { this.calculationMethod = calculationMethod; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public BigDecimal getPercentage() { return percentage; }
    public void setPercentage(BigDecimal percentage) { this.percentage = percentage; }
    public int getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(int displayOrder) { this.displayOrder = displayOrder; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
}
