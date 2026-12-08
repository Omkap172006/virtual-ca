package com.virtualca.dto.accounting.arap;

import com.virtualca.dto.PaginatedResponse;

import java.time.LocalDate;
import java.util.UUID;

public record ArApReconciliationReportDto(
        UUID organizationId,
        LocalDate generatedDate,
        long totalItemsChecked,
        long matchedCount,
        long discrepancyCount,
        PaginatedResponse<ArApReconciliationItemDto> items
) {}
