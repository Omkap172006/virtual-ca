package com.virtualca.dto.accounting.arap;

import com.virtualca.model.accounting.ArApPartyType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ArApAccountStatementDto(
        UUID organizationId,
        ArApPartyType partyType,
        UUID partyId,
        String partyCode,
        String partyName,
        String currency,
        LocalDate fromDate,
        LocalDate toDate,
        BigDecimal openingBalance,
        BigDecimal totalDebits,
        BigDecimal totalCredits,
        BigDecimal closingBalance,
        BigDecimal totalOutstandingDocuments,
        BigDecimal unallocatedAdvances,
        BigDecimal availableCreditNotes,
        String runningBalanceBasisNote,
        List<ArApStatementLineDto> lines,
        List<ArApAllocationResponse> allocations
) {}
