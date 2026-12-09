package com.virtualca.dto.accounting.banking;

import com.virtualca.model.accounting.BankReconciliationStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class BankReconciliationResponse {
    private UUID id;
    private UUID bankAccountId;
    private String bankName;
    private String accountNumberMasked;
    private LocalDate asOfDate;
    private BigDecimal statementOpeningBalance;
    private BigDecimal statementClosingBalance;
    private String statementBalanceSource;
    private BigDecimal bookBalance;
    private BigDecimal depositsInTransit;
    private BigDecimal outstandingPayments;
    private BigDecimal unrecordedStatementCredits;
    private BigDecimal unrecordedStatementDebits;
    private BigDecimal adjustedStatementBalance;
    private BigDecimal adjustedBookBalance;
    private BigDecimal differenceAmount;
    private BigDecimal matchedAmountTotal;
    private BankReconciliationStatus status;
    private String notes;
    private String discrepancyReason;
    private UUID createdBy;
    private OffsetDateTime createdAt;
    private UUID finalizedBy;
    private OffsetDateTime finalizedAt;
    private List<BankReconciliationItemResponse> items = new ArrayList<>();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getBankAccountId() { return bankAccountId; }
    public void setBankAccountId(UUID bankAccountId) { this.bankAccountId = bankAccountId; }
    public String getBankName() { return bankName; }
    public void setBankName(String bankName) { this.bankName = bankName; }
    public String getAccountNumberMasked() { return accountNumberMasked; }
    public void setAccountNumberMasked(String accountNumberMasked) { this.accountNumberMasked = accountNumberMasked; }
    public LocalDate getAsOfDate() { return asOfDate; }
    public void setAsOfDate(LocalDate asOfDate) { this.asOfDate = asOfDate; }
    public BigDecimal getStatementOpeningBalance() { return statementOpeningBalance; }
    public void setStatementOpeningBalance(BigDecimal statementOpeningBalance) { this.statementOpeningBalance = statementOpeningBalance; }
    public BigDecimal getStatementClosingBalance() { return statementClosingBalance; }
    public void setStatementClosingBalance(BigDecimal statementClosingBalance) { this.statementClosingBalance = statementClosingBalance; }
    public String getStatementBalanceSource() { return statementBalanceSource; }
    public void setStatementBalanceSource(String statementBalanceSource) { this.statementBalanceSource = statementBalanceSource; }
    public BigDecimal getBookBalance() { return bookBalance; }
    public void setBookBalance(BigDecimal bookBalance) { this.bookBalance = bookBalance; }
    public BigDecimal getDepositsInTransit() { return depositsInTransit; }
    public void setDepositsInTransit(BigDecimal depositsInTransit) { this.depositsInTransit = depositsInTransit; }
    public BigDecimal getOutstandingPayments() { return outstandingPayments; }
    public void setOutstandingPayments(BigDecimal outstandingPayments) { this.outstandingPayments = outstandingPayments; }
    public BigDecimal getUnrecordedStatementCredits() { return unrecordedStatementCredits; }
    public void setUnrecordedStatementCredits(BigDecimal unrecordedStatementCredits) { this.unrecordedStatementCredits = unrecordedStatementCredits; }
    public BigDecimal getUnrecordedStatementDebits() { return unrecordedStatementDebits; }
    public void setUnrecordedStatementDebits(BigDecimal unrecordedStatementDebits) { this.unrecordedStatementDebits = unrecordedStatementDebits; }
    public BigDecimal getAdjustedStatementBalance() { return adjustedStatementBalance; }
    public void setAdjustedStatementBalance(BigDecimal adjustedStatementBalance) { this.adjustedStatementBalance = adjustedStatementBalance; }
    public BigDecimal getAdjustedBookBalance() { return adjustedBookBalance; }
    public void setAdjustedBookBalance(BigDecimal adjustedBookBalance) { this.adjustedBookBalance = adjustedBookBalance; }
    public BigDecimal getDifferenceAmount() { return differenceAmount; }
    public void setDifferenceAmount(BigDecimal differenceAmount) { this.differenceAmount = differenceAmount; }
    public BigDecimal getMatchedAmountTotal() { return matchedAmountTotal; }
    public void setMatchedAmountTotal(BigDecimal matchedAmountTotal) { this.matchedAmountTotal = matchedAmountTotal; }
    public BankReconciliationStatus getStatus() { return status; }
    public void setStatus(BankReconciliationStatus status) { this.status = status; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public String getDiscrepancyReason() { return discrepancyReason; }
    public void setDiscrepancyReason(String discrepancyReason) { this.discrepancyReason = discrepancyReason; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public UUID getFinalizedBy() { return finalizedBy; }
    public void setFinalizedBy(UUID finalizedBy) { this.finalizedBy = finalizedBy; }
    public OffsetDateTime getFinalizedAt() { return finalizedAt; }
    public void setFinalizedAt(OffsetDateTime finalizedAt) { this.finalizedAt = finalizedAt; }
    public List<BankReconciliationItemResponse> getItems() { return items; }
    public void setItems(List<BankReconciliationItemResponse> items) { this.items = items != null ? items : new ArrayList<>(); }
}
