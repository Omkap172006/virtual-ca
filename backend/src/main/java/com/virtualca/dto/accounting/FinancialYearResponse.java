package com.virtualca.dto.accounting;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class FinancialYearResponse {

    private UUID id;
    private UUID organizationId;
    private String name;
    private LocalDate startDate;
    private LocalDate endDate;
    private boolean isClosed;
    private OffsetDateTime closedAt;
    private UUID closedBy;
    private UUID retainedEarningsAccountId;
    private UUID closingJournalEntryId;
    private List<PeriodItem> periods = new ArrayList<>();

    public static class PeriodItem {
        private UUID id;
        private int periodNumber;
        private String periodName;
        private LocalDate startDate;
        private LocalDate endDate;
        private boolean isClosed;

        public PeriodItem() {}
        public PeriodItem(UUID id, int periodNumber, String periodName, LocalDate startDate, LocalDate endDate, boolean isClosed) {
            this.id = id;
            this.periodNumber = periodNumber;
            this.periodName = periodName;
            this.startDate = startDate;
            this.endDate = endDate;
            this.isClosed = isClosed;
        }

        public UUID getId() { return id; }
        public void setId(UUID id) { this.id = id; }
        public int getPeriodNumber() { return periodNumber; }
        public void setPeriodNumber(int periodNumber) { this.periodNumber = periodNumber; }
        public String getPeriodName() { return periodName; }
        public void setPeriodName(String periodName) { this.periodName = periodName; }
        public LocalDate getStartDate() { return startDate; }
        public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
        public LocalDate getEndDate() { return endDate; }
        public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
        public boolean isClosed() { return isClosed; }
        public void setClosed(boolean closed) { isClosed = closed; }
    }

    public FinancialYearResponse() {}

    public FinancialYearResponse(UUID id, UUID organizationId, String name, LocalDate startDate,
                                 LocalDate endDate, boolean isClosed, List<PeriodItem> periods) {
        this.id = id;
        this.organizationId = organizationId;
        this.name = name;
        this.startDate = startDate;
        this.endDate = endDate;
        this.isClosed = isClosed;
        this.periods = periods != null ? periods : new ArrayList<>();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public boolean isClosed() { return isClosed; }
    public void setClosed(boolean closed) { isClosed = closed; }
    public OffsetDateTime getClosedAt() { return closedAt; }
    public void setClosedAt(OffsetDateTime closedAt) { this.closedAt = closedAt; }
    public UUID getClosedBy() { return closedBy; }
    public void setClosedBy(UUID closedBy) { this.closedBy = closedBy; }
    public UUID getRetainedEarningsAccountId() { return retainedEarningsAccountId; }
    public void setRetainedEarningsAccountId(UUID retainedEarningsAccountId) { this.retainedEarningsAccountId = retainedEarningsAccountId; }
    public UUID getClosingJournalEntryId() { return closingJournalEntryId; }
    public void setClosingJournalEntryId(UUID closingJournalEntryId) { this.closingJournalEntryId = closingJournalEntryId; }
    public List<PeriodItem> getPeriods() { return periods; }
    public void setPeriods(List<PeriodItem> periods) { this.periods = periods; }
}

