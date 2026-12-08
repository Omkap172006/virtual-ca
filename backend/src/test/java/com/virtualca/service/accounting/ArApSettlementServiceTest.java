package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.arap.*;
import com.virtualca.model.accounting.*;
import com.virtualca.model.gst.*;
import com.virtualca.repository.accounting.AccountingVoucherRepository;
import com.virtualca.repository.accounting.ArApAllocationRepository;
import com.virtualca.repository.accounting.CustomerRepository;
import com.virtualca.repository.accounting.SupplierRepository;
import com.virtualca.repository.gst.GstDocumentRepository;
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
class ArApSettlementServiceTest {

    @Mock private ArApAllocationRepository allocationRepository;
    @Mock private GstDocumentRepository documentRepository;
    @Mock private AccountingVoucherRepository voucherRepository;
    @Mock private CustomerRepository customerRepository;
    @Mock private SupplierRepository supplierRepository;
    @Mock private AccountingPeriodService periodService;
    @Mock private AuditLogService auditLogService;

    private ArApSettlementService service;
    private UUID orgId;
    private UUID userId;
    private UUID custId;
    private UUID suppId;

    @BeforeEach
    void setUp() {
        ArApAllocationSourceValidator validator = new ArApAllocationSourceValidator(customerRepository, supplierRepository);
        service = new ArApSettlementService(
                allocationRepository, documentRepository, voucherRepository,
                customerRepository, supplierRepository, validator, periodService, auditLogService);
        orgId = UUID.randomUUID();
        userId = UUID.randomUUID();
        custId = UUID.randomUUID();
        suppId = UUID.randomUUID();
    }

    @Test
    void customerReceipt_partialAndFullSettlement_updatesSummariesAndPreservesAdvance() {
        Customer cust = Customer.builder().id(custId).organizationId(orgId).name("Cust A").build();
        when(customerRepository.findByIdAndOrganizationId(custId, orgId)).thenReturn(Optional.of(cust));

        UUID recId = UUID.randomUUID();
        AccountingVoucher receipt = makeVoucher(recId, VoucherType.RECEIPT, custId, null, "10000.0000", "POSTED");
        UUID invId = UUID.randomUUID();
        GstDocument invoice = makeDoc(invId, GstDocumentType.SALES_INVOICE, GstPartyType.CUSTOMER, custId, false, "5000.0000", "6000.0000");

        when(voucherRepository.findByIdAndOrganizationIdForUpdate(recId, orgId)).thenReturn(Optional.of(receipt));
        when(documentRepository.findByIdAndOrganizationIdForUpdate(invId, orgId)).thenReturn(Optional.of(invoice));
        when(allocationRepository.saveAndFlush(any(ArApAllocation.class))).thenAnswer(inv -> {
            ArApAllocation a = inv.getArgument(0);
            a.setId(UUID.randomUUID());
            return a;
        });

        // 1st allocation: partial 2500
        when(allocationRepository.sumActiveAllocationsForVoucher(orgId, recId))
                .thenReturn(BigDecimal.ZERO)
                .thenReturn(new BigDecimal("2500.0000"));
        when(allocationRepository.sumActiveAllocationsForTarget(orgId, invId))
                .thenReturn(BigDecimal.ZERO)
                .thenReturn(new BigDecimal("2500.0000"));

        ArApAllocationCreateRequest req1 = new ArApAllocationCreateRequest();
        req1.setPartyType(ArApPartyType.CUSTOMER);
        req1.setPartyId(custId);
        req1.setSourceType(ArApAllocationSourceType.VOUCHER);
        req1.setSourceId(recId);
        req1.setTargetDocumentId(invId);
        req1.setAllocatedAmount(new BigDecimal("2500.00"));
        req1.setAllocationDate(LocalDate.of(2026, 4, 15));

        ArApAllocationResponse res1 = service.createManualAllocation(orgId, req1, userId, "u@test.com");
        assertEquals(ArApAllocationStatus.ACTIVE, res1.status());
        assertEquals(GstSettlementStatus.PARTIAL, invoice.getSettlementStatus());
        assertEquals(0, new BigDecimal("3500.0000").compareTo(invoice.getOutstandingAmount()));
        assertEquals(0, new BigDecimal("2500.0000").compareTo(receipt.getAllocatedAmount()));

        // 2nd allocation: remaining 3500 -> PAID, 4000 advance preserved on receipt
        when(allocationRepository.sumActiveAllocationsForVoucher(orgId, recId))
                .thenReturn(new BigDecimal("2500.0000"))
                .thenReturn(new BigDecimal("6000.0000"));
        when(allocationRepository.sumActiveAllocationsForTarget(orgId, invId))
                .thenReturn(new BigDecimal("2500.0000"))
                .thenReturn(new BigDecimal("6000.0000"));

        req1.setAllocatedAmount(new BigDecimal("3500.00"));
        service.createManualAllocation(orgId, req1, userId, "u@test.com");
        assertEquals(GstSettlementStatus.PAID, invoice.getSettlementStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(invoice.getOutstandingAmount()));
        assertEquals(0, new BigDecimal("6000.0000").compareTo(receipt.getAllocatedAmount()));
        verify(auditLogService, times(2)).logEvent(eq(orgId), eq(userId), eq("u@test.com"), eq("AR_AP_ALLOCATION_CREATED"), any());
    }

    @Test
    void reverseChargePurchaseBill_usesTaxableTotalAndRejectsOverAllocation() {
        Supplier supp = Supplier.builder().id(suppId).organizationId(orgId).name("Supp A").build();
        when(supplierRepository.findByIdAndOrganizationId(suppId, orgId)).thenReturn(Optional.of(supp));

        UUID payId = UUID.randomUUID();
        AccountingVoucher payment = makeVoucher(payId, VoucherType.PAYMENT, null, suppId, "5000.0000", "POSTED");
        UUID rcmBillId = UUID.randomUUID();
        GstDocument rcmBill = makeDoc(rcmBillId, GstDocumentType.PURCHASE_BILL, GstPartyType.SUPPLIER, suppId, true, "1000.0000", "1180.0000");

        when(voucherRepository.findByIdAndOrganizationIdForUpdate(payId, orgId)).thenReturn(Optional.of(payment));
        when(documentRepository.findByIdAndOrganizationIdForUpdate(rcmBillId, orgId)).thenReturn(Optional.of(rcmBill));
        when(allocationRepository.sumActiveAllocationsForVoucher(orgId, payId)).thenReturn(BigDecimal.ZERO);
        when(allocationRepository.sumActiveAllocationsForTarget(orgId, rcmBillId)).thenReturn(BigDecimal.ZERO);

        // Attempting 1180 (grandTotal) fails because RCM AP amount is 1000 (taxableTotal)
        ArApAllocationCreateRequest overReq = new ArApAllocationCreateRequest();
        overReq.setPartyType(ArApPartyType.SUPPLIER);
        overReq.setPartyId(suppId);
        overReq.setSourceType(ArApAllocationSourceType.VOUCHER);
        overReq.setSourceId(payId);
        overReq.setTargetDocumentId(rcmBillId);
        overReq.setAllocatedAmount(new BigDecimal("1180.00"));
        assertThrows(IllegalStateException.class, () -> service.createManualAllocation(orgId, overReq, userId, "u@test.com"));
    }

    @Test
    void autoAllocateCreditNote_appliesToOriginalAndPreservesExcessWithoutMutatingCnSummary() {
        Customer cust = Customer.builder().id(custId).organizationId(orgId).name("Cust A").build();
        when(customerRepository.findByIdAndOrganizationId(custId, orgId)).thenReturn(Optional.of(cust));

        UUID invId = UUID.randomUUID();
        GstDocument invoice = makeDoc(invId, GstDocumentType.SALES_INVOICE, GstPartyType.CUSTOMER, custId, false, "500.0000", "600.0000");
        UUID cnId = UUID.randomUUID();
        GstDocument cn = makeDoc(cnId, GstDocumentType.SALES_CREDIT_NOTE, GstPartyType.CUSTOMER, custId, false, "800.0000", "900.0000");
        cn.setOriginalDocumentId(invId);

        when(documentRepository.findByIdAndOrganizationId(invId, orgId)).thenReturn(Optional.of(invoice));
        when(documentRepository.findOpenTargetsForParty(orgId, GstPartyType.CUSTOMER, custId)).thenReturn(List.of(invoice));
        when(documentRepository.findByIdAndOrganizationIdForUpdate(cnId, orgId)).thenReturn(Optional.of(cn));
        when(documentRepository.findByIdAndOrganizationIdForUpdate(invId, orgId)).thenReturn(Optional.of(invoice));
        when(allocationRepository.sumActiveAllocationsForCreditNote(orgId, cnId)).thenReturn(BigDecimal.ZERO);
        java.util.concurrent.atomic.AtomicReference<BigDecimal> activeSum =
                new java.util.concurrent.atomic.AtomicReference<>(BigDecimal.ZERO);
        when(allocationRepository.sumActiveAllocationsForTarget(orgId, invId))
                .thenAnswer(inv -> activeSum.get());
        when(allocationRepository.saveAndFlush(any(ArApAllocation.class))).thenAnswer(inv -> {
            ArApAllocation a = inv.getArgument(0);
            a.setId(UUID.randomUUID());
            activeSum.set(activeSum.get().add(a.getAllocatedAmount()));
            return a;
        });

        service.autoAllocateOnDocumentPosted(orgId, cn, userId, "u@test.com");

        assertEquals(GstSettlementStatus.PAID, invoice.getSettlementStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(invoice.getOutstandingAmount()));
        // Credit note target summary fields stay 0 / UNPAID
        assertEquals(0, BigDecimal.ZERO.compareTo(cn.getPaidAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(cn.getOutstandingAmount()));
        assertEquals(GstSettlementStatus.UNPAID, cn.getSettlementStatus());
    }

    @Test
    void reverseAllocation_restoresBalancesAndRejectsClosedPeriodOrDuplicateReversal() {
        UUID allocId = UUID.randomUUID();
        UUID recId = UUID.randomUUID();
        UUID invId = UUID.randomUUID();

        ArApAllocation alloc = new ArApAllocation();
        alloc.setId(allocId);
        alloc.setOrganizationId(orgId);
        alloc.setPartyType(ArApPartyType.CUSTOMER);
        alloc.setCustomerId(custId);
        alloc.setSourceType(ArApAllocationSourceType.VOUCHER);
        alloc.setSourceVoucherId(recId);
        alloc.setTargetGstDocumentId(invId);
        alloc.setAllocatedAmount(new BigDecimal("500.0000"));
        alloc.setStatus(ArApAllocationStatus.ACTIVE);

        AccountingVoucher receipt = makeVoucher(recId, VoucherType.RECEIPT, custId, null, "1000.0000", "POSTED");
        receipt.setAllocatedAmount(new BigDecimal("500.0000"));
        GstDocument invoice = makeDoc(invId, GstDocumentType.SALES_INVOICE, GstPartyType.CUSTOMER, custId, false, "1000.0000", "1000.0000");
        invoice.setPaidAmount(new BigDecimal("500.0000"));
        invoice.setOutstandingAmount(new BigDecimal("500.0000"));
        invoice.setSettlementStatus(GstSettlementStatus.PARTIAL);

        when(allocationRepository.findByIdAndOrganizationIdForUpdate(allocId, orgId)).thenReturn(Optional.of(alloc));
        when(voucherRepository.findByIdAndOrganizationIdForUpdate(recId, orgId)).thenReturn(Optional.of(receipt));
        when(documentRepository.findByIdAndOrganizationIdForUpdate(invId, orgId)).thenReturn(Optional.of(invoice));
        when(allocationRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(allocationRepository.sumActiveAllocationsForTarget(orgId, invId)).thenReturn(BigDecimal.ZERO);
        when(allocationRepository.sumActiveAllocationsForVoucher(orgId, recId)).thenReturn(BigDecimal.ZERO);

        ArApAllocationResponse rev = service.reverseAllocation(orgId, allocId, "Wrong invoice", LocalDate.of(2026, 4, 20), userId, "u@test.com");
        assertEquals(ArApAllocationStatus.REVERSED, rev.status());
        assertEquals(GstSettlementStatus.UNPAID, invoice.getSettlementStatus());
        assertEquals(0, new BigDecimal("1000.0000").compareTo(invoice.getOutstandingAmount()));
        assertEquals(0, BigDecimal.ZERO.compareTo(receipt.getAllocatedAmount()));

        // Duplicate reversal rejected
        assertThrows(IllegalStateException.class,
                () -> service.reverseAllocation(orgId, allocId, "Again", LocalDate.of(2026, 4, 20), userId, "u@test.com"));

        // Closed period rejected
        doThrow(new IllegalStateException("Accounting period is closed")).when(periodService).validatePeriodIsOpenForDate(orgId, LocalDate.of(2025, 1, 1));
        assertThrows(IllegalStateException.class,
                () -> service.reverseAllocation(orgId, allocId, "Closed", LocalDate.of(2025, 1, 1), userId, "u@test.com"));
    }

    private AccountingVoucher makeVoucher(UUID id, VoucherType type, UUID cId, UUID sId, String amount, String status) {
        AccountingVoucher v = new AccountingVoucher();
        v.setId(id);
        v.setOrganizationId(orgId);
        v.setVoucherType(type);
        v.setVoucherNumber(type == VoucherType.RECEIPT ? "RV-1" : "PV-1");
        v.setVoucherDate(LocalDate.of(2026, 4, 10));
        v.setCustomerId(cId);
        v.setSupplierId(sId);
        v.setAmount(new BigDecimal(amount));
        v.setStatus(status);
        return v;
    }

    private GstDocument makeDoc(UUID id, GstDocumentType type, GstPartyType pType, UUID pId, boolean rcm, String taxable, String grand) {
        GstDocument d = new GstDocument();
        d.setId(id);
        d.setOrganizationId(orgId);
        d.setDocumentType(type);
        d.setDocumentNumber("DOC-1");
        d.setDocumentDate(LocalDate.of(2026, 4, 10));
        d.setPartyType(pType);
        d.setPartyId(pId);
        d.setPartyName("Party");
        d.setReverseCharge(rcm);
        d.setStatus(GstDocumentStatus.POSTED);
        d.setTaxableTotal(new BigDecimal(taxable));
        d.setGrandTotal(new BigDecimal(grand));
        if (type != GstDocumentType.SALES_CREDIT_NOTE && type != GstDocumentType.PURCHASE_CREDIT_NOTE) {
            d.setOutstandingAmount(rcm ? new BigDecimal(taxable) : new BigDecimal(grand));
        }
        return d;
    }
}
