package com.virtualca.dto.accounting;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class PeriodCloseAcknowledgeRequest {
    @NotBlank(message = "Acknowledgement reason is required")
    @Size(min = 5, max = 1000, message = "Acknowledgement reason must be between 5 and 1000 characters")
    private String reason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
