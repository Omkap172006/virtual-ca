package com.virtualca.dto.accounting;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public class FinancialYearCloseRequest {

    @NotNull(message = "Retained earnings account ID is required")
    private UUID retainedEarningsAccountId;

    @Size(max = 1000, message = "Notes must not exceed 1000 characters")
    private String notes;

    public UUID getRetainedEarningsAccountId() {
        return retainedEarningsAccountId;
    }

    public void setRetainedEarningsAccountId(UUID retainedEarningsAccountId) {
        this.retainedEarningsAccountId = retainedEarningsAccountId;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}
