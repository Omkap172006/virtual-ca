package com.virtualca.dto.accounting.arap;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.model.accounting.ArApPartyType;

import java.time.LocalDate;
import java.util.UUID;

public record ArApPartyAgingDetailDto(
        UUID organizationId,
        ArApPartyType partyType,
        UUID partyId,
        String partyCode,
        String partyName,
        boolean isMsme,
        String msmeUdyamNumber,
        LocalDate asOfDate,
        ArApPartyAgingRowDto summary,
        PaginatedResponse<ArApOutstandingDocumentDto> openDocuments,
        PaginatedResponse<ArApAllocationResponse> settlementHistory
) {}
