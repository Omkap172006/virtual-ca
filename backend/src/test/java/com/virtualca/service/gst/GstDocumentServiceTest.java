package com.virtualca.service.gst;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.JournalEntryLineRequest;
import com.virtualca.dto.accounting.JournalEntryRequest;
import com.virtualca.dto.accounting.JournalEntryResponse;
import com.virtualca.dto.gst.GstDocumentLineRequest;
import com.virtualca.dto.gst.GstDocumentRequest;
import com.virtualca.dto.gst.GstDocumentResponse;
import com.virtualca.dto.gst.GstOriginalDocumentOption;
import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.accounting.Customer;
import com.virtualca.model.accounting.Supplier;
import com.virtualca.model.gst.*;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.accounting.CustomerRepository;
import com.virtualca.repository.accounting.SupplierRepository;
import com.virtualca.repository.gst.*;
import com.virtualca.service.AuditLogService;
import com.virtualca.service.accounting.AccountingPeriodService;
import com.virtualca.service.accounting.DoubleEntryAccountingEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GstDocumentServiceTest {

    @Mock private GstDocumentRepository documentRepository;
    @Mock private GstDocumentLineRepository lineRepository;
    @Mock private GstDocumentSequenceRepository sequenceRepository;
    @Mock private GstHsnSacCodeRepository hsnSacRepository;
    @Mock private GstSettingsRepository settingsRepository;
    @Mock private CustomerRepository customerRepository;
    @Mock private SupplierRepository supplierRepository;
    @Mock private ChartOfAccountRepository accountRepository;
    @Mock private GstTaxRateRepository taxRateRepository;
    @Mock private DoubleEntryAccountingEngine accountingEngine;
    @Mock private AccountingPeriodService periodService;
    @Mock private GstReturnPeriodService returnPeriodService;
    @Mock private AuditLogService auditLogService;

    private GstDocumentService service;
    private UUID orgId;
    private UUID userId;
    private GstSettings settings;

    @BeforeEach
    void setUp() {
        GstCalculationService calcService = new GstCalculationService(taxRateRepository);
        service = new GstDocumentService(
                documentRepository, lineRepository, sequenceRepository, hsnSacRepository, settingsRepository,
                customerRepository, supplierRepository, accountRepository, calcService,
                accountingEngine, periodService, returnPeriodService, auditLogService);
        orgId = UUID.randomUUID();
        userId = UUID.randomUUID();

        settings = new GstSettings();
        settings.setOrganizationId(orgId);
        settings.setStateCode("27");
        settings.setOutputCgstAccountId(UUID.randomUUID());
        settings.setOutputSgstAccountId(UUID.randomUUID());
        settings.setOutputIgstAccountId(UUID.randomUUID());
        settings.setInputCgstAccountId(UUID.randomUUID());
        settings.setInputSgstAccountId(UUID.randomUUID());
        settings.setInputIgstAccountId(UUID.randomUUID());
    }

    @Test
    void createAndPostSalesInvoice_postsBalancedDoubleEntry() {
        UUID custId = UUID.randomUUID();
        UUID arAccId = UUID.randomUUID();
        UUID revAccId = UUID.randomUUID();

        Customer customer = Customer.builder()
                .id(custId).organizationId(orgId).name("Acme Retail").receivableAccountId(arAccId).build();
        ChartOfAccount revAcc = activeAccount(revAccId, AccountType.REVENUE);
        ChartOfAccount arAcc = activeAccount(arAccId, AccountType.ASSET);
        ChartOfAccount outCgst = activeAccount(settings.getOutputCgstAccountId(), AccountType.LIABILITY);
        ChartOfAccount outSgst = activeAccount(settings.getOutputSgstAccountId(), AccountType.LIABILITY);

        when(customerRepository.findById(custId)).thenReturn(Optional.of(customer));
        when(accountRepository.findById(revAccId)).thenReturn(Optional.of(revAcc));
        when(accountRepository.findById(arAccId)).thenReturn(Optional.of(arAcc));
        when(accountRepository.findById(settings.getOutputCgstAccountId())).thenReturn(Optional.of(outCgst));
        when(accountRepository.findById(settings.getOutputSgstAccountId())).thenReturn(Optional.of(outSgst));
        when(settingsRepository.findByOrganizationId(orgId)).thenReturn(Optional.of(settings));
        when(sequenceRepository.getNextSequenceNumber(orgId, "SALES_INVOICE", 2026)).thenReturn(1L);
        when(documentRepository.save(any(GstDocument.class))).thenAnswer(inv -> {
            GstDocument d = inv.getArgument(0);
            if (d.getId() == null) d.setId(UUID.randomUUID());
            return d;
        });
        when(documentRepository.findByIdAndOrganizationId(any(), eq(orgId))).thenAnswer(inv -> {
            GstDocument d = new GstDocument();
            d.setId(inv.getArgument(0));
            d.setOrganizationId(orgId);
            d.setDocumentType(GstDocumentType.SALES_INVOICE);
            d.setDocumentNumber("INV-2026-0001");
            d.setDocumentDate(LocalDate.of(2026, 4, 10));
            d.setPartyType(GstPartyType.CUSTOMER);
            d.setPartyId(custId);
            d.setPartyName("Acme Retail");
            d.setSupplierStateCode("27");
            d.setPlaceOfSupplyStateCode("27");
            d.setSupplyType(GstSupplyType.INTRA_STATE);
            d.setTaxableTotal(new BigDecimal("1000.00"));
            d.setCgstTotal(new BigDecimal("90.00"));
            d.setSgstTotal(new BigDecimal("90.00"));
            d.setGrandTotal(new BigDecimal("1180.00"));
            GstDocumentLine line = new GstDocumentLine();
            line.setAccountId(revAccId);
            line.setDescription("Software License");
            line.setTaxableValue(new BigDecimal("1000.00"));
            d.addLine(line);
            return Optional.of(d);
        });

        JournalEntryResponse jeResp = new JournalEntryResponse();
        jeResp.setId(UUID.randomUUID());
        jeResp.setEntryNumber("JE-2026-0001");
        when(accountingEngine.createJournalEntry(eq(orgId), any(JournalEntryRequest.class), eq(userId), any()))
                .thenReturn(jeResp);

        GstDocumentLineRequest lineReq = new GstDocumentLineRequest();
        lineReq.setDescription("Software License");
        lineReq.setQuantity(BigDecimal.ONE);
        lineReq.setUnitPrice(new BigDecimal("1000.00"));
        lineReq.setTaxRatePercent(new BigDecimal("18.00"));
        lineReq.setAccountId(revAccId);

        GstDocumentRequest req = new GstDocumentRequest();
        req.setDocumentType(GstDocumentType.SALES_INVOICE);
        req.setDocumentDate(LocalDate.of(2026, 4, 10));
        req.setPartyId(custId);
        req.setLines(List.of(lineReq));

        GstDocumentResponse draft = service.createDocument(orgId, req, userId, "owner@virtualca.com");
        assertEquals(GstDocumentStatus.DRAFT, draft.getStatus());

        GstDocumentResponse res = service.postDocument(orgId, draft.getId(), userId, "owner@virtualca.com");
        assertEquals(GstDocumentStatus.POSTED, res.getStatus());
        assertEquals(jeResp.getId(), res.getJournalEntryId());

        ArgumentCaptor<JournalEntryRequest> jeCaptor = ArgumentCaptor.forClass(JournalEntryRequest.class);
        verify(accountingEngine).createJournalEntry(eq(orgId), jeCaptor.capture(), eq(userId), any());

        BigDecimal totalDr = jeCaptor.getValue().getLines().stream()
                .map(JournalEntryLineRequest::getDebitAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalCr = jeCaptor.getValue().getLines().stream()
                .map(JournalEntryLineRequest::getCreditAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, new BigDecimal("1180.00").compareTo(totalDr));
        assertEquals(0, totalDr.compareTo(totalCr));
    }

    @Test
    void postPurchaseBillWithRcmAndIneligibleItc_createsBalancedRcmEntry() {
        UUID docId = UUID.randomUUID();
        UUID suppId = UUID.randomUUID();
        UUID apAccId = UUID.randomUUID();
        UUID expAccId = UUID.randomUUID();

        Supplier supplier = Supplier.builder()
                .id(suppId).organizationId(orgId).name("Legal Counsel").payableAccountId(apAccId).build();
        when(supplierRepository.findById(suppId)).thenReturn(Optional.of(supplier));
        when(settingsRepository.findByOrganizationId(orgId)).thenReturn(Optional.of(settings));
        when(accountRepository.findById(apAccId)).thenReturn(Optional.of(activeAccount(apAccId, AccountType.LIABILITY)));
        when(accountRepository.findById(expAccId)).thenReturn(Optional.of(activeAccount(expAccId, AccountType.EXPENSE)));
        when(accountRepository.findById(settings.getOutputIgstAccountId()))
                .thenReturn(Optional.of(activeAccount(settings.getOutputIgstAccountId(), AccountType.LIABILITY)));

        GstDocument bill = new GstDocument();
        bill.setId(docId);
        bill.setOrganizationId(orgId);
        bill.setDocumentType(GstDocumentType.PURCHASE_BILL);
        bill.setDocumentNumber("BILL-2026-0001");
        bill.setDocumentDate(LocalDate.of(2026, 4, 12));
        bill.setPartyType(GstPartyType.SUPPLIER);
        bill.setPartyId(suppId);
        bill.setPartyName("Legal Counsel");
        bill.setSupplyType(GstSupplyType.INTER_STATE);
        bill.setReverseCharge(true);
        bill.setTaxableTotal(new BigDecimal("10000.00"));
        bill.setIgstTotal(new BigDecimal("1800.00"));
        bill.setGrandTotal(new BigDecimal("11800.00"));

        GstDocumentLine line = new GstDocumentLine();
        line.setAccountId(expAccId);
        line.setDescription("Legal retainer");
        line.setTaxableValue(new BigDecimal("10000.00"));
        line.setIgstAmount(new BigDecimal("1800.00"));
        line.setItcEligible(false);
        bill.addLine(line);

        when(documentRepository.findByIdAndOrganizationId(docId, orgId)).thenReturn(Optional.of(bill));
        when(documentRepository.save(any(GstDocument.class))).thenAnswer(inv -> inv.getArgument(0));
        JournalEntryResponse jeResp = new JournalEntryResponse();
        jeResp.setId(UUID.randomUUID());
        jeResp.setEntryNumber("JE-2026-0002");
        when(accountingEngine.createJournalEntry(eq(orgId), any(JournalEntryRequest.class), eq(userId), any()))
                .thenReturn(jeResp);

        GstDocumentResponse res = service.postDocument(orgId, docId, userId, "owner@virtualca.com");
        assertEquals(GstDocumentStatus.POSTED, res.getStatus());

        ArgumentCaptor<JournalEntryRequest> jeCaptor = ArgumentCaptor.forClass(JournalEntryRequest.class);
        verify(accountingEngine).createJournalEntry(eq(orgId), jeCaptor.capture(), eq(userId), any());

        BigDecimal totalDr = jeCaptor.getValue().getLines().stream()
                .map(JournalEntryLineRequest::getDebitAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalCr = jeCaptor.getValue().getLines().stream()
                .map(JournalEntryLineRequest::getCreditAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, new BigDecimal("11800.00").compareTo(totalDr));
        assertEquals(0, totalDr.compareTo(totalCr));
    }

    @Test
    void reverseDocument_clonesNegatedLineItemsWithHsnAndTaxSnapshots() {
        UUID docId = UUID.randomUUID();
        UUID origJeId = UUID.randomUUID();
        UUID revJeId = UUID.randomUUID();
        UUID taxRateId = UUID.randomUUID();
        UUID revAccId = UUID.randomUUID();

        GstDocument original = new GstDocument();
        original.setId(docId);
        original.setOrganizationId(orgId);
        original.setDocumentType(GstDocumentType.SALES_INVOICE);
        original.setDocumentNumber("INV-2026-0005");
        original.setDocumentDate(LocalDate.of(2026, 4, 15));
        original.setPartyType(GstPartyType.CUSTOMER);
        original.setPartyId(UUID.randomUUID());
        original.setPartyName("Beta Corp");
        original.setSupplierStateCode("27");
        original.setPlaceOfSupplyStateCode("27");
        original.setSupplyType(GstSupplyType.INTRA_STATE);
        original.setStatus(GstDocumentStatus.POSTED);
        original.setJournalEntryId(origJeId);
        original.setSubtotalAmount(new BigDecimal("1000.00"));
        original.setDiscountTotal(BigDecimal.ZERO);
        original.setTaxableTotal(new BigDecimal("1000.00"));
        original.setCgstTotal(new BigDecimal("90.00"));
        original.setSgstTotal(new BigDecimal("90.00"));
        original.setIgstTotal(BigDecimal.ZERO);
        original.setCessTotal(BigDecimal.ZERO);
        original.setRoundOffAmount(BigDecimal.ZERO);
        original.setGrandTotal(new BigDecimal("1180.00"));

        GstDocumentLine origLine = new GstDocumentLine();
        origLine.setLineNumber(1);
        origLine.setDescription("Consulting");
        origLine.setHsnSacCode("998314");
        origLine.setQuantity(new BigDecimal("2"));
        origLine.setUnitPrice(new BigDecimal("500.00"));
        origLine.setDiscountAmount(BigDecimal.ZERO);
        origLine.setTaxRateId(taxRateId);
        origLine.setTaxRateName("GST 18%");
        origLine.setTaxRatePercent(new BigDecimal("18.00"));
        origLine.setCessPercent(BigDecimal.ZERO);
        origLine.setTaxableValue(new BigDecimal("1000.00"));
        origLine.setCgstAmount(new BigDecimal("90.00"));
        origLine.setSgstAmount(new BigDecimal("90.00"));
        origLine.setIgstAmount(BigDecimal.ZERO);
        origLine.setCessAmount(BigDecimal.ZERO);
        origLine.setLineTotal(new BigDecimal("1180.00"));
        origLine.setAccountId(revAccId);
        origLine.setItcEligible(true);
        original.addLine(origLine);

        JournalEntryResponse revJe = new JournalEntryResponse();
        revJe.setId(revJeId);
        revJe.setEntryNumber("JE-REV-1");

        when(documentRepository.findByIdAndOrganizationIdForUpdate(docId, orgId)).thenReturn(Optional.of(original));
        when(accountingEngine.reverseJournalEntry(eq(orgId), eq(origJeId), eq("Entered in error"), eq(userId), any()))
                .thenReturn(revJe);
        when(sequenceRepository.getNextSequenceNumber(eq(orgId), eq("SALES_INVOICE"), any(Integer.class))).thenReturn(6L);
        when(documentRepository.save(any(GstDocument.class))).thenAnswer(inv -> {
            GstDocument d = inv.getArgument(0);
            if (d.getId() == null) d.setId(UUID.randomUUID());
            return d;
        });

        GstDocumentResponse reversal = service.reverseDocument(orgId, docId, "Entered in error", userId, "owner@virtualca.com");

        assertEquals(GstDocumentStatus.POSTED, reversal.getStatus());
        assertEquals(docId, reversal.getReversalOfDocumentId());
        assertEquals(GstDocumentStatus.REVERSED, original.getStatus());
        assertEquals(reversal.getId(), original.getReversedByDocumentId());
        assertEquals(1, reversal.getLines().size());
        assertEquals("998314", reversal.getLines().get(0).getHsnSacCode());
        assertEquals(taxRateId, reversal.getLines().get(0).getTaxRateId());
        assertEquals(0, new BigDecimal("2").compareTo(reversal.getLines().get(0).getQuantity()));
        assertEquals(0, new BigDecimal("-1000.00").compareTo(reversal.getLines().get(0).getTaxableValue()));
        assertEquals(0, new BigDecimal("-90.00").compareTo(reversal.getLines().get(0).getCgstAmount()));
        assertEquals(0, new BigDecimal("-1180.00").compareTo(reversal.getLines().get(0).getLineTotal()));
        verify(accountingEngine, never()).createJournalEntry(any(), any(), any(), any());
    }

    @Test
    void creditNoteValidation_supportsPartialCreditsAndRejectsOverCrediting() {
        UUID custId = UUID.randomUUID();
        UUID revAccId = UUID.randomUUID();
        UUID origId = UUID.randomUUID();

        Customer customer = Customer.builder().id(custId).organizationId(orgId).name("Acme").build();
        GstDocument orig = new GstDocument();
        orig.setId(origId);
        orig.setOrganizationId(orgId);
        orig.setPartyId(custId);
        orig.setStatus(GstDocumentStatus.POSTED);
        orig.setGrandTotal(new BigDecimal("1000.00"));

        when(customerRepository.findById(custId)).thenReturn(Optional.of(customer));
        when(accountRepository.findById(revAccId)).thenReturn(Optional.of(activeAccount(revAccId, AccountType.REVENUE)));
        when(settingsRepository.findByOrganizationId(orgId)).thenReturn(Optional.of(settings));
        when(documentRepository.findByIdAndOrganizationIdForUpdate(origId, orgId)).thenReturn(Optional.of(orig));
        when(sequenceRepository.getNextSequenceNumber(eq(orgId), eq("SALES_CREDIT_NOTE"), any(Integer.class))).thenReturn(1L);
        when(documentRepository.save(any(GstDocument.class))).thenAnswer(inv -> {
            GstDocument d = inv.getArgument(0);
            if (d.getId() == null) d.setId(UUID.randomUUID());
            return d;
        });

        // 1. First partial credit note of 400.00 (existing = 0) -> allowed
        when(documentRepository.sumActiveCreditNotesForOriginalDocument(eq(orgId), eq(origId), any(), any(), isNull()))
                .thenReturn(BigDecimal.ZERO);
        GstDocumentResponse cn1 = service.createDocument(orgId, buildCreditNoteReq(custId, revAccId, origId, "400.00"), userId, "owner@virtualca.com");
        assertNotNull(cn1.getId());

        // 2. Second partial credit note of 500.00 (existing = 400.00, total 900 <= 1000) -> allowed
        when(documentRepository.sumActiveCreditNotesForOriginalDocument(eq(orgId), eq(origId), any(), any(), isNull()))
                .thenReturn(new BigDecimal("400.00"));
        GstDocumentResponse cn2 = service.createDocument(orgId, buildCreditNoteReq(custId, revAccId, origId, "500.00"), userId, "owner@virtualca.com");
        assertNotNull(cn2.getId());

        // 3. Third partial / concurrent credit note of 200.00 (existing = 900.00, total 1100 > 1000) -> rejected
        when(documentRepository.sumActiveCreditNotesForOriginalDocument(eq(orgId), eq(origId), any(), any(), isNull()))
                .thenReturn(new BigDecimal("900.00"));
        assertThrows(IllegalArgumentException.class,
                () -> service.createDocument(orgId, buildCreditNoteReq(custId, revAccId, origId, "200.00"), userId, "owner@virtualca.com"));

        // 4. Updating existing draft excludes its own ID (remaining = 600.00, updated to 600.00 -> allowed)
        UUID draftId = UUID.randomUUID();
        GstDocument existingDraft = new GstDocument();
        existingDraft.setId(draftId);
        existingDraft.setOrganizationId(orgId);
        existingDraft.setStatus(GstDocumentStatus.DRAFT);
        when(documentRepository.findByIdAndOrganizationId(draftId, orgId)).thenReturn(Optional.of(existingDraft));
        when(documentRepository.sumActiveCreditNotesForOriginalDocument(eq(orgId), eq(origId), any(), any(), eq(draftId)))
                .thenReturn(new BigDecimal("400.00"));
        GstDocumentResponse updated = service.updateDraftDocument(orgId, draftId, buildCreditNoteReq(custId, revAccId, origId, "600.00"), userId, "owner@virtualca.com");
        assertEquals(0, new BigDecimal("600.00").compareTo(updated.getGrandTotal()));

        // 5. Cancelled/reversed credit notes are excluded by repository status filter (returns 0 -> 1000.00 allowed)
        when(documentRepository.sumActiveCreditNotesForOriginalDocument(eq(orgId), eq(origId), any(), any(), isNull()))
                .thenReturn(BigDecimal.ZERO);
        GstDocumentResponse cnFullAfterCancel = service.createDocument(orgId, buildCreditNoteReq(custId, revAccId, origId, "1000.00"), userId, "owner@virtualca.com");
        assertEquals(0, new BigDecimal("1000.00").compareTo(cnFullAfterCancel.getGrandTotal()));

        // 6. Cross-organization original document is rejected
        UUID otherOrgOrigId = UUID.randomUUID();
        when(documentRepository.findByIdAndOrganizationIdForUpdate(otherOrgOrigId, orgId)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class,
                () -> service.createDocument(orgId, buildCreditNoteReq(custId, revAccId, otherOrgOrigId, "100.00"), userId, "owner@virtualca.com"));
    }

    @Test
    void creditNoteValidation_concurrentAttempts_serializeViaRowLockAndPreventOverCrediting() throws Exception {
        UUID custId = UUID.randomUUID();
        UUID revAccId = UUID.randomUUID();
        UUID origId = UUID.randomUUID();

        Customer customer = Customer.builder().id(custId).organizationId(orgId).name("Acme").build();
        GstDocument orig = new GstDocument();
        orig.setId(origId);
        orig.setOrganizationId(orgId);
        orig.setPartyId(custId);
        orig.setStatus(GstDocumentStatus.POSTED);
        orig.setGrandTotal(new BigDecimal("1000.00"));

        ReentrantLock dbRowLock = new ReentrantLock();
        AtomicReference<BigDecimal> committedCredits = new AtomicReference<>(BigDecimal.ZERO);

        when(customerRepository.findById(custId)).thenReturn(Optional.of(customer));
        when(accountRepository.findById(revAccId)).thenReturn(Optional.of(activeAccount(revAccId, AccountType.REVENUE)));
        when(settingsRepository.findByOrganizationId(orgId)).thenReturn(Optional.of(settings));
        when(documentRepository.findByIdAndOrganizationIdForUpdate(origId, orgId)).thenAnswer(inv -> {
            dbRowLock.lock();
            return Optional.of(orig);
        });
        when(documentRepository.sumActiveCreditNotesForOriginalDocument(eq(orgId), eq(origId), any(), any(), isNull()))
                .thenAnswer(inv -> committedCredits.get());
        when(sequenceRepository.getNextSequenceNumber(eq(orgId), eq("SALES_CREDIT_NOTE"), any(Integer.class))).thenReturn(1L);
        when(documentRepository.save(any(GstDocument.class))).thenAnswer(inv -> {
            GstDocument d = inv.getArgument(0);
            if (d.getId() == null) d.setId(UUID.randomUUID());
            committedCredits.updateAndGet(cur -> cur.add(d.getGrandTotal()));
            return d;
        });

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Callable<Boolean> attempt = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            try {
                service.createDocument(orgId, buildCreditNoteReq(custId, revAccId, origId, "600.00"), userId, "owner@virtualca.com");
                return true;
            } catch (IllegalArgumentException ex) {
                return false;
            } finally {
                if (dbRowLock.isHeldByCurrentThread()) {
                    dbRowLock.unlock();
                }
            }
        };

        Future<Boolean> f1 = pool.submit(attempt);
        Future<Boolean> f2 = pool.submit(attempt);
        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();

        boolean r1 = f1.get(5, TimeUnit.SECONDS);
        boolean r2 = f2.get(5, TimeUnit.SECONDS);
        pool.shutdownNow();

        assertTrue(r1 ^ r2, "Exactly one concurrent 600.00 credit note must succeed and the second must be rejected");
        assertEquals(0, new BigDecimal("600.00").compareTo(committedCredits.get()));
    }

    @Test
    void postDocument_rejectsTaxableDraftWhenOrgSwitchedToComposition() {
        UUID docId = UUID.randomUUID();
        settings.setRegistrationType(GstRegistrationType.COMPOSITION);
        when(settingsRepository.findByOrganizationId(orgId)).thenReturn(Optional.of(settings));

        GstDocument draft = new GstDocument();
        draft.setId(docId);
        draft.setOrganizationId(orgId);
        draft.setDocumentType(GstDocumentType.SALES_INVOICE);
        draft.setDocumentDate(LocalDate.of(2026, 4, 15));
        draft.setStatus(GstDocumentStatus.DRAFT);
        draft.setCgstTotal(new BigDecimal("90.00"));
        draft.setSgstTotal(new BigDecimal("90.00"));
        draft.setIgstTotal(BigDecimal.ZERO);
        draft.setCessTotal(BigDecimal.ZERO);

        when(documentRepository.findByIdAndOrganizationId(docId, orgId)).thenReturn(Optional.of(draft));

        assertThrows(IllegalArgumentException.class,
                () -> service.postDocument(orgId, docId, userId, "owner@virtualca.com"));
        assertEquals(GstDocumentStatus.DRAFT, draft.getStatus());
        verify(accountingEngine, never()).createJournalEntry(any(), any(), any(), any());
    }

    @Test
    void hsnSacValidation_enforcesOrgMasterWhenConfiguredAndAllowsManualWhenEmpty() {
        UUID custId = UUID.randomUUID();
        UUID revAccId = UUID.randomUUID();
        Customer customer = Customer.builder().id(custId).organizationId(orgId).name("Acme").build();

        when(customerRepository.findById(custId)).thenReturn(Optional.of(customer));
        when(accountRepository.findById(revAccId)).thenReturn(Optional.of(activeAccount(revAccId, AccountType.REVENUE)));
        when(settingsRepository.findByOrganizationId(orgId)).thenReturn(Optional.of(settings));
        when(sequenceRepository.getNextSequenceNumber(eq(orgId), eq("SALES_INVOICE"), any(Integer.class))).thenReturn(1L);
        when(documentRepository.save(any(GstDocument.class))).thenAnswer(inv -> {
            GstDocument d = inv.getArgument(0);
            if (d.getId() == null) d.setId(UUID.randomUUID());
            return d;
        });

        // Org has HSN master configured
        when(hsnSacRepository.existsByOrganizationId(orgId)).thenReturn(true);

        GstHsnSacCode activeHsn = new GstHsnSacCode();
        activeHsn.setOrganizationId(orgId);
        activeHsn.setCode("998314");
        activeHsn.setActive(true);
        when(hsnSacRepository.findByOrganizationIdAndCodeIgnoreCase(orgId, "998314")).thenReturn(Optional.of(activeHsn));

        GstHsnSacCode inactiveHsn = new GstHsnSacCode();
        inactiveHsn.setOrganizationId(orgId);
        inactiveHsn.setCode("998315");
        inactiveHsn.setActive(false);
        when(hsnSacRepository.findByOrganizationIdAndCodeIgnoreCase(orgId, "998315")).thenReturn(Optional.of(inactiveHsn));

        when(hsnSacRepository.findByOrganizationIdAndCodeIgnoreCase(orgId, "847130")).thenReturn(Optional.empty());

        // Valid active HSN -> succeeds
        assertNotNull(service.createDocument(orgId, buildInvoiceReqWithHsn(custId, revAccId, "998314"), userId, "owner@virtualca.com").getId());
        // Inactive HSN -> fails
        assertThrows(IllegalArgumentException.class,
                () -> service.createDocument(orgId, buildInvoiceReqWithHsn(custId, revAccId, "998315"), userId, "owner@virtualca.com"));
        // Missing / cross-org HSN -> fails
        assertThrows(IllegalArgumentException.class,
                () -> service.createDocument(orgId, buildInvoiceReqWithHsn(custId, revAccId, "847130"), userId, "owner@virtualca.com"));

        // Org without HSN master -> manual valid-format HSN allowed
        when(hsnSacRepository.existsByOrganizationId(orgId)).thenReturn(false);
        assertNotNull(service.createDocument(orgId, buildInvoiceReqWithHsn(custId, revAccId, "847130"), userId, "owner@virtualca.com").getId());
    }

    @Test
    void postDocument_rejectsInactiveOrWrongTypePostingAccounts() {
        UUID docId = UUID.randomUUID();
        UUID custId = UUID.randomUUID();
        UUID arAccId = UUID.randomUUID();
        UUID revAccId = UUID.randomUUID();

        Customer customer = Customer.builder().id(custId).organizationId(orgId).name("Acme").receivableAccountId(arAccId).build();
        when(customerRepository.findById(custId)).thenReturn(Optional.of(customer));
        when(settingsRepository.findByOrganizationId(orgId)).thenReturn(Optional.of(settings));

        GstDocument draft = new GstDocument();
        draft.setId(docId);
        draft.setOrganizationId(orgId);
        draft.setDocumentType(GstDocumentType.SALES_INVOICE);
        draft.setDocumentNumber("INV-2026-0010");
        draft.setDocumentDate(LocalDate.of(2026, 4, 15));
        draft.setPartyType(GstPartyType.CUSTOMER);
        draft.setPartyId(custId);
        draft.setPartyName("Acme");
        draft.setStatus(GstDocumentStatus.DRAFT);
        draft.setTaxableTotal(new BigDecimal("1000.00"));
        draft.setCgstTotal(new BigDecimal("90.00"));
        draft.setSgstTotal(new BigDecimal("90.00"));
        draft.setGrandTotal(new BigDecimal("1180.00"));
        GstDocumentLine line = new GstDocumentLine();
        line.setAccountId(revAccId);
        line.setDescription("Service");
        line.setTaxableValue(new BigDecimal("1000.00"));
        draft.addLine(line);

        when(documentRepository.findByIdAndOrganizationId(docId, orgId)).thenReturn(Optional.of(draft));

        // Case 1: Inactive AR account
        ChartOfAccount inactiveAr = activeAccount(arAccId, AccountType.ASSET);
        inactiveAr.setActive(false);
        when(accountRepository.findById(arAccId)).thenReturn(Optional.of(inactiveAr));
        assertThrows(IllegalStateException.class, () -> service.postDocument(orgId, docId, userId, "owner@virtualca.com"));

        // Case 2: Active AR & line account, but inactive Output CGST account
        when(accountRepository.findById(arAccId)).thenReturn(Optional.of(activeAccount(arAccId, AccountType.ASSET)));
        when(accountRepository.findById(revAccId)).thenReturn(Optional.of(activeAccount(revAccId, AccountType.REVENUE)));
        ChartOfAccount inactiveCgst = activeAccount(settings.getOutputCgstAccountId(), AccountType.LIABILITY);
        inactiveCgst.setActive(false);
        when(accountRepository.findById(settings.getOutputCgstAccountId())).thenReturn(Optional.of(inactiveCgst));
        assertThrows(IllegalStateException.class, () -> service.postDocument(orgId, docId, userId, "owner@virtualca.com"));

        verify(accountingEngine, never()).createJournalEntry(any(), any(), any(), any());
    }

    private ChartOfAccount activeAccount(UUID id, AccountType type) {
        ChartOfAccount acc = new ChartOfAccount();
        acc.setId(id);
        acc.setOrganizationId(orgId);
        acc.setAccountName("Test " + type);
        acc.setAccountType(type);
        acc.setActive(true);
        return acc;
    }

    private GstDocumentRequest buildCreditNoteReq(UUID custId, UUID revAccId, UUID originalDocId, String amount) {
        GstDocumentLineRequest line = new GstDocumentLineRequest();
        line.setDescription("Credit adjustment");
        line.setQuantity(BigDecimal.ONE);
        line.setUnitPrice(new BigDecimal(amount));
        line.setTaxRatePercent(BigDecimal.ZERO);
        line.setAccountId(revAccId);

        GstDocumentRequest req = new GstDocumentRequest();
        req.setDocumentType(GstDocumentType.SALES_CREDIT_NOTE);
        req.setDocumentDate(LocalDate.of(2026, 4, 20));
        req.setPartyId(custId);
        req.setOriginalDocumentId(originalDocId);
        req.setLines(List.of(line));
        return req;
    }

    @Test
    void getDocuments_forwardsNormalizedSearchAndPreservesFiltersAndPagination() {
        GstDocument doc = new GstDocument();
        doc.setId(UUID.randomUUID());
        doc.setOrganizationId(orgId);
        doc.setDocumentType(GstDocumentType.SALES_INVOICE);
        doc.setDocumentNumber("INV-2026-0025");
        doc.setPartyName("Kolhapur Agro");
        doc.setStatus(GstDocumentStatus.POSTED);

        when(documentRepository.findFiltered(
                eq(orgId), eq(GstDocumentType.SALES_INVOICE), eq(GstDocumentStatus.POSTED),
                isNull(), isNull(), isNull(), eq("kolhapur"), eq(PageRequest.of(1, 20))))
                .thenReturn(new PageImpl<>(List.of(doc), PageRequest.of(1, 20), 21L));

        PaginatedResponse<GstDocumentResponse> res = service.getDocuments(
                orgId, GstDocumentType.SALES_INVOICE, GstDocumentStatus.POSTED,
                null, null, null, "  KoLhApUr  ", 1, 20);

        assertEquals(21L, res.getTotalElements());
        assertEquals(1, res.getPage());
        assertEquals(1, res.getContent().size());
        assertEquals("INV-2026-0025", res.getContent().get(0).getDocumentNumber());

        // Null/blank search backward compatibility
        when(documentRepository.findFiltered(
                eq(orgId), isNull(), isNull(), isNull(), isNull(), isNull(), eq(""), eq(PageRequest.of(0, 25))))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 25), 0L));
        PaginatedResponse<GstDocumentResponse> emptySearchRes = service.getDocuments(orgId, null, null, null, null, null, 0, 25);
        assertEquals(0L, emptySearchRes.getTotalElements());
    }

    @Test
    void getEligibleOriginalDocuments_mapsNoteTypeAndRejectsNonNoteTypes() {
        GstOriginalDocumentOption salesOpt = new GstOriginalDocumentOption(
                UUID.randomUUID(), "INV-2026-0001", GstDocumentType.SALES_INVOICE,
                UUID.randomUUID(), "Acme", LocalDate.of(2026, 4, 1), new BigDecimal("1180.00"));
        when(documentRepository.findEligibleOriginalDocuments(
                eq(orgId), eq(GstDocumentType.SALES_INVOICE), isNull(), eq("acme"), eq(PageRequest.of(0, 20))))
                .thenReturn(new PageImpl<>(List.of(salesOpt), PageRequest.of(0, 20), 1L));

        PaginatedResponse<GstOriginalDocumentOption> salesRes = service.getEligibleOriginalDocuments(
                orgId, GstDocumentType.SALES_CREDIT_NOTE, null, "  ACME ", 0, 20);
        assertEquals(1, salesRes.getContent().size());
        assertEquals("INV-2026-0001", salesRes.getContent().get(0).documentNumber());

        when(documentRepository.findEligibleOriginalDocuments(
                eq(orgId), eq(GstDocumentType.PURCHASE_BILL), isNull(), eq(""), eq(PageRequest.of(0, 20))))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0L));
        PaginatedResponse<GstOriginalDocumentOption> purchaseRes = service.getEligibleOriginalDocuments(
                orgId, GstDocumentType.PURCHASE_DEBIT_NOTE, null, null, 0, 20);
        assertEquals(0, purchaseRes.getContent().size());

        assertThrows(IllegalArgumentException.class,
                () -> service.getEligibleOriginalDocuments(orgId, GstDocumentType.SALES_INVOICE, null, null, 0, 20));
    }

    @Test
    void creditLimitSoftWarning_warnsWithoutBlockingAndInitializesSettlementOnPost() {
        UUID custId = UUID.randomUUID();
        UUID revAccId = UUID.randomUUID();
        UUID arAccId = UUID.randomUUID();

        Customer cust = Customer.builder()
                .id(custId)
                .organizationId(orgId)
                .name("Credit Limit Customer")
                .state("Maharashtra")
                .creditLimit(new BigDecimal("1500.00"))
                .receivableAccountId(arAccId)
                .build();
        when(customerRepository.findById(custId)).thenReturn(Optional.of(cust));
        when(customerRepository.findByIdAndOrganizationId(custId, orgId)).thenReturn(Optional.of(cust));

        ChartOfAccount revAcc = ChartOfAccount.builder()
                .id(revAccId).organizationId(orgId).accountType(AccountType.REVENUE).isActive(true).build();
        when(accountRepository.findById(revAccId)).thenReturn(Optional.of(revAcc));
        when(settingsRepository.findByOrganizationId(orgId)).thenReturn(Optional.of(settings));
        when(documentRepository.save(any(GstDocument.class))).thenAnswer(inv -> {
            GstDocument d = inv.getArgument(0);
            if (d.getId() == null) d.setId(UUID.randomUUID());
            return d;
        });

        when(sequenceRepository.getNextSequenceNumber(orgId, "SALES_INVOICE", 2026)).thenReturn(1L);

        // Case 1: Below limit (0 + 1000 <= 1500) -> no warning
        when(documentRepository.sumCustomerOpenReceivables(orgId, custId)).thenReturn(BigDecimal.ZERO);
        GstDocumentResponse belowRes = service.createDocument(
                orgId, buildInvoiceReqWithHsn(custId, revAccId, "998314"), userId, "owner@virtualca.com");
        assertNull(belowRes.getCreditLimitWarning());

        // Case 2: Above limit (800 + 1000 > 1500) -> soft warning returned, creation NOT blocked
        when(documentRepository.sumCustomerOpenReceivables(orgId, custId)).thenReturn(new BigDecimal("800.00"));
        GstDocumentResponse aboveRes = service.createDocument(
                orgId, buildInvoiceReqWithHsn(custId, revAccId, "998314"), userId, "owner@virtualca.com");
        assertNotNull(aboveRes.getCreditLimitWarning());
        assertTrue(aboveRes.getCreditLimitWarning().contains("credit limit"));

        // Case 3: Zero credit limit -> no warning
        cust.setCreditLimit(BigDecimal.ZERO);
        GstDocumentResponse zeroLimitRes = service.createDocument(
                orgId, buildInvoiceReqWithHsn(custId, revAccId, "998314"), userId, "owner@virtualca.com");
        assertNull(zeroLimitRes.getCreditLimitWarning());

        // Case 3b: Null credit limit -> no warning
        cust.setCreditLimit(null);
        GstDocumentResponse nullLimitRes = service.createDocument(
                orgId, buildInvoiceReqWithHsn(custId, revAccId, "998314"), userId, "owner@virtualca.com");
        assertNull(nullLimitRes.getCreditLimitWarning());

        // Case 3c: updateDraftDocument & postDocument warning without blocking (800 open + 1000 > 1500)
        cust.setCreditLimit(new BigDecimal("1500.00"));
        when(documentRepository.sumCustomerOpenReceivables(orgId, custId)).thenReturn(new BigDecimal("800.00"));
        UUID draftInvId = UUID.randomUUID();
        GstDocument draftInv = new GstDocument();
        draftInv.setId(draftInvId);
        draftInv.setOrganizationId(orgId);
        draftInv.setDocumentType(GstDocumentType.SALES_INVOICE);
        draftInv.setDocumentNumber("INV-2026-0002");
        draftInv.setDocumentDate(LocalDate.of(2026, 4, 20));
        draftInv.setPartyType(GstPartyType.CUSTOMER);
        draftInv.setPartyId(custId);
        draftInv.setPartyName("Credit Limit Customer");
        draftInv.setSupplierStateCode("27");
        draftInv.setPlaceOfSupplyStateCode("27");
        draftInv.setSupplyType(GstSupplyType.INTRA_STATE);
        draftInv.setStatus(GstDocumentStatus.DRAFT);
        draftInv.setTaxableTotal(new BigDecimal("1000.00"));
        draftInv.setGrandTotal(new BigDecimal("1000.00"));
        GstDocumentLine invLine = new GstDocumentLine();
        invLine.setLineNumber(1);
        invLine.setDescription("Consulting");
        invLine.setQuantity(BigDecimal.ONE);
        invLine.setUnitPrice(new BigDecimal("1000.00"));
        invLine.setTaxableValue(new BigDecimal("1000.00"));
        invLine.setAccountId(revAccId);
        draftInv.addLine(invLine);
        when(documentRepository.findByIdAndOrganizationId(draftInvId, orgId)).thenReturn(Optional.of(draftInv));

        GstDocumentResponse updatedRes = service.updateDraftDocument(
                orgId, draftInvId, buildInvoiceReqWithHsn(custId, revAccId, "998314"), userId, "owner@virtualca.com");
        assertNotNull(updatedRes.getCreditLimitWarning());

        ChartOfAccount arAcc = ChartOfAccount.builder()
                .id(arAccId).organizationId(orgId).accountType(AccountType.ASSET).isActive(true).build();
        when(accountRepository.findById(arAccId)).thenReturn(Optional.of(arAcc));
        JournalEntryResponse invJe = new JournalEntryResponse();
        invJe.setId(UUID.randomUUID());
        invJe.setEntryNumber("JE-2026-0008");
        when(accountingEngine.createJournalEntry(eq(orgId), any(JournalEntryRequest.class), eq(userId), any()))
                .thenReturn(invJe);

        GstDocumentResponse postedInv = service.postDocument(orgId, draftInvId, userId, "owner@virtualca.com");
        assertEquals(GstDocumentStatus.POSTED, postedInv.getStatus());
        assertNotNull(postedInv.getCreditLimitWarning());
        assertEquals(0, new BigDecimal("1000.00").compareTo(postedInv.getOutstandingAmount()));
        assertEquals(GstSettlementStatus.UNPAID, postedInv.getSettlementStatus());

        // Case 4: Posting Reverse-Charge Purchase Bill initializes outstandingAmount = taxableTotal (not grandTotal)
        UUID suppId = UUID.randomUUID();
        UUID expAccId = UUID.randomUUID();
        UUID apAccId = UUID.randomUUID();
        UUID billId = UUID.randomUUID();
        ChartOfAccount expAcc = ChartOfAccount.builder()
                .id(expAccId).organizationId(orgId).accountType(AccountType.EXPENSE).isActive(true).build();
        ChartOfAccount apAcc = ChartOfAccount.builder()
                .id(apAccId).organizationId(orgId).accountType(AccountType.LIABILITY).isActive(true).build();
        Supplier supp = Supplier.builder().id(suppId).organizationId(orgId).name("RCM Vendor").payableAccountId(apAccId).build();
        when(supplierRepository.findById(suppId)).thenReturn(Optional.of(supp));
        when(accountRepository.findById(expAccId)).thenReturn(Optional.of(expAcc));
        when(accountRepository.findById(apAccId)).thenReturn(Optional.of(apAcc));

        GstDocument rcmBill = new GstDocument();
        rcmBill.setId(billId);
        rcmBill.setOrganizationId(orgId);
        rcmBill.setDocumentType(GstDocumentType.PURCHASE_BILL);
        rcmBill.setDocumentNumber("PB-2026-0099");
        rcmBill.setDocumentDate(LocalDate.of(2026, 4, 20));
        rcmBill.setPartyType(GstPartyType.SUPPLIER);
        rcmBill.setPartyId(suppId);
        rcmBill.setPartyName("RCM Vendor");
        rcmBill.setSupplierStateCode("27");
        rcmBill.setPlaceOfSupplyStateCode("27");
        rcmBill.setSupplyType(GstSupplyType.INTRA_STATE);
        rcmBill.setReverseCharge(true);
        rcmBill.setStatus(GstDocumentStatus.APPROVED);
        rcmBill.setTaxableTotal(new BigDecimal("1000.00"));
        rcmBill.setGrandTotal(new BigDecimal("1180.00"));
        GstDocumentLine billLine = new GstDocumentLine();
        billLine.setLineNumber(1);
        billLine.setDescription("Legal");
        billLine.setQuantity(BigDecimal.ONE);
        billLine.setUnitPrice(new BigDecimal("1000.00"));
        billLine.setTaxableValue(new BigDecimal("1000.00"));
        billLine.setAccountId(expAccId);
        rcmBill.addLine(billLine);

        when(documentRepository.findByIdAndOrganizationId(billId, orgId)).thenReturn(Optional.of(rcmBill));
        JournalEntryResponse jeResp = new JournalEntryResponse();
        jeResp.setId(UUID.randomUUID());
        jeResp.setEntryNumber("JE-2026-0099");
        when(accountingEngine.createJournalEntry(eq(orgId), any(JournalEntryRequest.class), eq(userId), any()))
                .thenReturn(jeResp);

        GstDocumentResponse postedRcm = service.postDocument(orgId, billId, userId, "owner@virtualca.com");
        assertEquals(0, new BigDecimal("1000.00").compareTo(postedRcm.getOutstandingAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(postedRcm.getPaidAmount()));
        assertEquals(GstSettlementStatus.UNPAID, postedRcm.getSettlementStatus());
    }

    private GstDocumentRequest buildInvoiceReqWithHsn(UUID custId, UUID revAccId, String hsn) {
        GstDocumentLineRequest line = new GstDocumentLineRequest();
        line.setDescription("Consulting");
        line.setHsnSacCode(hsn);
        line.setQuantity(BigDecimal.ONE);
        line.setUnitPrice(new BigDecimal("1000.00"));
        line.setTaxRatePercent(BigDecimal.ZERO);
        line.setAccountId(revAccId);

        GstDocumentRequest req = new GstDocumentRequest();
        req.setDocumentType(GstDocumentType.SALES_INVOICE);
        req.setDocumentDate(LocalDate.of(2026, 4, 20));
        req.setPartyId(custId);
        req.setLines(List.of(line));
        return req;
    }
}
