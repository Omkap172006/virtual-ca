package com.virtualca.dto.hr;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public class ApplyTdsToRunRequest {

    @NotNull(message = "TDS deduction salary component ID is required")
    private UUID tdsComponentId;

    @NotBlank(message = "Financial year is required")
    private String financialYear;

    public UUID getTdsComponentId() { return tdsComponentId; }
    public void setTdsComponentId(UUID tdsComponentId) { this.tdsComponentId = tdsComponentId; }
    public String getFinancialYear() { return financialYear; }
    public void setFinancialYear(String financialYear) { this.financialYear = financialYear; }
}
