package com.virtualca.dto.hr;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public class EmployeeSalaryAssignmentRequest {

    @NotNull(message = "Salary structure ID is required")
    private UUID salaryStructureId;

    @NotNull(message = "Effective start date is required")
    private LocalDate effectiveFrom;

    private LocalDate effectiveTo;

    @Size(max = 500)
    private String notes;

    public UUID getSalaryStructureId() { return salaryStructureId; }
    public void setSalaryStructureId(UUID salaryStructureId) { this.salaryStructureId = salaryStructureId; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public LocalDate getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
