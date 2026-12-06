package com.virtualca.service.gst;

import com.virtualca.dto.gst.Gstr3bReportResponse;
import com.virtualca.dto.gst.Gstr3bReportResponse.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.gst.*;
import com.virtualca.repository.gst.GstDocumentLineRepository;
import com.virtualca.repository.gst.GstDocumentRepository;
import com.virtualca.repository.gst.GstItcEntryRepository;
import com.virtualca.repository.gst.GstReturnPeriodRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

@Service
public class Gstr3bService {

    private static final List<GstDocumentType> SALES_DOC_TYPES = List.of(
            GstDocumentType.SALES_INVOICE,
            GstDocumentType.SALES_CREDIT_NOTE,
            GstDocumentType.SALES_DEBIT_NOTE
    );

    private static final List<GstDocumentType> PURCHASE_DOC_TYPES = List.of(
            GstDocumentType.PURCHASE_BILL,
            GstDocumentType.PURCHASE_CREDIT_NOTE,
            GstDocumentType.PURCHASE_DEBIT_NOTE
    );

    private static final List<GstDocumentStatus> POSTED_OR_REVERSED = List.of(
            GstDocumentStatus.POSTED,
            GstDocumentStatus.REVERSED
    );

    private final GstReturnPeriodRepository periodRepository;
    private final GstDocumentRepository documentRepository;
    private final GstDocumentLineRepository lineRepository;
    private final GstItcEntryRepository itcEntryRepository;
    private final GstItcUtilizationCalculator utilizationCalculator;

    public Gstr3bService(GstReturnPeriodRepository periodRepository,
                         GstDocumentRepository documentRepository,
                         GstDocumentLineRepository lineRepository,
                         GstItcEntryRepository itcEntryRepository,
                         GstItcUtilizationCalculator utilizationCalculator) {
        this.periodRepository = periodRepository;
        this.documentRepository = documentRepository;
        this.lineRepository = lineRepository;
        this.itcEntryRepository = itcEntryRepository;
        this.utilizationCalculator = utilizationCalculator;
    }

    @Transactional(readOnly = true)
    public Gstr3bReportResponse calculateGstr3b(UUID organizationId, UUID returnPeriodId) {
        GstReturnPeriod period = periodRepository.findByIdAndOrganizationId(returnPeriodId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST return period not found"));

        List<GstDocument> salesDocs = documentRepository.findForPeriodAndTypes(
                organizationId, SALES_DOC_TYPES, POSTED_OR_REVERSED, period.getStartDate(), period.getEndDate());
        List<GstDocument> purchaseDocs = documentRepository.findForPeriodAndTypes(
                organizationId, PURCHASE_DOC_TYPES, POSTED_OR_REVERSED, period.getStartDate(), period.getEndDate());

        TaxAcc outTaxable = new TaxAcc();
        TaxAcc outZeroRated = new TaxAcc();
        TaxAcc outNilExemptNonGst = new TaxAcc();
        BigDecimal t32UnregInterStateTaxable = BigDecimal.ZERO;
        BigDecimal t32UnregInterStateIgst = BigDecimal.ZERO;

        for (GstDocument doc : salesDocs) {
            boolean isCredit = doc.getDocumentType() == GstDocumentType.SALES_CREDIT_NOTE;
            BigDecimal sign = isCredit ? BigDecimal.ONE.negate() : BigDecimal.ONE;
            boolean unregistered = doc.getPartyGstin() == null || doc.getPartyGstin().isBlank();

            for (GstDocumentLine line : resolveLines(doc)) {
                GstSupplyCategory cat = line.getSupplyCategory() != null
                        ? line.getSupplyCategory()
                        : GstSupplyCategory.TAXABLE;
                switch (cat) {
                    case TAXABLE -> {
                        outTaxable.add(line, sign);
                        if (unregistered && doc.getSupplyType() == GstSupplyType.INTER_STATE) {
                            t32UnregInterStateTaxable = t32UnregInterStateTaxable.add(safe(line.getTaxableValue()).multiply(sign));
                            t32UnregInterStateIgst = t32UnregInterStateIgst.add(safe(line.getIgstAmount()).multiply(sign));
                        }
                    }
                    case ZERO_RATED_EXPORT, ZERO_RATED_SEZ -> outZeroRated.add(line, sign);
                    case NIL_RATED, EXEMPT, NON_GST -> outNilExemptNonGst.add(line, sign);
                }
            }
        }

        TaxAcc rcmInward = new TaxAcc();
        BigDecimal inExempt = BigDecimal.ZERO;
        BigDecimal inNil = BigDecimal.ZERO;
        BigDecimal inNonGst = BigDecimal.ZERO;

        for (GstDocument doc : purchaseDocs) {
            boolean isCredit = doc.getDocumentType() == GstDocumentType.PURCHASE_CREDIT_NOTE;
            BigDecimal sign = isCredit ? BigDecimal.ONE.negate() : BigDecimal.ONE;

            for (GstDocumentLine line : resolveLines(doc)) {
                if (doc.isReverseCharge()) {
                    rcmInward.add(line, sign);
                }
                GstSupplyCategory cat = line.getSupplyCategory() != null
                        ? line.getSupplyCategory()
                        : GstSupplyCategory.TAXABLE;
                BigDecimal val = safe(line.getTaxableValue()).multiply(sign);
                if (cat == GstSupplyCategory.EXEMPT) inExempt = inExempt.add(val);
                else if (cat == GstSupplyCategory.NIL_RATED) inNil = inNil.add(val);
                else if (cat == GstSupplyCategory.NON_GST) inNonGst = inNonGst.add(val);
            }
        }

        Table4Summary table4 = buildTable4FromItcRegister(organizationId, period.getId());
        boolean statutoryReviewComplete =
                table4.pendingReviewItcCgst().compareTo(BigDecimal.ZERO) == 0
                        && table4.pendingReviewItcSgst().compareTo(BigDecimal.ZERO) == 0
                        && table4.pendingReviewItcIgst().compareTo(BigDecimal.ZERO) == 0
                        && table4.pendingReviewItcCess().compareTo(BigDecimal.ZERO) == 0;

        BigDecimal totalOutCgst = outTaxable.cgst.add(outZeroRated.cgst);
        BigDecimal totalOutSgst = outTaxable.sgst.add(outZeroRated.sgst);
        BigDecimal totalOutIgst = outTaxable.igst.add(outZeroRated.igst);
        BigDecimal totalOutCess = outTaxable.cess.add(outZeroRated.cess);

        GstItcUtilizationCalculator.UtilizationResult table61 = utilizationCalculator.calculate(
                totalOutCgst, totalOutSgst, totalOutIgst, totalOutCess,
                rcmInward.cgst, rcmInward.sgst, rcmInward.igst, rcmInward.cess,
                table4.netClaimableItcCgst(), table4.netClaimableItcSgst(),
                table4.netClaimableItcIgst(), table4.netClaimableItcCess());

        return new Gstr3bReportResponse(
                period.getId(),
                period.getPeriodCode(),
                period.getStartDate(),
                period.getEndDate(),
                new Table31Summary(
                        outTaxable.toBreakup(),
                        outZeroRated.toBreakup(),
                        outNilExemptNonGst.toBreakup(),
                        rcmInward.toBreakup()),
                new Table32Summary(scale2(t32UnregInterStateTaxable), scale2(t32UnregInterStateIgst)),
                table4,
                new Table5Summary(scale2(inExempt), scale2(inNil), scale2(inNonGst)),
                table61,
                statutoryReviewComplete
        );
    }

    private Table4Summary buildTable4FromItcRegister(UUID organizationId, UUID periodId) {
        List<GstItcEntry> entries = itcEntryRepository
                .findByOrganizationIdAndReturnPeriodIdOrderByCreatedAtDesc(organizationId, periodId);

        BigDecimal rcmCgst = BigDecimal.ZERO, rcmSgst = BigDecimal.ZERO, rcmIgst = BigDecimal.ZERO, rcmCess = BigDecimal.ZERO;
        BigDecimal othCgst = BigDecimal.ZERO, othSgst = BigDecimal.ZERO, othIgst = BigDecimal.ZERO, othCess = BigDecimal.ZERO;
        BigDecimal revCgst = BigDecimal.ZERO, revSgst = BigDecimal.ZERO, revIgst = BigDecimal.ZERO, revCess = BigDecimal.ZERO;
        BigDecimal penCgst = BigDecimal.ZERO, penSgst = BigDecimal.ZERO, penIgst = BigDecimal.ZERO, penCess = BigDecimal.ZERO;
        BigDecimal inelCgst = BigDecimal.ZERO, inelSgst = BigDecimal.ZERO, inelIgst = BigDecimal.ZERO, inelCess = BigDecimal.ZERO;
        BigDecimal recCgst = BigDecimal.ZERO, recSgst = BigDecimal.ZERO, recIgst = BigDecimal.ZERO, recCess = BigDecimal.ZERO;

        for (GstItcEntry e : entries) {
            BigDecimal c = safe(e.getCgstAmount());
            BigDecimal s = safe(e.getSgstAmount());
            BigDecimal i = safe(e.getIgstAmount());
            BigDecimal cs = safe(e.getCessAmount());

            revCgst = revCgst.add(safe(e.getReversedCgstAmount()));
            revSgst = revSgst.add(safe(e.getReversedSgstAmount()));
            revIgst = revIgst.add(safe(e.getReversedIgstAmount()));
            revCess = revCess.add(safe(e.getReversedCessAmount()));

            recCgst = recCgst.add(safe(e.getReclaimedCgstAmount()));
            recSgst = recSgst.add(safe(e.getReclaimedSgstAmount()));
            recIgst = recIgst.add(safe(e.getReclaimedIgstAmount()));
            recCess = recCess.add(safe(e.getReclaimedCessAmount()));

            switch (e.getStatutoryStatus()) {
                case ELIGIBLE, RECLAIMED -> {
                    if (e.isReverseCharge()) {
                        rcmCgst = rcmCgst.add(c);
                        rcmSgst = rcmSgst.add(s);
                        rcmIgst = rcmIgst.add(i);
                        rcmCess = rcmCess.add(cs);
                    } else {
                        othCgst = othCgst.add(c);
                        othSgst = othSgst.add(s);
                        othIgst = othIgst.add(i);
                        othCess = othCess.add(cs);
                    }
                }
                case PENDING_REVIEW -> {
                    penCgst = penCgst.add(c);
                    penSgst = penSgst.add(s);
                    penIgst = penIgst.add(i);
                    penCess = penCess.add(cs);
                }
                case INELIGIBLE -> {
                    inelCgst = inelCgst.add(c);
                    inelSgst = inelSgst.add(s);
                    inelIgst = inelIgst.add(i);
                    inelCess = inelCess.add(cs);
                }
                case REVERSED -> {
                    // Base credit counted in gross/other or rcm; reversal amount captured in rev*
                    if (e.isReverseCharge()) {
                        rcmCgst = rcmCgst.add(c);
                        rcmSgst = rcmSgst.add(s);
                        rcmIgst = rcmIgst.add(i);
                        rcmCess = rcmCess.add(cs);
                    } else {
                        othCgst = othCgst.add(c);
                        othSgst = othSgst.add(s);
                        othIgst = othIgst.add(i);
                        othCess = othCess.add(cs);
                    }
                }
            }
        }

        BigDecimal netCgst = rcmCgst.add(othCgst).subtract(revCgst).add(recCgst);
        BigDecimal netSgst = rcmSgst.add(othSgst).subtract(revSgst).add(recSgst);
        BigDecimal netIgst = rcmIgst.add(othIgst).subtract(revIgst).add(recIgst);
        BigDecimal netCess = rcmCess.add(othCess).subtract(revCess).add(recCess);

        return new Table4Summary(
                scale2(rcmCgst), scale2(rcmSgst), scale2(rcmIgst), scale2(rcmCess),
                scale2(othCgst), scale2(othSgst), scale2(othIgst), scale2(othCess),
                scale2(revCgst), scale2(revSgst), scale2(revIgst), scale2(revCess),
                scale2(netCgst), scale2(netSgst), scale2(netIgst), scale2(netCess),
                scale2(penCgst), scale2(penSgst), scale2(penIgst), scale2(penCess),
                scale2(inelCgst), scale2(inelSgst), scale2(inelIgst), scale2(inelCess)
        );
    }

    private List<GstDocumentLine> resolveLines(GstDocument doc) {
        List<GstDocumentLine> lines = doc.getLines();
        if (lines == null || lines.isEmpty()) {
            lines = lineRepository.findByDocumentIdOrderByLineNumberAsc(doc.getId());
        }
        return lines != null ? lines : List.of();
    }

    private static BigDecimal safe(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    private static BigDecimal scale2(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    private static class TaxAcc {
        BigDecimal taxable = BigDecimal.ZERO;
        BigDecimal igst = BigDecimal.ZERO;
        BigDecimal cgst = BigDecimal.ZERO;
        BigDecimal sgst = BigDecimal.ZERO;
        BigDecimal cess = BigDecimal.ZERO;

        void add(GstDocumentLine line, BigDecimal sign) {
            taxable = taxable.add(safe(line.getTaxableValue()).multiply(sign));
            igst = igst.add(safe(line.getIgstAmount()).multiply(sign));
            cgst = cgst.add(safe(line.getCgstAmount()).multiply(sign));
            sgst = sgst.add(safe(line.getSgstAmount()).multiply(sign));
            cess = cess.add(safe(line.getCessAmount()).multiply(sign));
        }

        TaxBreakup toBreakup() {
            return new TaxBreakup(scale2(taxable), scale2(igst), scale2(cgst), scale2(sgst), scale2(cess));
        }
    }
}
