package com.virtualca.dto.accounting.arap;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public class ArApAllocationReverseRequest {

    @NotBlank(message = "Reversal reason is required")
    @Size(max = 500, message = "Reversal reason must be at most 500 characters")
    private String reason;

    private LocalDate reversalDate;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public LocalDate getReversalDate() { return reversalDate; }
    public void setReversalDate(LocalDate reversalDate) { this.reversalDate = reversalDate; }
}
