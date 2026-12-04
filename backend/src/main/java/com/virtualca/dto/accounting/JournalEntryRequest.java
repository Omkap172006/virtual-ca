package com.virtualca.dto.accounting;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class JournalEntryRequest {

    @NotNull(message = "Entry date is required")
    private LocalDate entryDate;

    private UUID financialYearId;

    private UUID financialPeriodId;

    @Size(max = 100)
    private String referenceNumber;

    private String description;

    private boolean autoPost = true;

    @NotEmpty(message = "At least two entry lines are required")
    @Valid
    private List<JournalEntryLineRequest> lines = new ArrayList<>();

    public JournalEntryRequest() {}

    public JournalEntryRequest(LocalDate entryDate, String referenceNumber, String description,
                               boolean autoPost, List<JournalEntryLineRequest> lines) {
        this.entryDate = entryDate;
        this.referenceNumber = referenceNumber;
        this.description = description;
        this.autoPost = autoPost;
        this.lines = lines != null ? lines : new ArrayList<>();
    }

    public LocalDate getEntryDate() { return entryDate; }
    public void setEntryDate(LocalDate entryDate) { this.entryDate = entryDate; }
    public UUID getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(UUID financialYearId) { this.financialYearId = financialYearId; }
    public UUID getFinancialPeriodId() { return financialPeriodId; }
    public void setFinancialPeriodId(UUID financialPeriodId) { this.financialPeriodId = financialPeriodId; }
    public String getReferenceNumber() { return referenceNumber; }
    public void setReferenceNumber(String referenceNumber) { this.referenceNumber = referenceNumber; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public boolean isAutoPost() { return autoPost; }
    public void setAutoPost(boolean autoPost) { this.autoPost = autoPost; }
    public List<JournalEntryLineRequest> getLines() { return lines; }
    public void setLines(List<JournalEntryLineRequest> lines) { this.lines = lines; }
}
