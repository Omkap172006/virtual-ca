package com.virtualca.dto.accounting.arap;

import com.virtualca.dto.PaginatedResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record ArApMsmeReportDto(
        UUID organizationId,
        LocalDate asOfDate,
        String currency,
        int alertThresholdDays,
        long totalMsmeSuppliers,
        BigDecimal totalMsmeOutstanding,
        BigDecimal totalMsmeOverdue,
        long msmeSuppliersExceedingThreshold,
        String statutoryDisclaimer,
        PaginatedResponse<ArApMsmeSupplierRowDto> suppliers
) {}
