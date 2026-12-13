package com.virtualca.service.gst;

import com.virtualca.model.Organization;
import com.virtualca.model.accounting.Customer;
import com.virtualca.model.gst.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class GstEInvoiceEligibilityValidatorTest {

    private final GstEInvoiceEligibilityValidator validator =
            new GstEInvoiceEligibilityValidator(true, 24, 0);

    private static final String SELLER_GSTIN = "27AABCU9603R1Z" + GstinValidator.computeCheckDigit("27AABCU9603R1Z");
    private static final String BUYER_GSTIN = "29AABCU9603R1Z" + GstinValidator.computeCheckDigit("29AABCU9603R1Z");

    @Test
    void validPostedSalesDocs_passEligibility() {
        UUID orgId = UUID.randomUUID();
        Organization org = buildOrg(orgId);
        GstSettings settings = buildSettings(orgId, SELLER_GSTIN);
        GstComplianceConfig config = buildConfig(orgId, SELLER_GSTIN);
        Customer customer = buildCustomer(orgId);

        for (GstDocumentType type : List.of(
                GstDocumentType.SALES_INVOICE, GstDocumentType.SALES_CREDIT_NOTE, GstDocumentType.SALES_DEBIT_NOTE)) {
            GstDocument doc = buildDoc(orgId, customer.getId(), type, GstDocumentStatus.POSTED);
            GstDocumentLine line = buildLine(doc);
            assertDoesNotThrow(() -> validator.validateForGeneration(org, settings, config, doc, List.of(line), customer));
        }
    }

    @Test
    void invalidStatesAndTypes_rejected() {
        UUID orgId = UUID.randomUUID();
        Organization org = buildOrg(orgId);
        GstSettings settings = buildSettings(orgId, SELLER_GSTIN);
        GstComplianceConfig config = buildConfig(orgId, SELLER_GSTIN);
        Customer customer = buildCustomer(orgId);

        GstDocument draft = buildDoc(orgId, customer.getId(), GstDocumentType.SALES_INVOICE, GstDocumentStatus.DRAFT);
        assertThrows(IllegalStateException.class,
                () -> validator.validateForGeneration(org, settings, config, draft, List.of(buildLine(draft)), customer));

        GstDocument cancelled = buildDoc(orgId, customer.getId(), GstDocumentType.SALES_INVOICE, GstDocumentStatus.CANCELLED);
        assertThrows(IllegalStateException.class,
                () -> validator.validateForGeneration(org, settings, config, cancelled, List.of(buildLine(cancelled)), customer));

        GstDocument reversed = buildDoc(orgId, customer.getId(), GstDocumentType.SALES_INVOICE, GstDocumentStatus.POSTED);
        reversed.setReversedByDocumentId(UUID.randomUUID());
        assertThrows(IllegalStateException.class,
                () -> validator.validateForGeneration(org, settings, config, reversed, List.of(buildLine(reversed)), customer));

        GstDocument purchase = buildDoc(orgId, customer.getId(), GstDocumentType.PURCHASE_BILL, GstDocumentStatus.POSTED);
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateForGeneration(org, settings, config, purchase, List.of(buildLine(purchase)), customer));
    }

    @Test
    void invalidGstinMissingHsnMissingAddressAndTaxMismatch_rejected() {
        UUID orgId = UUID.randomUUID();
        Organization org = buildOrg(orgId);
        GstSettings settings = buildSettings(orgId, SELLER_GSTIN);
        GstComplianceConfig config = buildConfig(orgId, SELLER_GSTIN);
        Customer customer = buildCustomer(orgId);

        // Invalid buyer GSTIN
        GstDocument badGstin = buildDoc(orgId, customer.getId(), GstDocumentType.SALES_INVOICE, GstDocumentStatus.POSTED);
        badGstin.setPartyGstin("29INVALIDGSTIN1");
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateForGeneration(org, settings, config, badGstin, List.of(buildLine(badGstin)), customer));

        // Missing HSN
        GstDocument doc = buildDoc(orgId, customer.getId(), GstDocumentType.SALES_INVOICE, GstDocumentStatus.POSTED);
        GstDocumentLine noHsn = buildLine(doc);
        noHsn.setHsnSacCode(" ");
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateForGeneration(org, settings, config, doc, List.of(noHsn), customer));

        // Missing buyer address
        Customer noAddrCustomer = buildCustomer(orgId);
        noAddrCustomer.setAddressLine1(null);
        noAddrCustomer.setBillingAddress(null);
        noAddrCustomer.setAddress(null);
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateForGeneration(org, settings, config, doc, List.of(buildLine(doc)), noAddrCustomer));

        // Wrong GSTIN on compliance config
        GstComplianceConfig otherGstinCfg = buildConfig(orgId, BUYER_GSTIN);
        assertThrows(IllegalArgumentException.class,
                () -> validator.validateForGeneration(org, settings, otherGstinCfg, doc, List.of(buildLine(doc)), customer));

        // Tax total mismatch
        GstDocument mismatch = buildDoc(orgId, customer.getId(), GstDocumentType.SALES_INVOICE, GstDocumentStatus.POSTED);
        mismatch.setIgstTotal(new BigDecimal("99.0000"));
        assertThrows(IllegalStateException.class,
                () -> validator.validateForGeneration(org, settings, config, mismatch, List.of(buildLine(mismatch)), customer));
    }

    private static Organization buildOrg(UUID orgId) {
        Organization o = new Organization();
        o.setId(orgId);
        o.setBusinessName("Seller Pvt Ltd");
        o.setBusinessAddress("101 BKC Mumbai");
        o.setActive(true);
        return o;
    }

    private static GstSettings buildSettings(UUID orgId, String gstin) {
        GstSettings s = new GstSettings();
        s.setId(UUID.randomUUID());
        s.setOrganizationId(orgId);
        s.setGstin(gstin);
        s.setLegalName("Seller Pvt Ltd");
        s.setStateCode("27");
        s.setPincode("400051");
        s.setActive(true);
        return s;
    }

    private static GstComplianceConfig buildConfig(UUID orgId, String gstin) {
        GstComplianceConfig c = new GstComplianceConfig();
        c.setId(UUID.randomUUID());
        c.setOrganizationId(orgId);
        c.setGstin(gstin);
        c.setEnvironment(GstComplianceEnvironment.MOCK);
        c.setProviderCode("MOCK");
        c.setEinvoiceEnabled(true);
        c.setActive(true);
        return c;
    }

    private static Customer buildCustomer(UUID orgId) {
        Customer c = new Customer();
        c.setId(UUID.randomUUID());
        c.setOrganizationId(orgId);
        c.setName("Buyer Co");
        c.setAddressLine1("MG Road Bengaluru");
        c.setPincode("560001");
        c.setStateCode("29");
        return c;
    }

    private static GstDocument buildDoc(UUID orgId, UUID partyId, GstDocumentType type, GstDocumentStatus status) {
        GstDocument d = new GstDocument();
        d.setId(UUID.randomUUID());
        d.setOrganizationId(orgId);
        d.setDocumentType(type);
        d.setDocumentNumber("INV-2026-001");
        d.setDocumentDate(LocalDate.now());
        d.setPartyType(GstPartyType.CUSTOMER);
        d.setPartyId(partyId);
        d.setPartyName("Buyer Co");
        d.setPartyGstin(BUYER_GSTIN);
        d.setSupplierStateCode("27");
        d.setPlaceOfSupplyStateCode("29");
        d.setSupplyType(GstSupplyType.INTER_STATE);
        d.setStatus(status);
        d.setTaxableTotal(new BigDecimal("1000.0000"));
        d.setIgstTotal(new BigDecimal("180.0000"));
        d.setGrandTotal(new BigDecimal("1180.0000"));
        return d;
    }

    private static GstDocumentLine buildLine(GstDocument doc) {
        GstDocumentLine l = new GstDocumentLine();
        l.setId(UUID.randomUUID());
        l.setDocument(doc);
        l.setLineNumber(1);
        l.setDescription("Consulting Services");
        l.setHsnSacCode("998314");
        l.setQuantity(new BigDecimal("1.0000"));
        l.setUnitPrice(new BigDecimal("1000.0000"));
        l.setTaxableValue(new BigDecimal("1000.0000"));
        l.setIgstAmount(new BigDecimal("180.0000"));
        l.setLineTotal(new BigDecimal("1180.0000"));
        return l;
    }
}
