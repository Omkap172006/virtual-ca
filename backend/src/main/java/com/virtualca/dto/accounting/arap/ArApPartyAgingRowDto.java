package com.virtualca.dto.accounting.arap;

import com.virtualca.model.accounting.ArApPartyType;

import java.math.BigDecimal;
import java.util.UUID;

public record ArApPartyAgingRowDto(
        UUID partyId,
        ArApPartyType partyType,
        String partyCode,
        String partyName,
        boolean isMsme,
        String msmeUdyamNumber,
        BigDecimal totalOutstanding,
        BigDecimal totalOverdue,
        BigDecimal currentAmount,
        BigDecimal days1To30Amount,
        BigDecimal days31To60Amount,
        BigDecimal days61To90Amount,
        BigDecimal daysOver90Amount,
        long openDocumentCount,
        long overdueDocumentCount,
        int maxDaysOverdue
) {}
