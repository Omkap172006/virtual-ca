package com.virtualca.service.gst;

import com.virtualca.dto.gst.GstEwayBillExtendRequest;
import com.virtualca.dto.gst.GstEwayBillGenerateRequest;
import com.virtualca.dto.gst.GstEwayBillVehicleUpdateRequest;
import com.virtualca.model.gst.*;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class GstEwayBillValidatorTest {

    private final GstEwayBillValidator validator =
            new GstEwayBillValidator(200, 20, true, true, 3, 180, 24);

    private static final String TRANSPORTER_GSTIN = "27AABCU9603R1Z" + GstinValidator.computeCheckDigit("27AABCU9603R1Z");

    @Test
    void partAAndPartB_roadRailAndTransporterOnly_validatedCorrectly() {
        // Road with vehicle number
        GstEwayBillGenerateRequest road = new GstEwayBillGenerateRequest();
        road.setDistanceKm(250);
        road.setTransMode(GstEwayBillTransportMode.ROAD);
        road.setVehicleNo("MH-12-AB-1234");
        assertDoesNotThrow(() -> validator.validatePartAAndPartB("400051", "27", "560038", "29", road));
        assertEquals("MH12AB1234", GstEwayBillValidator.normalizeVehicleNo("MH-12-AB-1234"));

        // Rail without vehicle number (transDocNo + transDocDate required)
        GstEwayBillGenerateRequest rail = new GstEwayBillGenerateRequest();
        rail.setDistanceKm(500);
        rail.setTransMode(GstEwayBillTransportMode.RAIL);
        rail.setTransDocNo("RR-9988");
        rail.setTransDocDate(LocalDate.now());
        assertDoesNotThrow(() -> validator.validatePartAAndPartB("400051", "27", "560038", "29", rail));

        // Part-A handoff with transporterId only
        GstEwayBillGenerateRequest partAOnly = new GstEwayBillGenerateRequest();
        partAOnly.setDistanceKm(100);
        partAOnly.setTransporterId(TRANSPORTER_GSTIN);
        assertDoesNotThrow(() -> validator.validatePartAAndPartB("400051", "27", "560038", "29", partAOnly));
    }

    @Test
    void invalidPincodeVehicleModeAndStateTransitions_rejected() {
        GstEwayBillGenerateRequest req = new GstEwayBillGenerateRequest();
        req.setDistanceKm(100);
        req.setTransMode(GstEwayBillTransportMode.ROAD);
        req.setVehicleNo("MH12AB1234");

        // Invalid PIN
        assertThrows(IllegalArgumentException.class,
                () -> validator.validatePartAAndPartB("000051", "27", "560038", "29", req));

        // Invalid vehicle number
        GstEwayBillGenerateRequest badVeh = new GstEwayBillGenerateRequest();
        badVeh.setDistanceKm(100);
        badVeh.setTransMode(GstEwayBillTransportMode.ROAD);
        badVeh.setVehicleNo("INVALID");
        assertThrows(IllegalArgumentException.class,
                () -> validator.validatePartAAndPartB("400051", "27", "560038", "29", badVeh));

        // Rail missing transDocNo
        GstEwayBillGenerateRequest badRail = new GstEwayBillGenerateRequest();
        badRail.setDistanceKm(100);
        badRail.setTransMode(GstEwayBillTransportMode.RAIL);
        assertThrows(IllegalArgumentException.class,
                () -> validator.validatePartAAndPartB("400051", "27", "560038", "29", badRail));

        // Cancelled EWB cannot update vehicle, extend, or cancel
        GstEwayBill cancelled = new GstEwayBill();
        cancelled.setStatus(GstEwayBillStatus.CANCELLED);
        GstEwayBillVehicleUpdateRequest vehUpd = new GstEwayBillVehicleUpdateRequest();
        vehUpd.setTransMode(GstEwayBillTransportMode.ROAD);
        vehUpd.setVehicleNo("MH12AB9999");
        assertThrows(IllegalStateException.class, () -> validator.validateVehicleUpdate(cancelled, vehUpd));

        GstEwayBillExtendRequest extReq = new GstEwayBillExtendRequest();
        extReq.setRemainingDistanceKm(150);
        assertThrows(IllegalStateException.class, () -> validator.validateExtension(cancelled, extReq));
        assertThrows(IllegalStateException.class, () -> validator.validateCancellation(cancelled));

        // Expired EWB cannot be cancelled
        GstEwayBill expired = new GstEwayBill();
        expired.setStatus(GstEwayBillStatus.EXPIRED);
        assertThrows(IllegalStateException.class, () -> validator.validateCancellation(expired));

        // Validity estimate normal vs ODC
        OffsetDateTime start = OffsetDateTime.now();
        assertEquals(start.plusDays(3), validator.estimateValidUntil(start, 450, GstEwayBillVehicleType.REGULAR));
        assertEquals(start.plusDays(3), validator.estimateValidUntil(start, 45, GstEwayBillVehicleType.ODC));

        // Missing IRN rejected
        GstDocument doc = new GstDocument();
        doc.setId(UUID.randomUUID());
        doc.setOrganizationId(UUID.randomUUID());
        assertThrows(IllegalStateException.class, () -> validator.validateByIrnPrerequisite(null, doc));
    }
}
