package com.virtualca.dto.accounting;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public class PeriodCloseEvaluateRequest {
    @NotNull(message = "accountingPeriodId is required")
    private UUID accountingPeriodId;

    public UUID getAccountingPeriodId() { return accountingPeriodId; }
    public void setAccountingPeriodId(UUID accountingPeriodId) { this.accountingPeriodId = accountingPeriodId; }
}
