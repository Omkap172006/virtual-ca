package com.virtualca.dto.gst;

import com.virtualca.service.gst.GstItcUtilizationCalculator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record Gstr3bReportResponse(
        UUID returnPeriodId,
        String periodCode,
        LocalDate startDate,
        LocalDate endDate,
        Table31Summary table31,
        Table32Summary table32,
        Table4Summary table4,
        Table5Summary table5,
        GstItcUtilizationCalculator.UtilizationResult table61Utilization,
        boolean statutoryReviewComplete
) {
    public record TaxBreakup(
            BigDecimal taxableValue,
            BigDecimal igst,
            BigDecimal cgst,
            BigDecimal sgst,
            BigDecimal cess
    ) {}

    public record Table31Summary(
            TaxBreakup outwardTaxableSupplies,
            TaxBreakup outwardZeroRatedSupplies,
            TaxBreakup outwardNilExemptNonGstSupplies,
            TaxBreakup inwardReverseChargeSupplies
    ) {}

    public record Table32Summary(
            BigDecimal unregisteredInterStateTaxableValue,
            BigDecimal unregisteredInterStateIgst
    ) {}

    public record Table4Summary(
            BigDecimal rcmEligibleItcCgst,
            BigDecimal rcmEligibleItcSgst,
            BigDecimal rcmEligibleItcIgst,
            BigDecimal rcmEligibleItcCess,
            BigDecimal otherEligibleItcCgst,
            BigDecimal otherEligibleItcSgst,
            BigDecimal otherEligibleItcIgst,
            BigDecimal otherEligibleItcCess,
            BigDecimal reversedItcCgst,
            BigDecimal reversedItcSgst,
            BigDecimal reversedItcIgst,
            BigDecimal reversedItcCess,
            BigDecimal netClaimableItcCgst,
            BigDecimal netClaimableItcSgst,
            BigDecimal netClaimableItcIgst,
            BigDecimal netClaimableItcCess,
            BigDecimal pendingReviewItcCgst,
            BigDecimal pendingReviewItcSgst,
            BigDecimal pendingReviewItcIgst,
            BigDecimal pendingReviewItcCess,
            BigDecimal ineligibleItcCgst,
            BigDecimal ineligibleItcSgst,
            BigDecimal ineligibleItcIgst,
            BigDecimal ineligibleItcCess
    ) {}

    public record Table5Summary(
            BigDecimal inwardExemptSupplies,
            BigDecimal inwardNilRatedSupplies,
            BigDecimal inwardNonGstSupplies
    ) {}
}
