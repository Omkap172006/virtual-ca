package com.virtualca.service.gst;

import com.virtualca.dto.gst.*;
import com.virtualca.model.gst.*;
import com.virtualca.repository.gst.*;
import com.virtualca.service.AuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GstItcServiceTest {

    @Mock private GstItcEntryRepository itcEntryRepository;
    @Mock private GstItcAdjustmentRepository adjustmentRepository;
    @Mock private GstReturnPeriodRepository periodRepository;
    @Mock private GstDocumentRepository documentRepository;
    @Mock private GstDocumentLineRepository lineRepository;
    @Mock private GstReturnPeriodService returnPeriodService;
    @Mock private AuditLogService auditLogService;

    private GstItcService service;
    private UUID orgId;
    private UUID userId;
    private UUID periodId;
    private GstReturnPeriod period;

    @BeforeEach
    void setUp() {
        service = new GstItcService(
                itcEntryRepository, adjustmentRepository, periodRepository,
                documentRepository, lineRepository, returnPeriodService, auditLogService);
        orgId = UUID.randomUUID();
        userId = UUID.randomUUID();
        periodId = UUID.randomUUID();

        period = new GstReturnPeriod();
        period.setId(periodId);
        period.setOrganizationId(orgId);
        period.setPeriodCode("2026-04");
        period.setFilingFrequency(GstFilingFrequency.MONTHLY);
        period.setStartDate(LocalDate.of(2026, 4, 1));
        period.setEndDate(LocalDate.of(2026, 4, 30));
        period.setStatus(GstReturnPeriodStatus.OPEN);
    }

    @Test
    void syncItcRegister_handlesBillsRcmDebitCreditNotesReversalsAndPreventsDuplicates() {
        when(periodRepository.findByIdAndOrganizationIdForUpdate(periodId, orgId)).thenReturn(Optional.of(period));
        when(returnPeriodService.isPeriodLocked(orgId, period)).thenReturn(false);

        // 1. Purchase Bill (180 CGST + 180 SGST, itcEligible=true)
        GstDocument bill = buildDoc(GstDocumentType.PURCHASE_BILL, GstDocumentStatus.POSTED, false, "90.00", "90.00", "0.00");
        // 2. RCM Purchase Bill (1800 IGST, itcEligible=true)
        GstDocument rcmBill = buildDoc(GstDocumentType.PURCHASE_BILL, GstDocumentStatus.POSTED, true, "0.00", "0.00", "1800.00");
        // 3. Purchase Debit Note (+18 CGST +18 SGST)
        GstDocument debitNote = buildDoc(GstDocumentType.PURCHASE_DEBIT_NOTE, GstDocumentStatus.POSTED, false, "18.00", "18.00", "0.00");
        // 4. Purchase Credit Note (negated to -9 CGST -9 SGST)
        GstDocument creditNote = buildDoc(GstDocumentType.PURCHASE_CREDIT_NOTE, GstDocumentStatus.POSTED, false, "9.00", "9.00", "0.00");
        // 5. Same-period reversal pair (original REVERSED +45 +45, reversal POSTED -45 -45 -> nets to 0)
        GstDocument origRev = buildDoc(GstDocumentType.PURCHASE_BILL, GstDocumentStatus.REVERSED, false, "45.00", "45.00", "0.00");
        GstDocument revDoc = buildDoc(GstDocumentType.PURCHASE_BILL, GstDocumentStatus.POSTED, false, "-45.00", "-45.00", "0.00");
        revDoc.setReversalOfDocumentId(origRev.getId());

        when(documentRepository.findForPeriodAndTypes(eq(orgId), any(), any(), eq(period.getStartDate()), eq(period.getEndDate())))
                .thenReturn(List.of(bill, rcmBill, debitNote, creditNote, origRev, revDoc));

        List<GstItcEntry> savedEntries = new ArrayList<>();
        when(itcEntryRepository.findByOrganizationIdAndSourceDocumentIdAndSourceDocumentLineId(eq(orgId), any(), any()))
                .thenAnswer(inv -> {
                    UUID docId = inv.getArgument(1);
                    UUID lineId = inv.getArgument(2);
                    return savedEntries.stream()
                            .filter(e -> e.getSourceDocumentId().equals(docId) && e.getSourceDocumentLineId().equals(lineId))
                            .findFirst();
                });
        when(itcEntryRepository.save(any(GstItcEntry.class))).thenAnswer(inv -> {
            GstItcEntry e = inv.getArgument(0);
            if (e.getId() == null) e.setId(UUID.randomUUID());
            savedEntries.add(e);
            return e;
        });
        when(itcEntryRepository.findByOrganizationIdAndReturnPeriodIdOrderByCreatedAtDesc(orgId, periodId))
                .thenReturn(savedEntries);
        when(itcEntryRepository.findByOrganizationIdAndReturnPeriodIdOrderByCreatedAtDesc(eq(orgId), eq(periodId), any(PageRequest.class)))
                .thenAnswer(inv -> new PageImpl<>(savedEntries, inv.getArgument(2), savedEntries.size()));

        GstItcRegisterResponse register = service.syncAndGetItcRegister(orgId, periodId, 0, 25, userId, "owner@virtualca.com");
        assertEquals(6, savedEntries.size());
        // 90 + 18 - 9 + 45 - 45 = 99.00 CGST
        assertEquals(0, new BigDecimal("99.00").compareTo(register.totalNetCgst()));
        assertEquals(0, new BigDecimal("1800.00").compareTo(register.totalNetIgst()));
        assertTrue(savedEntries.stream().allMatch(e -> e.getStatutoryStatus() == GstItcStatutoryStatus.PENDING_REVIEW));
        assertTrue(savedEntries.stream().anyMatch(e -> e.getEntryType() == GstItcEntryType.RCM_ITC));
        assertTrue(savedEntries.stream().anyMatch(e -> e.getEntryType() == GstItcEntryType.PURCHASE_CREDIT_NOTE));

        // Re-syncing does NOT create duplicate entries
        service.syncAndGetItcRegister(orgId, periodId, 0, 25, userId, "owner@virtualca.com");
        assertEquals(6, savedEntries.size());
    }

    @Test
    void recordAdjustment_reversalReclaimMatchUpdateAndFinalizedLock() {
        UUID entryId = UUID.randomUUID();
        GstItcEntry entry = new GstItcEntry();
        entry.setId(entryId);
        entry.setOrganizationId(orgId);
        entry.setReturnPeriodId(periodId);
        entry.setSourceDocumentId(UUID.randomUUID());
        entry.setSourceDocumentLineId(UUID.randomUUID());
        entry.setEntryType(GstItcEntryType.ELIGIBLE_PURCHASE);
        entry.setCgstAmount(new BigDecimal("100.00"));
        entry.setSgstAmount(new BigDecimal("100.00"));

        when(periodRepository.findByIdAndOrganizationIdForUpdate(periodId, orgId)).thenReturn(Optional.of(period));
        when(returnPeriodService.isPeriodLocked(orgId, period)).thenReturn(false);
        when(itcEntryRepository.findByIdAndOrganizationIdForUpdate(entryId, orgId)).thenReturn(Optional.of(entry));
        when(itcEntryRepository.save(any(GstItcEntry.class))).thenAnswer(inv -> inv.getArgument(0));
        when(adjustmentRepository.save(any(GstItcAdjustment.class))).thenAnswer(inv -> {
            GstItcAdjustment a = inv.getArgument(0);
            if (a.getId() == null) a.setId(UUID.randomUUID());
            return a;
        });

        // Rule 37 reversal
        GstItcAdjustmentRequest revReq = new GstItcAdjustmentRequest();
        revReq.setReturnPeriodId(periodId);
        revReq.setItcEntryId(entryId);
        revReq.setEntryType(GstItcEntryType.REVERSAL_RULE_37);
        revReq.setCgstAmount(new BigDecimal("40.00"));
        revReq.setSgstAmount(new BigDecimal("40.00"));
        revReq.setReason("Unpaid beyond 180 days");

        GstItcAdjustmentResponse revResp = service.recordAdjustment(orgId, revReq, userId, "owner@virtualca.com");
        assertEquals(GstItcEntryType.REVERSAL_RULE_37, revResp.entryType());
        assertEquals(GstItcStatutoryStatus.REVERSED, entry.getStatutoryStatus());
        assertEquals(0, new BigDecimal("40.00").compareTo(entry.getReversedCgstAmount()));

        // Reclaim
        GstItcAdjustmentRequest recReq = new GstItcAdjustmentRequest();
        recReq.setReturnPeriodId(periodId);
        recReq.setItcEntryId(entryId);
        recReq.setEntryType(GstItcEntryType.RECLAIM);
        recReq.setCgstAmount(new BigDecimal("40.00"));
        recReq.setSgstAmount(new BigDecimal("40.00"));
        recReq.setGstr2bMatchStatus(Gstr2bMatchStatus.MATCHED);
        recReq.setReason("Supplier paid");

        service.recordAdjustment(orgId, recReq, userId, "owner@virtualca.com");
        assertEquals(GstItcStatutoryStatus.RECLAIMED, entry.getStatutoryStatus());
        assertEquals(Gstr2bMatchStatus.MATCHED, entry.getGstr2bMatchStatus());

        // GSTR-2B review update
        GstItcMatchUpdateRequest matchReq = new GstItcMatchUpdateRequest();
        matchReq.setGstr2bMatchStatus(Gstr2bMatchStatus.MATCHED);
        matchReq.setStatutoryStatus(GstItcStatutoryStatus.ELIGIBLE);
        GstItcEntryResponse updated = service.updateMatchAndReviewStatus(orgId, entryId, matchReq, userId, "owner@virtualca.com");
        assertEquals(GstItcStatutoryStatus.ELIGIBLE, updated.statutoryStatus());
        assertEquals(0, new BigDecimal("100.00").compareTo(updated.netCgstAmount()));

        // Finalized period blocks further adjustments
        when(returnPeriodService.isPeriodLocked(orgId, period)).thenReturn(true);
        assertThrows(IllegalStateException.class,
                () -> service.recordAdjustment(orgId, revReq, userId, "owner@virtualca.com"));
        assertThrows(IllegalStateException.class,
                () -> service.updateMatchAndReviewStatus(orgId, entryId, matchReq, userId, "owner@virtualca.com"));
    }

    private GstDocument buildDoc(GstDocumentType type, GstDocumentStatus status, boolean rcm,
                                 String cgst, String sgst, String igst) {
        GstDocument doc = new GstDocument();
        doc.setId(UUID.randomUUID());
        doc.setOrganizationId(orgId);
        doc.setDocumentType(type);
        doc.setStatus(status);
        doc.setReverseCharge(rcm);
        doc.setDocumentDate(LocalDate.of(2026, 4, 10));

        GstDocumentLine line = new GstDocumentLine();
        line.setId(UUID.randomUUID());
        line.setCgstAmount(new BigDecimal(cgst));
        line.setSgstAmount(new BigDecimal(sgst));
        line.setIgstAmount(new BigDecimal(igst));
        line.setCessAmount(BigDecimal.ZERO);
        line.setItcEligible(true);
        doc.addLine(line);
        return doc;
    }
}
