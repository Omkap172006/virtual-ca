package com.virtualca.dto.hr;

import com.virtualca.model.hr.LeaveSession;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public class LeaveApplicationRequest {

    private UUID employeeId;

    @NotNull(message = "Leave type ID is required")
    private UUID leaveTypeId;

    @NotNull(message = "Start date is required")
    private LocalDate startDate;

    @NotNull(message = "End date is required")
    private LocalDate endDate;

    @NotNull(message = "Start session is required")
    private LeaveSession startSession = LeaveSession.FULL;

    @NotNull(message = "End session is required")
    private LeaveSession endSession = LeaveSession.FULL;

    @Size(max = 1000)
    private String reason;

    public UUID getEmployeeId() { return employeeId; }
    public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
    public UUID getLeaveTypeId() { return leaveTypeId; }
    public void setLeaveTypeId(UUID leaveTypeId) { this.leaveTypeId = leaveTypeId; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public LeaveSession getStartSession() { return startSession; }
    public void setStartSession(LeaveSession startSession) { this.startSession = startSession; }
    public LeaveSession getEndSession() { return endSession; }
    public void setEndSession(LeaveSession endSession) { this.endSession = endSession; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
