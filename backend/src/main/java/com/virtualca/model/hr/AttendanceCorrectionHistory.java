package com.virtualca.model.hr;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "attendance_correction_history")
public class AttendanceCorrectionHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "attendance_record_id", nullable = false)
    private UUID attendanceRecordId;

    @Column(name = "employee_id", nullable = false)
    private UUID employeeId;

    @Column(name = "attendance_date", nullable = false)
    private LocalDate attendanceDate;

    @Column(name = "original_shift_id")
    private UUID originalShiftId;

    @Enumerated(EnumType.STRING)
    @Column(name = "original_status", nullable = false, length = 20)
    private AttendanceStatus originalStatus;

    @Column(name = "original_check_in_at")
    private OffsetDateTime originalCheckInAt;

    @Column(name = "original_check_out_at")
    private OffsetDateTime originalCheckOutAt;

    @Column(name = "original_worked_minutes", nullable = false)
    private int originalWorkedMinutes = 0;

    @Column(name = "original_late_minutes", nullable = false)
    private int originalLateMinutes = 0;

    @Column(name = "original_early_departure_minutes", nullable = false)
    private int originalEarlyDepartureMinutes = 0;

    @Column(name = "original_source", nullable = false, length = 20)
    private String originalSource;

    @Column(name = "original_remarks", length = 500)
    private String originalRemarks;

    @Column(name = "corrected_shift_id")
    private UUID correctedShiftId;

    @Enumerated(EnumType.STRING)
    @Column(name = "corrected_status", nullable = false, length = 20)
    private AttendanceStatus correctedStatus;

    @Column(name = "corrected_check_in_at")
    private OffsetDateTime correctedCheckInAt;

    @Column(name = "corrected_check_out_at")
    private OffsetDateTime correctedCheckOutAt;

    @Column(name = "corrected_worked_minutes", nullable = false)
    private int correctedWorkedMinutes = 0;

    @Column(name = "corrected_late_minutes", nullable = false)
    private int correctedLateMinutes = 0;

    @Column(name = "corrected_early_departure_minutes", nullable = false)
    private int correctedEarlyDepartureMinutes = 0;

    @Column(name = "corrected_remarks", length = 500)
    private String correctedRemarks;

    @Column(nullable = false, length = 1000)
    private String reason;

    @Column(name = "corrected_by", nullable = false)
    private UUID correctedBy;

    @Column(name = "corrected_by_email", length = 255)
    private String correctedByEmail;

    @Column(name = "corrected_at", nullable = false, updatable = false)
    private OffsetDateTime correctedAt;

    @PrePersist
    protected void onCreate() {
        if (this.correctedAt == null) this.correctedAt = OffsetDateTime.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getAttendanceRecordId() { return attendanceRecordId; }
    public void setAttendanceRecordId(UUID attendanceRecordId) { this.attendanceRecordId = attendanceRecordId; }
    public UUID getEmployeeId() { return employeeId; }
    public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
    public LocalDate getAttendanceDate() { return attendanceDate; }
    public void setAttendanceDate(LocalDate attendanceDate) { this.attendanceDate = attendanceDate; }
    public UUID getOriginalShiftId() { return originalShiftId; }
    public void setOriginalShiftId(UUID originalShiftId) { this.originalShiftId = originalShiftId; }
    public AttendanceStatus getOriginalStatus() { return originalStatus; }
    public void setOriginalStatus(AttendanceStatus originalStatus) { this.originalStatus = originalStatus; }
    public OffsetDateTime getOriginalCheckInAt() { return originalCheckInAt; }
    public void setOriginalCheckInAt(OffsetDateTime originalCheckInAt) { this.originalCheckInAt = originalCheckInAt; }
    public OffsetDateTime getOriginalCheckOutAt() { return originalCheckOutAt; }
    public void setOriginalCheckOutAt(OffsetDateTime originalCheckOutAt) { this.originalCheckOutAt = originalCheckOutAt; }
    public int getOriginalWorkedMinutes() { return originalWorkedMinutes; }
    public void setOriginalWorkedMinutes(int originalWorkedMinutes) { this.originalWorkedMinutes = originalWorkedMinutes; }
    public int getOriginalLateMinutes() { return originalLateMinutes; }
    public void setOriginalLateMinutes(int originalLateMinutes) { this.originalLateMinutes = originalLateMinutes; }
    public int getOriginalEarlyDepartureMinutes() { return originalEarlyDepartureMinutes; }
    public void setOriginalEarlyDepartureMinutes(int originalEarlyDepartureMinutes) { this.originalEarlyDepartureMinutes = originalEarlyDepartureMinutes; }
    public String getOriginalSource() { return originalSource; }
    public void setOriginalSource(String originalSource) { this.originalSource = originalSource; }
    public String getOriginalRemarks() { return originalRemarks; }
    public void setOriginalRemarks(String originalRemarks) { this.originalRemarks = originalRemarks; }
    public UUID getCorrectedShiftId() { return correctedShiftId; }
    public void setCorrectedShiftId(UUID correctedShiftId) { this.correctedShiftId = correctedShiftId; }
    public AttendanceStatus getCorrectedStatus() { return correctedStatus; }
    public void setCorrectedStatus(AttendanceStatus correctedStatus) { this.correctedStatus = correctedStatus; }
    public OffsetDateTime getCorrectedCheckInAt() { return correctedCheckInAt; }
    public void setCorrectedCheckInAt(OffsetDateTime correctedCheckInAt) { this.correctedCheckInAt = correctedCheckInAt; }
    public OffsetDateTime getCorrectedCheckOutAt() { return correctedCheckOutAt; }
    public void setCorrectedCheckOutAt(OffsetDateTime correctedCheckOutAt) { this.correctedCheckOutAt = correctedCheckOutAt; }
    public int getCorrectedWorkedMinutes() { return correctedWorkedMinutes; }
    public void setCorrectedWorkedMinutes(int correctedWorkedMinutes) { this.correctedWorkedMinutes = correctedWorkedMinutes; }
    public int getCorrectedLateMinutes() { return correctedLateMinutes; }
    public void setCorrectedLateMinutes(int correctedLateMinutes) { this.correctedLateMinutes = correctedLateMinutes; }
    public int getCorrectedEarlyDepartureMinutes() { return correctedEarlyDepartureMinutes; }
    public void setCorrectedEarlyDepartureMinutes(int correctedEarlyDepartureMinutes) { this.correctedEarlyDepartureMinutes = correctedEarlyDepartureMinutes; }
    public String getCorrectedRemarks() { return correctedRemarks; }
    public void setCorrectedRemarks(String correctedRemarks) { this.correctedRemarks = correctedRemarks; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public UUID getCorrectedBy() { return correctedBy; }
    public void setCorrectedBy(UUID correctedBy) { this.correctedBy = correctedBy; }
    public String getCorrectedByEmail() { return correctedByEmail; }
    public void setCorrectedByEmail(String correctedByEmail) { this.correctedByEmail = correctedByEmail; }
    public OffsetDateTime getCorrectedAt() { return correctedAt; }
    public void setCorrectedAt(OffsetDateTime correctedAt) { this.correctedAt = correctedAt; }
}
