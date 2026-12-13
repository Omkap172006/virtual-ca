package com.virtualca.dto.hr;

import com.virtualca.model.hr.EmploymentStatus;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public class EmployeeStatusRequest {

    @NotNull(message = "Employment status is required")
    private EmploymentStatus employmentStatus;

    private LocalDate exitDate;

    public EmploymentStatus getEmploymentStatus() { return employmentStatus; }
    public void setEmploymentStatus(EmploymentStatus employmentStatus) { this.employmentStatus = employmentStatus; }
    public LocalDate getExitDate() { return exitDate; }
    public void setExitDate(LocalDate exitDate) { this.exitDate = exitDate; }
}
