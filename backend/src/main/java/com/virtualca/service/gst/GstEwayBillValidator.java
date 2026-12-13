package com.virtualca.service.gst;

import com.virtualca.dto.gst.GstEwayBillExtendRequest;
import com.virtualca.dto.gst.GstEwayBillGenerateRequest;
import com.virtualca.dto.gst.GstEwayBillVehicleUpdateRequest;
import com.virtualca.model.Organization;
import com.virtualca.model.gst.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Validates E-Way Bill Part A, Part B, transport modes, validity estimates, and state transitions.
 * Regulatory distance/extension/age/cancellation thresholds are externalized for CA/legal governance.
 */
@Component
public class GstEwayBillValidator {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final Pattern VEHICLE_NO_PATTERN = Pattern.compile("^[A-Z]{2}[0-9]{1,2}[A-Z]{1,3}[0-9]{1,4}$");
    private static final Pattern HSN_SAC_PATTERN = Pattern.compile("^[0-9A-Z]{2,16}$");
    private static final Set<GstDocumentType> ELIGIBLE_DOC_TYPES = Set.of(
            GstDocumentType.SALES_INVOICE,
            GstDocumentType.SALES_DEBIT_NOTE,
            GstDocumentType.SALES_CREDIT_NOTE,
            GstDocumentType.PURCHASE_BILL,
            GstDocumentType.PURCHASE_DEBIT_NOTE,
            GstDocumentType.PURCHASE_CREDIT_NOTE
    );
    private static final Set<GstEwayBillStatus> MODIFIABLE_ACTIVE_STATES = Set.of(
            GstEwayBillStatus.GENERATED,
            GstEwayBillStatus.ACTIVE
    );

    private final int normalKmPerDay;
    private final int odcKmPerDay;
    private final boolean odcEnabled;
    private final boolean extensionEnabled;
    private final int maxExtensions;
    private final long maxDocumentAgeDays;
    private final long cancellationWindowHours;

    public GstEwayBillValidator(
            @Value("${app.gst.ewaybill.normal-km-per-day:200}") int normalKmPerDay,
            @Value("${app.gst.ewaybill.odc-km-per-day:20}") int odcKmPerDay,
            @Value("${app.gst.ewaybill.odc-enabled:true}") boolean odcEnabled,
            @Value("${app.gst.ewaybill.extension-enabled:true}") boolean extensionEnabled,
            @Value("${app.gst.ewaybill.max-extensions:3}") int maxExtensions,
            @Value("${app.gst.ewaybill.max-document-age-days:180}") long maxDocumentAgeDays,
            @Value("${app.gst.ewaybill.cancellation-window-hours:24}") long cancellationWindowHours) {
        this.normalKmPerDay = normalKmPerDay;
        this.odcKmPerDay = odcKmPerDay;
        this.odcEnabled = odcEnabled;
        this.extensionEnabled = extensionEnabled;
        this.maxExtensions = maxExtensions;
        this.maxDocumentAgeDays = maxDocumentAgeDays;
        this.cancellationWindowHours = cancellationWindowHours;
    }

    public void validateDocumentAndConfig(Organization org,
                                          GstSettings settings,
                                          GstComplianceConfig config,
                                          GstDocument doc,
                                          List<GstDocumentLine> lines) {
        if (org == null || !org.isActive()) {
            throw new IllegalStateException("Organization is not active");
        }
        if (doc.getStatus() != GstDocumentStatus.POSTED) {
            throw new IllegalStateException(
                    "Only POSTED GST documents are eligible for E-Way Bill generation (current status: " + doc.getStatus() + ")");
        }
        if (doc.getReversalOfDocumentId() != null || doc.getReversedByDocumentId() != null) {
            throw new IllegalStateException("Reversed or reversal documents are not eligible for E-Way Bill generation");
        }
        if (!ELIGIBLE_DOC_TYPES.contains(doc.getDocumentType())) {
            throw new IllegalArgumentException("Document type " + doc.getDocumentType() + " is not eligible for E-Way Bill");
        }
        if (doc.getDocumentNumber() == null || doc.getDocumentNumber().isBlank() || doc.getDocumentDate() == null) {
            throw new IllegalArgumentException("Document number and date are required for E-Way Bill generation");
        }
        if (maxDocumentAgeDays > 0) {
            long ageDays = ChronoUnit.DAYS.between(doc.getDocumentDate(), LocalDate.now(IST));
            if (ageDays > maxDocumentAgeDays) {
                throw new IllegalStateException(
                        "Document date (" + doc.getDocumentDate() + ") exceeds configured E-Way Bill document age limit of "
                                + maxDocumentAgeDays + " days");
            }
        }
        if (!config.getOrganizationId().equals(org.getId())) {
            throw new IllegalArgumentException("Compliance configuration does not belong to the active organization");
        }
        if (!config.isActive()) {
            throw new IllegalStateException("Selected GST compliance configuration is inactive");
        }
        if (!config.isEwayBillEnabled()) {
            throw new IllegalStateException("E-Way Bill is disabled on the selected GST compliance configuration");
        }
        if (config.getEnvironment() != GstComplianceEnvironment.MOCK) {
            throw new UnsupportedOperationException(
                    "Stage 12D supports MOCK environment only; configured environment is " + config.getEnvironment());
        }
        if (settings == null || !settings.isActive()) {
            throw new IllegalStateException("Active organization GST settings are required");
        }
        String sellerGstin = GstinValidator.validateAndNormalize(settings.getGstin());
        String configGstin = GstinValidator.validateAndNormalize(config.getGstin());
        if (!sellerGstin.equals(configGstin)) {
            throw new IllegalArgumentException("Compliance configuration GSTIN does not match organization GSTIN");
        }

        if (lines == null || lines.isEmpty()) {
            throw new IllegalArgumentException("At least one GST document line is required for E-Way Bill generation");
        }
        for (GstDocumentLine l : lines) {
            if (l.getHsnSacCode() == null || !HSN_SAC_PATTERN.matcher(l.getHsnSacCode().trim().toUpperCase(Locale.ROOT)).matches()) {
                throw new IllegalArgumentException("Line " + l.getLineNumber() + ": valid HSN/SAC code is required");
            }
        }
    }

    public void validateByIrnPrerequisite(GstEInvoice eInvoice, GstDocument doc) {
        if (eInvoice == null || !eInvoice.getOrganizationId().equals(doc.getOrganizationId())
                || !eInvoice.getDocumentId().equals(doc.getId())) {
            throw new IllegalStateException("No E-Invoice record found for this document in the active organization");
        }
        if (eInvoice.getStatus() != GstEInvoiceStatus.GENERATED || eInvoice.getIrn() == null || eInvoice.getIrn().isBlank()) {
            throw new IllegalStateException(
                    "E-Invoice must have a GENERATED IRN before generating an IRN-linked E-Way Bill (current status: "
                            + eInvoice.getStatus() + ")");
        }
    }

    public void validatePartAAndPartB(String fromPincode,
                                      String dispatchStateCode,
                                      String toPincode,
                                      String shipToStateCode,
                                      GstEwayBillGenerateRequest req) {
        IndianAddressValidator.normalizeAndValidatePincode(fromPincode, "From PIN code");
        if (fromPincode == null || fromPincode.isBlank()) {
            throw new IllegalArgumentException("From (dispatch) 6-digit PIN code is required");
        }
        IndianAddressValidator.normalizeAndValidatePincode(toPincode, "To PIN code");
        if (toPincode == null || toPincode.isBlank()) {
            throw new IllegalArgumentException("To (destination) 6-digit PIN code is required");
        }
        if (dispatchStateCode == null || !GstinValidator.isValidStateCode(dispatchStateCode)) {
            throw new IllegalArgumentException("Valid dispatch-from state code is required");
        }
        if (shipToStateCode == null || !GstinValidator.isValidStateCode(shipToStateCode)) {
            throw new IllegalArgumentException("Valid ship-to state code is required");
        }
        if (req.getDistanceKm() == null || req.getDistanceKm() < 0) {
            throw new IllegalArgumentException("Approximate distance in km must be non-negative");
        }

        if (req.getVehicleType() == GstEwayBillVehicleType.ODC && !odcEnabled) {
            throw new IllegalArgumentException("Over-Dimensional Cargo (ODC) is disabled by configuration");
        }

        boolean hasTransporterId = req.getTransporterId() != null && !req.getTransporterId().isBlank();
        if (hasTransporterId) {
            GstinValidator.validateAndNormalize(req.getTransporterId());
        }

        if (req.getTransMode() == null) {
            if (!hasTransporterId) {
                throw new IllegalArgumentException(
                        "Either transport mode (Part B) or transporter ID (Part A handoff) is required");
            }
            return;
        }

        validateTransportDetails(req.getTransMode(), req.getVehicleNo(), req.getTransDocNo(), req.getTransDocDate(), hasTransporterId);
    }

    public void validateVehicleUpdate(GstEwayBill ewb, GstEwayBillVehicleUpdateRequest req) {
        if (!MODIFIABLE_ACTIVE_STATES.contains(ewb.getStatus())) {
            throw new IllegalStateException("Cannot update vehicle for E-Way Bill in status " + ewb.getStatus());
        }
        if (req.getVehicleType() == GstEwayBillVehicleType.ODC && !odcEnabled) {
            throw new IllegalArgumentException("Over-Dimensional Cargo (ODC) is disabled by configuration");
        }
        validateTransportDetails(req.getTransMode(), req.getVehicleNo(), req.getTransDocNo(), req.getTransDocDate(), false);
    }

    public void validateTransporterUpdate(GstEwayBill ewb, String transporterId) {
        if (!MODIFIABLE_ACTIVE_STATES.contains(ewb.getStatus())) {
            throw new IllegalStateException("Cannot update transporter for E-Way Bill in status " + ewb.getStatus());
        }
        GstinValidator.validateAndNormalize(transporterId);
    }

    public void validateExtension(GstEwayBill ewb, GstEwayBillExtendRequest req) {
        if (!extensionEnabled) {
            throw new IllegalStateException("E-Way Bill extension is disabled by configuration");
        }
        if (ewb.getStatus() != GstEwayBillStatus.ACTIVE
                && ewb.getStatus() != GstEwayBillStatus.GENERATED
                && ewb.getStatus() != GstEwayBillStatus.EXPIRED) {
            throw new IllegalStateException("Cannot extend E-Way Bill in status " + ewb.getStatus());
        }
        if (maxExtensions > 0 && ewb.getExtensionCount() >= maxExtensions) {
            throw new IllegalStateException("Maximum configured E-Way Bill extensions (" + maxExtensions + ") reached");
        }
        if (req.getRemainingDistanceKm() == null || req.getRemainingDistanceKm() <= 0) {
            throw new IllegalArgumentException("Remaining distance in km must be positive for extension");
        }
        if (req.getTransMode() != null) {
            validateTransportDetails(req.getTransMode(), req.getVehicleNo(), req.getTransDocNo(), req.getTransDocDate(), false);
        }
    }

    public void validateCancellation(GstEwayBill ewb) {
        if (ewb.getStatus() == GstEwayBillStatus.CANCELLED) {
            throw new IllegalStateException("E-Way Bill has already been cancelled");
        }
        if (ewb.getStatus() == GstEwayBillStatus.EXPIRED) {
            throw new IllegalStateException("Cannot cancel an EXPIRED E-Way Bill");
        }
        if (!MODIFIABLE_ACTIVE_STATES.contains(ewb.getStatus())) {
            throw new IllegalStateException("Cannot cancel E-Way Bill in status " + ewb.getStatus());
        }
        if (ewb.getValidUntil() != null && OffsetDateTime.now().isAfter(ewb.getValidUntil())) {
            throw new IllegalStateException("Cannot cancel E-Way Bill after validity expiration");
        }
        if (cancellationWindowHours > 0 && ewb.getGeneratedAt() != null) {
            if (OffsetDateTime.now().isAfter(ewb.getGeneratedAt().plusHours(cancellationWindowHours))) {
                throw new IllegalStateException(
                        "E-Way Bill cancellation window of " + cancellationWindowHours + " hours has elapsed");
            }
        }
    }

    public OffsetDateTime estimateValidUntil(OffsetDateTime start, int distanceKm, GstEwayBillVehicleType vehicleType) {
        int kmPerDay = (vehicleType == GstEwayBillVehicleType.ODC) ? odcKmPerDay : normalKmPerDay;
        if (kmPerDay <= 0) kmPerDay = 200;
        long days = Math.max(1L, (long) Math.ceil((double) Math.max(1, distanceKm) / kmPerDay));
        return start.plusDays(days);
    }

    public static String normalizeVehicleNo(String vehicleNo) {
        if (vehicleNo == null || vehicleNo.isBlank()) {
            return null;
        }
        String normalized = vehicleNo.trim().replaceAll("[\\s-]+", "").toUpperCase(Locale.ROOT);
        if (!VEHICLE_NO_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException("Invalid Indian vehicle registration number format: " + vehicleNo);
        }
        return normalized;
    }

    private void validateTransportDetails(GstEwayBillTransportMode mode,
                                          String vehicleNo,
                                          String transDocNo,
                                          LocalDate transDocDate,
                                          boolean hasTransporterId) {
        if (mode == GstEwayBillTransportMode.ROAD) {
            if (vehicleNo != null && !vehicleNo.isBlank()) {
                normalizeVehicleNo(vehicleNo);
            } else if (!(hasTransporterId && transDocNo != null && !transDocNo.isBlank())) {
                throw new IllegalArgumentException(
                        "For ROAD transport, vehicle number (or transporter ID with transport document number) is required");
            }
        } else {
            // RAIL / AIR / SHIP do not require a road vehicle number, but require transport document details
            if (transDocNo == null || transDocNo.isBlank() || transDocDate == null) {
                throw new IllegalArgumentException(
                        "For " + mode + " transport, transport document number and date are required");
            }
        }
    }
}
