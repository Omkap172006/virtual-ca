package com.virtualca.model.hr;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "payroll_run_item")
public class PayrollRunItem {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "payroll_run_id", nullable = false)
    private UUID payrollRunId;

    @Column(name = "employee_id", nullable = false)
    private UUID employeeId;

    @Column(name = "employee_code_snapshot", nullable = false, length = 50)
    private String employeeCodeSnapshot;

    @Column(name = "employee_name_snapshot", nullable = false, length = 255)
    private String employeeNameSnapshot;

    @Column(name = "primary_assignment_id")
    private UUID primaryAssignmentId;

    @Column(name = "salary_structure_id")
    private UUID salaryStructureId;

    @Column(name = "structure_code_snapshot", length = 50)
    private String structureCodeSnapshot;

    @Column(name = "eligible_days", nullable = false)
    private int eligibleDays;

    @Column(name = "total_period_days", nullable = false)
    private int totalPeriodDays;

    @Column(name = "gross_before_lop", nullable = false, precision = 19, scale = 4)
    private BigDecimal grossBeforeLop = BigDecimal.ZERO;

    @Column(name = "lop_days", nullable = false, precision = 7, scale = 2)
    private BigDecimal lopDays = BigDecimal.ZERO;

    @Column(name = "lop_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal lopAmount = BigDecimal.ZERO;

    @Column(name = "total_earnings", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalEarnings = BigDecimal.ZERO;

    @Column(name = "total_deductions", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalDeductions = BigDecimal.ZERO;

    @Column(name = "total_employer_contributions", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalEmployerContributions = BigDecimal.ZERO;

    @Column(name = "net_payable", nullable = false, precision = 19, scale = 4)
    private BigDecimal netPayable = BigDecimal.ZERO;

    @Column(name = "taxable_earnings", nullable = false, precision = 19, scale = 4)
    private BigDecimal taxableEarnings = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "calculation_status", nullable = false, length = 20)
    private PayrollItemCalculationStatus calculationStatus;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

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
    public UUID getPayrollRunId() { return payrollRunId; }
    public void setPayrollRunId(UUID payrollRunId) { this.payrollRunId = payrollRunId; }
    public UUID getEmployeeId() { return employeeId; }
    public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
    public String getEmployeeCodeSnapshot() { return employeeCodeSnapshot; }
    public void setEmployeeCodeSnapshot(String employeeCodeSnapshot) { this.employeeCodeSnapshot = employeeCodeSnapshot; }
    public String getEmployeeNameSnapshot() { return employeeNameSnapshot; }
    public void setEmployeeNameSnapshot(String employeeNameSnapshot) { this.employeeNameSnapshot = employeeNameSnapshot; }
    public UUID getPrimaryAssignmentId() { return primaryAssignmentId; }
    public void setPrimaryAssignmentId(UUID primaryAssignmentId) { this.primaryAssignmentId = primaryAssignmentId; }
    public UUID getSalaryStructureId() { return salaryStructureId; }
    public void setSalaryStructureId(UUID salaryStructureId) { this.salaryStructureId = salaryStructureId; }
    public String getStructureCodeSnapshot() { return structureCodeSnapshot; }
    public void setStructureCodeSnapshot(String structureCodeSnapshot) { this.structureCodeSnapshot = structureCodeSnapshot; }
    public int getEligibleDays() { return eligibleDays; }
    public void setEligibleDays(int eligibleDays) { this.eligibleDays = eligibleDays; }
    public int getTotalPeriodDays() { return totalPeriodDays; }
    public void setTotalPeriodDays(int totalPeriodDays) { this.totalPeriodDays = totalPeriodDays; }
    public BigDecimal getGrossBeforeLop() { return grossBeforeLop; }
    public void setGrossBeforeLop(BigDecimal grossBeforeLop) { this.grossBeforeLop = grossBeforeLop; }
    public BigDecimal getLopDays() { return lopDays; }
    public void setLopDays(BigDecimal lopDays) { this.lopDays = lopDays; }
    public BigDecimal getLopAmount() { return lopAmount; }
    public void setLopAmount(BigDecimal lopAmount) { this.lopAmount = lopAmount; }
    public BigDecimal getTotalEarnings() { return totalEarnings; }
    public void setTotalEarnings(BigDecimal totalEarnings) { this.totalEarnings = totalEarnings; }
    public BigDecimal getTotalDeductions() { return totalDeductions; }
    public void setTotalDeductions(BigDecimal totalDeductions) { this.totalDeductions = totalDeductions; }
    public BigDecimal getTotalEmployerContributions() { return totalEmployerContributions; }
    public void setTotalEmployerContributions(BigDecimal totalEmployerContributions) { this.totalEmployerContributions = totalEmployerContributions; }
    public BigDecimal getNetPayable() { return netPayable; }
    public void setNetPayable(BigDecimal netPayable) { this.netPayable = netPayable; }
    public BigDecimal getTaxableEarnings() { return taxableEarnings; }
    public void setTaxableEarnings(BigDecimal taxableEarnings) { this.taxableEarnings = taxableEarnings; }
    public PayrollItemCalculationStatus getCalculationStatus() { return calculationStatus; }
    public void setCalculationStatus(PayrollItemCalculationStatus calculationStatus) { this.calculationStatus = calculationStatus; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
}
