package com.virtualca.dto.accounting.banking;

import java.math.BigDecimal;
import java.time.LocalDate;

public class BankReconciliationCreateRequest {
    private LocalDate asOfDate;
    private BigDecimal statementOpeningBalance;
    private BigDecimal statementClosingBalance;
    private String notes;

    public LocalDate getAsOfDate() { return asOfDate; }
    public void setAsOfDate(LocalDate asOfDate) { this.asOfDate = asOfDate; }
    public BigDecimal getStatementOpeningBalance() { return statementOpeningBalance; }
    public void setStatementOpeningBalance(BigDecimal statementOpeningBalance) { this.statementOpeningBalance = statementOpeningBalance; }
    public BigDecimal getStatementClosingBalance() { return statementClosingBalance; }
    public void setStatementClosingBalance(BigDecimal statementClosingBalance) { this.statementClosingBalance = statementClosingBalance; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
