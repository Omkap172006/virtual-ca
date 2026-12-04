package com.virtualca.model.accounting;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public class VoucherSequenceId implements Serializable {

    private UUID organizationId;
    private String voucherType;
    private int fiscalYear;

    public VoucherSequenceId() {}

    public VoucherSequenceId(UUID organizationId, String voucherType, int fiscalYear) {
        this.organizationId = organizationId;
        this.voucherType = voucherType;
        this.fiscalYear = fiscalYear;
    }

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }

    public String getVoucherType() { return voucherType; }
    public void setVoucherType(String voucherType) { this.voucherType = voucherType; }

    public int getFiscalYear() { return fiscalYear; }
    public void setFiscalYear(int fiscalYear) { this.fiscalYear = fiscalYear; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        VoucherSequenceId that = (VoucherSequenceId) o;
        return fiscalYear == that.fiscalYear &&
                Objects.equals(organizationId, that.organizationId) &&
                Objects.equals(voucherType, that.voucherType);
    }

    @Override
    public int hashCode() {
        return Objects.hash(organizationId, voucherType, fiscalYear);
    }
}

