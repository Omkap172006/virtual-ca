package com.virtualca.dto.hr;

import com.virtualca.model.hr.TaxRegime;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public class EmployeeTaxRegimeSelectionRequest {

    @NotNull(message = "Employee ID is required")
    private UUID employeeId;

    @NotBlank(message = "Financial year is required")
    private String financialYear;

    @NotNull(message = "Regime is required")
    private TaxRegime regime;

    @Size(max = 500)
    private String notes;

    public UUID getEmployeeId() { return employeeId; }
    public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
    public String getFinancialYear() { return financialYear; }
    public void setFinancialYear(String financialYear) { this.financialYear = financialYear; }
    public TaxRegime getRegime() { return regime; }
    public void setRegime(TaxRegime regime) { this.regime = regime; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
