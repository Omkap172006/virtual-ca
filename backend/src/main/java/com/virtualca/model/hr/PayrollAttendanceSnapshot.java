package com.virtualca.model.hr;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "payroll_attendance_snapshot")
public class PayrollAttendanceSnapshot {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "payroll_run_id", nullable = false)
    private UUID payrollRunId;

    @Column(name = "employee_id", nullable = false)
    private UUID employeeId;

    @Column(name = "payroll_period_id", nullable = false)
    private UUID payrollPeriodId;

    @Column(name = "range_start", nullable = false)
    private LocalDate rangeStart;

    @Column(name = "range_end", nullable = false)
    private LocalDate rangeEnd;

    @Column(name = "total_period_days", nullable = false)
    private int totalPeriodDays;

    @Column(name = "eligible_days", nullable = false)
    private int eligibleDays;

    @Column(name = "present_days", nullable = false, precision = 7, scale = 2)
    private BigDecimal presentDays = BigDecimal.ZERO;

    @Column(name = "absent_days", nullable = false, precision = 7, scale = 2)
    private BigDecimal absentDays = BigDecimal.ZERO;

    @Column(name = "paid_leave_days", nullable = false, precision = 7, scale = 2)
    private BigDecimal paidLeaveDays = BigDecimal.ZERO;

    @Column(name = "unpaid_leave_days", nullable = false, precision = 7, scale = 2)
    private BigDecimal unpaidLeaveDays = BigDecimal.ZERO;

    @Column(name = "half_days", nullable = false, precision = 7, scale = 2)
    private BigDecimal halfDays = BigDecimal.ZERO;

    @Column(name = "holiday_days", nullable = false, precision = 7, scale = 2)
    private BigDecimal holidayDays = BigDecimal.ZERO;

    @Column(name = "weekly_off_days", nullable = false, precision = 7, scale = 2)
    private BigDecimal weeklyOffDays = BigDecimal.ZERO;

    @Column(name = "missing_days", nullable = false, precision = 7, scale = 2)
    private BigDecimal missingDays = BigDecimal.ZERO;

    @Column(name = "lop_days", nullable = false, precision = 7, scale = 2)
    private BigDecimal lopDays = BigDecimal.ZERO;

    @Column(name = "gross_before_lop", nullable = false, precision = 19, scale = 4)
    private BigDecimal grossBeforeLop = BigDecimal.ZERO;

    @Column(name = "lop_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal lopAmount = BigDecimal.ZERO;

    @Column(name = "gross_after_lop", nullable = false, precision = 19, scale = 4)
    private BigDecimal grossAfterLop = BigDecimal.ZERO;

    @Column(name = "policy_enabled", nullable = false)
    private boolean policyEnabled = false;

    @Column(name = "policy_version", nullable = false)
    private long policyVersion = 0L;

    @Column(name = "missing_treatment", nullable = false, length = 20)
    private String missingTreatment = "IGNORE";

    @Column(name = "half_day_factor", nullable = false, precision = 4, scale = 2)
    private BigDecimal halfDayFactor = new BigDecimal("0.50");

    @Column(length = 1000)
    private String warnings;

    @Column(nullable = false)
    private boolean locked = false;

    @Column(name = "locked_at")
    private OffsetDateTime lockedAt;

    @Column(name = "calculated_by")
    private UUID calculatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        OffsetDateTime now = OffsetDateTime.now();
        if (this.createdAt == null) this.createdAt = now;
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
    public UUID getPayrollRunId() { return payrollRunId; }
    public void setPayrollRunId(UUID payrollRunId) { this.payrollRunId = payrollRunId; }
    public UUID getEmployeeId() { return employeeId; }
    public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
    public UUID getPayrollPeriodId() { return payrollPeriodId; }
    public void setPayrollPeriodId(UUID payrollPeriodId) { this.payrollPeriodId = payrollPeriodId; }
    public LocalDate getRangeStart() { return rangeStart; }
    public void setRangeStart(LocalDate rangeStart) { this.rangeStart = rangeStart; }
    public LocalDate getRangeEnd() { return rangeEnd; }
    public void setRangeEnd(LocalDate rangeEnd) { this.rangeEnd = rangeEnd; }
    public int getTotalPeriodDays() { return totalPeriodDays; }
    public void setTotalPeriodDays(int totalPeriodDays) { this.totalPeriodDays = totalPeriodDays; }
    public int getEligibleDays() { return eligibleDays; }
    public void setEligibleDays(int eligibleDays) { this.eligibleDays = eligibleDays; }
    public BigDecimal getPresentDays() { return presentDays; }
    public void setPresentDays(BigDecimal presentDays) { this.presentDays = presentDays; }
    public BigDecimal getAbsentDays() { return absentDays; }
    public void setAbsentDays(BigDecimal absentDays) { this.absentDays = absentDays; }
    public BigDecimal getPaidLeaveDays() { return paidLeaveDays; }
    public void setPaidLeaveDays(BigDecimal paidLeaveDays) { this.paidLeaveDays = paidLeaveDays; }
    public BigDecimal getUnpaidLeaveDays() { return unpaidLeaveDays; }
    public void setUnpaidLeaveDays(BigDecimal unpaidLeaveDays) { this.unpaidLeaveDays = unpaidLeaveDays; }
    public BigDecimal getHalfDays() { return halfDays; }
    public void setHalfDays(BigDecimal halfDays) { this.halfDays = halfDays; }
    public BigDecimal getHolidayDays() { return holidayDays; }
    public void setHolidayDays(BigDecimal holidayDays) { this.holidayDays = holidayDays; }
    public BigDecimal getWeeklyOffDays() { return weeklyOffDays; }
    public void setWeeklyOffDays(BigDecimal weeklyOffDays) { this.weeklyOffDays = weeklyOffDays; }
    public BigDecimal getMissingDays() { return missingDays; }
    public void setMissingDays(BigDecimal missingDays) { this.missingDays = missingDays; }
    public BigDecimal getLopDays() { return lopDays; }
    public void setLopDays(BigDecimal lopDays) { this.lopDays = lopDays; }
    public BigDecimal getGrossBeforeLop() { return grossBeforeLop; }
    public void setGrossBeforeLop(BigDecimal grossBeforeLop) { this.grossBeforeLop = grossBeforeLop; }
    public BigDecimal getLopAmount() { return lopAmount; }
    public void setLopAmount(BigDecimal lopAmount) { this.lopAmount = lopAmount; }
    public BigDecimal getGrossAfterLop() { return grossAfterLop; }
    public void setGrossAfterLop(BigDecimal grossAfterLop) { this.grossAfterLop = grossAfterLop; }
    public boolean isPolicyEnabled() { return policyEnabled; }
    public void setPolicyEnabled(boolean policyEnabled) { this.policyEnabled = policyEnabled; }
    public long getPolicyVersion() { return policyVersion; }
    public void setPolicyVersion(long policyVersion) { this.policyVersion = policyVersion; }
    public String getMissingTreatment() { return missingTreatment; }
    public void setMissingTreatment(String missingTreatment) { this.missingTreatment = missingTreatment; }
    public BigDecimal getHalfDayFactor() { return halfDayFactor; }
    public void setHalfDayFactor(BigDecimal halfDayFactor) { this.halfDayFactor = halfDayFactor; }
    public String getWarnings() { return warnings; }
    public void setWarnings(String warnings) { this.warnings = warnings; }
    public boolean isLocked() { return locked; }
    public void setLocked(boolean locked) { this.locked = locked; }
    public OffsetDateTime getLockedAt() { return lockedAt; }
    public void setLockedAt(OffsetDateTime lockedAt) { this.lockedAt = lockedAt; }
    public UUID getCalculatedBy() { return calculatedBy; }
    public void setCalculatedBy(UUID calculatedBy) { this.calculatedBy = calculatedBy; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
