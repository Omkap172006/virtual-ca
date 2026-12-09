package com.virtualca.dto.accounting.banking;

public class BankMatchReverseRequest {
    private String reason;

    public BankMatchReverseRequest() {}

    public BankMatchReverseRequest(String reason) {
        this.reason = reason;
    }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
