package com.virtualca.dto.accounting.arap;

import com.virtualca.model.accounting.ArApAllocationSourceType;
import com.virtualca.model.accounting.ArApPartyType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record ArApAvailableSourceDto(
        UUID sourceId,
        ArApAllocationSourceType sourceType,
        String documentOrVoucherNumber,
        LocalDate sourceDate,
        ArApPartyType partyType,
        UUID partyId,
        BigDecimal totalAmount,
        BigDecimal allocatedAmount,
        BigDecimal availableAmount
) {}
