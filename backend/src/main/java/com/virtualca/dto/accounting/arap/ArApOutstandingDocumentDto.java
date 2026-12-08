package com.virtualca.dto.accounting.arap;

import com.virtualca.model.accounting.ArApPartyType;
import com.virtualca.model.gst.GstDocumentType;
import com.virtualca.model.gst.GstSettlementStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record ArApOutstandingDocumentDto(
        UUID documentId,
        GstDocumentType documentType,
        String documentNumber,
        LocalDate documentDate,
        LocalDate dueDate,
        LocalDate effectiveDueDate,
        boolean dueDateFallbackUsed,
        ArApPartyType partyType,
        UUID partyId,
        String partyName,
        boolean reverseCharge,
        boolean isMsme,
        String msmeUdyamNumber,
        BigDecimal originalPartyAmount,
        BigDecimal allocatedAmount,
        BigDecimal outstandingAmount,
        GstSettlementStatus settlementStatus,
        int daysOverdue,
        ArApAgingBucket agingBucket
) {}
