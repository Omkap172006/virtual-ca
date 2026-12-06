package com.virtualca.service.gst;

import com.virtualca.dto.gst.Gstr1ReportResponse;
import com.virtualca.model.gst.*;
import com.virtualca.repository.gst.GstDocumentLineRepository;
import com.virtualca.repository.gst.GstDocumentRepository;
import com.virtualca.repository.gst.GstReturnPeriodRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class Gstr1ServiceTest {

    @Mock private GstReturnPeriodRepository periodRepository;
    @Mock private GstDocumentRepository documentRepository;
    @Mock private GstDocumentLineRepository lineRepository;

    private Gstr1Service service;
    private UUID orgId;
    private UUID periodId;
    private GstReturnPeriod period;

    @BeforeEach
    void setUp() {
        GstStatutoryRuleConfig config = new GstStatutoryRuleConfig(new BigDecimal("250000"), "2017-07-01");
        service = new Gstr1Service(periodRepository, documentRepository, lineRepository, config);
        orgId = UUID.randomUUID();
        periodId = UUID.randomUUID();

        period = new GstReturnPeriod();
        period.setId(periodId);
        period.setOrganizationId(orgId);
        period.setPeriodCode("2026-04");
        period.setStartDate(LocalDate.of(2026, 4, 1));
        period.setEndDate(LocalDate.of(2026, 4, 30));
    }

    @Test
    void calculateGstr1_aggregatesB2bB2cNotesHsnSummaryReversalsAndFlagsUnsupportedCategories() {
        when(periodRepository.findByIdAndOrganizationId(periodId, orgId)).thenReturn(Optional.of(period));

        // 1. B2B invoice (with GSTIN)
        GstDocument b2b = salesDoc(GstDocumentType.SALES_INVOICE, GstDocumentStatus.POSTED, "INV-1", "27AAACP1234A1Z5",
                "27", GstSupplyType.INTRA_STATE, "1000.00", "90.00", "90.00", "0.00", "1180.00", "998314", GstSupplyCategory.TAXABLE);
        // 2. B2C Large inter-state (> 250000, no GSTIN)
        GstDocument b2cLarge = salesDoc(GstDocumentType.SALES_INVOICE, GstDocumentStatus.POSTED, "INV-2", null,
                "29", GstSupplyType.INTER_STATE, "300000.00", "0.00", "0.00", "54000.00", "354000.00", "847130", GstSupplyCategory.TAXABLE);
        // 3. B2C Small intra-state
        GstDocument b2cSmall = salesDoc(GstDocumentType.SALES_INVOICE, GstDocumentStatus.POSTED, "INV-3", null,
                "27", GstSupplyType.INTRA_STATE, "500.00", "45.00", "45.00", "0.00", "590.00", "998314", GstSupplyCategory.TAXABLE);
        // 4. Sales Credit Note (-200 taxable, -18 CGST, -18 SGST)
        GstDocument creditNote = salesDoc(GstDocumentType.SALES_CREDIT_NOTE, GstDocumentStatus.POSTED, "SCN-1", "27AAACP1234A1Z5",
                "27", GstSupplyType.INTRA_STATE, "200.00", "18.00", "18.00", "0.00", "236.00", "998314", GstSupplyCategory.TAXABLE);
        // 5. Intra-period reversal pair (must be excluded from B2B/totals, counted in document summary)
        GstDocument revOrig = salesDoc(GstDocumentType.SALES_INVOICE, GstDocumentStatus.REVERSED, "INV-4", "27AAACP1234A1Z5",
                "27", GstSupplyType.INTRA_STATE, "5000.00", "450.00", "450.00", "0.00", "5900.00", "998314", GstSupplyCategory.TAXABLE);
        GstDocument revCounter = salesDoc(GstDocumentType.SALES_INVOICE, GstDocumentStatus.POSTED, "INV-5", "27AAACP1234A1Z5",
                "27", GstSupplyType.INTRA_STATE, "-5000.00", "-450.00", "-450.00", "0.00", "-5900.00", "998314", GstSupplyCategory.TAXABLE);
        revOrig.setReversedByDocumentId(revCounter.getId());
        revCounter.setReversalOfDocumentId(revOrig.getId());
        // 6. Export line flagged as unsupported instead of silently dumped in B2B/B2C taxable
        GstDocument exportDoc = salesDoc(GstDocumentType.SALES_INVOICE, GstDocumentStatus.POSTED, "INV-6", null,
                "96", GstSupplyType.INTER_STATE, "10000.00", "0.00", "0.00", "0.00", "10000.00", "998314", GstSupplyCategory.ZERO_RATED_EXPORT);

        when(documentRepository.findForPeriodAndTypes(eq(orgId), any(), any(), eq(period.getStartDate()), eq(period.getEndDate())))
                .thenReturn(List.of(b2b, b2cLarge, b2cSmall, creditNote, revOrig, revCounter, exportDoc));

        Gstr1ReportResponse report = service.calculateGstr1(orgId, periodId);

        assertEquals(1, report.b2bSupplies().size());
        assertEquals(1, report.b2cLargeSupplies().size());
        assertEquals(1, report.b2cSmallSupplies().size());
        assertEquals(1, report.creditDebitNotes().size());
        assertEquals(1, report.unsupportedOrIncompleteSupplies().size());
        assertEquals(GstSupplyCategory.ZERO_RATED_EXPORT, report.unsupportedOrIncompleteSupplies().get(0).supplyCategory());

        // Total taxable = 1000 + 300000 + 500 - 200 = 301300.00
        assertEquals(0, new BigDecimal("301300.00").compareTo(report.totalTaxableValue()));
        // Total CGST = 90 + 45 - 18 = 117.00
        assertEquals(0, new BigDecimal("117.00").compareTo(report.totalCgst()));
        // Total IGST = 54000.00
        assertEquals(0, new BigDecimal("54000.00").compareTo(report.totalIgst()));
        assertEquals(2, report.hsnSummary().size());
        assertFalse(report.documentSummary().isEmpty());
    }

    private GstDocument salesDoc(GstDocumentType type, GstDocumentStatus status, String num, String gstin,
                               String pos, GstSupplyType supplyType, String taxable, String cgst, String sgst,
                               String igst, String grand, String hsn, GstSupplyCategory cat) {
        GstDocument d = new GstDocument();
        d.setId(UUID.randomUUID());
        d.setOrganizationId(orgId);
        d.setDocumentType(type);
        d.setStatus(status);
        d.setDocumentNumber(num);
        d.setDocumentDate(LocalDate.of(2026, 4, 10));
        d.setPartyGstin(gstin);
        d.setPartyName("Party " + num);
        d.setPlaceOfSupplyStateCode(pos);
        d.setSupplyType(supplyType);
        d.setTaxableTotal(new BigDecimal(taxable));
        d.setCgstTotal(new BigDecimal(cgst));
        d.setSgstTotal(new BigDecimal(sgst));
        d.setIgstTotal(new BigDecimal(igst));
        d.setCessTotal(BigDecimal.ZERO);
        d.setGrandTotal(new BigDecimal(grand));

        GstDocumentLine l = new GstDocumentLine();
        l.setId(UUID.randomUUID());
        l.setHsnSacCode(hsn);
        l.setQuantity(BigDecimal.ONE);
        l.setTaxRatePercent(new BigDecimal("18.00"));
        l.setTaxableValue(new BigDecimal(taxable));
        l.setCgstAmount(new BigDecimal(cgst));
        l.setSgstAmount(new BigDecimal(sgst));
        l.setIgstAmount(new BigDecimal(igst));
        l.setCessAmount(BigDecimal.ZERO);
        l.setSupplyCategory(cat);
        d.addLine(l);
        return d;
    }
}
