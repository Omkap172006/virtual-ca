package com.virtualca.service.accounting;

import com.virtualca.model.accounting.AccountingPeriod;
import com.virtualca.model.accounting.PeriodCloseItemStatus;
import com.virtualca.model.accounting.PeriodCloseSeverity;

import java.util.UUID;

public interface PeriodCloseCheck {

    record CheckResult(
            String checkCode,
            String title,
            String description,
            String category,
            PeriodCloseSeverity severity,
            PeriodCloseItemStatus status,
            int affectedRecordCount,
            String evaluationDetails
    ) {}

    CheckResult evaluate(UUID organizationId, AccountingPeriod period);
}
