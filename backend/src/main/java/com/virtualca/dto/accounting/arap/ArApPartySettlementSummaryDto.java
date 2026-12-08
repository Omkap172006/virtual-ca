package com.virtualca.dto.accounting.arap;

import com.virtualca.model.accounting.ArApPartyType;

import java.math.BigDecimal;
import java.util.UUID;

public record ArApPartySettlementSummaryDto(
        UUID organizationId,
        ArApPartyType partyType,
        UUID partyId,
        String partyName,
        BigDecimal openingBalance,
        BigDecimal totalOpenTargetOutstanding,
        BigDecimal totalUnallocatedAdvances,
        BigDecimal totalAvailableCreditNotes,
        BigDecimal netOpenBalance,
        long openTargetCount
) {}
