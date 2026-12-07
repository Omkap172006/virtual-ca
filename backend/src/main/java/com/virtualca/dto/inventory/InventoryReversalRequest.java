package com.virtualca.dto.inventory;

import jakarta.validation.constraints.Size;

public class InventoryReversalRequest {

    @Size(max = 500, message = "Reversal reason must not exceed 500 characters")
    private String reason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
