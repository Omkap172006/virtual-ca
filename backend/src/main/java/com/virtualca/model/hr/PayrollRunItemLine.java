package com.virtualca.model.hr;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "payroll_run_item_line")
public class PayrollRunItemLine {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "payroll_run_item_id", nullable = false)
    private UUID payrollRunItemId;

    @Column(name = "assignment_id", nullable = false)
    private UUID assignmentId;

    @Column(name = "segment_start", nullable = false)
    private LocalDate segmentStart;

    @Column(name = "segment_end", nullable = false)
    private LocalDate segmentEnd;

    @Column(name = "segment_days", nullable = false)
    private int segmentDays;

    @Column(name = "salary_component_id", nullable = false)
    private UUID salaryComponentId;

    @Column(name = "component_code", nullable = false, length = 50)
    private String componentCode;

    @Column(name = "component_name", nullable = false, length = 150)
    private String componentName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private SalaryComponentCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "calculation_method", nullable = false, length = 30)
    private SalaryCalculationMethod calculationMethod;

    @Column(nullable = false)
    private boolean taxable = true;

    @Column(name = "configured_amount", precision = 19, scale = 4)
    private BigDecimal configuredAmount;

    @Column(name = "configured_percentage", precision = 7, scale = 4)
    private BigDecimal configuredPercentage;

    @Column(name = "calculated_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal calculatedAmount = BigDecimal.ZERO;

    @Column(name = "gl_account_id")
    private UUID glAccountId;

    @Column(name = "display_order", nullable = false)
    private int displayOrder = 1;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getPayrollRunItemId() { return payrollRunItemId; }
    public void setPayrollRunItemId(UUID payrollRunItemId) { this.payrollRunItemId = payrollRunItemId; }
    public UUID getAssignmentId() { return assignmentId; }
    public void setAssignmentId(UUID assignmentId) { this.assignmentId = assignmentId; }
    public LocalDate getSegmentStart() { return segmentStart; }
    public void setSegmentStart(LocalDate segmentStart) { this.segmentStart = segmentStart; }
    public LocalDate getSegmentEnd() { return segmentEnd; }
    public void setSegmentEnd(LocalDate segmentEnd) { this.segmentEnd = segmentEnd; }
    public int getSegmentDays() { return segmentDays; }
    public void setSegmentDays(int segmentDays) { this.segmentDays = segmentDays; }
    public UUID getSalaryComponentId() { return salaryComponentId; }
    public void setSalaryComponentId(UUID salaryComponentId) { this.salaryComponentId = salaryComponentId; }
    public String getComponentCode() { return componentCode; }
    public void setComponentCode(String componentCode) { this.componentCode = componentCode; }
    public String getComponentName() { return componentName; }
    public void setComponentName(String componentName) { this.componentName = componentName; }
    public SalaryComponentCategory getCategory() { return category; }
    public void setCategory(SalaryComponentCategory category) { this.category = category; }
    public SalaryCalculationMethod getCalculationMethod() { return calculationMethod; }
    public void setCalculationMethod(SalaryCalculationMethod calculationMethod) { this.calculationMethod = calculationMethod; }
    public boolean isTaxable() { return taxable; }
    public void setTaxable(boolean taxable) { this.taxable = taxable; }
    public BigDecimal getConfiguredAmount() { return configuredAmount; }
    public void setConfiguredAmount(BigDecimal configuredAmount) { this.configuredAmount = configuredAmount; }
    public BigDecimal getConfiguredPercentage() { return configuredPercentage; }
    public void setConfiguredPercentage(BigDecimal configuredPercentage) { this.configuredPercentage = configuredPercentage; }
    public BigDecimal getCalculatedAmount() { return calculatedAmount; }
    public void setCalculatedAmount(BigDecimal calculatedAmount) { this.calculatedAmount = calculatedAmount; }
    public UUID getGlAccountId() { return glAccountId; }
    public void setGlAccountId(UUID glAccountId) { this.glAccountId = glAccountId; }
    public int getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(int displayOrder) { this.displayOrder = displayOrder; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
