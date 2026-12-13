package com.virtualca.service.gst.compliance;

import com.virtualca.model.gst.GstComplianceEnvironment;
import com.virtualca.model.gst.GstComplianceOutcome;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;

public final class GspSpiModels {

    private GspSpiModels() {}

    public record GspAuthContext(
            UUID organizationId,
            String gstin,
            GstComplianceEnvironment environment,
            String providerCode,
            String clientId,
            String clientSecret,
            String apiUsername,
            String apiPassword
    ) {}

    public record GspIrnGenerateRequest(
            UUID documentId,
            String documentNumber,
            String payloadJson
    ) {}

    public record GspIrnCancelRequest(
            UUID documentId,
            String irn,
            String cancelReasonCode,
            String cancelRemark
    ) {}

    public record GspEwbGenerateRequest(
            UUID documentId,
            String documentNumber,
            String irn,
            String payloadJson
    ) {}

    public record GspEwbVehicleUpdateRequest(
            UUID documentId,
            String ewbNo,
            String vehicleNo,
            String transMode,
            String reasonCode,
            String reasonRemark
    ) {}

    public record GspEwbTransporterUpdateRequest(
            UUID documentId,
            String ewbNo,
            String transporterId,
            String transporterName
    ) {}

    public record GspEwbExtendRequest(
            UUID documentId,
            String ewbNo,
            int remainingDistanceKm,
            String reasonCode,
            String reasonRemark
    ) {}

    public record GspEwbCancelRequest(
            UUID documentId,
            String ewbNo,
            String cancelReasonCode,
            String cancelRemark
    ) {}

    public record GspOperationResult(
            GstComplianceOutcome outcome,
            boolean simulated,
            Integer httpStatus,
            String errorCode,
            String message,
            String referenceId,
            OffsetDateTime timestamp,
            String redactedRequest,
            String redactedResponse,
            Map<String, Object> metadata
    ) {}
}
