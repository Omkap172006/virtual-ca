package com.virtualca.model.accounting;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "financial_year_closing")
public class FinancialYearClosing {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "financial_year_id", nullable = false)
    private UUID financialYearId;

    @Column(name = "retained_earnings_account_id", nullable = false)
    private UUID retainedEarningsAccountId;

    @Column(name = "closing_journal_entry_id")
    private UUID closingJournalEntryId;

    @Column(name = "total_income", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalIncome = BigDecimal.ZERO;

    @Column(name = "total_expense", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalExpense = BigDecimal.ZERO;

    @Column(name = "net_profit_or_loss", nullable = false, precision = 19, scale = 4)
    private BigDecimal netProfitOrLoss = BigDecimal.ZERO;

    @Column(name = "closing_entry_posted", nullable = false)
    private boolean closingEntryPosted = false;

    @Column(name = "closed_by", nullable = false)
    private UUID closedBy;

    @Column(name = "closed_at", nullable = false)
    private OffsetDateTime closedAt;

    @Column(length = 1000)
    private String notes;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        OffsetDateTime now = OffsetDateTime.now();
        if (this.closedAt == null) this.closedAt = now;
        if (this.createdAt == null) this.createdAt = now;
    }

    public UUID getId() { return id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(UUID financialYearId) { this.financialYearId = financialYearId; }
    public UUID getRetainedEarningsAccountId() { return retainedEarningsAccountId; }
    public void setRetainedEarningsAccountId(UUID retainedEarningsAccountId) { this.retainedEarningsAccountId = retainedEarningsAccountId; }
    public UUID getClosingJournalEntryId() { return closingJournalEntryId; }
    public void setClosingJournalEntryId(UUID closingJournalEntryId) { this.closingJournalEntryId = closingJournalEntryId; }
    public BigDecimal getTotalIncome() { return totalIncome; }
    public void setTotalIncome(BigDecimal totalIncome) { this.totalIncome = totalIncome; }
    public BigDecimal getTotalExpense() { return totalExpense; }
    public void setTotalExpense(BigDecimal totalExpense) { this.totalExpense = totalExpense; }
    public BigDecimal getNetProfitOrLoss() { return netProfitOrLoss; }
    public void setNetProfitOrLoss(BigDecimal netProfitOrLoss) { this.netProfitOrLoss = netProfitOrLoss; }
    public boolean isClosingEntryPosted() { return closingEntryPosted; }
    public void setClosingEntryPosted(boolean closingEntryPosted) { this.closingEntryPosted = closingEntryPosted; }
    public UUID getClosedBy() { return closedBy; }
    public void setClosedBy(UUID closedBy) { this.closedBy = closedBy; }
    public OffsetDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(OffsetDateTime closedAt) { this.closedAt = closedAt; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
}
