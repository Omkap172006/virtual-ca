package com.virtualca.service.gst;

import com.virtualca.model.Organization;
import com.virtualca.model.accounting.Customer;
import com.virtualca.model.gst.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Validates E-Invoice eligibility, party/registration ownership, addresses, HSN/SAC, and financial reconciliation.
 * Regulatory thresholds (e.g., B2B buyer GSTIN requirement, reporting window, cancellation window) are configurable
 * rather than hardcoded so CA/legal policies can govern enforcement.
 */
@Component
public class GstEInvoiceEligibilityValidator {

    private static final Pattern HSN_SAC_PATTERN = Pattern.compile("^[0-9A-Z]{2,16}$");
    private static final Set<GstDocumentType> ELIGIBLE_SALES_TYPES = Set.of(
            GstDocumentType.SALES_INVOICE,
            GstDocumentType.SALES_CREDIT_NOTE,
            GstDocumentType.SALES_DEBIT_NOTE
    );

    private final boolean requireBuyerGstin;
    private final long cancellationWindowHours;
    private final long reportingWindowDays;

    public GstEInvoiceEligibilityValidator(
            @Value("${app.gst.einvoice.require-buyer-gstin:true}") boolean requireBuyerGstin,
            @Value("${app.gst.einvoice.cancellation-window-hours:24}") long cancellationWindowHours,
            @Value("${app.gst.einvoice.reporting-window-days:0}") long reportingWindowDays) {
        this.requireBuyerGstin = requireBuyerGstin;
        this.cancellationWindowHours = cancellationWindowHours;
        this.reportingWindowDays = reportingWindowDays;
    }

    public void validateForGeneration(Organization org,
                                      GstSettings settings,
                                      GstComplianceConfig config,
                                      GstDocument doc,
                                      List<GstDocumentLine> lines,
                                      Customer customer) {
        if (org == null || !org.isActive()) {
            throw new IllegalStateException("Organization is not active");
        }
        if (doc.getStatus() != GstDocumentStatus.POSTED) {
            throw new IllegalStateException(
                    "Only POSTED GST documents are eligible for E-Invoice generation (current status: " + doc.getStatus() + ")");
        }
        if (doc.getReversalOfDocumentId() != null || doc.getReversedByDocumentId() != null) {
            throw new IllegalStateException("Reversed or reversal documents are not eligible for E-Invoice generation");
        }
        if (!ELIGIBLE_SALES_TYPES.contains(doc.getDocumentType())) {
            throw new IllegalArgumentException(
                    "Document type " + doc.getDocumentType() + " is not eligible for E-Invoice generation; only sales invoices, credit notes, and debit notes are supported");
        }
        if (doc.getDocumentNumber() == null || doc.getDocumentNumber().isBlank()) {
            throw new IllegalArgumentException("Document number is required for E-Invoice generation");
        }
        if (doc.getDocumentDate() == null) {
            throw new IllegalArgumentException("Document date is required for E-Invoice generation");
        }
        if (reportingWindowDays > 0) {
            long ageDays = ChronoUnit.DAYS.between(doc.getDocumentDate(), LocalDate.now());
            if (ageDays > reportingWindowDays) {
                throw new IllegalStateException(
                        "Document date (" + doc.getDocumentDate() + ") exceeds configured E-Invoice reporting window of "
                                + reportingWindowDays + " days");
            }
        }

        // Compliance config & GST registration ownership
        if (!config.getOrganizationId().equals(org.getId())) {
            throw new IllegalArgumentException("Compliance configuration does not belong to the active organization");
        }
        if (!config.isActive()) {
            throw new IllegalStateException("Selected GST compliance configuration is inactive");
        }
        if (!config.isEinvoiceEnabled()) {
            throw new IllegalStateException("E-Invoice is disabled on the selected GST compliance configuration");
        }
        if (config.getEnvironment() != GstComplianceEnvironment.MOCK) {
            throw new UnsupportedOperationException(
                    "Stage 12C supports MOCK environment only; configured environment is " + config.getEnvironment());
        }

        if (settings == null || !settings.isActive()) {
            throw new IllegalStateException("Active organization GST settings are required for E-Invoice generation");
        }
        String sellerGstin = GstinValidator.validateAndNormalize(settings.getGstin());
        String configGstin = GstinValidator.validateAndNormalize(config.getGstin());
        if (!sellerGstin.equals(configGstin)) {
            throw new IllegalArgumentException(
                    "Compliance configuration GSTIN (" + configGstin + ") does not match organization seller GSTIN (" + sellerGstin + ")");
        }

        // Seller address (structured preferred, compatible with free-text businessAddress)
        String sellerAddress = firstNonBlank(settings.getAddressLine1(), org.getAddressLine1(), org.getBusinessAddress());
        if (sellerAddress == null) {
            throw new IllegalArgumentException("Seller address is required (configure GST settings or organization address)");
        }
        if (doc.getSupplierStateCode() == null || !GstinValidator.isValidStateCode(doc.getSupplierStateCode())) {
            throw new IllegalArgumentException("Valid seller state code is required on the document");
        }
        if (settings.getPincode() != null) {
            IndianAddressValidator.normalizeAndValidatePincode(settings.getPincode(), "Seller PIN code");
        }

        // Buyer & Buyer GSTIN / address
        if (customer == null || !customer.getOrganizationId().equals(org.getId())) {
            throw new IllegalArgumentException("Customer record not found for active organization");
        }
        if (requireBuyerGstin) {
            if (doc.getPartyGstin() == null || doc.getPartyGstin().isBlank()) {
                throw new IllegalArgumentException("Buyer GSTIN is required for B2B E-Invoice generation");
            }
            GstinValidator.validateAndNormalize(doc.getPartyGstin());
        } else if (doc.getPartyGstin() != null && !doc.getPartyGstin().isBlank()) {
            GstinValidator.validateAndNormalize(doc.getPartyGstin());
        }

        String buyerAddress = firstNonBlank(
                customer.getAddressLine1(),
                customer.getBillingAddress(),
                customer.getAddress(),
                doc.getShipToAddressLine1());
        if (buyerAddress == null) {
            throw new IllegalArgumentException("Buyer address is required on customer record or document ship-to address");
        }
        if (doc.getPlaceOfSupplyStateCode() == null || !GstinValidator.isValidStateCode(doc.getPlaceOfSupplyStateCode())) {
            throw new IllegalArgumentException("Valid place of supply state code is required on the document");
        }

        // Lines & financial reconciliation
        if (lines == null || lines.isEmpty()) {
            throw new IllegalArgumentException("At least one GST document line is required for E-Invoice generation");
        }

        BigDecimal sumTaxable = BigDecimal.ZERO;
        BigDecimal sumCgst = BigDecimal.ZERO;
        BigDecimal sumSgst = BigDecimal.ZERO;
        BigDecimal sumIgst = BigDecimal.ZERO;
        BigDecimal sumCess = BigDecimal.ZERO;

        for (GstDocumentLine line : lines) {
            if (line.getDescription() == null || line.getDescription().isBlank()) {
                throw new IllegalArgumentException("Line " + line.getLineNumber() + ": item description is required");
            }
            if (line.getHsnSacCode() == null || line.getHsnSacCode().isBlank()
                    || !HSN_SAC_PATTERN.matcher(line.getHsnSacCode().trim().toUpperCase()).matches()) {
                throw new IllegalArgumentException("Line " + line.getLineNumber() + ": valid HSN/SAC code is required");
            }
            if (line.getQuantity() == null || line.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Line " + line.getLineNumber() + ": quantity must be positive");
            }
            if (line.getUnitPrice() == null || line.getUnitPrice().compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Line " + line.getLineNumber() + ": unit price must be non-negative");
            }
            if (line.getTaxableValue() == null || line.getTaxableValue().compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Line " + line.getLineNumber() + ": taxable value must be non-negative");
            }
            BigDecimal cgst = nvl(line.getCgstAmount());
            BigDecimal sgst = nvl(line.getSgstAmount());
            BigDecimal igst = nvl(line.getIgstAmount());
            BigDecimal cess = nvl(line.getCessAmount());
            if (cgst.signum() < 0 || sgst.signum() < 0 || igst.signum() < 0 || cess.signum() < 0) {
                throw new IllegalArgumentException("Line " + line.getLineNumber() + ": tax components must be non-negative");
            }

            sumTaxable = sumTaxable.add(line.getTaxableValue());
            sumCgst = sumCgst.add(cgst);
            sumSgst = sumSgst.add(sgst);
            sumIgst = sumIgst.add(igst);
            sumCess = sumCess.add(cess);
        }

        if (sumTaxable.compareTo(nvl(doc.getTaxableTotal())) != 0
                || sumCgst.compareTo(nvl(doc.getCgstTotal())) != 0
                || sumSgst.compareTo(nvl(doc.getSgstTotal())) != 0
                || sumIgst.compareTo(nvl(doc.getIgstTotal())) != 0
                || sumCess.compareTo(nvl(doc.getCessTotal())) != 0) {
            throw new IllegalStateException("Document tax/taxable totals do not reconcile with persisted line totals");
        }

        BigDecimal expectedGrandTotal = nvl(doc.getTaxableTotal())
                .add(nvl(doc.getCgstTotal()))
                .add(nvl(doc.getSgstTotal()))
                .add(nvl(doc.getIgstTotal()))
                .add(nvl(doc.getCessTotal()))
                .add(nvl(doc.getRoundOffAmount()));
        if (expectedGrandTotal.compareTo(nvl(doc.getGrandTotal())) != 0) {
            throw new IllegalStateException("Document grand total does not reconcile with taxable + tax + round-off totals");
        }
    }

    public void validateCancellationWindow(GstEInvoice eInvoice) {
        if (cancellationWindowHours > 0 && eInvoice.getAckDate() != null) {
            OffsetDateTime deadline = eInvoice.getAckDate().plusHours(cancellationWindowHours);
            if (OffsetDateTime.now().isAfter(deadline)) {
                throw new IllegalStateException(
                        "E-Invoice cancellation window of " + cancellationWindowHours + " hours has elapsed since acknowledgement");
            }
        }
    }

    private static BigDecimal nvl(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v.trim();
            }
        }
        return null;
    }
}
