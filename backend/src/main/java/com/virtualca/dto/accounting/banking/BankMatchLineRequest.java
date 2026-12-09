package com.virtualca.dto.accounting.banking;

import com.virtualca.model.accounting.BankMatchSource;

import java.math.BigDecimal;
import java.util.UUID;

public class BankMatchLineRequest {
    private UUID journalEntryLineId;
    private BigDecimal matchedAmount;
    private BankMatchSource matchSource = BankMatchSource.MANUAL;
    private String notes;

    public BankMatchLineRequest() {}

    public BankMatchLineRequest(UUID journalEntryLineId, BigDecimal matchedAmount, BankMatchSource matchSource, String notes) {
        this.journalEntryLineId = journalEntryLineId;
        this.matchedAmount = matchedAmount;
        this.matchSource = matchSource != null ? matchSource : BankMatchSource.MANUAL;
        this.notes = notes;
    }

    public UUID getJournalEntryLineId() { return journalEntryLineId; }
    public void setJournalEntryLineId(UUID journalEntryLineId) { this.journalEntryLineId = journalEntryLineId; }
    public BigDecimal getMatchedAmount() { return matchedAmount; }
    public void setMatchedAmount(BigDecimal matchedAmount) { this.matchedAmount = matchedAmount; }
    public BankMatchSource getMatchSource() { return matchSource; }
    public void setMatchSource(BankMatchSource matchSource) { this.matchSource = matchSource; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
