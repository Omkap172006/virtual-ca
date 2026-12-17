package com.virtualca.dto.hr;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public class EmployeeSalaryAssignmentEndRequest {

    @NotNull(message = "Effective end date is required")
    private LocalDate effectiveTo;

    public LocalDate getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }
}
