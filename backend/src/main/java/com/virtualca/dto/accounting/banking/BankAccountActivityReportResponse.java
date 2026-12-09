package com.virtualca.dto.accounting.banking;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class BankAccountActivityReportResponse {
    private UUID bankAccountId;
    private String bankName;
    private String accountNumberMasked;
    private UUID ledgerAccountId;
    private String ledgerAccountCode;
    private String ledgerAccountName;
    private LocalDate fromDate;
    private LocalDate toDate;
    private BigDecimal openingBookBalance;
    private BigDecimal bookDebits;
    private BigDecimal bookCredits;
    private BigDecimal closingBookBalance;
    private long statementTransactionCount;
    private BigDecimal statementCredits;
    private BigDecimal statementDebits;
    private BigDecimal matchedStatementAmount;
    private BigDecimal unmatchedStatementAmount;

    public UUID getBankAccountId() { return bankAccountId; }
    public void setBankAccountId(UUID bankAccountId) { this.bankAccountId = bankAccountId; }
    public String getBankName() { return bankName; }
    public void setBankName(String bankName) { this.bankName = bankName; }
    public String getAccountNumberMasked() { return accountNumberMasked; }
    public void setAccountNumberMasked(String accountNumberMasked) { this.accountNumberMasked = accountNumberMasked; }
    public UUID getLedgerAccountId() { return ledgerAccountId; }
    public void setLedgerAccountId(UUID ledgerAccountId) { this.ledgerAccountId = ledgerAccountId; }
    public String getLedgerAccountCode() { return ledgerAccountCode; }
    public void setLedgerAccountCode(String ledgerAccountCode) { this.ledgerAccountCode = ledgerAccountCode; }
    public String getLedgerAccountName() { return ledgerAccountName; }
    public void setLedgerAccountName(String ledgerAccountName) { this.ledgerAccountName = ledgerAccountName; }
    public LocalDate getFromDate() { return fromDate; }
    public void setFromDate(LocalDate fromDate) { this.fromDate = fromDate; }
    public LocalDate getToDate() { return toDate; }
    public void setToDate(LocalDate toDate) { this.toDate = toDate; }
    public BigDecimal getOpeningBookBalance() { return openingBookBalance; }
    public void setOpeningBookBalance(BigDecimal openingBookBalance) { this.openingBookBalance = openingBookBalance; }
    public BigDecimal getBookDebits() { return bookDebits; }
    public void setBookDebits(BigDecimal bookDebits) { this.bookDebits = bookDebits; }
    public BigDecimal getBookCredits() { return bookCredits; }
    public void setBookCredits(BigDecimal bookCredits) { this.bookCredits = bookCredits; }
    public BigDecimal getClosingBookBalance() { return closingBookBalance; }
    public void setClosingBookBalance(BigDecimal closingBookBalance) { this.closingBookBalance = closingBookBalance; }
    public long getStatementTransactionCount() { return statementTransactionCount; }
    public void setStatementTransactionCount(long statementTransactionCount) { this.statementTransactionCount = statementTransactionCount; }
    public BigDecimal getStatementCredits() { return statementCredits; }
    public void setStatementCredits(BigDecimal statementCredits) { this.statementCredits = statementCredits; }
    public BigDecimal getStatementDebits() { return statementDebits; }
    public void setStatementDebits(BigDecimal statementDebits) { this.statementDebits = statementDebits; }
    public BigDecimal getMatchedStatementAmount() { return matchedStatementAmount; }
    public void setMatchedStatementAmount(BigDecimal matchedStatementAmount) { this.matchedStatementAmount = matchedStatementAmount; }
    public BigDecimal getUnmatchedStatementAmount() { return unmatchedStatementAmount; }
    public void setUnmatchedStatementAmount(BigDecimal unmatchedStatementAmount) { this.unmatchedStatementAmount = unmatchedStatementAmount; }
}
