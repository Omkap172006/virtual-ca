package com.virtualca.dto.accounting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public class FinancialYearCloseResponse {

    private UUID financialYearId;
    private String financialYearName;
    private LocalDate startDate;
    private LocalDate endDate;
    private boolean closed;
    private OffsetDateTime closedAt;
    private UUID closedBy;
    private UUID retainedEarningsAccountId;
    private String retainedEarningsAccountCode;
    private String retainedEarningsAccountName;
    private UUID closingJournalEntryId;
    private String closingJournalEntryNumber;
    private boolean closingEntryPosted;
    private BigDecimal totalIncome;
    private BigDecimal totalExpense;
    private BigDecimal netProfitOrLoss;
    private String notes;

    public UUID getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(UUID financialYearId) { this.financialYearId = financialYearId; }
    public String getFinancialYearName() { return financialYearName; }
    public void setFinancialYearName(String financialYearName) { this.financialYearName = financialYearName; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public boolean isClosed() { return closed; }
    public void setClosed(boolean closed) { this.closed = closed; }
    public OffsetDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(OffsetDateTime closedAt) { this.closedAt = closedAt; }
    public UUID getClosedBy() { return closedBy; }
    public void setClosedBy(UUID closedBy) { this.closedBy = closedBy; }
    public UUID getRetainedEarningsAccountId() { return retainedEarningsAccountId; }
    public void setRetainedEarningsAccountId(UUID retainedEarningsAccountId) { this.retainedEarningsAccountId = retainedEarningsAccountId; }
    public String getRetainedEarningsAccountCode() { return retainedEarningsAccountCode; }
    public void setRetainedEarningsAccountCode(String retainedEarningsAccountCode) { this.retainedEarningsAccountCode = retainedEarningsAccountCode; }
    public String getRetainedEarningsAccountName() { return retainedEarningsAccountName; }
    public void setRetainedEarningsAccountName(String retainedEarningsAccountName) { this.retainedEarningsAccountName = retainedEarningsAccountName; }
    public UUID getClosingJournalEntryId() { return closingJournalEntryId; }
    public void setClosingJournalEntryId(UUID closingJournalEntryId) { this.closingJournalEntryId = closingJournalEntryId; }
    public String getClosingJournalEntryNumber() { return closingJournalEntryNumber; }
    public void setClosingJournalEntryNumber(String closingJournalEntryNumber) { this.closingJournalEntryNumber = closingJournalEntryNumber; }
    public boolean isClosingEntryPosted() { return closingEntryPosted; }
    public void setClosingEntryPosted(boolean closingEntryPosted) { this.closingEntryPosted = closingEntryPosted; }
    public BigDecimal getTotalIncome() { return totalIncome; }
    public void setTotalIncome(BigDecimal totalIncome) { this.totalIncome = totalIncome; }
    public BigDecimal getTotalExpense() { return totalExpense; }
    public void setTotalExpense(BigDecimal totalExpense) { this.totalExpense = totalExpense; }
    public BigDecimal getNetProfitOrLoss() { return netProfitOrLoss; }
    public void setNetProfitOrLoss(BigDecimal netProfitOrLoss) { this.netProfitOrLoss = netProfitOrLoss; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
