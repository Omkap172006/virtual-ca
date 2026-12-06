package com.virtualca.service.gst;

import com.virtualca.dto.gst.GstGlReconciliationResponse;
import com.virtualca.dto.gst.GstGlReconciliationResponse.ReconciliationLine;
import com.virtualca.dto.gst.Gstr3bReportResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.JournalEntryLine;
import com.virtualca.model.gst.*;
import com.virtualca.repository.accounting.JournalEntryLineRepository;
import com.virtualca.repository.gst.GstDocumentRepository;
import com.virtualca.repository.gst.GstReturnPeriodRepository;
import com.virtualca.repository.gst.GstSettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

@Service
public class GstGlReconciliationService {

    private final GstReturnPeriodRepository periodRepository;
    private final GstSettingsRepository settingsRepository;
    private final JournalEntryLineRepository journalEntryLineRepository;
    private final GstDocumentRepository documentRepository;
    private final Gstr3bService gstr3bService;

    public GstGlReconciliationService(GstReturnPeriodRepository periodRepository,
                                      GstSettingsRepository settingsRepository,
                                      JournalEntryLineRepository journalEntryLineRepository,
                                      GstDocumentRepository documentRepository,
                                      Gstr3bService gstr3bService) {
        this.periodRepository = periodRepository;
        this.settingsRepository = settingsRepository;
        this.journalEntryLineRepository = journalEntryLineRepository;
        this.documentRepository = documentRepository;
        this.gstr3bService = gstr3bService;
    }

    @Transactional(readOnly = true)
    public GstGlReconciliationResponse reconcilePeriod(UUID organizationId, UUID returnPeriodId) {
        GstReturnPeriod period = periodRepository.findByIdAndOrganizationId(returnPeriodId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST return period not found"));
        GstSettings settings = settingsRepository.findByOrganizationId(organizationId)
                .orElseThrow(() -> new IllegalStateException("GST settings must be configured before reconciliation"));

        Gstr3bReportResponse gstr3b = gstr3bService.calculateGstr3b(organizationId, returnPeriodId);

        List<UUID> salesDocIds = documentRepository.findForPeriodAndTypes(
                        organizationId,
                        List.of(GstDocumentType.SALES_INVOICE, GstDocumentType.SALES_CREDIT_NOTE, GstDocumentType.SALES_DEBIT_NOTE),
                        List.of(GstDocumentStatus.POSTED, GstDocumentStatus.REVERSED),
                        period.getStartDate(), period.getEndDate())
                .stream().map(GstDocument::getId).toList();

        List<UUID> purchaseDocIds = documentRepository.findForPeriodAndTypes(
                        organizationId,
                        List.of(GstDocumentType.PURCHASE_BILL, GstDocumentType.PURCHASE_CREDIT_NOTE, GstDocumentType.PURCHASE_DEBIT_NOTE),
                        List.of(GstDocumentStatus.POSTED, GstDocumentStatus.REVERSED),
                        period.getStartDate(), period.getEndDate())
                .stream().map(GstDocument::getId).toList();

        BigDecimal statOutCgst = gstr3b.table31().outwardTaxableSupplies().cgst()
                .add(gstr3b.table31().inwardReverseChargeSupplies().cgst());
        BigDecimal statOutSgst = gstr3b.table31().outwardTaxableSupplies().sgst()
                .add(gstr3b.table31().inwardReverseChargeSupplies().sgst());
        BigDecimal statOutIgst = gstr3b.table31().outwardTaxableSupplies().igst()
                .add(gstr3b.table31().inwardReverseChargeSupplies().igst());
        BigDecimal statOutCess = gstr3b.table31().outwardTaxableSupplies().cess()
                .add(gstr3b.table31().inwardReverseChargeSupplies().cess());

        BigDecimal statInCgst = gstr3b.table4().netClaimableItcCgst();
        BigDecimal statInSgst = gstr3b.table4().netClaimableItcSgst();
        BigDecimal statInIgst = gstr3b.table4().netClaimableItcIgst();
        BigDecimal statInCess = gstr3b.table4().netClaimableItcCess();

        List<ReconciliationLine> lines = List.of(
                buildLine("Output CGST (incl. RCM)", settings.getOutputCgstAccountId(), false, period, statOutCgst, salesDocIds),
                buildLine("Output SGST (incl. RCM)", settings.getOutputSgstAccountId(), false, period, statOutSgst, salesDocIds),
                buildLine("Output IGST (incl. RCM)", settings.getOutputIgstAccountId(), false, period, statOutIgst, salesDocIds),
                buildLine("Output Cess (incl. RCM)", settings.getOutputCessAccountId(), false, period, statOutCess, salesDocIds),
                buildLine("Input CGST (Eligible ITC)", settings.getInputCgstAccountId(), true, period, statInCgst, purchaseDocIds),
                buildLine("Input SGST (Eligible ITC)", settings.getInputSgstAccountId(), true, period, statInSgst, purchaseDocIds),
                buildLine("Input IGST (Eligible ITC)", settings.getInputIgstAccountId(), true, period, statInIgst, purchaseDocIds),
                buildLine("Input Cess (Eligible ITC)", settings.getInputCessAccountId(), true, period, statInCess, purchaseDocIds)
        );

        boolean allMatched = lines.stream().allMatch(l -> "MATCHED".equals(l.status()) || "UNMAPPED".equals(l.status()));
        return new GstGlReconciliationResponse(period.getId(), period.getPeriodCode(), lines, allMatched);
    }

    private ReconciliationLine buildLine(String taxHead, UUID accountId, boolean isAssetDebitNormal,
                                         GstReturnPeriod period, BigDecimal statutoryAmount, List<UUID> sourceDocIds) {
        BigDecimal stat = scale2(statutoryAmount != null ? statutoryAmount : BigDecimal.ZERO);
        if (accountId == null) {
            return new ReconciliationLine(
                    taxHead, null, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    stat, stat.negate(), "UNMAPPED", sourceDocIds);
        }

        List<JournalEntryLine> glLines = journalEntryLineRepository.findPostedLinesForAccountBetween(
                period.getOrganizationId(), accountId, period.getStartDate(), period.getEndDate());
        BigDecimal glBalance = BigDecimal.ZERO;
        for (JournalEntryLine l : glLines) {
            BigDecimal dr = l.getDebitAmount() != null ? l.getDebitAmount() : BigDecimal.ZERO;
            BigDecimal cr = l.getCreditAmount() != null ? l.getCreditAmount() : BigDecimal.ZERO;
            glBalance = glBalance.add(isAssetDebitNormal ? dr.subtract(cr) : cr.subtract(dr));
        }
        glBalance = scale2(glBalance);
        BigDecimal diff = scale2(glBalance.subtract(stat));
        String status = diff.compareTo(BigDecimal.ZERO) == 0 ? "MATCHED" : "MISMATCH";

        return new ReconciliationLine(taxHead, accountId, glBalance, stat, diff, status, sourceDocIds);
    }

    private static BigDecimal scale2(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }
}
