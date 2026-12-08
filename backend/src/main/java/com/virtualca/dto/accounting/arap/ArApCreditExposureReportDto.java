package com.virtualca.dto.accounting.arap;

import com.virtualca.dto.PaginatedResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record ArApCreditExposureReportDto(
        UUID organizationId,
        LocalDate asOfDate,
        String currency,
        long customersExceedingLimit,
        BigDecimal totalCreditLimit,
        BigDecimal totalOpenReceivables,
        BigDecimal totalExcessExposure,
        PaginatedResponse<ArApCreditExposureRowDto> customers
) {}
