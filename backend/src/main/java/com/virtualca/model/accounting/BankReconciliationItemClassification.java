package com.virtualca.model.accounting;

public enum BankReconciliationItemClassification {
    MATCHED,
    DEPOSIT_IN_TRANSIT,
    OUTSTANDING_PAYMENT,
    UNRECORDED_STATEMENT_CREDIT,
    UNRECORDED_STATEMENT_DEBIT
}
