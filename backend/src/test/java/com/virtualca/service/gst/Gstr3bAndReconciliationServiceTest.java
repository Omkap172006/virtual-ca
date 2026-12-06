package com.virtualca.service.gst;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.virtualca.dto.gst.GstGlReconciliationResponse;
import com.virtualca.dto.gst.GstReturnSubmissionResponse;
import com.virtualca.dto.gst.Gstr1ReportResponse;
import com.virtualca.dto.gst.Gstr3bReportResponse;
import com.virtualca.model.accounting.JournalEntryLine;
import com.virtualca.model.gst.*;
import com.virtualca.repository.accounting.JournalEntryLineRepository;
import com.virtualca.repository.gst.*;
import com.virtualca.service.AuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class Gstr3bAndReconciliationServiceTest {

    @Mock private GstReturnPeriodRepository periodRepository;
    @Mock private GstReturnSubmissionRepository submissionRepository;
    @Mock private GstDocumentRepository documentRepository;
    @Mock private GstDocumentLineRepository lineRepository;
    @Mock private GstItcEntryRepository itcEntryRepository;
    @Mock private GstSettingsRepository settingsRepository;
    @Mock private JournalEntryLineRepository journalEntryLineRepository;
    @Mock private Gstr1Service gstr1Service;
    @Mock private AuditLogService auditLogService;

    private Gstr3bService gstr3bService;
    private GstGlReconciliationService reconciliationService;
    private GstReturnSubmissionService submissionService;

    private UUID orgId;
    private UUID userId;
    private UUID periodId;
    private GstReturnPeriod period;

    @BeforeEach
    void setUp() {
        gstr3bService = new Gstr3bService(
                periodRepository, documentRepository, lineRepository,
                itcEntryRepository, new GstItcUtilizationCalculator());
        reconciliationService = new GstGlReconciliationService(
                periodRepository, settingsRepository, journalEntryLineRepository,
                documentRepository, gstr3bService);
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        submissionService = new GstReturnSubmissionService(
                periodRepository, submissionRepository, gstr1Service, gstr3bService, mapper, auditLogService);

        orgId = UUID.randomUUID();
        userId = UUID.randomUUID();
        periodId = UUID.randomUUID();

        period = new GstReturnPeriod();
        period.setId(periodId);
        period.setOrganizationId(orgId);
        period.setPeriodCode("2026-04");
        period.setStartDate(LocalDate.of(2026, 4, 1));
        period.setEndDate(LocalDate.of(2026, 4, 30));
        period.setStatus(GstReturnPeriodStatus.OPEN);
    }

    @Test
    void gstr3bAndReconciliation_separatesPendingReviewItcAndMatchesGlBalances() {
        when(periodRepository.findByIdAndOrganizationId(periodId, orgId)).thenReturn(Optional.of(period));

        // Sales invoice: 1000 taxable, 90 CGST, 90 SGST
        GstDocument salesInv = new GstDocument();
        salesInv.setId(UUID.randomUUID());
        salesInv.setDocumentType(GstDocumentType.SALES_INVOICE);
        salesInv.setStatus(GstDocumentStatus.POSTED);
        salesInv.setSupplyType(GstSupplyType.INTRA_STATE);
        GstDocumentLine sLine = new GstDocumentLine();
        sLine.setTaxableValue(new BigDecimal("1000.00"));
        sLine.setCgstAmount(new BigDecimal("90.00"));
        sLine.setSgstAmount(new BigDecimal("90.00"));
        sLine.setSupplyCategory(GstSupplyCategory.TAXABLE);
        salesInv.addLine(sLine);

        when(documentRepository.findForPeriodAndTypes(eq(orgId), argThat(c -> c.contains(GstDocumentType.SALES_INVOICE)), any(), any(), any()))
                .thenReturn(List.of(salesInv));
        when(documentRepository.findForPeriodAndTypes(eq(orgId), argThat(c -> c.contains(GstDocumentType.PURCHASE_BILL)), any(), any(), any()))
                .thenReturn(List.of());

        // ITC Register: 50 ELIGIBLE CGST, 30 PENDING_REVIEW CGST (must NOT be claimed yet)
        GstItcEntry eligibleEntry = new GstItcEntry();
        eligibleEntry.setStatutoryStatus(GstItcStatutoryStatus.ELIGIBLE);
        eligibleEntry.setCgstAmount(new BigDecimal("50.00"));
        eligibleEntry.setSgstAmount(new BigDecimal("50.00"));

        GstItcEntry pendingEntry = new GstItcEntry();
        pendingEntry.setStatutoryStatus(GstItcStatutoryStatus.PENDING_REVIEW);
        pendingEntry.setCgstAmount(new BigDecimal("30.00"));
        pendingEntry.setSgstAmount(new BigDecimal("30.00"));

        when(itcEntryRepository.findByOrganizationIdAndReturnPeriodIdOrderByCreatedAtDesc(orgId, periodId))
                .thenReturn(List.of(eligibleEntry, pendingEntry));

        Gstr3bReportResponse gstr3b = gstr3bService.calculateGstr3b(orgId, periodId);
        assertFalse(gstr3b.statutoryReviewComplete());
        assertEquals(0, new BigDecimal("50.00").compareTo(gstr3b.table4().netClaimableItcCgst()));
        assertEquals(0, new BigDecimal("30.00").compareTo(gstr3b.table4().pendingReviewItcCgst()));
        // Cash payable = (90 - 50) CGST + (90 - 50) SGST = 80.00
        assertEquals(0, new BigDecimal("80.00").compareTo(gstr3b.table61Utilization().totalCashPayable()));

        // GL Reconciliation: Output CGST GL = 90.00 -> MATCHED; Input CGST GL = 80.00 vs 50.00 statutory -> MISMATCH (diff 30.00)
        UUID outCgstId = UUID.randomUUID();
        UUID inCgstId = UUID.randomUUID();
        GstSettings settings = new GstSettings();
        settings.setOrganizationId(orgId);
        settings.setOutputCgstAccountId(outCgstId);
        settings.setInputCgstAccountId(inCgstId);
        when(settingsRepository.findByOrganizationId(orgId)).thenReturn(Optional.of(settings));

        JournalEntryLine outGl = new JournalEntryLine();
        outGl.setCreditAmount(new BigDecimal("90.00"));
        outGl.setDebitAmount(BigDecimal.ZERO);
        JournalEntryLine inGl = new JournalEntryLine();
        inGl.setDebitAmount(new BigDecimal("80.00"));
        inGl.setCreditAmount(BigDecimal.ZERO);

        when(journalEntryLineRepository.findPostedLinesForAccountBetween(eq(orgId), eq(outCgstId), any(), any()))
                .thenReturn(List.of(outGl));
        when(journalEntryLineRepository.findPostedLinesForAccountBetween(eq(orgId), eq(inCgstId), any(), any()))
                .thenReturn(List.of(inGl));

        GstGlReconciliationResponse recon = reconciliationService.reconcilePeriod(orgId, periodId);
        assertFalse(recon.allMatched());
        assertEquals("MATCHED", recon.lines().get(0).status());
        assertEquals("MISMATCH", recon.lines().get(4).status());
        assertEquals(0, new BigDecimal("30.00").compareTo(recon.lines().get(4).difference()));
    }

    @Test
    void submissionLifecycle_independentFinalizationImmutableSnapshotAndRevisionHistory() {
        when(periodRepository.findByIdAndOrganizationId(periodId, orgId)).thenReturn(Optional.of(period));
        when(periodRepository.findByIdAndOrganizationIdForUpdate(periodId, orgId)).thenReturn(Optional.of(period));

        Gstr1ReportResponse gstr1Report = new Gstr1ReportResponse(
                periodId, "2026-04", period.getStartDate(), period.getEndDate(),
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                new BigDecimal("1000.00"), new BigDecimal("90.00"), new BigDecimal("90.00"),
                BigDecimal.ZERO, BigDecimal.ZERO);
        when(gstr1Service.calculateGstr1(orgId, periodId)).thenReturn(gstr1Report);

        List<GstReturnSubmission> subStore = new ArrayList<>();
        when(submissionRepository.findTopByOrganizationIdAndReturnPeriodIdAndReturnTypeOrderByRevisionNumberDesc(
                eq(orgId), eq(periodId), eq(GstReturnType.GSTR1)))
                .thenAnswer(inv -> subStore.stream()
                        .filter(s -> s.getReturnType() == GstReturnType.GSTR1)
                        .max(Comparator.comparingInt(GstReturnSubmission::getRevisionNumber)));
        when(submissionRepository.save(any(GstReturnSubmission.class))).thenAnswer(inv -> {
            GstReturnSubmission s = inv.getArgument(0);
            if (s.getId() == null) s.setId(UUID.randomUUID());
            if (!subStore.contains(s)) subStore.add(s);
            return s;
        });

        // 1. Generate draft rev 1
        GstReturnSubmissionResponse rev1 = submissionService.generateDraft(orgId, periodId, GstReturnType.GSTR1, userId, "owner@virtualca.com");
        assertEquals(1, rev1.revisionNumber());
        assertEquals(GstReturnSubmissionStatus.DRAFT, rev1.status());

        // 2. Generate rev 2 supersedes rev 1
        GstReturnSubmissionResponse rev2 = submissionService.generateDraft(orgId, periodId, GstReturnType.GSTR1, userId, "owner@virtualca.com");
        assertEquals(2, rev2.revisionNumber());
        assertEquals(GstReturnSubmissionStatus.SUPERSEDED, subStore.get(0).getStatus());

        // 3. Finalize GSTR-1 -> GSTR-3B remains unfinalized, period remains OPEN
        when(submissionRepository.existsByOrganizationIdAndReturnPeriodIdAndReturnTypeAndStatusIn(eq(orgId), eq(periodId), eq(GstReturnType.GSTR1), any()))
                .thenReturn(true);
        when(submissionRepository.existsByOrganizationIdAndReturnPeriodIdAndReturnTypeAndStatusIn(eq(orgId), eq(periodId), eq(GstReturnType.GSTR3B), any()))
                .thenReturn(false);

        GstReturnSubmissionResponse finalized = submissionService.finalizeReturn(
                orgId, periodId, GstReturnType.GSTR1, "ARN-001", userId, "owner@virtualca.com");
        assertEquals(GstReturnSubmissionStatus.FINALIZED, finalized.status());
        assertEquals(GstReturnPeriodStatus.OPEN, period.getStatus());

        // 4. Finalized snapshot cannot be overwritten or recalculated
        assertThrows(IllegalStateException.class,
                () -> submissionService.generateDraft(orgId, periodId, GstReturnType.GSTR1, userId, "owner@virtualca.com"));
        assertThrows(IllegalStateException.class,
                () -> submissionService.recalculateDraft(orgId, periodId, GstReturnType.GSTR1, userId, "owner@virtualca.com"));

        // 5. Retrieving GSTR-1 view returns frozen snapshot without calling calculateGstr1 again
        reset(gstr1Service);
        Gstr1ReportResponse cached = submissionService.getGstr1View(orgId, periodId);
        assertEquals(0, new BigDecimal("1000.00").compareTo(cached.totalTaxableValue()));
        verifyNoInteractions(gstr1Service);
    }
}
