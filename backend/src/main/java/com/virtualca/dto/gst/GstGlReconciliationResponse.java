package com.virtualca.dto.gst;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record GstGlReconciliationResponse(
        UUID returnPeriodId,
        String periodCode,
        List<ReconciliationLine> lines,
        boolean allMatched
) {
    public record ReconciliationLine(
            String taxHead,
            UUID glAccountId,
            BigDecimal accountingLedgerBalance,
            BigDecimal statutoryReturnAmount,
            BigDecimal difference,
            String status,
            List<UUID> sourceDocumentIds
    ) {}
}
