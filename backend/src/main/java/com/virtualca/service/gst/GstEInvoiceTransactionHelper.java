package com.virtualca.service.gst;

import com.virtualca.dto.gst.GstEInvoiceCancelRequest;
import com.virtualca.dto.gst.GstEInvoiceGenerateRequest;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.Organization;
import com.virtualca.model.accounting.Customer;
import com.virtualca.model.gst.*;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.accounting.CustomerRepository;
import com.virtualca.repository.gst.*;
import com.virtualca.service.AuditLogService;
import com.virtualca.service.gst.compliance.GspSpiModels.GspAuthContext;
import com.virtualca.service.gst.compliance.GspSpiModels.GspOperationResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Isolates short database transactions (with PESSIMISTIC_WRITE locks) from external provider calls.
 * External provider calls are NEVER executed inside these transactions.
 */
@Service
public class GstEInvoiceTransactionHelper {

    public record PreparedOperation(
            boolean replay,
            GstEInvoice eInvoice,
            GstEInvoiceAttempt attempt,
            GstComplianceConfig config,
            GspAuthContext authContext,
            String payloadSummary
    ) {}

    private final GstEInvoiceRepository eInvoiceRepository;
    private final GstEInvoiceAttemptRepository attemptRepository;
    private final GstDocumentRepository documentRepository;
    private final GstDocumentLineRepository lineRepository;
    private final GstSettingsRepository settingsRepository;
    private final GstComplianceConfigRepository configRepository;
    private final GstComplianceApiLogRepository apiLogRepository;
    private final OrganizationRepository organizationRepository;
    private final CustomerRepository customerRepository;
    private final GstEInvoiceEligibilityValidator eligibilityValidator;
    private final CredentialEncryptionService encryptionService;
    private final AuditLogService auditLogService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private GstEwayBillRepository ewayBillRepository;

    public GstEInvoiceTransactionHelper(GstEInvoiceRepository eInvoiceRepository,
                                        GstEInvoiceAttemptRepository attemptRepository,
                                        GstDocumentRepository documentRepository,
                                        GstDocumentLineRepository lineRepository,
                                        GstSettingsRepository settingsRepository,
                                        GstComplianceConfigRepository configRepository,
                                        GstComplianceApiLogRepository apiLogRepository,
                                        OrganizationRepository organizationRepository,
                                        CustomerRepository customerRepository,
                                        GstEInvoiceEligibilityValidator eligibilityValidator,
                                        CredentialEncryptionService encryptionService,
                                        AuditLogService auditLogService) {
        this.eInvoiceRepository = eInvoiceRepository;
        this.attemptRepository = attemptRepository;
        this.documentRepository = documentRepository;
        this.lineRepository = lineRepository;
        this.settingsRepository = settingsRepository;
        this.configRepository = configRepository;
        this.apiLogRepository = apiLogRepository;
        this.organizationRepository = organizationRepository;
        this.customerRepository = customerRepository;
        this.eligibilityValidator = eligibilityValidator;
        this.encryptionService = encryptionService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public PreparedOperation prepareGeneration(UUID organizationId,
                                               UUID documentId,
                                               GstEInvoiceGenerateRequest request,
                                               UUID actorUserId,
                                               String actorEmail) {
        Organization org = organizationRepository.findById(organizationId)
                .filter(Organization::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found or inactive"));

        GstDocument doc = documentRepository.findByIdAndOrganizationIdForUpdate(documentId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST document not found"));

        GstEInvoice existing = eInvoiceRepository.findByOrganizationIdAndDocumentIdForUpdate(organizationId, documentId)
                .orElse(null);

        String idempotencyKey = (request != null && request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank())
                ? request.getIdempotencyKey().trim()
                : null;

        if (idempotencyKey != null) {
            Optional<GstEInvoiceAttempt> priorAttempt = attemptRepository
                    .findByOrganizationIdAndDocumentIdAndOperationTypeAndIdempotencyKey(
                            organizationId, documentId, GstComplianceOperationType.GENERATE_IRN, idempotencyKey);
            if (priorAttempt.isPresent() && existing != null) {
                return new PreparedOperation(true, existing, priorAttempt.get(), null, null, null);
            }
        }

        if (existing != null) {
            switch (existing.getStatus()) {
                case GENERATED -> throw new IllegalStateException("E-Invoice IRN has already been generated for this document");
                case PENDING, CANCEL_PENDING -> throw new IllegalStateException("An E-Invoice operation is already in progress for this document");
                case UNKNOWN -> throw new IllegalStateException(
                        "Previous E-Invoice generation outcome is UNKNOWN; run status-check reconciliation before retrying");
                case CANCELLED -> throw new IllegalStateException("Cannot generate IRN for a cancelled E-Invoice");
                case NOT_GENERATED, FAILED -> { /* eligible for generation */ }
            }
        }

        GstSettings settings = settingsRepository.findByOrganizationId(organizationId).orElse(null);
        GstComplianceConfig config = resolveComplianceConfig(organizationId, settings,
                request != null ? request.getComplianceConfigId() : null);

        List<GstDocumentLine> lines = lineRepository.findByDocumentIdOrderByLineNumberAsc(doc.getId());
        Customer customer = doc.getPartyId() != null
                ? customerRepository.findByIdAndOrganizationId(doc.getPartyId(), organizationId).orElse(null)
                : null;

        eligibilityValidator.validateForGeneration(org, settings, config, doc, lines, customer);

        GstEInvoice eInvoice = existing != null ? existing : new GstEInvoice();
        eInvoice.setOrganizationId(organizationId);
        eInvoice.setComplianceConfigId(config.getId());
        eInvoice.setDocumentId(doc.getId());
        eInvoice.setDocumentType(doc.getDocumentType());
        eInvoice.setDocumentNumber(doc.getDocumentNumber());
        eInvoice.setDocumentDate(doc.getDocumentDate());
        eInvoice.setSellerGstin(config.getGstin());
        eInvoice.setBuyerGstin(doc.getPartyGstin());
        eInvoice.setProviderCode(config.getProviderCode());
        eInvoice.setEnvironment(config.getEnvironment());
        eInvoice.setStatus(GstEInvoiceStatus.PENDING);
        eInvoice.setLastIdempotencyKey(idempotencyKey);
        eInvoice.setAttemptCount(eInvoice.getAttemptCount() + 1);
        eInvoice.setLastErrorCode(null);
        eInvoice.setLastErrorMessage(null);
        if (eInvoice.getCreatedBy() == null) {
            eInvoice.setCreatedBy(actorUserId);
        }
        eInvoice.setUpdatedBy(actorUserId);
        eInvoice = eInvoiceRepository.save(eInvoice);

        GstEInvoiceAttempt attempt = new GstEInvoiceAttempt();
        attempt.setOrganizationId(organizationId);
        attempt.setEInvoiceId(eInvoice.getId());
        attempt.setDocumentId(doc.getId());
        attempt.setOperationType(GstComplianceOperationType.GENERATE_IRN);
        attempt.setIdempotencyKey(idempotencyKey);
        attempt.setProviderCode(config.getProviderCode());
        attempt.setEnvironment(config.getEnvironment());
        attempt.setOutcome(GstEInvoiceAttemptOutcome.PENDING);
        attempt.setSimulated(config.getEnvironment() == GstComplianceEnvironment.MOCK);
        attempt.setActorUserId(actorUserId);
        attempt.setActorEmail(actorEmail);
        attempt = attemptRepository.save(attempt);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "E_INVOICE_GENERATION_REQUESTED",
                "Requested E-Invoice IRN generation for " + doc.getDocumentNumber()
                        + " (" + config.getEnvironment() + ", provider " + config.getProviderCode() + ")");

        String payloadSummary = "{\"documentId\":\"" + doc.getId() + "\",\"documentNumber\":\""
                + doc.getDocumentNumber() + "\",\"sellerGstin\":\"" + config.getGstin()
                + "\",\"grandTotal\":" + doc.getGrandTotal() + "}";

        return new PreparedOperation(false, eInvoice, attempt, config, buildAuthContext(config), payloadSummary);
    }

    @Transactional
    public GstEInvoice completeGeneration(UUID organizationId,
                                          UUID documentId,
                                          UUID attemptId,
                                          GspOperationResult result,
                                          UUID actorUserId,
                                          String actorEmail) {
        GstEInvoice eInvoice = eInvoiceRepository.findByOrganizationIdAndDocumentIdForUpdate(organizationId, documentId)
                .orElseThrow(() -> new ResourceNotFoundException("E-Invoice record not found"));
        GstEInvoiceAttempt attempt = attemptRepository.findById(attemptId)
                .filter(a -> a.getOrganizationId().equals(organizationId) && a.getDocumentId().equals(documentId))
                .orElseThrow(() -> new ResourceNotFoundException("E-Invoice attempt not found"));
        if (attempt.getOutcome() != GstEInvoiceAttemptOutcome.PENDING) {
            return eInvoice;
        }

        attempt.setHttpStatus(result.httpStatus());
        attempt.setSimulated(result.simulated());
        attempt.setErrorCode(result.errorCode());
        attempt.setErrorMessage(result.message());
        attempt.setRedactedRequest(result.redactedRequest());
        attempt.setRedactedResponse(result.redactedResponse());

        switch (result.outcome()) {
            case SUCCESS -> {
                Map<String, Object> meta = result.metadata() != null ? result.metadata() : Map.of();
                String irn = stringMeta(meta, "irn", result.referenceId());
                if (irn == null || irn.isBlank()) {
                    eInvoice.setStatus(GstEInvoiceStatus.FAILED);
                    eInvoice.setLastErrorCode("MALFORMED_PROVIDER_RESPONSE");
                    eInvoice.setLastErrorMessage("Provider returned SUCCESS without a valid IRN");
                    attempt.setOutcome(GstEInvoiceAttemptOutcome.FAILURE);
                    attempt.setErrorCode("MALFORMED_PROVIDER_RESPONSE");
                    attempt.setErrorMessage("Provider returned SUCCESS without a valid IRN");

                    auditLogService.logEvent(organizationId, actorUserId, actorEmail, "E_INVOICE_GENERATION_FAILED",
                            "E-Invoice generation failed for " + eInvoice.getDocumentNumber()
                                    + " (MALFORMED_PROVIDER_RESPONSE)");
                    break;
                }
                String ackNo = stringMeta(meta, "ackNo", null);
                OffsetDateTime ackDate = parseDateMeta(meta.get("ackDate"), result.timestamp());
                String signedInv = stringMeta(meta, "signedInvoice", null);
                String signedQr = stringMeta(meta, "signedQrCode", null);

                eInvoice.setStatus(GstEInvoiceStatus.GENERATED);
                eInvoice.setIrn(irn);
                eInvoice.setAckNo(ackNo);
                eInvoice.setAckDate(ackDate);
                eInvoice.setSignedInvoice(signedInv);
                eInvoice.setSignedQrCode(signedQr);
                eInvoice.setLastErrorCode(null);
                eInvoice.setLastErrorMessage(null);

                attempt.setOutcome(GstEInvoiceAttemptOutcome.SUCCESS);
                attempt.setIrn(irn);
                attempt.setAckNo(ackNo);
                attempt.setAckDate(ackDate);

                auditLogService.logEvent(organizationId, actorUserId, actorEmail, "E_INVOICE_GENERATED",
                        "Generated E-Invoice IRN " + irn + " for document " + eInvoice.getDocumentNumber());
            }
            case FAILURE -> {
                eInvoice.setStatus(GstEInvoiceStatus.FAILED);
                eInvoice.setLastErrorCode(result.errorCode());
                eInvoice.setLastErrorMessage(result.message());

                attempt.setOutcome(GstEInvoiceAttemptOutcome.FAILURE);

                auditLogService.logEvent(organizationId, actorUserId, actorEmail, "E_INVOICE_GENERATION_FAILED",
                        "E-Invoice generation failed for " + eInvoice.getDocumentNumber()
                                + " (" + result.errorCode() + ")");
            }
            case UNKNOWN -> {
                eInvoice.setStatus(GstEInvoiceStatus.UNKNOWN);
                eInvoice.setLastErrorCode(result.errorCode());
                eInvoice.setLastErrorMessage(result.message());

                attempt.setOutcome(GstEInvoiceAttemptOutcome.UNKNOWN);

                auditLogService.logEvent(organizationId, actorUserId, actorEmail, "E_INVOICE_OUTCOME_UNKNOWN",
                        "E-Invoice generation outcome UNKNOWN for " + eInvoice.getDocumentNumber()
                                + "; status reconciliation required");
            }
        }
        eInvoice.setUpdatedBy(actorUserId);
        attemptRepository.save(attempt);
        GstEInvoice saved = eInvoiceRepository.save(eInvoice);
        saveApiLog(organizationId, eInvoice.getSellerGstin(), documentId, eInvoice.getProviderCode(),
                eInvoice.getEnvironment(), GstComplianceOperationType.GENERATE_IRN, result, actorUserId, actorEmail);
        return saved;
    }

    @Transactional
    public PreparedOperation prepareStatusCheck(UUID organizationId,
                                                UUID documentId,
                                                UUID actorUserId,
                                                String actorEmail) {
        GstEInvoice eInvoice = eInvoiceRepository.findByOrganizationIdAndDocumentIdForUpdate(organizationId, documentId)
                .orElseThrow(() -> new ResourceNotFoundException("E-Invoice record not found for document"));

        if (eInvoice.getStatus() == GstEInvoiceStatus.NOT_GENERATED
                || eInvoice.getStatus() == GstEInvoiceStatus.PENDING
                || eInvoice.getStatus() == GstEInvoiceStatus.CANCEL_PENDING) {
            throw new IllegalStateException("Cannot check status while E-Invoice is in state " + eInvoice.getStatus());
        }

        GstComplianceConfig config = configRepository.findByIdAndOrganizationId(eInvoice.getComplianceConfigId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Compliance configuration not found"));
        if (config.getEnvironment() != GstComplianceEnvironment.MOCK) {
            throw new UnsupportedOperationException("Stage 12C supports MOCK environment only");
        }

        eInvoice.setAttemptCount(eInvoice.getAttemptCount() + 1);
        eInvoice.setUpdatedBy(actorUserId);
        eInvoice = eInvoiceRepository.save(eInvoice);

        GstEInvoiceAttempt attempt = new GstEInvoiceAttempt();
        attempt.setOrganizationId(organizationId);
        attempt.setEInvoiceId(eInvoice.getId());
        attempt.setDocumentId(documentId);
        attempt.setOperationType(GstComplianceOperationType.GET_IRN);
        attempt.setProviderCode(config.getProviderCode());
        attempt.setEnvironment(config.getEnvironment());
        attempt.setOutcome(GstEInvoiceAttemptOutcome.PENDING);
        attempt.setSimulated(config.getEnvironment() == GstComplianceEnvironment.MOCK);
        attempt.setActorUserId(actorUserId);
        attempt.setActorEmail(actorEmail);
        attempt = attemptRepository.save(attempt);

        String ref = (eInvoice.getIrn() != null && !eInvoice.getIrn().isBlank())
                ? eInvoice.getIrn()
                : eInvoice.getDocumentNumber();

        return new PreparedOperation(false, eInvoice, attempt, config, buildAuthContext(config), ref);
    }

    @Transactional
    public GstEInvoice completeStatusCheck(UUID organizationId,
                                           UUID documentId,
                                           UUID attemptId,
                                           GspOperationResult result,
                                           UUID actorUserId,
                                           String actorEmail) {
        GstEInvoice eInvoice = eInvoiceRepository.findByOrganizationIdAndDocumentIdForUpdate(organizationId, documentId)
                .orElseThrow(() -> new ResourceNotFoundException("E-Invoice record not found"));
        GstEInvoiceAttempt attempt = attemptRepository.findById(attemptId)
                .filter(a -> a.getOrganizationId().equals(organizationId) && a.getDocumentId().equals(documentId))
                .orElseThrow(() -> new ResourceNotFoundException("E-Invoice attempt not found"));
        if (attempt.getOutcome() != GstEInvoiceAttemptOutcome.PENDING) {
            return eInvoice;
        }

        attempt.setHttpStatus(result.httpStatus());
        attempt.setSimulated(result.simulated());
        attempt.setErrorCode(result.errorCode());
        attempt.setErrorMessage(result.message());
        attempt.setRedactedRequest(result.redactedRequest());
        attempt.setRedactedResponse(result.redactedResponse());

        if (result.outcome() == GstComplianceOutcome.SUCCESS) {
            Map<String, Object> meta = result.metadata() != null ? result.metadata() : Map.of();
            String remoteStatus = stringMeta(meta, "status", "ACTIVE");
            String irn = stringMeta(meta, "irn", result.referenceId());
            String ackNo = stringMeta(meta, "ackNo", eInvoice.getAckNo());
            OffsetDateTime ackDate = parseDateMeta(meta.get("ackDate"), eInvoice.getAckDate());

            attempt.setOutcome(GstEInvoiceAttemptOutcome.SUCCESS);
            attempt.setIrn(irn);
            attempt.setAckNo(ackNo);
            attempt.setAckDate(ackDate);

            // Reconcile UNKNOWN or confirm existing state without overwriting a valid IRN or CANCELLED state
            if (eInvoice.getStatus() == GstEInvoiceStatus.UNKNOWN) {
                if ("CANCELLED".equalsIgnoreCase(remoteStatus)) {
                    eInvoice.setStatus(GstEInvoiceStatus.CANCELLED);
                    if (eInvoice.getCancelledAt() == null) {
                        eInvoice.setCancelledAt(OffsetDateTime.now());
                    }
                    eInvoice.setLastErrorCode(null);
                    eInvoice.setLastErrorMessage(null);
                } else {
                    String resolvedIrn = (eInvoice.getIrn() != null && !eInvoice.getIrn().isBlank()) ? eInvoice.getIrn() : irn;
                    if (resolvedIrn == null || resolvedIrn.isBlank()) {
                        eInvoice.setLastErrorCode("MALFORMED_PROVIDER_RESPONSE");
                        eInvoice.setLastErrorMessage("Provider status check returned ACTIVE without an IRN");
                    } else {
                        eInvoice.setStatus(GstEInvoiceStatus.GENERATED);
                        if (eInvoice.getIrn() == null || eInvoice.getIrn().isBlank()) eInvoice.setIrn(resolvedIrn);
                        if (eInvoice.getAckNo() == null) eInvoice.setAckNo(ackNo);
                        if (eInvoice.getAckDate() == null) eInvoice.setAckDate(ackDate);
                        if (eInvoice.getSignedInvoice() == null) {
                            eInvoice.setSignedInvoice(stringMeta(meta, "signedInvoice", null));
                        }
                        if (eInvoice.getSignedQrCode() == null) {
                            eInvoice.setSignedQrCode(stringMeta(meta, "signedQrCode", null));
                        }
                        eInvoice.setLastErrorCode(null);
                        eInvoice.setLastErrorMessage(null);
                    }
                }
            } else if (eInvoice.getStatus() == GstEInvoiceStatus.GENERATED && "CANCELLED".equalsIgnoreCase(remoteStatus)) {
                eInvoice.setStatus(GstEInvoiceStatus.CANCELLED);
                if (eInvoice.getCancelledAt() == null) eInvoice.setCancelledAt(OffsetDateTime.now());
            }
        } else if (result.outcome() == GstComplianceOutcome.FAILURE) {
            attempt.setOutcome(GstEInvoiceAttemptOutcome.FAILURE);
            if (eInvoice.getStatus() == GstEInvoiceStatus.UNKNOWN) {
                if (eInvoice.getIrn() != null && !eInvoice.getIrn().isBlank()) {
                    // Preserve already-confirmed IRN instead of allowing duplicate regeneration
                    eInvoice.setStatus(GstEInvoiceStatus.GENERATED);
                } else {
                    eInvoice.setStatus(GstEInvoiceStatus.FAILED);
                }
                eInvoice.setLastErrorCode(result.errorCode());
                eInvoice.setLastErrorMessage(result.message());
            }
        } else {
            attempt.setOutcome(GstEInvoiceAttemptOutcome.UNKNOWN);
        }

        eInvoice.setUpdatedBy(actorUserId);
        attemptRepository.save(attempt);
        GstEInvoice saved = eInvoiceRepository.save(eInvoice);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "E_INVOICE_STATUS_CHECKED",
                "Checked E-Invoice status for " + eInvoice.getDocumentNumber() + " -> outcome " + result.outcome());
        saveApiLog(organizationId, eInvoice.getSellerGstin(), documentId, eInvoice.getProviderCode(),
                eInvoice.getEnvironment(), GstComplianceOperationType.GET_IRN, result, actorUserId, actorEmail);
        return saved;
    }

    @Transactional
    public PreparedOperation prepareCancellation(UUID organizationId,
                                                 UUID documentId,
                                                 GstEInvoiceCancelRequest request,
                                                 UUID actorUserId,
                                                 String actorEmail) {
        GstDocument doc = documentRepository.findByIdAndOrganizationIdForUpdate(documentId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST document not found"));

        if (doc.getStatus() != GstDocumentStatus.POSTED || doc.getReversedByDocumentId() != null) {
            throw new IllegalStateException("Associated GST document is not in a cancellable E-Invoice state");
        }

        GstEInvoice eInvoice = eInvoiceRepository.findByOrganizationIdAndDocumentIdForUpdate(organizationId, documentId)
                .orElseThrow(() -> new ResourceNotFoundException("E-Invoice record not found for document"));

        String idempotencyKey = (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank())
                ? request.getIdempotencyKey().trim()
                : null;

        if (idempotencyKey != null) {
            Optional<GstEInvoiceAttempt> priorAttempt = attemptRepository
                    .findByOrganizationIdAndDocumentIdAndOperationTypeAndIdempotencyKey(
                            organizationId, documentId, GstComplianceOperationType.CANCEL_IRN, idempotencyKey);
            if (priorAttempt.isPresent()) {
                return new PreparedOperation(true, eInvoice, priorAttempt.get(), null, null, null);
            }
        }

        if (eInvoice.getStatus() == GstEInvoiceStatus.CANCELLED) {
            throw new IllegalStateException("E-Invoice IRN has already been cancelled");
        }
        if (eInvoice.getStatus() != GstEInvoiceStatus.GENERATED) {
            throw new IllegalStateException(
                    "Only GENERATED E-Invoices can be cancelled (current status: " + eInvoice.getStatus() + ")");
        }
        if (eInvoice.getIrn() == null || eInvoice.getIrn().isBlank()) {
            throw new IllegalStateException("E-Invoice has no IRN to cancel");
        }
        if (ewayBillRepository != null
                && ewayBillRepository.existsByOrganizationIdAndDocumentIdAndStatusIn(
                        organizationId,
                        documentId,
                        List.of(GstEwayBillStatus.PENDING, GstEwayBillStatus.GENERATED,
                                GstEwayBillStatus.ACTIVE, GstEwayBillStatus.UPDATE_PENDING,
                                GstEwayBillStatus.EXTENSION_PENDING, GstEwayBillStatus.CANCEL_PENDING,
                                GstEwayBillStatus.UNKNOWN))) {
            throw new IllegalStateException(
                    "Cannot cancel E-Invoice IRN while an active or pending E-Way Bill exists; cancel the E-Way Bill first");
        }

        eligibilityValidator.validateCancellationWindow(eInvoice);

        GstComplianceConfig config = configRepository.findByIdAndOrganizationId(eInvoice.getComplianceConfigId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Compliance configuration not found"));
        if (config.getEnvironment() != GstComplianceEnvironment.MOCK) {
            throw new UnsupportedOperationException("Stage 12C supports MOCK environment only");
        }

        eInvoice.setStatus(GstEInvoiceStatus.CANCEL_PENDING);
        eInvoice.setCancelReasonCode(request.getCancelReasonCode().trim());
        eInvoice.setCancelRemark(request.getCancelRemark().trim());
        eInvoice.setLastIdempotencyKey(idempotencyKey);
        eInvoice.setAttemptCount(eInvoice.getAttemptCount() + 1);
        eInvoice.setUpdatedBy(actorUserId);
        eInvoice = eInvoiceRepository.save(eInvoice);

        GstEInvoiceAttempt attempt = new GstEInvoiceAttempt();
        attempt.setOrganizationId(organizationId);
        attempt.setEInvoiceId(eInvoice.getId());
        attempt.setDocumentId(documentId);
        attempt.setOperationType(GstComplianceOperationType.CANCEL_IRN);
        attempt.setIdempotencyKey(idempotencyKey);
        attempt.setProviderCode(config.getProviderCode());
        attempt.setEnvironment(config.getEnvironment());
        attempt.setOutcome(GstEInvoiceAttemptOutcome.PENDING);
        attempt.setSimulated(config.getEnvironment() == GstComplianceEnvironment.MOCK);
        attempt.setIrn(eInvoice.getIrn());
        attempt.setActorUserId(actorUserId);
        attempt.setActorEmail(actorEmail);
        attempt = attemptRepository.save(attempt);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "E_INVOICE_CANCELLATION_REQUESTED",
                "Requested cancellation of E-Invoice IRN " + eInvoice.getIrn()
                        + " for document " + eInvoice.getDocumentNumber());

        return new PreparedOperation(false, eInvoice, attempt, config, buildAuthContext(config), eInvoice.getIrn());
    }

    @Transactional
    public GstEInvoice completeCancellation(UUID organizationId,
                                            UUID documentId,
                                            UUID attemptId,
                                            GspOperationResult result,
                                            UUID actorUserId,
                                            String actorEmail) {
        GstEInvoice eInvoice = eInvoiceRepository.findByOrganizationIdAndDocumentIdForUpdate(organizationId, documentId)
                .orElseThrow(() -> new ResourceNotFoundException("E-Invoice record not found"));
        GstEInvoiceAttempt attempt = attemptRepository.findById(attemptId)
                .filter(a -> a.getOrganizationId().equals(organizationId) && a.getDocumentId().equals(documentId))
                .orElseThrow(() -> new ResourceNotFoundException("E-Invoice attempt not found"));
        if (attempt.getOutcome() != GstEInvoiceAttemptOutcome.PENDING) {
            return eInvoice;
        }

        attempt.setHttpStatus(result.httpStatus());
        attempt.setSimulated(result.simulated());
        attempt.setErrorCode(result.errorCode());
        attempt.setErrorMessage(result.message());
        attempt.setRedactedRequest(result.redactedRequest());
        attempt.setRedactedResponse(result.redactedResponse());

        switch (result.outcome()) {
            case SUCCESS -> {
                eInvoice.setStatus(GstEInvoiceStatus.CANCELLED);
                eInvoice.setCancelledAt(result.timestamp() != null ? result.timestamp() : OffsetDateTime.now());
                eInvoice.setLastErrorCode(null);
                eInvoice.setLastErrorMessage(null);
                attempt.setOutcome(GstEInvoiceAttemptOutcome.SUCCESS);

                auditLogService.logEvent(organizationId, actorUserId, actorEmail, "E_INVOICE_CANCELLED",
                        "Cancelled E-Invoice IRN " + eInvoice.getIrn() + " for document " + eInvoice.getDocumentNumber());
            }
            case FAILURE -> {
                // Cancellation failed: IRN remains active (GENERATED)
                eInvoice.setStatus(GstEInvoiceStatus.GENERATED);
                eInvoice.setLastErrorCode(result.errorCode());
                eInvoice.setLastErrorMessage(result.message());
                attempt.setOutcome(GstEInvoiceAttemptOutcome.FAILURE);

                auditLogService.logEvent(organizationId, actorUserId, actorEmail, "E_INVOICE_CANCELLATION_FAILED",
                        "E-Invoice cancellation failed for IRN " + eInvoice.getIrn()
                                + " (" + result.errorCode() + ")");
            }
            case UNKNOWN -> {
                eInvoice.setStatus(GstEInvoiceStatus.UNKNOWN);
                eInvoice.setLastErrorCode(result.errorCode());
                eInvoice.setLastErrorMessage(result.message());
                attempt.setOutcome(GstEInvoiceAttemptOutcome.UNKNOWN);

                auditLogService.logEvent(organizationId, actorUserId, actorEmail, "E_INVOICE_OUTCOME_UNKNOWN",
                        "E-Invoice cancellation outcome UNKNOWN for IRN " + eInvoice.getIrn()
                                + "; status reconciliation required");
            }
        }

        eInvoice.setUpdatedBy(actorUserId);
        attemptRepository.save(attempt);
        GstEInvoice saved = eInvoiceRepository.save(eInvoice);
        saveApiLog(organizationId, eInvoice.getSellerGstin(), documentId, eInvoice.getProviderCode(),
                eInvoice.getEnvironment(), GstComplianceOperationType.CANCEL_IRN, result, actorUserId, actorEmail);
        return saved;
    }

    private GstComplianceConfig resolveComplianceConfig(UUID organizationId, GstSettings settings, UUID requestedConfigId) {
        if (requestedConfigId != null) {
            return configRepository.findByIdAndOrganizationId(requestedConfigId, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("GST compliance configuration not found"));
        }
        if (settings == null || settings.getGstin() == null) {
            throw new IllegalStateException("Organization GST settings must be configured before E-Invoice generation");
        }
        String sellerGstin = GstinValidator.validateAndNormalize(settings.getGstin());
        return configRepository.findByOrganizationIdAndGstinAndEnvironment(
                        organizationId, sellerGstin, GstComplianceEnvironment.MOCK)
                .orElseThrow(() -> new IllegalStateException(
                        "No MOCK GST compliance configuration found for seller GSTIN " + sellerGstin));
    }

    private GspAuthContext buildAuthContext(GstComplianceConfig config) {
        return new GspAuthContext(
                config.getOrganizationId(),
                config.getGstin(),
                config.getEnvironment(),
                config.getProviderCode(),
                config.getClientId(),
                decryptIfPresent(config.getClientSecretEnc()),
                decryptIfPresent(config.getApiUsernameEnc()),
                decryptIfPresent(config.getApiPasswordEnc())
        );
    }

    private String decryptIfPresent(String enc) {
        return (enc == null || enc.isBlank()) ? null : encryptionService.decrypt(enc);
    }

    private void saveApiLog(UUID orgId, String gstin, UUID docId, String providerCode,
                            GstComplianceEnvironment env, GstComplianceOperationType opType,
                            GspOperationResult result, UUID actorUserId, String actorEmail) {
        GstComplianceApiLog log = new GstComplianceApiLog();
        log.setOrganizationId(orgId);
        log.setGstin(gstin);
        log.setDocumentId(docId);
        log.setProviderCode(providerCode);
        log.setEnvironment(env);
        log.setOperationType(opType);
        log.setOutcome(result.outcome());
        log.setHttpStatus(result.httpStatus());
        log.setErrorCode(result.errorCode());
        log.setErrorMessage(result.message());
        log.setRedactedRequest(result.redactedRequest());
        log.setRedactedResponse(result.redactedResponse());
        log.setAttemptedAt(result.timestamp() != null ? result.timestamp() : OffsetDateTime.now());
        log.setActorUserId(actorUserId);
        log.setActorEmail(actorEmail);
        apiLogRepository.save(log);
    }

    private static String stringMeta(Map<String, Object> meta, String key, String fallback) {
        Object val = meta.get(key);
        return val != null ? val.toString() : fallback;
    }

    private static OffsetDateTime parseDateMeta(Object raw, OffsetDateTime fallback) {
        if (raw == null) return fallback;
        try {
            return OffsetDateTime.parse(raw.toString());
        } catch (RuntimeException ex) {
            return fallback;
        }
    }
}
