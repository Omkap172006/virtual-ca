package com.virtualca.model.hr;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "payroll_attendance_policy")
public class PayrollAttendancePolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "organization_id", nullable = false, unique = true)
    private UUID organizationId;

    @Column(nullable = false)
    private boolean enabled = false;

    @Column(name = "deduct_unpaid_leave", nullable = false)
    private boolean deductUnpaidLeave = true;

    @Column(name = "deduct_absent", nullable = false)
    private boolean deductAbsent = true;

    @Column(name = "half_day_lop_factor", nullable = false, precision = 4, scale = 2)
    private BigDecimal halfDayLopFactor = new BigDecimal("0.50");

    @Column(name = "missing_attendance_treatment", nullable = false, length = 20)
    private String missingAttendanceTreatment = "IGNORE"; // IGNORE, WARN_ONLY, TREAT_AS_ABSENT

    @Version
    @Column(nullable = false)
    private long version = 0L;

    @Column(name = "updated_by")
    private UUID updatedBy;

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
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public boolean isDeductUnpaidLeave() { return deductUnpaidLeave; }
    public void setDeductUnpaidLeave(boolean deductUnpaidLeave) { this.deductUnpaidLeave = deductUnpaidLeave; }
    public boolean isDeductAbsent() { return deductAbsent; }
    public void setDeductAbsent(boolean deductAbsent) { this.deductAbsent = deductAbsent; }
    public BigDecimal getHalfDayLopFactor() { return halfDayLopFactor; }
    public void setHalfDayLopFactor(BigDecimal halfDayLopFactor) { this.halfDayLopFactor = halfDayLopFactor; }
    public String getMissingAttendanceTreatment() { return missingAttendanceTreatment; }
    public void setMissingAttendanceTreatment(String missingAttendanceTreatment) { this.missingAttendanceTreatment = missingAttendanceTreatment; }
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
    public UUID getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(UUID updatedBy) { this.updatedBy = updatedBy; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
