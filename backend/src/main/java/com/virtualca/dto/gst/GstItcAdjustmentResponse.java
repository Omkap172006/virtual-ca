package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstItcEntryType;
import com.virtualca.model.gst.Gstr2bMatchStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

public record GstItcAdjustmentResponse(
        UUID id,
        UUID returnPeriodId,
        UUID itcEntryId,
        UUID sourceDocumentId,
        UUID sourceDocumentLineId,
        GstItcEntryType entryType,
        BigDecimal cgstAmount,
        BigDecimal sgstAmount,
        BigDecimal igstAmount,
        BigDecimal cessAmount,
        Gstr2bMatchStatus gstr2bMatchStatus,
        String reason,
        String notes,
        UUID createdBy,
        OffsetDateTime createdAt
) {}
