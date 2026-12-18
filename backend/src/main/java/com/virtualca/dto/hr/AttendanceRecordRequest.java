package com.virtualca.dto.hr;

import com.virtualca.model.hr.AttendanceStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public class AttendanceRecordRequest {

    @NotNull(message = "Employee ID is required")
    private UUID employeeId;

    @NotNull(message = "Attendance date is required")
    private LocalDate attendanceDate;

    private UUID shiftId;

    private AttendanceStatus status;

    private OffsetDateTime checkInAt;

    private OffsetDateTime checkOutAt;

    @Size(max = 64, message = "Timezone must be at most 64 characters")
    private String timezone;

    @Size(max = 500, message = "Remarks must be at most 500 characters")
    private String remarks;

    private boolean deriveStatusFromHours = false;

    public UUID getEmployeeId() { return employeeId; }
    public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
    public LocalDate getAttendanceDate() { return attendanceDate; }
    public void setAttendanceDate(LocalDate attendanceDate) { this.attendanceDate = attendanceDate; }
    public UUID getShiftId() { return shiftId; }
    public void setShiftId(UUID shiftId) { this.shiftId = shiftId; }
    public AttendanceStatus getStatus() { return status; }
    public void setStatus(AttendanceStatus status) { this.status = status; }
    public OffsetDateTime getCheckInAt() { return checkInAt; }
    public void setCheckInAt(OffsetDateTime checkInAt) { this.checkInAt = checkInAt; }
    public OffsetDateTime getCheckOutAt() { return checkOutAt; }
    public void setCheckOutAt(OffsetDateTime checkOutAt) { this.checkOutAt = checkOutAt; }
    public String getTimezone() { return timezone; }
    public void setTimezone(String timezone) { this.timezone = timezone; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    public boolean isDeriveStatusFromHours() { return deriveStatusFromHours; }
    public void setDeriveStatusFromHours(boolean deriveStatusFromHours) { this.deriveStatusFromHours = deriveStatusFromHours; }
}
