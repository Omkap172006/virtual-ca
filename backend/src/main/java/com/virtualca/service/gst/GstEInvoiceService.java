package com.virtualca.service.gst;

import com.virtualca.dto.gst.GstEInvoiceAttemptResponse;
import com.virtualca.dto.gst.GstEInvoiceCancelRequest;
import com.virtualca.dto.gst.GstEInvoiceGenerateRequest;
import com.virtualca.dto.gst.GstEInvoiceResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.gst.GstComplianceEnvironment;
import com.virtualca.model.gst.GstEInvoice;
import com.virtualca.model.gst.GstEInvoiceAttempt;
import com.virtualca.repository.gst.GstDocumentRepository;
import com.virtualca.repository.gst.GstEInvoiceAttemptRepository;
import com.virtualca.repository.gst.GstEInvoiceRepository;
import com.virtualca.service.gst.GstEInvoiceTransactionHelper.PreparedOperation;
import com.virtualca.service.gst.compliance.GspClient;
import com.virtualca.service.gst.compliance.GspProviderFactory;
import com.virtualca.service.gst.compliance.GspSpiModels.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Orchestrates the E-Invoice lifecycle without holding database transactions or locks during provider calls.
 */
@Service
public class GstEInvoiceService {

    private final GstEInvoiceTransactionHelper txHelper;
    private final GstEInvoiceRepository eInvoiceRepository;
    private final GstEInvoiceAttemptRepository attemptRepository;
    private final GstDocumentRepository documentRepository;
    private final GspProviderFactory providerFactory;

    public GstEInvoiceService(GstEInvoiceTransactionHelper txHelper,
                              GstEInvoiceRepository eInvoiceRepository,
                              GstEInvoiceAttemptRepository attemptRepository,
                              GstDocumentRepository documentRepository,
                              GspProviderFactory providerFactory) {
        this.txHelper = txHelper;
        this.eInvoiceRepository = eInvoiceRepository;
        this.attemptRepository = attemptRepository;
        this.documentRepository = documentRepository;
        this.providerFactory = providerFactory;
    }

    public GstEInvoiceResponse generateIrn(UUID organizationId,
                                           UUID documentId,
                                           GstEInvoiceGenerateRequest request,
                                           UUID actorUserId,
                                           String actorEmail) {
        PreparedOperation prep = txHelper.prepareGeneration(organizationId, documentId, request, actorUserId, actorEmail);
        if (prep.replay()) {
            return toResponse(prep.eInvoice());
        }

        GspOperationResult result;
        try {
            GspClient client = providerFactory.getClient(prep.config().getProviderCode(), prep.config().getEnvironment());
            result = client.generateIrn(
                    prep.authContext(),
                    new GspIrnGenerateRequest(documentId, prep.eInvoice().getDocumentNumber(), prep.payloadSummary())
            );
        } catch (RuntimeException ex) {
            txHelper.completeGeneration(
                    organizationId, documentId, prep.attempt().getId(),
                    providerExceptionResult("PROVIDER_ERROR", ex), actorUserId, actorEmail);
            throw ex;
        }

        GstEInvoice updated = txHelper.completeGeneration(
                organizationId, documentId, prep.attempt().getId(), result, actorUserId, actorEmail);
        return toResponse(updated);
    }

    public GstEInvoiceResponse checkStatus(UUID organizationId,
                                           UUID documentId,
                                           UUID actorUserId,
                                           String actorEmail) {
        PreparedOperation prep = txHelper.prepareStatusCheck(organizationId, documentId, actorUserId, actorEmail);

        GspOperationResult result;
        try {
            GspClient client = providerFactory.getClient(prep.config().getProviderCode(), prep.config().getEnvironment());
            result = client.getIrnStatus(prep.authContext(), prep.payloadSummary());
        } catch (RuntimeException ex) {
            txHelper.completeStatusCheck(
                    organizationId, documentId, prep.attempt().getId(),
                    providerExceptionResult("PROVIDER_ERROR", ex), actorUserId, actorEmail);
            throw ex;
        }

        GstEInvoice updated = txHelper.completeStatusCheck(
                organizationId, documentId, prep.attempt().getId(), result, actorUserId, actorEmail);
        return toResponse(updated);
    }

    public GstEInvoiceResponse cancelIrn(UUID organizationId,
                                         UUID documentId,
                                         GstEInvoiceCancelRequest request,
                                         UUID actorUserId,
                                         String actorEmail) {
        PreparedOperation prep = txHelper.prepareCancellation(organizationId, documentId, request, actorUserId, actorEmail);
        if (prep.replay()) {
            return toResponse(prep.eInvoice());
        }

        GspOperationResult result;
        try {
            GspClient client = providerFactory.getClient(prep.config().getProviderCode(), prep.config().getEnvironment());
            result = client.cancelIrn(
                    prep.authContext(),
                    new GspIrnCancelRequest(
                            documentId,
                            prep.eInvoice().getIrn(),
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

        GstEInvoice updated = txHelper.completeCancellation(
                organizationId, documentId, prep.attempt().getId(), result, actorUserId, actorEmail);
        return toResponse(updated);
    }

    @Transactional(readOnly = true)
    public GstEInvoiceResponse getEInvoice(UUID organizationId, UUID documentId) {
        documentRepository.findByIdAndOrganizationId(documentId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST document not found"));
        GstEInvoice eInvoice = eInvoiceRepository.findByOrganizationIdAndDocumentId(organizationId, documentId)
                .orElseThrow(() -> new ResourceNotFoundException("E-Invoice not found for document"));
        return toResponse(eInvoice);
    }

    @Transactional(readOnly = true)
    public List<GstEInvoiceAttemptResponse> getAttemptHistory(UUID organizationId, UUID documentId) {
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

    private GstEInvoiceResponse toResponse(GstEInvoice e) {
        GstEInvoiceResponse r = new GstEInvoiceResponse();
        r.setId(e.getId());
        r.setOrganizationId(e.getOrganizationId());
        r.setComplianceConfigId(e.getComplianceConfigId());
        r.setDocumentId(e.getDocumentId());
        r.setDocumentType(e.getDocumentType());
        r.setDocumentNumber(e.getDocumentNumber());
        r.setDocumentDate(e.getDocumentDate());
        r.setSellerGstin(e.getSellerGstin());
        r.setBuyerGstin(e.getBuyerGstin());
        r.setProviderCode(e.getProviderCode());
        r.setEnvironment(e.getEnvironment());
        r.setStatus(e.getStatus());
        r.setIrn(e.getIrn());
        r.setAckNo(e.getAckNo());
        r.setAckDate(e.getAckDate());
        r.setSignedInvoice(e.getSignedInvoice());
        r.setSignedQrCode(e.getSignedQrCode());
        r.setAttemptCount(e.getAttemptCount());
        r.setLastErrorCode(e.getLastErrorCode());
        r.setLastErrorMessage(e.getLastErrorMessage());
        r.setCancelReasonCode(e.getCancelReasonCode());
        r.setCancelRemark(e.getCancelRemark());
        r.setCancelledAt(e.getCancelledAt());
        r.setSimulated(e.getEnvironment() == GstComplianceEnvironment.MOCK);
        r.setCreatedAt(e.getCreatedAt());
        r.setUpdatedAt(e.getUpdatedAt());
        return r;
    }

    private GstEInvoiceAttemptResponse toAttemptResponse(GstEInvoiceAttempt a) {
        GstEInvoiceAttemptResponse r = new GstEInvoiceAttemptResponse();
        r.setId(a.getId());
        r.setOperationType(a.getOperationType());
        r.setIdempotencyKey(a.getIdempotencyKey());
        r.setProviderCode(a.getProviderCode());
        r.setEnvironment(a.getEnvironment());
        r.setOutcome(a.getOutcome());
        r.setSimulated(a.isSimulated());
        r.setHttpStatus(a.getHttpStatus());
        r.setIrn(a.getIrn());
        r.setAckNo(a.getAckNo());
        r.setAckDate(a.getAckDate());
        r.setErrorCode(a.getErrorCode());
        r.setErrorMessage(a.getErrorMessage());
        r.setRedactedRequest(a.getRedactedRequest());
        r.setRedactedResponse(a.getRedactedResponse());
        r.setActorEmail(a.getActorEmail());
        r.setCreatedAt(a.getCreatedAt());
        return r;
    }
}
