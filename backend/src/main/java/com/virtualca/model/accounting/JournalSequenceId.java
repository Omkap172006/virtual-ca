package com.virtualca.model.accounting;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public class JournalSequenceId implements Serializable {

    private UUID organizationId;
    private int fiscalYear;

    public JournalSequenceId() {}

    public JournalSequenceId(UUID organizationId, int fiscalYear) {
        this.organizationId = organizationId;
        this.fiscalYear = fiscalYear;
    }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public int getFiscalYear() { return fiscalYear; }
    public void setFiscalYear(int fiscalYear) { this.fiscalYear = fiscalYear; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        JournalSequenceId that = (JournalSequenceId) o;
        return fiscalYear == that.fiscalYear && Objects.equals(organizationId, that.organizationId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(organizationId, fiscalYear);
    }
}

