package com.virtualca.model.accounting;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum AccountType {
    ASSET,
    LIABILITY,
    EQUITY,
    INCOME,
    REVENUE,
    EXPENSE;

    public NormalBalance getDefaultNormalBalance() {
        return (this == ASSET || this == EXPENSE) ? NormalBalance.DEBIT : NormalBalance.CREDIT;
    }

    public boolean isIncome() {
        return this == INCOME || this == REVENUE;
    }

    @JsonCreator
    public static AccountType fromString(String value) {
        if (value == null) return null;
        String val = value.trim().toUpperCase();
        return AccountType.valueOf(val);
    }
}

