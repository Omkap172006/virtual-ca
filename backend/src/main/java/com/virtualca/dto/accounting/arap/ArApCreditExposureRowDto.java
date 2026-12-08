package com.virtualca.dto.accounting.arap;

import java.math.BigDecimal;
import java.util.UUID;

public record ArApCreditExposureRowDto(
        UUID customerId,
        String customerCode,
        String customerName,
        BigDecimal creditLimit,
        BigDecimal openReceivables,
        BigDecimal utilizationPercent,
        BigDecimal availableCredit,
        BigDecimal excessExposure,
        String warningStatus
) {}
