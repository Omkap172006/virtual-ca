package com.virtualca.dto.accounting.arap;

import com.virtualca.model.accounting.ArApAllocationSourceType;
import com.virtualca.model.accounting.ArApAllocationStatus;
import com.virtualca.model.accounting.ArApPartyType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public record ArApAllocationResponse(
        UUID id,
        UUID organizationId,
        ArApPartyType partyType,
        UUID customerId,
        UUID supplierId,
        ArApAllocationSourceType sourceType,
        UUID sourceVoucherId,
        UUID sourceGstDocumentId,
        UUID targetGstDocumentId,
        BigDecimal allocatedAmount,
        LocalDate allocationDate,
        ArApAllocationStatus status,
        String reversalReason,
        OffsetDateTime reversedAt,
        UUID reversedBy,
        UUID createdBy,
        OffsetDateTime createdAt
) {}
