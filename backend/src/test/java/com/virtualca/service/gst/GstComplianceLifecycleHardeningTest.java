package com.virtualca.service.gst;

import com.virtualca.dto.gst.GstEInvoiceCancelRequest;
import com.virtualca.dto.gst.GstEInvoiceGenerateRequest;
import com.virtualca.dto.gst.GstEwayBillExtendRequest;
import com.virtualca.dto.gst.GstEwayBillGenerateRequest;
import com.virtualca.dto.gst.GstEwayBillTransporterUpdateRequest;
import com.virtualca.model.Organization;
import com.virtualca.model.accounting.Customer;
import com.virtualca.model.gst.*;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.accounting.CustomerRepository;
import com.virtualca.repository.accounting.SupplierRepository;
import com.virtualca.repository.gst.*;
import com.virtualca.service.AuditLogService;
import com.virtualca.service.gst.compliance.GspClient;
import com.virtualca.service.gst.compliance.GspProviderFactory;
import com.virtualca.service.gst.compliance.GspSpiModels.GspOperationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class GstComplianceLifecycleHardeningTest {

    private final UUID orgId = UUID.randomUUID();
    private final UUID docId = UUID.randomUUID();
    private final UUID cfgId = UUID.randomUUID();
    private final UUID actorId = UUID.randomUUID();

    private GstEInvoiceRepository eInvoiceRepository;
    private GstEInvoiceAttemptRepository eInvAttemptRepository;
    private GstEwayBillRepository ewbRepository;
    private GstEwayBillAttemptRepository ewbAttemptRepository;
    private GstDocumentRepository documentRepository;
    private GstDocumentLineRepository lineRepository;
    private GstSettingsRepository settingsRepository;
    private GstComplianceConfigRepository configRepository;
    private GstComplianceApiLogRepository apiLogRepository;
    private OrganizationRepository organizationRepository;
    private CustomerRepository customerRepository;
    private SupplierRepository supplierRepository;
    private AuditLogService auditLogService;
    private GspProviderFactory providerFactory;
    private GspClient gspClient;

    private GstEInvoiceTransactionHelper eInvHelper;
    private GstEInvoiceService eInvService;
    private GstEwayBillTransactionHelper ewbHelper;
    private GstEwayBillService ewbService;

    @BeforeEach
    void setUp() {
        eInvoiceRepository = mock(GstEInvoiceRepository.class);
        eInvAttemptRepository = mock(GstEInvoiceAttemptRepository.class);
        ewbRepository = mock(GstEwayBillRepository.class);
        ewbAttemptRepository = mock(GstEwayBillAttemptRepository.class);
        documentRepository = mock(GstDocumentRepository.class);
        lineRepository = mock(GstDocumentLineRepository.class);
        settingsRepository = mock(GstSettingsRepository.class);
        configRepository = mock(GstComplianceConfigRepository.class);
        apiLogRepository = mock(GstComplianceApiLogRepository.class);
        organizationRepository = mock(OrganizationRepository.class);
        customerRepository = mock(CustomerRepository.class);
        supplierRepository = mock(SupplierRepository.class);
        auditLogService = mock(AuditLogService.class);
        providerFactory = mock(GspProviderFactory.class);
        gspClient = mock(GspClient.class);

        when(providerFactory.getClient("MOCK", GstComplianceEnvironment.MOCK)).thenReturn(gspClient);

        CredentialEncryptionService enc = new CredentialEncryptionService("", "", false);
        GstEInvoiceEligibilityValidator eInvValidator = new GstEInvoiceEligibilityValidator(true, 24, 0);
        GstEwayBillValidator ewbValidator = new GstEwayBillValidator(200, 20, true, true, 3, 180, 24);

        eInvHelper = new GstEInvoiceTransactionHelper(
                eInvoiceRepository, eInvAttemptRepository, documentRepository, lineRepository,
                settingsRepository, configRepository, apiLogRepository, organizationRepository,
                customerRepository, eInvValidator, enc, auditLogService);
        eInvService = new GstEInvoiceService(
                eInvHelper, eInvoiceRepository, eInvAttemptRepository, documentRepository, providerFactory);

        ewbHelper = new GstEwayBillTransactionHelper(
                ewbRepository, ewbAttemptRepository, documentRepository, lineRepository,
                eInvoiceRepository, settingsRepository, configRepository, apiLogRepository,
                organizationRepository, customerRepository, supplierRepository,
                ewbValidator, enc, auditLogService);
        ewbService = new GstEwayBillService(
                ewbHelper, ewbRepository, ewbAttemptRepository, documentRepository, providerFactory);
    }

    @Test
    void eInvoice_providerRuntimeException_transitionsPendingToUnknown() {
        Organization org = activeOrg();
        GstDocument doc = postedSalesDoc();
        GstSettings settings = activeSettings();
        GstComplianceConfig cfg = activeMockConfig();
        Customer cust = activeCustomer();
        List<GstDocumentLine> lines = List.of(validLine());

        when(organizationRepository.findById(orgId)).thenReturn(Optional.of(org));
        when(documentRepository.findByIdAndOrganizationIdForUpdate(docId, orgId)).thenReturn(Optional.of(doc));
        when(settingsRepository.findByOrganizationId(orgId)).thenReturn(Optional.of(settings));
        when(configRepository.findByOrganizationIdAndGstinAndEnvironment(orgId, "27AABCU9603R1ZN", GstComplianceEnvironment.MOCK))
                .thenReturn(Optional.of(cfg));
        when(lineRepository.findByDocumentIdOrderByLineNumberAsc(docId)).thenReturn(lines);
        when(customerRepository.findByIdAndOrganizationId(doc.getPartyId(), orgId)).thenReturn(Optional.of(cust));

        List<GstEInvoice> savedEInv = new ArrayList<>();
        when(eInvoiceRepository.findByOrganizationIdAndDocumentIdForUpdate(orgId, docId))
                .thenAnswer(inv -> savedEInv.isEmpty() ? Optional.empty() : Optional.of(savedEInv.get(savedEInv.size() - 1)));
        when(eInvoiceRepository.save(any(GstEInvoice.class))).thenAnswer(inv -> {
            GstEInvoice e = inv.getArgument(0);
            if (e.getId() == null) e.setId(UUID.randomUUID());
            savedEInv.add(e);
            return e;
        });

        UUID attemptId = UUID.randomUUID();
        List<GstEInvoiceAttempt> savedAttempts = new ArrayList<>();
        when(eInvAttemptRepository.save(any(GstEInvoiceAttempt.class))).thenAnswer(inv -> {
            GstEInvoiceAttempt a = inv.getArgument(0);
            if (a.getId() == null) a.setId(attemptId);
            savedAttempts.add(a);
            return a;
        });
        when(eInvAttemptRepository.findById(attemptId)).thenAnswer(inv -> Optional.of(savedAttempts.get(savedAttempts.size() - 1)));

        when(gspClient.generateIrn(any(), any())).thenThrow(new IllegalStateException("Simulated socket reset"));

        assertThrows(IllegalStateException.class,
                () -> eInvService.generateIrn(orgId, docId, new GstEInvoiceGenerateRequest(), actorId, "owner@test.com"));

        GstEInvoice latest = savedEInv.get(savedEInv.size() - 1);
        assertEquals(GstEInvoiceStatus.UNKNOWN, latest.getStatus());
        assertEquals("PROVIDER_ERROR", latest.getLastErrorCode());
        assertEquals(GstEInvoiceAttemptOutcome.UNKNOWN, savedAttempts.get(savedAttempts.size() - 1).getOutcome());
    }

    @Test
    void eInvoice_malformedSuccessWithoutIrn_isRejectedAsFailed() {
        GstEInvoice eInv = baseEInvoice(GstEInvoiceStatus.PENDING, null);
        GstEInvoiceAttempt attempt = baseEInvAttempt(eInv.getId(), GstComplianceOperationType.GENERATE_IRN);

        when(eInvoiceRepository.findByOrganizationIdAndDocumentIdForUpdate(orgId, docId)).thenReturn(Optional.of(eInv));
        when(eInvAttemptRepository.findById(attempt.getId())).thenReturn(Optional.of(attempt));
        when(eInvoiceRepository.save(any(GstEInvoice.class))).thenAnswer(inv -> inv.getArgument(0));
        when(eInvAttemptRepository.save(any(GstEInvoiceAttempt.class))).thenAnswer(inv -> inv.getArgument(0));

        GspOperationResult malformed = new GspOperationResult(
                GstComplianceOutcome.SUCCESS, true, 200, null, "OK", null,
                OffsetDateTime.now(), "{}", "{}", Map.of("simulated", true));

        GstEInvoice result = eInvHelper.completeGeneration(orgId, docId, attempt.getId(), malformed, actorId, "owner@test.com");

        assertEquals(GstEInvoiceStatus.FAILED, result.getStatus());
        assertNull(result.getIrn());
        assertEquals("MALFORMED_PROVIDER_RESPONSE", result.getLastErrorCode());
        assertEquals(GstEInvoiceAttemptOutcome.FAILURE, attempt.getOutcome());
    }

    @Test
    void eInvoice_statusCheckFailureAfterCancelTimeout_preservesGeneratedIrnInsteadOfFailed() {
        GstEInvoice eInv = baseEInvoice(GstEInvoiceStatus.UNKNOWN, "MOCK-IRN-123456");
        GstEInvoiceAttempt attempt = baseEInvAttempt(eInv.getId(), GstComplianceOperationType.GET_IRN);

        when(eInvoiceRepository.findByOrganizationIdAndDocumentIdForUpdate(orgId, docId)).thenReturn(Optional.of(eInv));
        when(eInvAttemptRepository.findById(attempt.getId())).thenReturn(Optional.of(attempt));
        when(eInvoiceRepository.save(any(GstEInvoice.class))).thenAnswer(inv -> inv.getArgument(0));
        when(eInvAttemptRepository.save(any(GstEInvoiceAttempt.class))).thenAnswer(inv -> inv.getArgument(0));

        GspOperationResult lookupFailure = new GspOperationResult(
                GstComplianceOutcome.FAILURE, true, 503, "IRP_TEMP_ERR", "Temporary lookup failure",
                null, OffsetDateTime.now(), "{}", "{}", Map.of());

        GstEInvoice result = eInvHelper.completeStatusCheck(orgId, docId, attempt.getId(), lookupFailure, actorId, "owner@test.com");

        assertEquals(GstEInvoiceStatus.GENERATED, result.getStatus());
        assertEquals("MOCK-IRN-123456", result.getIrn());
        assertEquals(GstEInvoiceAttemptOutcome.FAILURE, attempt.getOutcome());
    }

    @Test
    void ewayBill_extensionFailureOnExpired_restoresExpiredNotActive() {
        GstEwayBill ewb = baseEwb(GstEwayBillStatus.EXTENSION_PENDING, "EWB-999");
        ewb.setValidUntil(OffsetDateTime.now().minusHours(2));
        GstEwayBillAttempt attempt = baseEwbAttempt(ewb.getId(), GstEwayBillOperationType.EXTEND_EWB);

        when(ewbRepository.findByOrganizationIdAndDocumentIdForUpdate(orgId, docId)).thenReturn(Optional.of(ewb));
        when(ewbAttemptRepository.findById(attempt.getId())).thenReturn(Optional.of(attempt));
        when(ewbRepository.save(any(GstEwayBill.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ewbAttemptRepository.save(any(GstEwayBillAttempt.class))).thenAnswer(inv -> inv.getArgument(0));

        GspOperationResult fail = new GspOperationResult(
                GstComplianceOutcome.FAILURE, true, 400, "EXT_DENIED", "Extension denied",
                null, OffsetDateTime.now(), "{}", "{}", Map.of());

        GstEwayBillExtendRequest req = new GstEwayBillExtendRequest();
        req.setRemainingDistanceKm(50);
        req.setReasonCode("1");
        req.setReasonRemark("Traffic");

        GstEwayBill result = ewbHelper.completeExtension(orgId, docId, attempt.getId(), req, fail, actorId, "owner@test.com");

        assertEquals(GstEwayBillStatus.EXPIRED, result.getStatus());
        assertEquals(GstEInvoiceAttemptOutcome.FAILURE, attempt.getOutcome());
    }

    @Test
    void ewayBill_statusCheckNeverOverwritesCancelledWithExpired_andPreservesEwbNoOnFailure() {
        GstEwayBill cancelled = baseEwb(GstEwayBillStatus.CANCELLED, "EWB-CANCELLED");
        GstEwayBillAttempt attempt1 = baseEwbAttempt(cancelled.getId(), GstEwayBillOperationType.GET_EWB);

        when(ewbRepository.findByOrganizationIdAndDocumentIdForUpdate(orgId, docId)).thenReturn(Optional.of(cancelled));
        when(ewbAttemptRepository.findById(attempt1.getId())).thenReturn(Optional.of(attempt1));
        when(ewbRepository.save(any(GstEwayBill.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ewbAttemptRepository.save(any(GstEwayBillAttempt.class))).thenAnswer(inv -> inv.getArgument(0));

        GspOperationResult staleExpired = new GspOperationResult(
                GstComplianceOutcome.SUCCESS, true, 200, null, "OK", "EWB-CANCELLED",
                OffsetDateTime.now(), "{}", "{}", Map.of("status", "EXPIRED", "ewbNo", "EWB-CANCELLED"));

        GstEwayBill res1 = ewbHelper.completeStatusCheck(orgId, docId, attempt1.getId(), staleExpired, actorId, "owner@test.com");
        assertEquals(GstEwayBillStatus.CANCELLED, res1.getStatus());

        // Now test UNKNOWN with existing RAIL transDocNo + ewbNo -> lookup FAILURE preserves ACTIVE, not FAILED
        GstEwayBill railUnknown = baseEwb(GstEwayBillStatus.UNKNOWN, "EWB-RAIL-1");
        railUnknown.setVehicleNo(null);
        railUnknown.setTransMode(GstEwayBillTransportMode.RAIL);
        railUnknown.setTransDocNo("RR-12345");
        GstEwayBillAttempt attempt2 = baseEwbAttempt(railUnknown.getId(), GstEwayBillOperationType.GET_EWB);

        when(ewbRepository.findByOrganizationIdAndDocumentIdForUpdate(orgId, docId)).thenReturn(Optional.of(railUnknown));
        when(ewbAttemptRepository.findById(attempt2.getId())).thenReturn(Optional.of(attempt2));

        GspOperationResult lookupFail = new GspOperationResult(
                GstComplianceOutcome.FAILURE, true, 503, "NIC_ERR", "Lookup failed",
                null, OffsetDateTime.now(), "{}", "{}", Map.of());

        GstEwayBill res2 = ewbHelper.completeStatusCheck(orgId, docId, attempt2.getId(), lookupFail, actorId, "owner@test.com");
        assertEquals(GstEwayBillStatus.ACTIVE, res2.getStatus());
        assertEquals("EWB-RAIL-1", res2.getEwbNo());
    }

    @Test
    void ewayBill_transporterUpdateOnRailMode_preservesActiveStatus() {
        GstEwayBill railEwb = baseEwb(GstEwayBillStatus.UPDATE_PENDING, "EWB-RAIL-2");
        railEwb.setVehicleNo(null);
        railEwb.setTransMode(GstEwayBillTransportMode.RAIL);
        railEwb.setTransDocNo("RR-999");
        GstEwayBillAttempt attempt = baseEwbAttempt(railEwb.getId(), GstEwayBillOperationType.UPDATE_TRANSPORTER);

        when(ewbRepository.findByOrganizationIdAndDocumentIdForUpdate(orgId, docId)).thenReturn(Optional.of(railEwb));
        when(ewbAttemptRepository.findById(attempt.getId())).thenReturn(Optional.of(attempt));
        when(ewbRepository.save(any(GstEwayBill.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ewbAttemptRepository.save(any(GstEwayBillAttempt.class))).thenAnswer(inv -> inv.getArgument(0));

        GstEwayBillTransporterUpdateRequest req = new GstEwayBillTransporterUpdateRequest();
        req.setTransporterId("27AABCU9603R1ZN");
        req.setTransporterName("Rail Logistics");

        GspOperationResult ok = new GspOperationResult(
                GstComplianceOutcome.SUCCESS, true, 200, null, "OK", "EWB-RAIL-2",
                OffsetDateTime.now(), "{}", "{}", Map.of());

        GstEwayBill res = ewbHelper.completeTransporterUpdate(orgId, docId, attempt.getId(), req, ok, actorId, "owner@test.com");
        assertEquals(GstEwayBillStatus.ACTIVE, res.getStatus());
    }

    private Organization activeOrg() {
        Organization o = new Organization();
        o.setId(orgId);
        o.setActive(true);
        o.setBusinessAddress("123 MG Road, Pune");
        return o;
    }

    private GstSettings activeSettings() {
        GstSettings s = new GstSettings();
        s.setId(UUID.randomUUID());
        s.setOrganizationId(orgId);
        s.setGstin("27AABCU9603R1ZN");
        s.setStateCode("27");
        s.setActive(true);
        s.setAddressLine1("123 MG Road");
        return s;
    }

    private GstComplianceConfig activeMockConfig() {
        GstComplianceConfig c = new GstComplianceConfig();
        c.setId(cfgId);
        c.setOrganizationId(orgId);
        c.setGstin("27AABCU9603R1ZN");
        c.setEnvironment(GstComplianceEnvironment.MOCK);
        c.setProviderCode("MOCK");
        c.setEinvoiceEnabled(true);
        c.setEwayBillEnabled(true);
        c.setActive(true);
        return c;
    }

    private Customer activeCustomer() {
        Customer c = new Customer();
        c.setId(UUID.randomUUID());
        c.setOrganizationId(orgId);
        c.setName("Buyer Ltd");
        c.setAddressLine1("45 Residency Rd");
        return c;
    }

    private GstDocument postedSalesDoc() {
        GstDocument d = new GstDocument();
        d.setId(docId);
        d.setOrganizationId(orgId);
        d.setDocumentType(GstDocumentType.SALES_INVOICE);
        d.setDocumentNumber("INV-2026-001");
        d.setDocumentDate(LocalDate.now());
        d.setStatus(GstDocumentStatus.POSTED);
        d.setPartyType(GstPartyType.CUSTOMER);
        d.setPartyId(UUID.randomUUID());
        d.setPartyGstin("27AABCU9603R1ZN");
        d.setSupplierStateCode("27");
        d.setPlaceOfSupplyStateCode("27");
        d.setTaxableTotal(new BigDecimal("1000.00"));
        d.setCgstTotal(new BigDecimal("90.00"));
        d.setSgstTotal(new BigDecimal("90.00"));
        d.setGrandTotal(new BigDecimal("1180.00"));
        return d;
    }

    private GstDocumentLine validLine() {
        GstDocumentLine l = new GstDocumentLine();
        l.setLineNumber(1);
        l.setDescription("Consulting");
        l.setHsnSacCode("998314");
        l.setQuantity(BigDecimal.ONE);
        l.setUnitPrice(new BigDecimal("1000.00"));
        l.setTaxableValue(new BigDecimal("1000.00"));
        l.setCgstAmount(new BigDecimal("90.00"));
        l.setSgstAmount(new BigDecimal("90.00"));
        return l;
    }

    private GstEInvoice baseEInvoice(GstEInvoiceStatus status, String irn) {
        GstEInvoice e = new GstEInvoice();
        e.setId(UUID.randomUUID());
        e.setOrganizationId(orgId);
        e.setComplianceConfigId(cfgId);
        e.setDocumentId(docId);
        e.setDocumentType(GstDocumentType.SALES_INVOICE);
        e.setDocumentNumber("INV-2026-001");
        e.setDocumentDate(LocalDate.now());
        e.setSellerGstin("27AABCU9603R1ZN");
        e.setBuyerGstin("27AABCU9603R1ZN");
        e.setProviderCode("MOCK");
        e.setEnvironment(GstComplianceEnvironment.MOCK);
        e.setStatus(status);
        e.setIrn(irn);
        return e;
    }

    private GstEInvoiceAttempt baseEInvAttempt(UUID eInvId, GstComplianceOperationType op) {
        GstEInvoiceAttempt a = new GstEInvoiceAttempt();
        a.setId(UUID.randomUUID());
        a.setOrganizationId(orgId);
        a.setEInvoiceId(eInvId);
        a.setDocumentId(docId);
        a.setOperationType(op);
        a.setProviderCode("MOCK");
        a.setEnvironment(GstComplianceEnvironment.MOCK);
        a.setOutcome(GstEInvoiceAttemptOutcome.PENDING);
        return a;
    }

    private GstEwayBill baseEwb(GstEwayBillStatus status, String ewbNo) {
        GstEwayBill e = new GstEwayBill();
        e.setId(UUID.randomUUID());
        e.setOrganizationId(orgId);
        e.setComplianceConfigId(cfgId);
        e.setDocumentId(docId);
        e.setDocumentType(GstDocumentType.SALES_INVOICE);
        e.setDocumentNumber("INV-2026-001");
        e.setDocumentDate(LocalDate.now());
        e.setProviderCode("MOCK");
        e.setEnvironment(GstComplianceEnvironment.MOCK);
        e.setStatus(status);
        e.setEwbNo(ewbNo);
        e.setDistanceKm(100);
        e.setVehicleType(GstEwayBillVehicleType.REGULAR);
        return e;
    }

    private GstEwayBillAttempt baseEwbAttempt(UUID ewbId, GstEwayBillOperationType op) {
        GstEwayBillAttempt a = new GstEwayBillAttempt();
        a.setId(UUID.randomUUID());
        a.setOrganizationId(orgId);
        a.setEWayBillId(ewbId);
        a.setDocumentId(docId);
        a.setOperationType(op);
        a.setProviderCode("MOCK");
        a.setEnvironment(GstComplianceEnvironment.MOCK);
        a.setOutcome(GstEInvoiceAttemptOutcome.PENDING);
        return a;
    }
}
