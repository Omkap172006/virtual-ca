package com.virtualca.dto.accounting;

public class PeriodReopenRequest {

    private String reason;

    public PeriodReopenRequest() {
    }

    public PeriodReopenRequest(String reason) {
        this.reason = reason;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}
