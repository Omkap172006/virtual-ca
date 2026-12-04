package com.virtualca.model.accounting;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "voucher_sequence")
@IdClass(VoucherSequenceId.class)
public class VoucherSequence {

    @Id
    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Id
    @Column(name = "voucher_type", nullable = false, length = 50)
    private String voucherType;

    @Id
    @Column(name = "fiscal_year", nullable = false)
    private int fiscalYear;

    @Column(name = "last_sequence_number", nullable = false)
    private long lastSequenceNumber = 0L;

    public VoucherSequence() {}

    public VoucherSequence(UUID organizationId, String voucherType, int fiscalYear, long lastSequenceNumber) {
        this.organizationId = organizationId;
        this.voucherType = voucherType;
        this.fiscalYear = fiscalYear;
        this.lastSequenceNumber = lastSequenceNumber;
    }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public String getVoucherType() { return voucherType; }
    public void setVoucherType(String voucherType) { this.voucherType = voucherType; }

    public int getFiscalYear() { return fiscalYear; }
    public void setFiscalYear(int fiscalYear) { this.fiscalYear = fiscalYear; }

    public long getLastSequenceNumber() { return lastSequenceNumber; }
    public void setLastSequenceNumber(long lastSequenceNumber) { this.lastSequenceNumber = lastSequenceNumber; }
}

