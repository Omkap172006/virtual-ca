package com.virtualca.model.accounting;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "journal_sequence")
@IdClass(JournalSequenceId.class)
public class JournalSequence {

    @Id
    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Id
    @Column(name = "fiscal_year", nullable = false)
    private int fiscalYear;

    @Column(name = "last_sequence_number", nullable = false)
    private long lastSequenceNumber = 0L;

    public JournalSequence() {}

    public JournalSequence(UUID organizationId, int fiscalYear, long lastSequenceNumber) {
        this.organizationId = organizationId;
        this.fiscalYear = fiscalYear;
        this.lastSequenceNumber = lastSequenceNumber;
    }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public int getFiscalYear() { return fiscalYear; }
    public void setFiscalYear(int fiscalYear) { this.fiscalYear = fiscalYear; }

    public long getLastSequenceNumber() { return lastSequenceNumber; }
    public void setLastSequenceNumber(long lastSequenceNumber) { this.lastSequenceNumber = lastSequenceNumber; }
}

