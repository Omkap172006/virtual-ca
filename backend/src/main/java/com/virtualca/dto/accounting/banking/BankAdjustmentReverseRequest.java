package com.virtualca.dto.accounting.banking;

public class BankAdjustmentReverseRequest {
    private String reason;

    public BankAdjustmentReverseRequest() {}

    public BankAdjustmentReverseRequest(String reason) {
        this.reason = reason;
    }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
