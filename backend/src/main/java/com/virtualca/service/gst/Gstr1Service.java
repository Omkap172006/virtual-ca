package com.virtualca.service.gst;

import com.virtualca.dto.gst.Gstr1ReportResponse;
import com.virtualca.dto.gst.Gstr1ReportResponse.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.gst.*;
import com.virtualca.repository.gst.GstDocumentLineRepository;
import com.virtualca.repository.gst.GstDocumentRepository;
import com.virtualca.repository.gst.GstReturnPeriodRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
public class Gstr1Service {

    private static final List<GstDocumentType> SALES_DOC_TYPES = List.of(
            GstDocumentType.SALES_INVOICE,
            GstDocumentType.SALES_CREDIT_NOTE,
            GstDocumentType.SALES_DEBIT_NOTE
    );

    private static final List<GstDocumentStatus> POSTED_OR_REVERSED = List.of(
            GstDocumentStatus.POSTED,
            GstDocumentStatus.REVERSED
    );

    private static final List<GstDocumentStatus> ALL_SUMMARY_STATUSES = List.of(
            GstDocumentStatus.POSTED,
            GstDocumentStatus.CANCELLED,
            GstDocumentStatus.REVERSED
    );

    private final GstReturnPeriodRepository periodRepository;
    private final GstDocumentRepository documentRepository;
    private final GstDocumentLineRepository lineRepository;
    private final GstStatutoryRuleConfig statutoryRuleConfig;

    public Gstr1Service(GstReturnPeriodRepository periodRepository,
                        GstDocumentRepository documentRepository,
                        GstDocumentLineRepository lineRepository,
                        GstStatutoryRuleConfig statutoryRuleConfig) {
        this.periodRepository = periodRepository;
        this.documentRepository = documentRepository;
        this.lineRepository = lineRepository;
        this.statutoryRuleConfig = statutoryRuleConfig;
    }

    @Transactional(readOnly = true)
    public Gstr1ReportResponse calculateGstr1(UUID organizationId, UUID returnPeriodId) {
        GstReturnPeriod period = periodRepository.findByIdAndOrganizationId(returnPeriodId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST return period not found"));

        List<GstDocument> allSummaryDocs = documentRepository.findForPeriodAndTypes(
                organizationId, SALES_DOC_TYPES, ALL_SUMMARY_STATUSES, period.getStartDate(), period.getEndDate());

        List<GstDocument> postedOrReversed = allSummaryDocs.stream()
                .filter(d -> POSTED_OR_REVERSED.contains(d.getStatus()))
                .toList();

        // Exclude intra-period reversed pairs (original REVERSED + its reversal POSTED in the same period)
        Set<UUID> periodDocIds = new HashSet<>();
        for (GstDocument d : postedOrReversed) {
            periodDocIds.add(d.getId());
        }
        Set<UUID> intraPeriodExcluded = new HashSet<>();
        for (GstDocument d : postedOrReversed) {
            if (d.getStatus() == GstDocumentStatus.REVERSED
                    && d.getReversedByDocumentId() != null
                    && periodDocIds.contains(d.getReversedByDocumentId())) {
                intraPeriodExcluded.add(d.getId());
                intraPeriodExcluded.add(d.getReversedByDocumentId());
            }
        }

        List<B2bSupplyRow> b2b = new ArrayList<>();
        List<B2cLargeRow> b2cLarge = new ArrayList<>();
        Map<String, B2cSmallAcc> b2cSmallMap = new LinkedHashMap<>();
        List<CreditDebitNoteRow> notes = new ArrayList<>();
        Map<String, HsnAcc> hsnMap = new LinkedHashMap<>();
        List<UnsupportedSupplyRow> unsupported = new ArrayList<>();

        BigDecimal totalTaxable = BigDecimal.ZERO;
        BigDecimal totalCgst = BigDecimal.ZERO;
        BigDecimal totalSgst = BigDecimal.ZERO;
        BigDecimal totalIgst = BigDecimal.ZERO;
        BigDecimal totalCess = BigDecimal.ZERO;

        BigDecimal b2cLargeThreshold = statutoryRuleConfig.getB2cLargeThreshold(period.getEndDate());

        for (GstDocument doc : postedOrReversed) {
            if (intraPeriodExcluded.contains(doc.getId())) {
                continue;
            }

            List<GstDocumentLine> lines = doc.getLines();
            if (lines == null || lines.isEmpty()) {
                lines = lineRepository.findByDocumentIdOrderByLineNumberAsc(doc.getId());
            }
            if (lines == null) lines = List.of();

            Optional<GstDocumentLine> nonTaxableLine = lines.stream()
                    .filter(l -> l.getSupplyCategory() != null && l.getSupplyCategory() != GstSupplyCategory.TAXABLE)
                    .findFirst();
            if (nonTaxableLine.isPresent()) {
                unsupported.add(new UnsupportedSupplyRow(
                        doc.getId(),
                        doc.getDocumentNumber(),
                        doc.getDocumentType(),
                        doc.getStatus(),
                        nonTaxableLine.get().getSupplyCategory(),
                        "Non-taxable supply category (" + nonTaxableLine.get().getSupplyCategory() + ") requires dedicated export/exempt GSTR-1 section"));
                continue;
            }

            boolean isCreditNote = doc.getDocumentType() == GstDocumentType.SALES_CREDIT_NOTE;
            BigDecimal sign = isCreditNote ? BigDecimal.ONE.negate() : BigDecimal.ONE;

            BigDecimal docTaxable = scale2(safe(doc.getTaxableTotal()).multiply(sign));
            BigDecimal docCgst = scale2(safe(doc.getCgstTotal()).multiply(sign));
            BigDecimal docSgst = scale2(safe(doc.getSgstTotal()).multiply(sign));
            BigDecimal docIgst = scale2(safe(doc.getIgstTotal()).multiply(sign));
            BigDecimal docCess = scale2(safe(doc.getCessTotal()).multiply(sign));
            BigDecimal docGrand = scale2(safe(doc.getGrandTotal()).multiply(sign));

            totalTaxable = totalTaxable.add(docTaxable);
            totalCgst = totalCgst.add(docCgst);
            totalSgst = totalSgst.add(docSgst);
            totalIgst = totalIgst.add(docIgst);
            totalCess = totalCess.add(docCess);

            boolean registered = doc.getPartyGstin() != null && !doc.getPartyGstin().isBlank();

            if (doc.getDocumentType() == GstDocumentType.SALES_INVOICE) {
                if (registered) {
                    b2b.add(new B2bSupplyRow(
                            doc.getId(), doc.getDocumentNumber(), doc.getDocumentDate(),
                            doc.getPartyGstin(), doc.getPartyName(), doc.getPlaceOfSupplyStateCode(),
                            doc.getSupplyType(), doc.isReverseCharge(),
                            docTaxable, docCgst, docSgst, docIgst, docCess, docGrand));
                } else if (doc.getSupplyType() == GstSupplyType.INTER_STATE
                        && b2cLargeThreshold != null
                        && safe(doc.getGrandTotal()).abs().compareTo(b2cLargeThreshold) > 0) {
                    b2cLarge.add(new B2cLargeRow(
                            doc.getId(), doc.getDocumentNumber(), doc.getDocumentDate(),
                            doc.getPlaceOfSupplyStateCode(),
                            docTaxable, docIgst, docCess, docGrand));
                } else {
                    String key = doc.getPlaceOfSupplyStateCode() + "|" + doc.getSupplyType();
                    B2cSmallAcc acc = b2cSmallMap.computeIfAbsent(key,
                            k -> new B2cSmallAcc(doc.getPlaceOfSupplyStateCode(), doc.getSupplyType()));
                    acc.taxable = acc.taxable.add(docTaxable);
                    acc.cgst = acc.cgst.add(docCgst);
                    acc.sgst = acc.sgst.add(docSgst);
                    acc.igst = acc.igst.add(docIgst);
                    acc.cess = acc.cess.add(docCess);
                    acc.count++;
                }
            } else {
                notes.add(new CreditDebitNoteRow(
                        doc.getId(), doc.getDocumentType(), doc.getDocumentNumber(), doc.getDocumentDate(),
                        doc.getOriginalDocumentId(), doc.getPartyGstin(), doc.getPartyName(),
                        doc.getPlaceOfSupplyStateCode(), registered,
                        docTaxable, docCgst, docSgst, docIgst, docCess, docGrand));
            }

            for (GstDocumentLine l : lines) {
                String hsn = (l.getHsnSacCode() != null && !l.getHsnSacCode().isBlank())
                        ? l.getHsnSacCode().trim().toUpperCase(Locale.ROOT)
                        : "UNSPECIFIED";
                BigDecimal ratePct = scale2(safe(l.getTaxRatePercent()));
                String hsnKey = hsn + "|" + ratePct.toPlainString();
                HsnAcc h = hsnMap.computeIfAbsent(hsnKey, k -> new HsnAcc(hsn, ratePct));
                h.qty = h.qty.add(safe(l.getQuantity()).multiply(sign));
                h.taxable = h.taxable.add(scale2(safe(l.getTaxableValue()).multiply(sign)));
                h.cgst = h.cgst.add(scale2(safe(l.getCgstAmount()).multiply(sign)));
                h.sgst = h.sgst.add(scale2(safe(l.getSgstAmount()).multiply(sign)));
                h.igst = h.igst.add(scale2(safe(l.getIgstAmount()).multiply(sign)));
                h.cess = h.cess.add(scale2(safe(l.getCessAmount()).multiply(sign)));
            }
        }

        List<B2cSmallRow> b2cSmall = b2cSmallMap.values().stream()
                .map(a -> new B2cSmallRow(a.pos, a.supplyType, scale2(a.taxable), scale2(a.cgst),
                        scale2(a.sgst), scale2(a.igst), scale2(a.cess), a.count))
                .toList();

        List<HsnSummaryRow> hsnSummary = hsnMap.values().stream()
                .map(h -> new HsnSummaryRow(h.hsn, h.rate, h.qty.setScale(4, RoundingMode.HALF_UP),
                        scale2(h.taxable), scale2(h.cgst), scale2(h.sgst), scale2(h.igst), scale2(h.cess)))
                .toList();

        List<DocumentSummaryRow> docSummary = buildDocumentSummary(allSummaryDocs);

        return new Gstr1ReportResponse(
                period.getId(),
                period.getPeriodCode(),
                period.getStartDate(),
                period.getEndDate(),
                b2b,
                b2cLarge,
                b2cSmall,
                notes,
                hsnSummary,
                docSummary,
                unsupported,
                scale2(totalTaxable),
                scale2(totalCgst),
                scale2(totalSgst),
                scale2(totalIgst),
                scale2(totalCess)
        );
    }

    private List<DocumentSummaryRow> buildDocumentSummary(List<GstDocument> docs) {
        Map<GstDocumentType, List<GstDocument>> byType = new EnumMap<>(GstDocumentType.class);
        for (GstDocument d : docs) {
            byType.computeIfAbsent(d.getDocumentType(), k -> new ArrayList<>()).add(d);
        }
        List<DocumentSummaryRow> rows = new ArrayList<>();
        for (Map.Entry<GstDocumentType, List<GstDocument>> entry : byType.entrySet()) {
            List<GstDocument> list = entry.getValue();
            long posted = list.stream().filter(d -> d.getStatus() == GstDocumentStatus.POSTED).count();
            long cancelled = list.stream().filter(d -> d.getStatus() == GstDocumentStatus.CANCELLED).count();
            long reversed = list.stream().filter(d -> d.getStatus() == GstDocumentStatus.REVERSED).count();
            String minNum = list.stream().map(GstDocument::getDocumentNumber).min(String::compareTo).orElse(null);
            String maxNum = list.stream().map(GstDocument::getDocumentNumber).max(String::compareTo).orElse(null);
            rows.add(new DocumentSummaryRow(entry.getKey(), list.size(), posted, cancelled, reversed, minNum, maxNum));
        }
        return rows;
    }

    private static BigDecimal safe(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    private static BigDecimal scale2(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    private static class B2cSmallAcc {
        final String pos;
        final GstSupplyType supplyType;
        BigDecimal taxable = BigDecimal.ZERO;
        BigDecimal cgst = BigDecimal.ZERO;
        BigDecimal sgst = BigDecimal.ZERO;
        BigDecimal igst = BigDecimal.ZERO;
        BigDecimal cess = BigDecimal.ZERO;
        long count = 0;

        B2cSmallAcc(String pos, GstSupplyType supplyType) {
            this.pos = pos;
            this.supplyType = supplyType;
        }
    }

    private static class HsnAcc {
        final String hsn;
        final BigDecimal rate;
        BigDecimal qty = BigDecimal.ZERO;
        BigDecimal taxable = BigDecimal.ZERO;
        BigDecimal cgst = BigDecimal.ZERO;
        BigDecimal sgst = BigDecimal.ZERO;
        BigDecimal igst = BigDecimal.ZERO;
        BigDecimal cess = BigDecimal.ZERO;

        HsnAcc(String hsn, BigDecimal rate) {
            this.hsn = hsn;
            this.rate = rate;
        }
    }
}
