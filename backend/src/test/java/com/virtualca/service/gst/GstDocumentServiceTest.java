package com.virtualca.service.gst;

import com.virtualca.dto.accounting.JournalEntryLineRequest;
import com.virtualca.dto.accounting.JournalEntryRequest;
import com.virtualca.dto.accounting.JournalEntryResponse;
import com.virtualca.dto.gst.GstDocumentLineRequest;
import com.virtualca.dto.gst.GstDocumentRequest;
import com.virtualca.dto.gst.GstDocumentResponse;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GstDocumentServiceTest {

    @Mock private GstDocumentRepository documentRepository;
    @Mock private GstDocumentLineRepository lineRepository;
    @Mock private GstDocumentSequenceRepository sequenceRepository;
    @Mock private GstSettingsRepository settingsRepository;
    @Mock private CustomerRepository customerRepository;
    @Mock private SupplierRepository supplierRepository;
    @Mock private ChartOfAccountRepository accountRepository;
    @Mock private GstTaxRateRepository taxRateRepository;
    @Mock private DoubleEntryAccountingEngine accountingEngine;
    @Mock private AccountingPeriodService periodService;
    @Mock private AuditLogService auditLogService;

    private GstDocumentService service;
    private UUID orgId;
    private UUID userId;
    private GstSettings settings;

    @BeforeEach
    void setUp() {
        GstCalculationService calcService = new GstCalculationService(taxRateRepository);
        service = new GstDocumentService(
                documentRepository, lineRepository, sequenceRepository, settingsRepository,
                customerRepository, supplierRepository, accountRepository, calcService,
                accountingEngine, periodService, auditLogService);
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
        ChartOfAccount revAcc = new ChartOfAccount();
        revAcc.setId(revAccId);
        revAcc.setOrganizationId(orgId);
        revAcc.setActive(true);

        when(customerRepository.findById(custId)).thenReturn(Optional.of(customer));
        when(accountRepository.findById(revAccId)).thenReturn(Optional.of(revAcc));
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
}
