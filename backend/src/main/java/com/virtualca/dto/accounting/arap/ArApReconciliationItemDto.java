package com.virtualca.dto.accounting.arap;

import java.math.BigDecimal;
import java.util.UUID;

public record ArApReconciliationItemDto(
        String entityType,
        UUID entityId,
        String referenceNumber,
        String fieldName,
        BigDecimal expectedAmount,
        BigDecimal storedAmount,
        BigDecimal difference,
        String status,
        String diagnosticExplanation
) {}
