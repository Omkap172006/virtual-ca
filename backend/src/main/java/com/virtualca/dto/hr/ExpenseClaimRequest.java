package com.virtualca.dto.hr;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class ExpenseClaimRequest {

    @NotNull(message = "Employee ID is required")
    private UUID employeeId;

    @NotNull(message = "Claim date is required")
    private LocalDate claimDate;

    @Size(max = 500)
    private String description;

    @NotEmpty(message = "At least one expense line is required")
    @Valid
    private List<ExpenseClaimLineRequest> lines = new ArrayList<>();

    public UUID getEmployeeId() { return employeeId; }
    public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
    public LocalDate getClaimDate() { return claimDate; }
    public void setClaimDate(LocalDate claimDate) { this.claimDate = claimDate; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public List<ExpenseClaimLineRequest> getLines() { return lines; }
    public void setLines(List<ExpenseClaimLineRequest> lines) { this.lines = lines; }
}
