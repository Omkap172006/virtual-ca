package com.virtualca.dto.accounting;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public class AccountingPeriodRequest {

    @NotNull(message = "Financial year ID is required")
    private UUID financialYearId;

    @NotNull(message = "Period number is required")
    private Integer periodNumber;

    @NotBlank(message = "Period name is required")
    @Size(max = 50)
    private String periodName;

    @NotNull(message = "Start date is required")
    private LocalDate startDate;

    @NotNull(message = "End date is required")
    private LocalDate endDate;

    public AccountingPeriodRequest() {}

    public AccountingPeriodRequest(UUID financialYearId, Integer periodNumber, String periodName,
                                   LocalDate startDate, LocalDate endDate) {
        this.financialYearId = financialYearId;
        this.periodNumber = periodNumber;
        this.periodName = periodName;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    public UUID getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(UUID financialYearId) { this.financialYearId = financialYearId; }
    public Integer getPeriodNumber() { return periodNumber; }
    public void setPeriodNumber(Integer periodNumber) { this.periodNumber = periodNumber; }
    public String getPeriodName() { return periodName; }
    public void setPeriodName(String periodName) { this.periodName = periodName; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
}

