package com.virtualca.model.inventory;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public class InventoryMovementSequenceId implements Serializable {
    private UUID organizationId;
    private int fiscalYear;

    public InventoryMovementSequenceId() {}

    public InventoryMovementSequenceId(UUID organizationId, int fiscalYear) {
        this.organizationId = organizationId;
        this.fiscalYear = fiscalYear;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof InventoryMovementSequenceId that)) return false;
        return fiscalYear == that.fiscalYear && Objects.equals(organizationId, that.organizationId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(organizationId, fiscalYear);
    }
}
