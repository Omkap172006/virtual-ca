package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstDocumentType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record GstOriginalDocumentOption(
        UUID id,
        String documentNumber,
        GstDocumentType documentType,
        UUID partyId,
        String partyName,
        LocalDate documentDate,
        BigDecimal grandTotal
) {}
