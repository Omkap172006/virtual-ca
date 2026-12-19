package com.virtualca.dto.accounting;

import java.time.OffsetDateTime;
import java.util.UUID;

public class PeriodReopenLogResponse {

    private UUID id;
    private UUID organizationId;
    private UUID accountingPeriodId;
    private UUID reopenedBy;
    private String reason;
    private OffsetDateTime reopenedAt;

    public PeriodReopenLogResponse() {
    }

    public PeriodReopenLogResponse(UUID id,
                                   UUID organizationId,
                                   UUID accountingPeriodId,
                                   UUID reopenedBy,
                                   String reason,
                                   OffsetDateTime reopenedAt) {
        this.id = id;
        this.organizationId = organizationId;
        this.accountingPeriodId = accountingPeriodId;
        this.reopenedBy = reopenedBy;
        this.reason = reason;
        this.reopenedAt = reopenedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public UUID getAccountingPeriodId() {
        return accountingPeriodId;
    }

    public UUID getReopenedBy() {
        return reopenedBy;
    }

    public String getReason() {
        return reason;
    }

    public OffsetDateTime getReopenedAt() {
        return reopenedAt;
    }
}
