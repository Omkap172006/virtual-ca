package com.virtualca.dto.accounting;

import java.time.LocalDate;
import java.util.UUID;

public class AccountingPeriodResponse {
    private UUID id;
    private UUID organizationId;
    private UUID financialYearId;
    private int periodNumber;
    private String periodName;
    private LocalDate startDate;
    private LocalDate endDate;
    private boolean isClosed;

    public AccountingPeriodResponse() {}

    public AccountingPeriodResponse(UUID id, UUID organizationId, UUID financialYearId, int periodNumber,
                                    String periodName, LocalDate startDate, LocalDate endDate, boolean isClosed) {
        this.id = id;
        this.organizationId = organizationId;
        this.financialYearId = financialYearId;
        this.periodNumber = periodNumber;
        this.periodName = periodName;
        this.startDate = startDate;
        this.endDate = endDate;
        this.isClosed = isClosed;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(UUID financialYearId) { this.financialYearId = financialYearId; }
    public int getPeriodNumber() { return periodNumber; }
    public void setPeriodNumber(int periodNumber) { this.periodNumber = periodNumber; }
    public String getPeriodName() { return periodName; }
    public void setPeriodName(String periodName) { this.periodName = periodName; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public boolean isClosed() { return isClosed; }
    public void setClosed(boolean closed) { isClosed = closed; }
}

