package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstItcEntryType;
import com.virtualca.model.gst.GstItcStatutoryStatus;
import com.virtualca.model.gst.Gstr2bMatchStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public record GstItcEntryResponse(
        UUID id,
        UUID returnPeriodId,
        UUID sourceDocumentId,
        UUID sourceDocumentLineId,
        String sourceDocumentNumber,
        LocalDate sourceDocumentDate,
        String supplierName,
        String supplierGstin,
        BigDecimal taxableValue,
        GstItcEntryType entryType,
        boolean accountingItcEligible,
        GstItcStatutoryStatus statutoryStatus,
        Gstr2bMatchStatus gstr2bMatchStatus,
        boolean reverseCharge,
        BigDecimal cgstAmount,
        BigDecimal sgstAmount,
        BigDecimal igstAmount,
        BigDecimal cessAmount,
        BigDecimal reversedCgstAmount,
        BigDecimal reversedSgstAmount,
        BigDecimal reversedIgstAmount,
        BigDecimal reversedCessAmount,
        BigDecimal reclaimedCgstAmount,
        BigDecimal reclaimedSgstAmount,
        BigDecimal reclaimedIgstAmount,
        BigDecimal reclaimedCessAmount,
        BigDecimal netCgstAmount,
        BigDecimal netSgstAmount,
        BigDecimal netIgstAmount,
        BigDecimal netCessAmount,
        String ineligibleReason,
        String notes,
        OffsetDateTime updatedAt
) {}
