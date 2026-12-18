package com.virtualca.model.hr;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "attendance_import_row")
public class AttendanceImportRow {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "batch_id", nullable = false)
    private UUID batchId;

    @Column(name = "row_number", nullable = false)
    private int rowNumber;

    @Column(name = "employee_code", length = 100)
    private String employeeCode;

    @Column(name = "attendance_date_raw", length = 50)
    private String attendanceDateRaw;

    @Column(name = "status_raw", length = 50)
    private String statusRaw;

    @Column(name = "shift_code_raw", length = 50)
    private String shiftCodeRaw;

    @Column(name = "check_in_raw", length = 80)
    private String checkInRaw;

    @Column(name = "check_out_raw", length = 80)
    private String checkOutRaw;

    @Column(name = "remarks_raw", length = 500)
    private String remarksRaw;

    @Column(name = "row_status", nullable = false, length = 20)
    private String rowStatus; // ACCEPTED, REJECTED, SKIPPED, DUPLICATE

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(name = "attendance_record_id")
    private UUID attendanceRecordId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) this.createdAt = OffsetDateTime.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getBatchId() { return batchId; }
    public void setBatchId(UUID batchId) { this.batchId = batchId; }
    public int getRowNumber() { return rowNumber; }
    public void setRowNumber(int rowNumber) { this.rowNumber = rowNumber; }
    public String getEmployeeCode() { return employeeCode; }
    public void setEmployeeCode(String employeeCode) { this.employeeCode = employeeCode; }
    public String getAttendanceDateRaw() { return attendanceDateRaw; }
    public void setAttendanceDateRaw(String attendanceDateRaw) { this.attendanceDateRaw = attendanceDateRaw; }
    public String getStatusRaw() { return statusRaw; }
    public void setStatusRaw(String statusRaw) { this.statusRaw = statusRaw; }
    public String getShiftCodeRaw() { return shiftCodeRaw; }
    public void setShiftCodeRaw(String shiftCodeRaw) { this.shiftCodeRaw = shiftCodeRaw; }
    public String getCheckInRaw() { return checkInRaw; }
    public void setCheckInRaw(String checkInRaw) { this.checkInRaw = checkInRaw; }
    public String getCheckOutRaw() { return checkOutRaw; }
    public void setCheckOutRaw(String checkOutRaw) { this.checkOutRaw = checkOutRaw; }
    public String getRemarksRaw() { return remarksRaw; }
    public void setRemarksRaw(String remarksRaw) { this.remarksRaw = remarksRaw; }
    public String getRowStatus() { return rowStatus; }
    public void setRowStatus(String rowStatus) { this.rowStatus = rowStatus; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public UUID getAttendanceRecordId() { return attendanceRecordId; }
    public void setAttendanceRecordId(UUID attendanceRecordId) { this.attendanceRecordId = attendanceRecordId; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
}
