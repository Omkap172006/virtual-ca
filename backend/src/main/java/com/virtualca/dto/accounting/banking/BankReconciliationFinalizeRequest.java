package com.virtualca.dto.accounting.banking;

public class BankReconciliationFinalizeRequest {
    private String discrepancyReason;
    private boolean confirmDifference = false;

    public BankReconciliationFinalizeRequest() {}

    public BankReconciliationFinalizeRequest(String discrepancyReason, boolean confirmDifference) {
        this.discrepancyReason = discrepancyReason;
        this.confirmDifference = confirmDifference;
    }

    public String getDiscrepancyReason() { return discrepancyReason; }
    public void setDiscrepancyReason(String discrepancyReason) { this.discrepancyReason = discrepancyReason; }
    public boolean isConfirmDifference() { return confirmDifference; }
    public void setConfirmDifference(boolean confirmDifference) { this.confirmDifference = confirmDifference; }
}
