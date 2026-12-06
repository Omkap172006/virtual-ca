package com.virtualca.dto.gst;

import com.virtualca.dto.PaginatedResponse;

import java.math.BigDecimal;
import java.util.UUID;

public record GstItcRegisterResponse(
        UUID returnPeriodId,
        String periodCode,
        BigDecimal totalGrossCgst,
        BigDecimal totalGrossSgst,
        BigDecimal totalGrossIgst,
        BigDecimal totalGrossCess,
        BigDecimal totalReversedCgst,
        BigDecimal totalReversedSgst,
        BigDecimal totalReversedIgst,
        BigDecimal totalReversedCess,
        BigDecimal totalReclaimedCgst,
        BigDecimal totalReclaimedSgst,
        BigDecimal totalReclaimedIgst,
        BigDecimal totalReclaimedCess,
        BigDecimal totalNetCgst,
        BigDecimal totalNetSgst,
        BigDecimal totalNetIgst,
        BigDecimal totalNetCess,
        BigDecimal eligibleCgst,
        BigDecimal eligibleSgst,
        BigDecimal eligibleIgst,
        BigDecimal eligibleCess,
        BigDecimal pendingReviewCgst,
        BigDecimal pendingReviewSgst,
        BigDecimal pendingReviewIgst,
        BigDecimal pendingReviewCess,
        BigDecimal ineligibleCgst,
        BigDecimal ineligibleSgst,
        BigDecimal ineligibleIgst,
        BigDecimal ineligibleCess,
        PaginatedResponse<GstItcEntryResponse> entries
) {}
