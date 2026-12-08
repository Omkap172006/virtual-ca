package com.virtualca.dto.accounting.arap;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record ArApMsmeSupplierRowDto(
        UUID supplierId,
        String supplierCode,
        String supplierName,
        boolean isMsme,
        String msmeUdyamNumber,
        String msmeMetadataStatus,
        String statutoryComplianceStatus,
        String statutoryNote,
        BigDecimal totalOutstanding,
        BigDecimal totalOverdue,
        LocalDate earliestDueDate,
        int maxDaysOverdue,
        long openDocumentCount,
        boolean informationalAlert
) {}
