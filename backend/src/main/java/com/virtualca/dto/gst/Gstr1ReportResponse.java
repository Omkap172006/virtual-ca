package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstDocumentStatus;
import com.virtualca.model.gst.GstDocumentType;
import com.virtualca.model.gst.GstSupplyCategory;
import com.virtualca.model.gst.GstSupplyType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record Gstr1ReportResponse(
        UUID returnPeriodId,
        String periodCode,
        LocalDate startDate,
        LocalDate endDate,
        List<B2bSupplyRow> b2bSupplies,
        List<B2cLargeRow> b2cLargeSupplies,
        List<B2cSmallRow> b2cSmallSupplies,
        List<CreditDebitNoteRow> creditDebitNotes,
        List<HsnSummaryRow> hsnSummary,
        List<DocumentSummaryRow> documentSummary,
        List<UnsupportedSupplyRow> unsupportedOrIncompleteSupplies,
        BigDecimal totalTaxableValue,
        BigDecimal totalCgst,
        BigDecimal totalSgst,
        BigDecimal totalIgst,
        BigDecimal totalCess
) {
    public record B2bSupplyRow(
            UUID documentId,
            String documentNumber,
            LocalDate documentDate,
            String receiverGstin,
            String receiverName,
            String placeOfSupplyStateCode,
            GstSupplyType supplyType,
            boolean reverseCharge,
            BigDecimal taxableValue,
            BigDecimal cgst,
            BigDecimal sgst,
            BigDecimal igst,
            BigDecimal cess,
            BigDecimal invoiceValue
    ) {}

    public record B2cLargeRow(
            UUID documentId,
            String documentNumber,
            LocalDate documentDate,
            String placeOfSupplyStateCode,
            BigDecimal taxableValue,
            BigDecimal igst,
            BigDecimal cess,
            BigDecimal invoiceValue
    ) {}

    public record B2cSmallRow(
            String placeOfSupplyStateCode,
            GstSupplyType supplyType,
            BigDecimal taxableValue,
            BigDecimal cgst,
            BigDecimal sgst,
            BigDecimal igst,
            BigDecimal cess,
            long documentCount
    ) {}

    public record CreditDebitNoteRow(
            UUID documentId,
            GstDocumentType documentType,
            String documentNumber,
            LocalDate documentDate,
            UUID originalDocumentId,
            String receiverGstin,
            String receiverName,
            String placeOfSupplyStateCode,
            boolean registeredParty,
            BigDecimal taxableValue,
            BigDecimal cgst,
            BigDecimal sgst,
            BigDecimal igst,
            BigDecimal cess,
            BigDecimal noteValue
    ) {}

    public record HsnSummaryRow(
            String hsnSacCode,
            BigDecimal taxRatePercent,
            BigDecimal totalQuantity,
            BigDecimal taxableValue,
            BigDecimal cgst,
            BigDecimal sgst,
            BigDecimal igst,
            BigDecimal cess
    ) {}

    public record DocumentSummaryRow(
            GstDocumentType documentType,
            long totalIssuedCount,
            long postedCount,
            long cancelledCount,
            long reversedCount,
            String minDocumentNumber,
            String maxDocumentNumber
    ) {}

    public record UnsupportedSupplyRow(
            UUID documentId,
            String documentNumber,
            GstDocumentType documentType,
            GstDocumentStatus status,
            GstSupplyCategory supplyCategory,
            String reason
    ) {}
}
