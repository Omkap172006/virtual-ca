package com.virtualca.dto.accounting.arap;

import com.virtualca.model.gst.GstDocumentType;
import com.virtualca.model.gst.GstPartyType;
import com.virtualca.model.gst.GstSettlementStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record ArApOpenTargetDto(
        UUID documentId,
        GstDocumentType documentType,
        String documentNumber,
        LocalDate documentDate,
        LocalDate dueDate,
        GstPartyType partyType,
        UUID partyId,
        String partyName,
        boolean reverseCharge,
        BigDecimal authoritativePartyAmount,
        BigDecimal paidAmount,
        BigDecimal outstandingAmount,
        GstSettlementStatus settlementStatus
) {}
