package com.virtualca.dto.hr;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class PayrollReasonRequest {

    @NotBlank(message = "Reason is required")
    @Size(max = 500, message = "Reason must not exceed 500 characters")
    private String reason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
