package com.virtualca.service.gst;

import com.virtualca.dto.gst.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.gst.GstComplianceEnvironment;
import com.virtualca.model.gst.GstEwayBill;
import com.virtualca.model.gst.GstEwayBillAttempt;
import com.virtualca.repository.gst.GstDocumentRepository;
import com.virtualca.repository.gst.GstEwayBillAttemptRepository;
import com.virtualca.repository.gst.GstEwayBillRepository;
import com.virtualca.service.gst.GstEwayBillTransactionHelper.PreparedEwbOp;
import com.virtualca.service.gst.compliance.GspClient;
import com.virtualca.service.gst.compliance.GspProviderFactory;
import com.virtualca.service.gst.compliance.GspSpiModels.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Orchestrates the E-Way Bill lifecycle without holding database transactions or locks during provider calls.
 */
@Service
public class GstEwayBillService {

    private final GstEwayBillTransactionHelper txHelper;
    private final GstEwayBillRepository ewbRepository;
    private final GstEwayBillAttemptRepository attemptRepository;
    private final GstDocumentRepository documentRepository;
    private final GspProviderFactory providerFactory;

    public GstEwayBillService(GstEwayBillTransactionHelper txHelper,
                              GstEwayBillRepository ewbRepository,
                              GstEwayBillAttemptRepository attemptRepository,
                              GstDocumentRepository documentRepository,
                              GspProviderFactory providerFactory) {
        this.txHelper = txHelper;
        this.ewbRepository = ewbRepository;
        this.attemptRepository = attemptRepository;
        this.documentRepository = documentRepository;
        this.providerFactory = providerFactory;
    }

    public GstEwayBillResponse generateStandalone(UUID organizationId,
                                                  UUID documentId,
                                                  GstEwayBillGenerateRequest request,
                                                  UUID actorUserId,
                                                  String actorEmail) {
        return generateInternal(organizationId, documentId, false, request, actorUserId, actorEmail);
    }

    public GstEwayBillResponse generateByIrn(UUID organizationId,
                                             UUID documentId,
                                             GstEwayBillGenerateRequest request,
                                             UUID actorUserId,
                                             String actorEmail) {
        return generateInternal(organizationId, documentId, true, request, actorUserId, actorEmail);
    }

    private GstEwayBillResponse generateInternal(UUID organizationId,
                                                 UUID documentId,
                                                 boolean byIrn,
                                                 GstEwayBillGenerateRequest request,
                                                 UUID actorUserId,
                                                 String actorEmail) {
        PreparedEwbOp prep = txHelper.prepareGeneration(organizationId, documentId, byIrn, request, actorUserId, actorEmail);
        if (prep.replay()) {
            return toResponse(prep.ewb());
        }
        GspOperationResult result;
        try {
            GspClient client = providerFactory.getClient(prep.config().getProviderCode(), prep.config().getEnvironment());
            result = client.generateEwayBill(
                    prep.authContext(),
                    new GspEwbGenerateRequest(documentId, prep.ewb().getDocumentNumber(), prep.irn(), prep.payloadSummary())
            );
        } catch (RuntimeException ex) {
            txHelper.completeGeneration(
                    organizationId, documentId, prep.attempt().getId(), byIrn,
                    providerExceptionResult("PROVIDER_ERROR", ex), actorUserId, actorEmail);
            throw ex;
        }
        return toResponse(txHelper.completeGeneration(
                organizationId, documentId, prep.attempt().getId(), byIrn, result, actorUserId, actorEmail));
    }

    public GstEwayBillResponse updateVehicle(UUID organizationId,
                                             UUID documentId,
                                             GstEwayBillVehicleUpdateRequest request,
                                             UUID actorUserId,
                                             String actorEmail) {
        PreparedEwbOp prep = txHelper.prepareVehicleUpdate(organizationId, documentId, request, actorUserId, actorEmail);
        if (prep.replay()) {
            return toResponse(prep.ewb());
        }
        GspOperationResult result;
        try {
            GspClient client = providerFactory.getClient(prep.config().getProviderCode(), prep.config().getEnvironment());
            result = client.updateEwayBillVehicle(
                    prep.authContext(),
                    new GspEwbVehicleUpdateRequest(
                            documentId,
                            prep.ewb().getEwbNo(),
                            prep.payloadSummary(),
                            request.getTransMode().name(),
                            request.getReasonCode().trim(),
                            request.getReasonRemark().trim()
                    )
            );
        } catch (RuntimeException ex) {
            txHelper.completeVehicleUpdate(
                    organizationId, documentId, prep.attempt().getId(), request,
                    providerExceptionResult("PROVIDER_ERROR", ex), actorUserId, actorEmail);
            throw ex;
        }
        return toResponse(txHelper.completeVehicleUpdate(
                organizationId, documentId, prep.attempt().getId(), request, result, actorUserId, actorEmail));
    }

    public GstEwayBillResponse updateTransporter(UUID organizationId,
                                                 UUID documentId,
                                                 GstEwayBillTransporterUpdateRequest request,
                                                 UUID actorUserId,
                                                 String actorEmail) {
        PreparedEwbOp prep = txHelper.prepareTransporterUpdate(organizationId, documentId, request, actorUserId, actorEmail);
        if (prep.replay()) {
            return toResponse(prep.ewb());
        }
        GspOperationResult result;
        try {
            GspClient client = providerFactory.getClient(prep.config().getProviderCode(), prep.config().getEnvironment());
            result = client.updateEwayBillTransporter(
                    prep.authContext(),
                    new GspEwbTransporterUpdateRequest(
                            documentId,
                            prep.ewb().getEwbNo(),
                            prep.payloadSummary(),
                            request.getTransporterName()
                    )
            );
        } catch (RuntimeException ex) {
            txHelper.completeTransporterUpdate(
                    organizationId, documentId, prep.attempt().getId(), request,
                    providerExceptionResult("PROVIDER_ERROR", ex), actorUserId, actorEmail);
            throw ex;
        }
        return toResponse(txHelper.completeTransporterUpdate(
                organizationId, documentId, prep.attempt().getId(), request, result, actorUserId, actorEmail));
    }

    public GstEwayBillResponse extendValidity(UUID organizationId,
                                              UUID documentId,
                                              GstEwayBillExtendRequest request,
                                              UUID actorUserId,
                                              String actorEmail) {
        PreparedEwbOp prep = txHelper.prepareExtension(organizationId, documentId, request, actorUserId, actorEmail);
        if (prep.replay()) {
            return toResponse(prep.ewb());
        }
        GspOperationResult result;
        try {
            GspClient client = providerFactory.getClient(prep.config().getProviderCode(), prep.config().getEnvironment());
            result = client.extendEwayBill(
                    prep.authContext(),
                    new GspEwbExtendRequest(
                            documentId,
                            prep.ewb().getEwbNo(),
                            request.getRemainingDistanceKm(),
                            request.getReasonCode().trim(),
                            request.getReasonRemark().trim()
                    )
            );
        } catch (RuntimeException ex) {
            txHelper.completeExtension(
                    organizationId, documentId, prep.attempt().getId(), request,
                    providerExceptionResult("PROVIDER_ERROR", ex), actorUserId, actorEmail);
            throw ex;
        }
        return toResponse(txHelper.completeExtension(
                organizationId, documentId, prep.attempt().getId(), request, result, actorUserId, actorEmail));
    }

    public GstEwayBillResponse checkStatus(UUID organizationId,
                                           UUID documentId,
                                           UUID actorUserId,
                                           String actorEmail) {
        PreparedEwbOp prep = txHelper.prepareStatusCheck(organizationId, documentId, actorUserId, actorEmail);
        GspOperationResult result;
        try {
            GspClient client = providerFactory.getClient(prep.config().getProviderCode(), prep.config().getEnvironment());
            result = client.getEwayBillStatus(prep.authContext(), prep.payloadSummary());
        } catch (RuntimeException ex) {
            txHelper.completeStatusCheck(
                    organizationId, documentId, prep.attempt().getId(),
                    providerExceptionResult("PROVIDER_ERROR", ex), actorUserId, actorEmail);
            throw ex;
        }
        return toResponse(txHelper.completeStatusCheck(
                organizationId, documentId, prep.attempt().getId(), result, actorUserId, actorEmail));
    }

    public GstEwayBillResponse cancelEwayBill(UUID organizationId,
                                              UUID documentId,
                                              GstEwayBillCancelRequest request,
                                              UUID actorUserId,
                                              String actorEmail) {
        PreparedEwbOp prep = txHelper.prepareCancellation(organizationId, documentId, request, actorUserId, actorEmail);
        if (prep.replay()) {
            return toResponse(prep.ewb());
        }
        GspOperationResult result;
        try {
            GspClient client = providerFactory.getClient(prep.config().getProviderCode(), prep.config().getEnvironment());
            result = client.cancelEwayBill(
                    prep.authContext(),
                    new GspEwbCancelRequest(
                            documentId,
                            prep.ewb().getEwbNo(),
                            request.getCancelReasonCode().trim(),
                            request.getCancelRemark().trim()
                    )
            );
        } catch (RuntimeException ex) {
            txHelper.completeCancellation(
                    organizationId, documentId, prep.attempt().getId(),
                    providerExceptionResult("PROVIDER_ERROR", ex), actorUserId, actorEmail);
            throw ex;
        }
        return toResponse(txHelper.completeCancellation(
                organizationId, documentId, prep.attempt().getId(), result, actorUserId, actorEmail));
    }

    @Transactional(readOnly = true)
    public GstEwayBillResponse getEwayBill(UUID organizationId, UUID documentId) {
        documentRepository.findByIdAndOrganizationId(documentId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST document not found"));
        GstEwayBill ewb = ewbRepository.findByOrganizationIdAndDocumentId(organizationId, documentId)
                .orElseThrow(() -> new ResourceNotFoundException("E-Way Bill not found for document"));
        return toResponse(ewb);
    }

    @Transactional(readOnly = true)
    public List<GstEwayBillAttemptResponse> getAttemptHistory(UUID organizationId, UUID documentId) {
        documentRepository.findByIdAndOrganizationId(documentId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST document not found"));
        return attemptRepository.findByOrganizationIdAndDocumentIdOrderByCreatedAtDesc(organizationId, documentId)
                .stream()
                .map(this::toAttemptResponse)
                .toList();
    }

    private static GspOperationResult providerExceptionResult(String errorCode, RuntimeException ex) {
        String msg = ex.getMessage() != null && !ex.getMessage().isBlank()
                ? ex.getMessage()
                : ex.getClass().getSimpleName();
        return new GspOperationResult(
                com.virtualca.model.gst.GstComplianceOutcome.UNKNOWN,
                true,
                502,
                errorCode,
                msg,
                null,
                java.time.OffsetDateTime.now(),
                null,
                null,
                java.util.Map.of()
        );
    }

    private GstEwayBillResponse toResponse(GstEwayBill e) {
        GstEwayBillResponse r = new GstEwayBillResponse();
        r.setId(e.getId());
        r.setOrganizationId(e.getOrganizationId());
        r.setComplianceConfigId(e.getComplianceConfigId());
        r.setDocumentId(e.getDocumentId());
        r.setEInvoiceId(e.getEInvoiceId());
        r.setEwbNo(e.getEwbNo());
        r.setDocumentNumber(e.getDocumentNumber());
        r.setDocumentType(e.getDocumentType());
        r.setDocumentDate(e.getDocumentDate());
        r.setSupplyType(e.getSupplyType());
        r.setTransactionType(e.getTransactionType());
        r.setFromGstin(e.getFromGstin());
        r.setToGstin(e.getToGstin());
        r.setDispatchFromAddress(e.getDispatchFromAddress());
        r.setDispatchFromCity(e.getDispatchFromCity());
        r.setFromPincode(e.getFromPincode());
        r.setDispatchFromStateCode(e.getDispatchFromStateCode());
        r.setShipToAddress(e.getShipToAddress());
        r.setShipToCity(e.getShipToCity());
        r.setToPincode(e.getToPincode());
        r.setShipToStateCode(e.getShipToStateCode());
        r.setDistanceKm(e.getDistanceKm());
        r.setTransMode(e.getTransMode());
        r.setTransporterId(e.getTransporterId());
        r.setTransporterName(e.getTransporterName());
        r.setTransDocNo(e.getTransDocNo());
        r.setTransDocDate(e.getTransDocDate());
        r.setVehicleNo(e.getVehicleNo());
        r.setVehicleType(e.getVehicleType());
        r.setGeneratedAt(e.getGeneratedAt());
        r.setValidFrom(e.getValidFrom());
        r.setValidUntil(e.getValidUntil());
        r.setEstimatedValidUntil(e.getEstimatedValidUntil());
        r.setStatus(e.getStatus());
        r.setCancelReasonCode(e.getCancelReasonCode());
        r.setCancelRemark(e.getCancelRemark());
        r.setCancelledAt(e.getCancelledAt());
        r.setExtensionCount(e.getExtensionCount());
        r.setLastExtensionReasonCode(e.getLastExtensionReasonCode());
        r.setLastExtensionRemark(e.getLastExtensionRemark());
        r.setLastExtendedAt(e.getLastExtendedAt());
        r.setProviderCode(e.getProviderCode());
        r.setEnvironment(e.getEnvironment());
        r.setAttemptCount(e.getAttemptCount());
        r.setLastErrorCode(e.getLastErrorCode());
        r.setLastErrorMessage(e.getLastErrorMessage());
        r.setSimulated(e.getEnvironment() == GstComplianceEnvironment.MOCK);
        r.setCreatedAt(e.getCreatedAt());
        r.setUpdatedAt(e.getUpdatedAt());
        return r;
    }

    private GstEwayBillAttemptResponse toAttemptResponse(GstEwayBillAttempt a) {
        GstEwayBillAttemptResponse r = new GstEwayBillAttemptResponse();
        r.setId(a.getId());
        r.setOperationType(a.getOperationType());
        r.setIdempotencyKey(a.getIdempotencyKey());
        r.setProviderCode(a.getProviderCode());
        r.setEnvironment(a.getEnvironment());
        r.setOutcome(a.getOutcome());
        r.setSimulated(a.isSimulated());
        r.setHttpStatus(a.getHttpStatus());
        r.setEwbNo(a.getEwbNo());
        r.setPreviousVehicleNo(a.getPreviousVehicleNo());
        r.setNewVehicleNo(a.getNewVehicleNo());
        r.setPreviousTransporterId(a.getPreviousTransporterId());
        r.setNewTransporterId(a.getNewTransporterId());
        r.setPreviousValidUntil(a.getPreviousValidUntil());
        r.setNewValidUntil(a.getNewValidUntil());
        r.setErrorCode(a.getErrorCode());
        r.setErrorMessage(a.getErrorMessage());
        r.setRedactedRequest(a.getRedactedRequest());
        r.setRedactedResponse(a.getRedactedResponse());
        r.setActorEmail(a.getActorEmail());
        r.setCreatedAt(a.getCreatedAt());
        return r;
    }
}
