package com.virtualca.dto.hr;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

public class EmployeeShiftAssignmentRequest {

    @NotNull(message = "Employee ID is required")
    private UUID employeeId;

    @NotNull(message = "Shift ID is required")
    private UUID shiftId;

    @NotNull(message = "Effective-from date is required")
    private LocalDate effectiveFrom;

    private LocalDate effectiveTo;

    @Size(max = 500, message = "Remarks must be at most 500 characters")
    private String remarks;

    private boolean endPreviousAssignment = false;

    public UUID getEmployeeId() { return employeeId; }
    public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
    public UUID getShiftId() { return shiftId; }
    public void setShiftId(UUID shiftId) { this.shiftId = shiftId; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public LocalDate getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }
    public String getRemarks() { return remarks; }
    public void setRemarks(String remarks) { this.remarks = remarks; }
    public boolean isEndPreviousAssignment() { return endPreviousAssignment; }
    public void setEndPreviousAssignment(boolean endPreviousAssignment) { this.endPreviousAssignment = endPreviousAssignment; }
}
