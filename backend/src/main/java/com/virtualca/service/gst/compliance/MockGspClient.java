package com.virtualca.service.gst.compliance;

import com.virtualca.model.gst.GstComplianceOutcome;
import com.virtualca.service.gst.compliance.GspSpiModels.*;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.Map;

/**
 * Deterministic, offline-safe mock GSP client for automated tests and local development.
 * Never makes external network requests and never echoes plaintext secrets.
 */
@Component
public class MockGspClient implements GspClient {

    public static final String PROVIDER_CODE = "MOCK";

    @Override
    public String getProviderCode() {
        return PROVIDER_CODE;
    }

    @Override
    public boolean isSimulated() {
        return true;
    }

    @Override
    public GspOperationResult testAuthentication(GspAuthContext context) {
        String redactedReq = "{\"gstin\":\"" + safe(context.gstin()) + "\",\"environment\":\""
                + context.environment() + "\",\"providerCode\":\"" + safe(context.providerCode())
                + "\",\"credentialsRedacted\":true}";

        if (containsMarker(context.clientId(), "FAIL") || containsMarker(context.apiUsername(), "FAIL")) {
            return new GspOperationResult(
                    GstComplianceOutcome.FAILURE,
                    true,
                    401,
                    "MOCK_AUTH_FAILED",
                    "Simulated mock authentication failure (no live GSTN/GSP call made)",
                    null,
                    OffsetDateTime.now(ZoneOffset.UTC),
                    redactedReq,
                    "{\"simulated\":true,\"status\":\"FAILED\",\"errorCode\":\"MOCK_AUTH_FAILED\"}",
                    Map.of("simulated", true)
            );
        }
        if (containsMarker(context.clientId(), "TIMEOUT") || containsMarker(context.apiUsername(), "TIMEOUT")) {
            return new GspOperationResult(
                    GstComplianceOutcome.UNKNOWN,
                    true,
                    504,
                    "MOCK_TIMEOUT",
                    "Simulated mock authentication timeout (outcome unknown)",
                    null,
                    OffsetDateTime.now(ZoneOffset.UTC),
                    redactedReq,
                    "{\"simulated\":true,\"status\":\"UNKNOWN\",\"errorCode\":\"MOCK_TIMEOUT\"}",
                    Map.of("simulated", true)
            );
        }

        return new GspOperationResult(
                GstComplianceOutcome.SUCCESS,
                true,
                200,
                null,
                "Simulated mock authentication succeeded (no live GSTN/GSP call made)",
                "MOCK-AUTH-" + shortHash(context.organizationId() + ":" + context.gstin()),
                OffsetDateTime.now(ZoneOffset.UTC),
                redactedReq,
                "{\"simulated\":true,\"status\":\"SUCCESS\"}",
                Map.of("simulated", true)
        );
    }

    @Override
    public GspOperationResult generateIrn(GspAuthContext context, GspIrnGenerateRequest request) {
        ensureMockContext(context);
        String ref = request.documentNumber() != null ? request.documentNumber() : String.valueOf(request.documentId());
        if (containsMarker(ref, "TIMEOUT") || containsMarker(ref, "UNKNOWN")) {
            return simulatedTimeout("GENERATE_IRN", ref);
        }
        if (containsMarker(ref, "INVALID") || containsMarker(ref, "VALIDATION_ERROR")) {
            return simulatedValidationFailure("Simulated IRP schema validation failure", ref);
        }
        if (containsMarker(ref, "FAIL") || containsMarker(ref, "REJECT")) {
            return simulatedFailure("MOCK_IRN_REJECTED", "Simulated IRP validation rejection", ref);
        }
        String mockIrn = "MOCK-IRN-" + shortHash(context.gstin() + ":" + ref);
        String mockAckNo = "MOCK-ACK-" + shortHash(mockIrn).substring(0, 12);
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        String mockSignedInvoice = "{\"simulated\":true,\"irn\":\"" + mockIrn + "\",\"docNo\":\"" + safe(ref) + "\"}";
        String mockSignedQr = "MOCK_QR|" + context.gstin() + "|" + ref + "|" + mockIrn;
        return new GspOperationResult(
                GstComplianceOutcome.SUCCESS,
                true,
                200,
                null,
                "Simulated IRN generated (mock mode)",
                mockIrn,
                now,
                "{\"documentNumber\":\"" + safe(ref) + "\",\"simulated\":true}",
                "{\"simulated\":true,\"irn\":\"" + mockIrn + "\",\"ackNo\":\"" + mockAckNo + "\"}",
                Map.of(
                        "simulated", true,
                        "irn", mockIrn,
                        "ackNo", mockAckNo,
                        "ackDate", now.toString(),
                        "signedInvoice", mockSignedInvoice,
                        "signedQrCode", mockSignedQr
                )
        );
    }

    @Override
    public GspOperationResult cancelIrn(GspAuthContext context, GspIrnCancelRequest request) {
        if (containsMarker(request.cancelRemark(), "TIMEOUT")) {
            return simulatedTimeout("CANCEL_IRN", request.irn());
        }
        if (containsMarker(request.irn(), "FAIL") || containsMarker(request.cancelRemark(), "FAIL")) {
            return simulatedFailure("MOCK_IRN_CANCEL_FAILED", "Simulated IRN cancellation failure", request.irn());
        }
        return new GspOperationResult(
                GstComplianceOutcome.SUCCESS,
                true,
                200,
                null,
                "Simulated IRN cancelled (mock mode)",
                request.irn(),
                OffsetDateTime.now(ZoneOffset.UTC),
                "{\"irn\":\"" + safe(request.irn()) + "\",\"reason\":\"" + safe(request.cancelReasonCode()) + "\"}",
                "{\"simulated\":true,\"cancelled\":true}",
                Map.of("simulated", true, "status", "CANCELLED")
        );
    }

    @Override
    public GspOperationResult getIrnStatus(GspAuthContext context, String irnOrDocRef) {
        if (containsMarker(irnOrDocRef, "FAIL") && !containsMarker(irnOrDocRef, "RECONCILE")) {
            return simulatedFailure("MOCK_IRN_NOT_FOUND", "Simulated IRN not found", irnOrDocRef);
        }
        String resolvedIrn = irnOrDocRef != null && irnOrDocRef.startsWith("MOCK-IRN-")
                ? irnOrDocRef
                : "MOCK-IRN-" + shortHash(context.gstin() + ":" + irnOrDocRef);
        String mockAckNo = "MOCK-ACK-" + shortHash(resolvedIrn).substring(0, 12);
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        String status = containsMarker(irnOrDocRef, "CANCELLED") ? "CANCELLED" : "ACTIVE";
        return new GspOperationResult(
                GstComplianceOutcome.SUCCESS,
                true,
                200,
                null,
                "Simulated IRN status retrieved (mock mode)",
                resolvedIrn,
                now,
                "{\"ref\":\"" + safe(irnOrDocRef) + "\"}",
                "{\"simulated\":true,\"status\":\"" + status + "\",\"irn\":\"" + resolvedIrn + "\"}",
                Map.of(
                        "simulated", true,
                        "status", status,
                        "irn", resolvedIrn,
                        "ackNo", mockAckNo,
                        "ackDate", now.toString(),
                        "signedInvoice", "{\"simulated\":true,\"irn\":\"" + resolvedIrn + "\"}",
                        "signedQrCode", "MOCK_QR|" + context.gstin() + "|" + resolvedIrn
                )
        );
    }

    @Override
    public GspOperationResult generateEwayBill(GspAuthContext context, GspEwbGenerateRequest request) {
        ensureMockContext(context);
        String ref = request.documentNumber() != null ? request.documentNumber() : String.valueOf(request.documentId());
        if (containsMarker(ref, "TIMEOUT") || containsMarker(ref, "UNKNOWN")) {
            return simulatedTimeout("GENERATE_EWB", ref);
        }
        if (containsMarker(ref, "INVALID") || containsMarker(ref, "VALIDATION_ERROR")) {
            return simulatedValidationFailure("Simulated E-Way Bill schema validation failure", ref);
        }
        if (containsMarker(ref, "FAIL") || containsMarker(ref, "REJECT")) {
            return simulatedFailure("MOCK_EWB_REJECTED", "Simulated E-Way Bill validation failure", ref);
        }
        String mockEwb = "MOCK-EWB-" + shortHash(context.gstin() + ":EWB:" + ref);
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        OffsetDateTime validUpto = now.plusDays(1);
        return new GspOperationResult(
                GstComplianceOutcome.SUCCESS,
                true,
                200,
                null,
                "Simulated E-Way Bill generated (mock mode)",
                mockEwb,
                now,
                "{\"documentNumber\":\"" + safe(ref) + "\",\"simulated\":true}",
                "{\"simulated\":true,\"ewbNo\":\"" + mockEwb + "\",\"validUpto\":\"" + validUpto + "\"}",
                Map.of(
                        "simulated", true,
                        "ewbNo", mockEwb,
                        "ewbDate", now.toString(),
                        "validUpto", validUpto.toString(),
                        "status", "ACTIVE"
                )
        );
    }

    @Override
    public GspOperationResult updateEwayBillVehicle(GspAuthContext context, GspEwbVehicleUpdateRequest request) {
        if (containsMarker(request.vehicleNo(), "TIMEOUT") || containsMarker(request.reasonRemark(), "TIMEOUT")) {
            return simulatedTimeout("UPDATE_VEHICLE", request.ewbNo());
        }
        if (containsMarker(request.vehicleNo(), "FAIL") || containsMarker(request.reasonRemark(), "FAIL")) {
            return simulatedFailure("MOCK_EWB_UPDATE_FAILED", "Simulated EWB vehicle update failure", request.ewbNo());
        }
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        return new GspOperationResult(
                GstComplianceOutcome.SUCCESS,
                true,
                200,
                null,
                "Simulated EWB Part-B vehicle updated (mock mode)",
                request.ewbNo(),
                now,
                "{\"ewbNo\":\"" + safe(request.ewbNo()) + "\",\"vehicleNo\":\"" + safe(request.vehicleNo()) + "\"}",
                "{\"simulated\":true,\"updated\":true}",
                Map.of("simulated", true, "status", "ACTIVE", "updatedAt", now.toString())
        );
    }

    @Override
    public GspOperationResult updateEwayBillTransporter(GspAuthContext context, GspEwbTransporterUpdateRequest request) {
        if (containsMarker(request.transporterId(), "TIMEOUT")) {
            return simulatedTimeout("UPDATE_TRANSPORTER", request.ewbNo());
        }
        if (containsMarker(request.transporterId(), "FAIL")) {
            return simulatedFailure("MOCK_EWB_TRANSPORTER_FAILED", "Simulated EWB transporter update failure", request.ewbNo());
        }
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        return new GspOperationResult(
                GstComplianceOutcome.SUCCESS,
                true,
                200,
                null,
                "Simulated EWB transporter updated (mock mode)",
                request.ewbNo(),
                now,
                "{\"ewbNo\":\"" + safe(request.ewbNo()) + "\",\"transporterId\":\"" + safe(request.transporterId()) + "\"}",
                "{\"simulated\":true,\"updated\":true}",
                Map.of("simulated", true, "status", "ACTIVE", "updatedAt", now.toString())
        );
    }

    @Override
    public GspOperationResult extendEwayBill(GspAuthContext context, GspEwbExtendRequest request) {
        if (containsMarker(request.reasonRemark(), "TIMEOUT")) {
            return simulatedTimeout("EXTEND_EWB", request.ewbNo());
        }
        if (containsMarker(request.ewbNo(), "FAIL") || containsMarker(request.reasonRemark(), "FAIL")) {
            return simulatedFailure("MOCK_EWB_EXTEND_FAILED", "Simulated EWB extension failure", request.ewbNo());
        }
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        OffsetDateTime newValidUpto = now.plusDays(2);
        return new GspOperationResult(
                GstComplianceOutcome.SUCCESS,
                true,
                200,
                null,
                "Simulated EWB validity extended (mock mode)",
                request.ewbNo(),
                now,
                "{\"ewbNo\":\"" + safe(request.ewbNo()) + "\",\"remainingDistanceKm\":" + request.remainingDistanceKm() + "}",
                "{\"simulated\":true,\"extended\":true,\"validUpto\":\"" + newValidUpto + "\"}",
                Map.of("simulated", true, "status", "ACTIVE", "validUpto", newValidUpto.toString())
        );
    }

    @Override
    public GspOperationResult getEwayBillStatus(GspAuthContext context, String ewbNoOrDocRef) {
        if (containsMarker(ewbNoOrDocRef, "FAIL") && !containsMarker(ewbNoOrDocRef, "RECONCILE")) {
            return simulatedFailure("MOCK_EWB_NOT_FOUND", "Simulated E-Way Bill not found", ewbNoOrDocRef);
        }
        String resolvedEwb = (ewbNoOrDocRef != null && ewbNoOrDocRef.startsWith("MOCK-EWB-"))
                ? ewbNoOrDocRef
                : "MOCK-EWB-" + shortHash(context.gstin() + ":EWB:" + ewbNoOrDocRef);
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        OffsetDateTime validUpto = now.plusDays(1);
        String status = containsMarker(ewbNoOrDocRef, "CANCELLED") ? "CANCELLED"
                : containsMarker(ewbNoOrDocRef, "EXPIRED") ? "EXPIRED" : "ACTIVE";
        return new GspOperationResult(
                GstComplianceOutcome.SUCCESS,
                true,
                200,
                null,
                "Simulated E-Way Bill status retrieved (mock mode)",
                resolvedEwb,
                now,
                "{\"ref\":\"" + safe(ewbNoOrDocRef) + "\"}",
                "{\"simulated\":true,\"status\":\"" + status + "\",\"ewbNo\":\"" + resolvedEwb + "\"}",
                Map.of(
                        "simulated", true,
                        "status", status,
                        "ewbNo", resolvedEwb,
                        "ewbDate", now.toString(),
                        "validUpto", validUpto.toString()
                )
        );
    }

    @Override
    public GspOperationResult cancelEwayBill(GspAuthContext context, GspEwbCancelRequest request) {
        if (containsMarker(request.cancelRemark(), "TIMEOUT")) {
            return simulatedTimeout("CANCEL_EWB", request.ewbNo());
        }
        if (containsMarker(request.ewbNo(), "FAIL") || containsMarker(request.cancelRemark(), "FAIL")) {
            return simulatedFailure("MOCK_EWB_CANCEL_FAILED", "Simulated EWB cancellation failure", request.ewbNo());
        }
        return new GspOperationResult(
                GstComplianceOutcome.SUCCESS,
                true,
                200,
                null,
                "Simulated EWB cancelled (mock mode)",
                request.ewbNo(),
                OffsetDateTime.now(ZoneOffset.UTC),
                "{\"ewbNo\":\"" + safe(request.ewbNo()) + "\"}",
                "{\"simulated\":true,\"cancelled\":true}",
                Map.of("simulated", true, "status", "CANCELLED")
        );
    }

    private static void ensureMockContext(GspAuthContext context) {
        if (context == null || context.environment() != com.virtualca.model.gst.GstComplianceEnvironment.MOCK) {
            throw new UnsupportedOperationException(
                    "MockGspClient only supports MOCK environment; live/sandbox execution is disabled");
        }
    }

    private static GspOperationResult simulatedValidationFailure(String message, String ref) {
        return new GspOperationResult(
                GstComplianceOutcome.FAILURE,
                true,
                422,
                "MOCK_VALIDATION_FAILED",
                message,
                null,
                OffsetDateTime.now(ZoneOffset.UTC),
                "{\"ref\":\"" + safe(ref) + "\",\"simulated\":true}",
                "{\"simulated\":true,\"errorCode\":\"MOCK_VALIDATION_FAILED\"}",
                Map.of("simulated", true)
        );
    }

    private static GspOperationResult simulatedFailure(String errorCode, String message, String ref) {
        return new GspOperationResult(
                GstComplianceOutcome.FAILURE,
                true,
                400,
                errorCode,
                message,
                null,
                OffsetDateTime.now(ZoneOffset.UTC),
                "{\"ref\":\"" + safe(ref) + "\",\"simulated\":true}",
                "{\"simulated\":true,\"errorCode\":\"" + errorCode + "\"}",
                Map.of("simulated", true)
        );
    }

    private static GspOperationResult simulatedTimeout(String operation, String ref) {
        return new GspOperationResult(
                GstComplianceOutcome.UNKNOWN,
                true,
                504,
                "MOCK_TIMEOUT",
                "Simulated timeout during " + operation + " (outcome unknown; reconcile via status API)",
                null,
                OffsetDateTime.now(ZoneOffset.UTC),
                "{\"ref\":\"" + safe(ref) + "\",\"simulated\":true}",
                "{\"simulated\":true,\"outcome\":\"UNKNOWN\"}",
                Map.of("simulated", true)
        );
    }

    private static boolean containsMarker(String value, String marker) {
        return value != null && value.toUpperCase().contains(marker);
    }

    private static String safe(String value) {
        return value == null ? "" : value.replace("\"", "'");
    }

    private static String shortHash(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).substring(0, 16).toUpperCase();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
