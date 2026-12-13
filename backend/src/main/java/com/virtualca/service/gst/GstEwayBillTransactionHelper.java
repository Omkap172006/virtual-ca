package com.virtualca.service.gst;

import com.virtualca.dto.gst.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.Organization;
import com.virtualca.model.accounting.Customer;
import com.virtualca.model.accounting.Supplier;
import com.virtualca.model.gst.*;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.accounting.CustomerRepository;
import com.virtualca.repository.accounting.SupplierRepository;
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
 * Isolates short database transactions (with PESSIMISTIC_WRITE locks) from external provider calls
 * for E-Way Bill generation, updates, extensions, status checks, and cancellations.
 */
@Service
public class GstEwayBillTransactionHelper {

    public record PreparedEwbOp(
            boolean replay,
            GstEwayBill ewb,
            GstEwayBillAttempt attempt,
            GstComplianceConfig config,
            GspAuthContext authContext,
            String irn,
            String payloadSummary
    ) {}

    private final GstEwayBillRepository ewbRepository;
    private final GstEwayBillAttemptRepository attemptRepository;
    private final GstDocumentRepository documentRepository;
    private final GstDocumentLineRepository lineRepository;
    private final GstEInvoiceRepository eInvoiceRepository;
    private final GstSettingsRepository settingsRepository;
    private final GstComplianceConfigRepository configRepository;
    private final GstComplianceApiLogRepository apiLogRepository;
    private final OrganizationRepository organizationRepository;
    private final CustomerRepository customerRepository;
    private final SupplierRepository supplierRepository;
    private final GstEwayBillValidator validator;
    private final CredentialEncryptionService encryptionService;
    private final AuditLogService auditLogService;

    public GstEwayBillTransactionHelper(GstEwayBillRepository ewbRepository,
                                        GstEwayBillAttemptRepository attemptRepository,
                                        GstDocumentRepository documentRepository,
                                        GstDocumentLineRepository lineRepository,
                                        GstEInvoiceRepository eInvoiceRepository,
                                        GstSettingsRepository settingsRepository,
                                        GstComplianceConfigRepository configRepository,
                                        GstComplianceApiLogRepository apiLogRepository,
                                        OrganizationRepository organizationRepository,
                                        CustomerRepository customerRepository,
                                        SupplierRepository supplierRepository,
                                        GstEwayBillValidator validator,
                                        CredentialEncryptionService encryptionService,
                                        AuditLogService auditLogService) {
        this.ewbRepository = ewbRepository;
        this.attemptRepository = attemptRepository;
        this.documentRepository = documentRepository;
        this.lineRepository = lineRepository;
        this.eInvoiceRepository = eInvoiceRepository;
        this.settingsRepository = settingsRepository;
        this.configRepository = configRepository;
        this.apiLogRepository = apiLogRepository;
        this.organizationRepository = organizationRepository;
        this.customerRepository = customerRepository;
        this.supplierRepository = supplierRepository;
        this.validator = validator;
        this.encryptionService = encryptionService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public PreparedEwbOp prepareGeneration(UUID organizationId,
                                           UUID documentId,
                                           boolean byIrn,
                                           GstEwayBillGenerateRequest req,
                                           UUID actorUserId,
                                           String actorEmail) {
        Organization org = organizationRepository.findById(organizationId)
                .filter(Organization::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found or inactive"));

        GstDocument doc = documentRepository.findByIdAndOrganizationIdForUpdate(documentId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST document not found"));

        GstEwayBill existing = ewbRepository.findByOrganizationIdAndDocumentIdForUpdate(organizationId, documentId)
                .orElse(null);

        GstEwayBillOperationType opType = byIrn ? GstEwayBillOperationType.GENERATE_EWB_BY_IRN : GstEwayBillOperationType.GENERATE_EWB;
        String idempotencyKey = trimToNull(req.getIdempotencyKey());
        if (idempotencyKey != null) {
            Optional<GstEwayBillAttempt> prior = attemptRepository
                    .findByOrganizationIdAndDocumentIdAndOperationTypeAndIdempotencyKey(
                            organizationId, documentId, opType, idempotencyKey);
            if (prior.isPresent() && existing != null) {
                return new PreparedEwbOp(true, existing, prior.get(), null, null, null, null);
            }
        }

        if (existing != null) {
            switch (existing.getStatus()) {
                case GENERATED, ACTIVE, EXPIRED -> throw new IllegalStateException(
                        "An E-Way Bill already exists for this document (status: " + existing.getStatus() + ")");
                case PENDING, UPDATE_PENDING, EXTENSION_PENDING, CANCEL_PENDING -> throw new IllegalStateException(
                        "An E-Way Bill operation is already in progress for this document");
                case UNKNOWN -> throw new IllegalStateException(
                        "Previous E-Way Bill outcome is UNKNOWN; run status-check reconciliation first");
                case CANCELLED -> throw new IllegalStateException(
                        "Cannot regenerate E-Way Bill for a cancelled E-Way Bill record");
                case NOT_GENERATED, FAILED -> { /* eligible */ }
            }
        }

        GstSettings settings = settingsRepository.findByOrganizationId(organizationId).orElse(null);
        GstComplianceConfig config = resolveComplianceConfig(organizationId, settings, req.getComplianceConfigId());
        List<GstDocumentLine> lines = lineRepository.findByDocumentIdOrderByLineNumberAsc(doc.getId());
        validator.validateDocumentAndConfig(org, settings, config, doc, lines);

        String irn = null;
        UUID eInvoiceId = null;
        if (byIrn) {
            GstEInvoice eInvoice = eInvoiceRepository.findByOrganizationIdAndDocumentId(organizationId, documentId)
                    .orElse(null);
            validator.validateByIrnPrerequisite(eInvoice, doc);
            irn = eInvoice.getIrn();
            eInvoiceId = eInvoice.getId();
        }

        AddressSnapshot addr = resolveAddresses(organizationId, org, settings, doc, req);
        validator.validatePartAAndPartB(addr.fromPincode, addr.dispatchStateCode, addr.toPincode, addr.shipToStateCode, req);

        GstEwayBill ewb = existing != null ? existing : new GstEwayBill();
        ewb.setOrganizationId(organizationId);
        ewb.setComplianceConfigId(config.getId());
        ewb.setDocumentId(doc.getId());
        ewb.setEInvoiceId(eInvoiceId);
        ewb.setDocumentNumber(doc.getDocumentNumber());
        ewb.setDocumentType(doc.getDocumentType());
        ewb.setDocumentDate(doc.getDocumentDate());
        ewb.setSupplyType(doc.getSupplyType());
        ewb.setTransactionType(req.getTransactionType() != null ? req.getTransactionType() : GstEwayBillTransactionType.REGULAR);
        ewb.setFromGstin(addr.fromGstin);
        ewb.setToGstin(addr.toGstin);
        ewb.setDispatchFromAddress(addr.dispatchAddress);
        ewb.setDispatchFromCity(addr.dispatchCity);
        ewb.setFromPincode(addr.fromPincode);
        ewb.setDispatchFromStateCode(addr.dispatchStateCode);
        ewb.setShipToAddress(addr.shipToAddress);
        ewb.setShipToCity(addr.shipToCity);
        ewb.setToPincode(addr.toPincode);
        ewb.setShipToStateCode(addr.shipToStateCode);
        ewb.setDistanceKm(req.getDistanceKm());
        ewb.setTransMode(req.getTransMode());
        ewb.setTransporterId(req.getTransporterId() != null && !req.getTransporterId().isBlank()
                ? GstinValidator.validateAndNormalize(req.getTransporterId()) : null);
        ewb.setTransporterName(trimToNull(req.getTransporterName()));
        ewb.setTransDocNo(trimToNull(req.getTransDocNo()));
        ewb.setTransDocDate(req.getTransDocDate());
        ewb.setVehicleNo(GstEwayBillValidator.normalizeVehicleNo(req.getVehicleNo()));
        ewb.setVehicleType(req.getVehicleType() != null ? req.getVehicleType() : GstEwayBillVehicleType.REGULAR);
        ewb.setProviderCode(config.getProviderCode());
        ewb.setEnvironment(config.getEnvironment());
        ewb.setStatus(GstEwayBillStatus.PENDING);
        ewb.setLastIdempotencyKey(idempotencyKey);
        ewb.setAttemptCount(ewb.getAttemptCount() + 1);
        ewb.setLastErrorCode(null);
        ewb.setLastErrorMessage(null);
        if (ewb.getCreatedBy() == null) ewb.setCreatedBy(actorUserId);
        ewb.setUpdatedBy(actorUserId);
        ewb = ewbRepository.save(ewb);

        GstEwayBillAttempt attempt = createAttempt(organizationId, ewb, doc.getId(), opType, idempotencyKey, config, actorUserId, actorEmail);
        attempt.setNewVehicleNo(ewb.getVehicleNo());
        attempt.setNewTransporterId(ewb.getTransporterId());
        attempt = attemptRepository.save(attempt);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EWAY_BILL_GENERATION_REQUESTED",
                "Requested E-Way Bill generation (" + (byIrn ? "by IRN" : "standalone") + ") for "
                        + doc.getDocumentNumber());

        String payloadSummary = "{\"documentNumber\":\"" + doc.getDocumentNumber()
                + "\",\"fromPin\":\"" + addr.fromPincode + "\",\"toPin\":\"" + addr.toPincode
                + "\",\"distanceKm\":" + req.getDistanceKm() + "}";
        return new PreparedEwbOp(false, ewb, attempt, config, buildAuthContext(config), irn, payloadSummary);
    }

    @Transactional
    public GstEwayBill completeGeneration(UUID organizationId,
                                          UUID documentId,
                                          UUID attemptId,
                                          boolean byIrn,
                                          GspOperationResult result,
                                          UUID actorUserId,
                                          String actorEmail) {
        GstEwayBill ewb = ewbRepository.findByOrganizationIdAndDocumentIdForUpdate(organizationId, documentId)
                .orElseThrow(() -> new ResourceNotFoundException("E-Way Bill record not found"));
        GstEwayBillAttempt attempt = loadPendingAttempt(organizationId, documentId, attemptId);
        if (attempt == null) {
            return ewb;
        }

        applyAttemptResult(attempt, result);

        switch (result.outcome()) {
            case SUCCESS -> {
                Map<String, Object> meta = result.metadata() != null ? result.metadata() : Map.of();
                String ewbNo = stringMeta(meta, "ewbNo", result.referenceId());
                if (ewbNo == null || ewbNo.isBlank()) {
                    ewb.setStatus(GstEwayBillStatus.FAILED);
                    ewb.setLastErrorCode("MALFORMED_PROVIDER_RESPONSE");
                    ewb.setLastErrorMessage("Provider returned SUCCESS without a valid E-Way Bill number");
                    attempt.setOutcome(GstEInvoiceAttemptOutcome.FAILURE);
                    attempt.setErrorCode("MALFORMED_PROVIDER_RESPONSE");
                    attempt.setErrorMessage("Provider returned SUCCESS without a valid E-Way Bill number");

                    auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EWAY_BILL_GENERATION_FAILED",
                            "E-Way Bill generation failed for " + ewb.getDocumentNumber()
                                    + " (MALFORMED_PROVIDER_RESPONSE)");
                    break;
                }
                OffsetDateTime genAt = parseDateMeta(meta.get("ewbDate"), result.timestamp() != null ? result.timestamp() : OffsetDateTime.now());
                OffsetDateTime validUpto = parseDateMeta(meta.get("validUpto"), null);

                ewb.setEwbNo(ewbNo);
                ewb.setGeneratedAt(genAt);
                ewb.setValidFrom(genAt);
                ewb.setValidUntil(validUpto);
                ewb.setEstimatedValidUntil(validator.estimateValidUntil(genAt, ewb.getDistanceKm(), ewb.getVehicleType()));
                ewb.setStatus(hasPartB(ewb) ? GstEwayBillStatus.ACTIVE : GstEwayBillStatus.GENERATED);
                ewb.setLastErrorCode(null);
                ewb.setLastErrorMessage(null);

                attempt.setOutcome(GstEInvoiceAttemptOutcome.SUCCESS);
                attempt.setEwbNo(ewbNo);
                attempt.setNewValidUntil(validUpto);

                auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EWAY_BILL_GENERATED",
                        "Generated E-Way Bill " + ewbNo + " for document " + ewb.getDocumentNumber());
            }
            case FAILURE -> {
                ewb.setStatus(GstEwayBillStatus.FAILED);
                ewb.setLastErrorCode(result.errorCode());
                ewb.setLastErrorMessage(result.message());
                attempt.setOutcome(GstEInvoiceAttemptOutcome.FAILURE);

                auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EWAY_BILL_GENERATION_FAILED",
                        "E-Way Bill generation failed for " + ewb.getDocumentNumber() + " (" + result.errorCode() + ")");
            }
            case UNKNOWN -> {
                ewb.setStatus(GstEwayBillStatus.UNKNOWN);
                ewb.setLastErrorCode(result.errorCode());
                ewb.setLastErrorMessage(result.message());
                attempt.setOutcome(GstEInvoiceAttemptOutcome.UNKNOWN);

                auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EWAY_BILL_OUTCOME_UNKNOWN",
                        "E-Way Bill generation outcome UNKNOWN for " + ewb.getDocumentNumber());
            }
        }

        ewb.setUpdatedBy(actorUserId);
        attemptRepository.save(attempt);
        GstEwayBill saved = ewbRepository.save(ewb);
        saveApiLog(organizationId, ewb.getFromGstin() != null ? ewb.getFromGstin() : ewb.getToGstin(),
                documentId, ewb.getProviderCode(), ewb.getEnvironment(),
                byIrn ? GstComplianceOperationType.GENERATE_EWB_BY_IRN : GstComplianceOperationType.GENERATE_EWB,
                result, actorUserId, actorEmail);
        return saved;
    }

    @Transactional
    public PreparedEwbOp prepareVehicleUpdate(UUID organizationId,
                                              UUID documentId,
                                              GstEwayBillVehicleUpdateRequest req,
                                              UUID actorUserId,
                                              String actorEmail) {
        GstEwayBill ewb = ewbRepository.findByOrganizationIdAndDocumentIdForUpdate(organizationId, documentId)
                .orElseThrow(() -> new ResourceNotFoundException("E-Way Bill not found for document"));

        String idempotencyKey = trimToNull(req.getIdempotencyKey());
        if (idempotencyKey != null) {
            Optional<GstEwayBillAttempt> prior = attemptRepository
                    .findByOrganizationIdAndDocumentIdAndOperationTypeAndIdempotencyKey(
                            organizationId, documentId, GstEwayBillOperationType.UPDATE_VEHICLE, idempotencyKey);
            if (prior.isPresent()) {
                return new PreparedEwbOp(true, ewb, prior.get(), null, null, null, null);
            }
        }

        validator.validateVehicleUpdate(ewb, req);
        GstComplianceConfig config = getMockConfig(organizationId, ewb.getComplianceConfigId());

        String normalizedVeh = GstEwayBillValidator.normalizeVehicleNo(req.getVehicleNo());
        GstEwayBillAttempt attempt = createAttempt(organizationId, ewb, documentId,
                GstEwayBillOperationType.UPDATE_VEHICLE, idempotencyKey, config, actorUserId, actorEmail);
        attempt.setEwbNo(ewb.getEwbNo());
        attempt.setPreviousVehicleNo(ewb.getVehicleNo());
        attempt.setNewVehicleNo(normalizedVeh);
        attempt = attemptRepository.save(attempt);

        ewb.setStatus(GstEwayBillStatus.UPDATE_PENDING);
        ewb.setLastIdempotencyKey(idempotencyKey);
        ewb.setAttemptCount(ewb.getAttemptCount() + 1);
        ewb.setUpdatedBy(actorUserId);
        ewb = ewbRepository.save(ewb);

        return new PreparedEwbOp(false, ewb, attempt, config, buildAuthContext(config), null, normalizedVeh);
    }

    @Transactional
    public GstEwayBill completeVehicleUpdate(UUID organizationId,
                                             UUID documentId,
                                             UUID attemptId,
                                             GstEwayBillVehicleUpdateRequest req,
                                             GspOperationResult result,
                                             UUID actorUserId,
                                             String actorEmail) {
        GstEwayBill ewb = ewbRepository.findByOrganizationIdAndDocumentIdForUpdate(organizationId, documentId)
                .orElseThrow(() -> new ResourceNotFoundException("E-Way Bill not found"));
        GstEwayBillAttempt attempt = loadPendingAttempt(organizationId, documentId, attemptId);
        if (attempt == null) {
            return ewb;
        }
        applyAttemptResult(attempt, result);

        if (result.outcome() == GstComplianceOutcome.SUCCESS) {
            ewb.setTransMode(req.getTransMode());
            ewb.setVehicleNo(GstEwayBillValidator.normalizeVehicleNo(req.getVehicleNo()));
            if (req.getVehicleType() != null) ewb.setVehicleType(req.getVehicleType());
            if (req.getTransDocNo() != null) ewb.setTransDocNo(trimToNull(req.getTransDocNo()));
            if (req.getTransDocDate() != null) ewb.setTransDocDate(req.getTransDocDate());
            ewb.setStatus(GstEwayBillStatus.ACTIVE);
            ewb.setLastErrorCode(null);
            ewb.setLastErrorMessage(null);
            attempt.setOutcome(GstEInvoiceAttemptOutcome.SUCCESS);

            auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EWAY_BILL_VEHICLE_UPDATED",
                    "Updated vehicle to " + ewb.getVehicleNo() + " on E-Way Bill " + ewb.getEwbNo());
        } else if (result.outcome() == GstComplianceOutcome.FAILURE) {
            ewb.setStatus(hasPartB(ewb) ? GstEwayBillStatus.ACTIVE : GstEwayBillStatus.GENERATED);
            ewb.setLastErrorCode(result.errorCode());
            ewb.setLastErrorMessage(result.message());
            attempt.setOutcome(GstEInvoiceAttemptOutcome.FAILURE);
        } else {
            ewb.setStatus(GstEwayBillStatus.UNKNOWN);
            ewb.setLastErrorCode(result.errorCode());
            ewb.setLastErrorMessage(result.message());
            attempt.setOutcome(GstEInvoiceAttemptOutcome.UNKNOWN);
            auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EWAY_BILL_OUTCOME_UNKNOWN",
                    "Vehicle update outcome UNKNOWN for E-Way Bill " + ewb.getEwbNo());
        }

        ewb.setUpdatedBy(actorUserId);
        attemptRepository.save(attempt);
        GstEwayBill saved = ewbRepository.save(ewb);
        saveApiLog(organizationId, ewb.getFromGstin() != null ? ewb.getFromGstin() : ewb.getToGstin(),
                documentId, ewb.getProviderCode(), ewb.getEnvironment(), GstComplianceOperationType.UPDATE_EWB_VEHICLE,
                result, actorUserId, actorEmail);
        return saved;
    }

    @Transactional
    public PreparedEwbOp prepareTransporterUpdate(UUID organizationId,
                                                  UUID documentId,
                                                  GstEwayBillTransporterUpdateRequest req,
                                                  UUID actorUserId,
                                                  String actorEmail) {
        GstEwayBill ewb = ewbRepository.findByOrganizationIdAndDocumentIdForUpdate(organizationId, documentId)
                .orElseThrow(() -> new ResourceNotFoundException("E-Way Bill not found for document"));

        String idempotencyKey = trimToNull(req.getIdempotencyKey());
        if (idempotencyKey != null) {
            Optional<GstEwayBillAttempt> prior = attemptRepository
                    .findByOrganizationIdAndDocumentIdAndOperationTypeAndIdempotencyKey(
                            organizationId, documentId, GstEwayBillOperationType.UPDATE_TRANSPORTER, idempotencyKey);
            if (prior.isPresent()) {
                return new PreparedEwbOp(true, ewb, prior.get(), null, null, null, null);
            }
        }

        validator.validateTransporterUpdate(ewb, req.getTransporterId());
        String normalizedTransporter = GstinValidator.validateAndNormalize(req.getTransporterId());
        GstComplianceConfig config = getMockConfig(organizationId, ewb.getComplianceConfigId());

        GstEwayBillAttempt attempt = createAttempt(organizationId, ewb, documentId,
                GstEwayBillOperationType.UPDATE_TRANSPORTER, idempotencyKey, config, actorUserId, actorEmail);
        attempt.setEwbNo(ewb.getEwbNo());
        attempt.setPreviousTransporterId(ewb.getTransporterId());
        attempt.setNewTransporterId(normalizedTransporter);
        attempt = attemptRepository.save(attempt);

        ewb.setStatus(GstEwayBillStatus.UPDATE_PENDING);
        ewb.setLastIdempotencyKey(idempotencyKey);
        ewb.setAttemptCount(ewb.getAttemptCount() + 1);
        ewb.setUpdatedBy(actorUserId);
        ewb = ewbRepository.save(ewb);

        return new PreparedEwbOp(false, ewb, attempt, config, buildAuthContext(config), null, normalizedTransporter);
    }

    @Transactional
    public GstEwayBill completeTransporterUpdate(UUID organizationId,
                                                 UUID documentId,
                                                 UUID attemptId,
                                                 GstEwayBillTransporterUpdateRequest req,
                                                 GspOperationResult result,
                                                 UUID actorUserId,
                                                 String actorEmail) {
        GstEwayBill ewb = ewbRepository.findByOrganizationIdAndDocumentIdForUpdate(organizationId, documentId)
                .orElseThrow(() -> new ResourceNotFoundException("E-Way Bill not found"));
        GstEwayBillAttempt attempt = loadPendingAttempt(organizationId, documentId, attemptId);
        if (attempt == null) {
            return ewb;
        }
        applyAttemptResult(attempt, result);

        if (result.outcome() == GstComplianceOutcome.SUCCESS) {
            ewb.setTransporterId(GstinValidator.validateAndNormalize(req.getTransporterId()));
            if (req.getTransporterName() != null) ewb.setTransporterName(trimToNull(req.getTransporterName()));
            ewb.setStatus(hasPartB(ewb) ? GstEwayBillStatus.ACTIVE : GstEwayBillStatus.GENERATED);
            ewb.setLastErrorCode(null);
            ewb.setLastErrorMessage(null);
            attempt.setOutcome(GstEInvoiceAttemptOutcome.SUCCESS);

            auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EWAY_BILL_TRANSPORTER_UPDATED",
                    "Updated transporter to " + ewb.getTransporterId() + " on E-Way Bill " + ewb.getEwbNo());
        } else if (result.outcome() == GstComplianceOutcome.FAILURE) {
            ewb.setStatus(hasPartB(ewb) ? GstEwayBillStatus.ACTIVE : GstEwayBillStatus.GENERATED);
            ewb.setLastErrorCode(result.errorCode());
            ewb.setLastErrorMessage(result.message());
            attempt.setOutcome(GstEInvoiceAttemptOutcome.FAILURE);
        } else {
            ewb.setStatus(GstEwayBillStatus.UNKNOWN);
            ewb.setLastErrorCode(result.errorCode());
            ewb.setLastErrorMessage(result.message());
            attempt.setOutcome(GstEInvoiceAttemptOutcome.UNKNOWN);
        }

        ewb.setUpdatedBy(actorUserId);
        attemptRepository.save(attempt);
        GstEwayBill saved = ewbRepository.save(ewb);
        saveApiLog(organizationId, ewb.getFromGstin() != null ? ewb.getFromGstin() : ewb.getToGstin(),
                documentId, ewb.getProviderCode(), ewb.getEnvironment(), GstComplianceOperationType.UPDATE_EWB_TRANSPORTER,
                result, actorUserId, actorEmail);
        return saved;
    }

    @Transactional
    public PreparedEwbOp prepareExtension(UUID organizationId,
                                          UUID documentId,
                                          GstEwayBillExtendRequest req,
                                          UUID actorUserId,
                                          String actorEmail) {
        GstEwayBill ewb = ewbRepository.findByOrganizationIdAndDocumentIdForUpdate(organizationId, documentId)
                .orElseThrow(() -> new ResourceNotFoundException("E-Way Bill not found for document"));

        String idempotencyKey = trimToNull(req.getIdempotencyKey());
        if (idempotencyKey != null) {
            Optional<GstEwayBillAttempt> prior = attemptRepository
                    .findByOrganizationIdAndDocumentIdAndOperationTypeAndIdempotencyKey(
                            organizationId, documentId, GstEwayBillOperationType.EXTEND_EWB, idempotencyKey);
            if (prior.isPresent()) {
                return new PreparedEwbOp(true, ewb, prior.get(), null, null, null, null);
            }
        }

        validator.validateExtension(ewb, req);
        GstComplianceConfig config = getMockConfig(organizationId, ewb.getComplianceConfigId());

        GstEwayBillAttempt attempt = createAttempt(organizationId, ewb, documentId,
                GstEwayBillOperationType.EXTEND_EWB, idempotencyKey, config, actorUserId, actorEmail);
        attempt.setEwbNo(ewb.getEwbNo());
        attempt.setPreviousValidUntil(ewb.getValidUntil());
        attempt = attemptRepository.save(attempt);

        ewb.setStatus(GstEwayBillStatus.EXTENSION_PENDING);
        ewb.setLastIdempotencyKey(idempotencyKey);
        ewb.setAttemptCount(ewb.getAttemptCount() + 1);
        ewb.setUpdatedBy(actorUserId);
        ewb = ewbRepository.save(ewb);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EWAY_BILL_EXTENSION_REQUESTED",
                "Requested extension for E-Way Bill " + ewb.getEwbNo());

        return new PreparedEwbOp(false, ewb, attempt, config, buildAuthContext(config), null, null);
    }

    @Transactional
    public GstEwayBill completeExtension(UUID organizationId,
                                         UUID documentId,
                                         UUID attemptId,
                                         GstEwayBillExtendRequest req,
                                         GspOperationResult result,
                                         UUID actorUserId,
                                         String actorEmail) {
        GstEwayBill ewb = ewbRepository.findByOrganizationIdAndDocumentIdForUpdate(organizationId, documentId)
                .orElseThrow(() -> new ResourceNotFoundException("E-Way Bill not found"));
        GstEwayBillAttempt attempt = loadPendingAttempt(organizationId, documentId, attemptId);
        if (attempt == null) {
            return ewb;
        }
        applyAttemptResult(attempt, result);

        if (result.outcome() == GstComplianceOutcome.SUCCESS) {
            Map<String, Object> meta = result.metadata() != null ? result.metadata() : Map.of();
            OffsetDateTime newValidUpto = parseDateMeta(meta.get("validUpto"),
                    validator.estimateValidUntil(OffsetDateTime.now(), req.getRemainingDistanceKm(), ewb.getVehicleType()));

            ewb.setValidUntil(newValidUpto);
            ewb.setEstimatedValidUntil(validator.estimateValidUntil(OffsetDateTime.now(), req.getRemainingDistanceKm(), ewb.getVehicleType()));
            ewb.setExtensionCount(ewb.getExtensionCount() + 1);
            ewb.setLastExtensionReasonCode(req.getReasonCode().trim());
            ewb.setLastExtensionRemark(req.getReasonRemark().trim());
            ewb.setLastExtendedAt(result.timestamp() != null ? result.timestamp() : OffsetDateTime.now());
            if (req.getTransMode() != null) ewb.setTransMode(req.getTransMode());
            if (req.getVehicleNo() != null && !req.getVehicleNo().isBlank()) {
                ewb.setVehicleNo(GstEwayBillValidator.normalizeVehicleNo(req.getVehicleNo()));
            }
            ewb.setStatus(GstEwayBillStatus.ACTIVE);
            ewb.setLastErrorCode(null);
            ewb.setLastErrorMessage(null);

            attempt.setOutcome(GstEInvoiceAttemptOutcome.SUCCESS);
            attempt.setNewValidUntil(newValidUpto);

            auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EWAY_BILL_EXTENDED",
                    "Extended E-Way Bill " + ewb.getEwbNo() + " until " + newValidUpto);
        } else if (result.outcome() == GstComplianceOutcome.FAILURE) {
            ewb.setStatus(restorePreOpStatus(ewb));
            ewb.setLastErrorCode(result.errorCode());
            ewb.setLastErrorMessage(result.message());
            attempt.setOutcome(GstEInvoiceAttemptOutcome.FAILURE);
        } else {
            ewb.setStatus(GstEwayBillStatus.UNKNOWN);
            ewb.setLastErrorCode(result.errorCode());
            ewb.setLastErrorMessage(result.message());
            attempt.setOutcome(GstEInvoiceAttemptOutcome.UNKNOWN);
            auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EWAY_BILL_OUTCOME_UNKNOWN",
                    "Extension outcome UNKNOWN for E-Way Bill " + ewb.getEwbNo());
        }

        ewb.setUpdatedBy(actorUserId);
        attemptRepository.save(attempt);
        GstEwayBill saved = ewbRepository.save(ewb);
        saveApiLog(organizationId, ewb.getFromGstin() != null ? ewb.getFromGstin() : ewb.getToGstin(),
                documentId, ewb.getProviderCode(), ewb.getEnvironment(), GstComplianceOperationType.EXTEND_EWB,
                result, actorUserId, actorEmail);
        return saved;
    }

    @Transactional
    public PreparedEwbOp prepareStatusCheck(UUID organizationId,
                                            UUID documentId,
                                            UUID actorUserId,
                                            String actorEmail) {
        GstEwayBill ewb = ewbRepository.findByOrganizationIdAndDocumentIdForUpdate(organizationId, documentId)
                .orElseThrow(() -> new ResourceNotFoundException("E-Way Bill not found for document"));

        if (ewb.getStatus() == GstEwayBillStatus.NOT_GENERATED
                || ewb.getStatus() == GstEwayBillStatus.PENDING
                || ewb.getStatus() == GstEwayBillStatus.UPDATE_PENDING
                || ewb.getStatus() == GstEwayBillStatus.EXTENSION_PENDING
                || ewb.getStatus() == GstEwayBillStatus.CANCEL_PENDING) {
            throw new IllegalStateException("Cannot check E-Way Bill status while in state " + ewb.getStatus());
        }

        GstComplianceConfig config = getMockConfig(organizationId, ewb.getComplianceConfigId());
        ewb.setAttemptCount(ewb.getAttemptCount() + 1);
        ewb.setUpdatedBy(actorUserId);
        ewb = ewbRepository.save(ewb);

        GstEwayBillAttempt attempt = createAttempt(organizationId, ewb, documentId,
                GstEwayBillOperationType.GET_EWB, null, config, actorUserId, actorEmail);
        attempt.setEwbNo(ewb.getEwbNo());
        attempt = attemptRepository.save(attempt);

        String ref = (ewb.getEwbNo() != null && !ewb.getEwbNo().isBlank()) ? ewb.getEwbNo() : ewb.getDocumentNumber();
        return new PreparedEwbOp(false, ewb, attempt, config, buildAuthContext(config), null, ref);
    }

    @Transactional
    public GstEwayBill completeStatusCheck(UUID organizationId,
                                           UUID documentId,
                                           UUID attemptId,
                                           GspOperationResult result,
                                           UUID actorUserId,
                                           String actorEmail) {
        GstEwayBill ewb = ewbRepository.findByOrganizationIdAndDocumentIdForUpdate(organizationId, documentId)
                .orElseThrow(() -> new ResourceNotFoundException("E-Way Bill not found"));
        GstEwayBillAttempt attempt = loadPendingAttempt(organizationId, documentId, attemptId);
        if (attempt == null) {
            return ewb;
        }
        applyAttemptResult(attempt, result);

        if (result.outcome() == GstComplianceOutcome.SUCCESS) {
            Map<String, Object> meta = result.metadata() != null ? result.metadata() : Map.of();
            String remoteStatus = stringMeta(meta, "status", "ACTIVE");
            String ewbNo = stringMeta(meta, "ewbNo", result.referenceId());
            OffsetDateTime validUpto = parseDateMeta(meta.get("validUpto"), ewb.getValidUntil());

            attempt.setOutcome(GstEInvoiceAttemptOutcome.SUCCESS);
            attempt.setEwbNo(ewbNo);
            attempt.setNewValidUntil(validUpto);

            if (ewb.getStatus() == GstEwayBillStatus.UNKNOWN) {
                if ("CANCELLED".equalsIgnoreCase(remoteStatus)) {
                    ewb.setStatus(GstEwayBillStatus.CANCELLED);
                    if (ewb.getCancelledAt() == null) ewb.setCancelledAt(OffsetDateTime.now());
                    ewb.setLastErrorCode(null);
                    ewb.setLastErrorMessage(null);
                } else if ("EXPIRED".equalsIgnoreCase(remoteStatus)) {
                    ewb.setStatus(GstEwayBillStatus.EXPIRED);
                    ewb.setLastErrorCode(null);
                    ewb.setLastErrorMessage(null);
                } else {
                    String resolvedEwbNo = (ewb.getEwbNo() != null && !ewb.getEwbNo().isBlank()) ? ewb.getEwbNo() : ewbNo;
                    if (resolvedEwbNo == null || resolvedEwbNo.isBlank()) {
                        ewb.setLastErrorCode("MALFORMED_PROVIDER_RESPONSE");
                        ewb.setLastErrorMessage("Provider status check returned ACTIVE without an E-Way Bill number");
                    } else {
                        if (ewb.getEwbNo() == null || ewb.getEwbNo().isBlank()) ewb.setEwbNo(resolvedEwbNo);
                        if (ewb.getGeneratedAt() == null) {
                            ewb.setGeneratedAt(parseDateMeta(meta.get("ewbDate"), OffsetDateTime.now()));
                        }
                        if (ewb.getValidFrom() == null) ewb.setValidFrom(ewb.getGeneratedAt());
                        if (validUpto != null) ewb.setValidUntil(validUpto);
                        ewb.setStatus(hasPartB(ewb) ? GstEwayBillStatus.ACTIVE : GstEwayBillStatus.GENERATED);
                        ewb.setLastErrorCode(null);
                        ewb.setLastErrorMessage(null);
                    }
                }
            } else if (ewb.getStatus() != GstEwayBillStatus.CANCELLED) {
                if ("CANCELLED".equalsIgnoreCase(remoteStatus)) {
                    ewb.setStatus(GstEwayBillStatus.CANCELLED);
                    if (ewb.getCancelledAt() == null) ewb.setCancelledAt(OffsetDateTime.now());
                } else if ("EXPIRED".equalsIgnoreCase(remoteStatus)) {
                    ewb.setStatus(GstEwayBillStatus.EXPIRED);
                }
            }
        } else if (result.outcome() == GstComplianceOutcome.FAILURE) {
            attempt.setOutcome(GstEInvoiceAttemptOutcome.FAILURE);
            if (ewb.getStatus() == GstEwayBillStatus.UNKNOWN) {
                if (ewb.getEwbNo() != null && !ewb.getEwbNo().isBlank()) {
                    // Preserve already-confirmed EWB number instead of allowing duplicate regeneration
                    ewb.setStatus(restorePreOpStatus(ewb));
                } else {
                    ewb.setStatus(GstEwayBillStatus.FAILED);
                }
                ewb.setLastErrorCode(result.errorCode());
                ewb.setLastErrorMessage(result.message());
            }
        } else {
            attempt.setOutcome(GstEInvoiceAttemptOutcome.UNKNOWN);
        }

        ewb.setUpdatedBy(actorUserId);
        attemptRepository.save(attempt);
        GstEwayBill saved = ewbRepository.save(ewb);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EWAY_BILL_STATUS_CHECKED",
                "Checked E-Way Bill status for " + ewb.getDocumentNumber() + " -> outcome " + result.outcome());
        saveApiLog(organizationId, ewb.getFromGstin() != null ? ewb.getFromGstin() : ewb.getToGstin(),
                documentId, ewb.getProviderCode(), ewb.getEnvironment(), GstComplianceOperationType.GET_EWB,
                result, actorUserId, actorEmail);
        return saved;
    }

    @Transactional
    public PreparedEwbOp prepareCancellation(UUID organizationId,
                                             UUID documentId,
                                             GstEwayBillCancelRequest req,
                                             UUID actorUserId,
                                             String actorEmail) {
        GstDocument doc = documentRepository.findByIdAndOrganizationIdForUpdate(documentId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST document not found"));
        if (doc.getStatus() != GstDocumentStatus.POSTED || doc.getReversedByDocumentId() != null) {
            throw new IllegalStateException("Associated GST document is not in a cancellable E-Way Bill state");
        }

        GstEwayBill ewb = ewbRepository.findByOrganizationIdAndDocumentIdForUpdate(organizationId, documentId)
                .orElseThrow(() -> new ResourceNotFoundException("E-Way Bill not found for document"));

        String idempotencyKey = trimToNull(req.getIdempotencyKey());
        if (idempotencyKey != null) {
            Optional<GstEwayBillAttempt> prior = attemptRepository
                    .findByOrganizationIdAndDocumentIdAndOperationTypeAndIdempotencyKey(
                            organizationId, documentId, GstEwayBillOperationType.CANCEL_EWB, idempotencyKey);
            if (prior.isPresent()) {
                return new PreparedEwbOp(true, ewb, prior.get(), null, null, null, null);
            }
        }

        validator.validateCancellation(ewb);
        GstComplianceConfig config = getMockConfig(organizationId, ewb.getComplianceConfigId());

        ewb.setStatus(GstEwayBillStatus.CANCEL_PENDING);
        ewb.setCancelReasonCode(req.getCancelReasonCode().trim());
        ewb.setCancelRemark(req.getCancelRemark().trim());
        ewb.setLastIdempotencyKey(idempotencyKey);
        ewb.setAttemptCount(ewb.getAttemptCount() + 1);
        ewb.setUpdatedBy(actorUserId);
        ewb = ewbRepository.save(ewb);

        GstEwayBillAttempt attempt = createAttempt(organizationId, ewb, documentId,
                GstEwayBillOperationType.CANCEL_EWB, idempotencyKey, config, actorUserId, actorEmail);
        attempt.setEwbNo(ewb.getEwbNo());
        attempt = attemptRepository.save(attempt);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EWAY_BILL_CANCELLATION_REQUESTED",
                "Requested cancellation of E-Way Bill " + ewb.getEwbNo());

        return new PreparedEwbOp(false, ewb, attempt, config, buildAuthContext(config), null, ewb.getEwbNo());
    }

    @Transactional
    public GstEwayBill completeCancellation(UUID organizationId,
                                            UUID documentId,
                                            UUID attemptId,
                                            GspOperationResult result,
                                            UUID actorUserId,
                                            String actorEmail) {
        GstEwayBill ewb = ewbRepository.findByOrganizationIdAndDocumentIdForUpdate(organizationId, documentId)
                .orElseThrow(() -> new ResourceNotFoundException("E-Way Bill not found"));
        GstEwayBillAttempt attempt = loadPendingAttempt(organizationId, documentId, attemptId);
        if (attempt == null) {
            return ewb;
        }
        applyAttemptResult(attempt, result);

        switch (result.outcome()) {
            case SUCCESS -> {
                ewb.setStatus(GstEwayBillStatus.CANCELLED);
                ewb.setCancelledAt(result.timestamp() != null ? result.timestamp() : OffsetDateTime.now());
                ewb.setLastErrorCode(null);
                ewb.setLastErrorMessage(null);
                attempt.setOutcome(GstEInvoiceAttemptOutcome.SUCCESS);
                auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EWAY_BILL_CANCELLED",
                        "Cancelled E-Way Bill " + ewb.getEwbNo());
            }
            case FAILURE -> {
                ewb.setStatus(hasPartB(ewb) ? GstEwayBillStatus.ACTIVE : GstEwayBillStatus.GENERATED);
                ewb.setLastErrorCode(result.errorCode());
                ewb.setLastErrorMessage(result.message());
                attempt.setOutcome(GstEInvoiceAttemptOutcome.FAILURE);
                auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EWAY_BILL_CANCELLATION_FAILED",
                        "E-Way Bill cancellation failed for " + ewb.getEwbNo() + " (" + result.errorCode() + ")");
            }
            case UNKNOWN -> {
                ewb.setStatus(GstEwayBillStatus.UNKNOWN);
                ewb.setLastErrorCode(result.errorCode());
                ewb.setLastErrorMessage(result.message());
                attempt.setOutcome(GstEInvoiceAttemptOutcome.UNKNOWN);
                auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EWAY_BILL_OUTCOME_UNKNOWN",
                        "E-Way Bill cancellation outcome UNKNOWN for " + ewb.getEwbNo());
            }
        }

        ewb.setUpdatedBy(actorUserId);
        attemptRepository.save(attempt);
        GstEwayBill saved = ewbRepository.save(ewb);
        saveApiLog(organizationId, ewb.getFromGstin() != null ? ewb.getFromGstin() : ewb.getToGstin(),
                documentId, ewb.getProviderCode(), ewb.getEnvironment(), GstComplianceOperationType.CANCEL_EWB,
                result, actorUserId, actorEmail);
        return saved;
    }

    private record AddressSnapshot(
            String fromGstin, String toGstin,
            String dispatchAddress, String dispatchCity, String fromPincode, String dispatchStateCode,
            String shipToAddress, String shipToCity, String toPincode, String shipToStateCode
    ) {}

    private AddressSnapshot resolveAddresses(UUID orgId, Organization org, GstSettings settings,
                                             GstDocument doc, GstEwayBillGenerateRequest req) {
        boolean isSales = doc.getPartyType() == GstPartyType.CUSTOMER;
        Customer cust = isSales ? customerRepository.findByIdAndOrganizationId(doc.getPartyId(), orgId).orElse(null) : null;
        Supplier supp = !isSales ? supplierRepository.findByIdAndOrganizationId(doc.getPartyId(), orgId).orElse(null) : null;

        String fromGstin = isSales ? settings.getGstin() : doc.getPartyGstin();
        String toGstin = isSales ? doc.getPartyGstin() : settings.getGstin();

        String dispatchAddr = firstNonBlank(req.getDispatchFromAddress(), doc.getDispatchFromAddressLine1(),
                isSales ? firstNonBlank(settings.getAddressLine1(), org.getAddressLine1(), org.getBusinessAddress())
                        : (supp != null ? firstNonBlank(supp.getAddressLine1(), supp.getAddress()) : null));
        String dispatchCity = firstNonBlank(req.getDispatchFromCity(), doc.getDispatchFromCity(),
                isSales ? firstNonBlank(settings.getCity(), org.getCity())
                        : (supp != null ? supp.getCity() : null));
        String fromPin = firstNonBlank(req.getFromPincode(), doc.getDispatchFromPincode(),
                isSales ? firstNonBlank(settings.getPincode(), org.getPincode())
                        : (supp != null ? supp.getPincode() : null));
        String dispatchState = firstNonBlank(req.getDispatchFromStateCode(), doc.getDispatchFromStateCode(),
                doc.getSupplierStateCode());

        String shipAddr = firstNonBlank(req.getShipToAddress(), doc.getShipToAddressLine1(),
                isSales ? (cust != null ? firstNonBlank(cust.getShippingAddressLine1(), cust.getShippingAddress(),
                        cust.getAddressLine1(), cust.getBillingAddress(), cust.getAddress()) : null)
                        : firstNonBlank(settings.getAddressLine1(), org.getAddressLine1(), org.getBusinessAddress()));
        String shipCity = firstNonBlank(req.getShipToCity(), doc.getShipToCity(),
                isSales ? (cust != null ? firstNonBlank(cust.getShippingCity(), cust.getCity()) : null)
                        : firstNonBlank(settings.getCity(), org.getCity()));
        String toPin = firstNonBlank(req.getToPincode(), doc.getShipToPincode(),
                isSales ? (cust != null ? firstNonBlank(cust.getShippingPincode(), cust.getPincode()) : null)
                        : firstNonBlank(settings.getPincode(), org.getPincode()));
        String shipState = firstNonBlank(req.getShipToStateCode(), doc.getShipToStateCode(),
                doc.getPlaceOfSupplyStateCode());

        return new AddressSnapshot(fromGstin, toGstin, dispatchAddr, dispatchCity, fromPin, dispatchState,
                shipAddr, shipCity, toPin, shipState);
    }

    private GstComplianceConfig resolveComplianceConfig(UUID organizationId, GstSettings settings, UUID requestedConfigId) {
        if (requestedConfigId != null) {
            return configRepository.findByIdAndOrganizationId(requestedConfigId, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("GST compliance configuration not found"));
        }
        if (settings == null || settings.getGstin() == null) {
            throw new IllegalStateException("Organization GST settings must be configured");
        }
        String sellerGstin = GstinValidator.validateAndNormalize(settings.getGstin());
        return configRepository.findByOrganizationIdAndGstinAndEnvironment(
                        organizationId, sellerGstin, GstComplianceEnvironment.MOCK)
                .orElseThrow(() -> new IllegalStateException(
                        "No MOCK GST compliance configuration found for GSTIN " + sellerGstin));
    }

    private GstComplianceConfig getMockConfig(UUID organizationId, UUID configId) {
        GstComplianceConfig config = configRepository.findByIdAndOrganizationId(configId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST compliance configuration not found"));
        if (config.getEnvironment() != GstComplianceEnvironment.MOCK) {
            throw new UnsupportedOperationException("Stage 12D supports MOCK environment only");
        }
        return config;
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

    private static GstEwayBillAttempt createAttempt(UUID orgId, GstEwayBill ewb, UUID docId,
                                                    GstEwayBillOperationType opType, String idemKey,
                                                    GstComplianceConfig cfg, UUID actorId, String actorEmail) {
        GstEwayBillAttempt a = new GstEwayBillAttempt();
        a.setOrganizationId(orgId);
        a.setEWayBillId(ewb.getId());
        a.setDocumentId(docId);
        a.setOperationType(opType);
        a.setIdempotencyKey(idemKey);
        a.setProviderCode(cfg.getProviderCode());
        a.setEnvironment(cfg.getEnvironment());
        a.setOutcome(GstEInvoiceAttemptOutcome.PENDING);
        a.setSimulated(cfg.getEnvironment() == GstComplianceEnvironment.MOCK);
        a.setActorUserId(actorId);
        a.setActorEmail(actorEmail);
        return a;
    }

    private static void applyAttemptResult(GstEwayBillAttempt attempt, GspOperationResult result) {
        attempt.setHttpStatus(result.httpStatus());
        attempt.setSimulated(result.simulated());
        attempt.setErrorCode(result.errorCode());
        attempt.setErrorMessage(result.message());
        attempt.setRedactedRequest(result.redactedRequest());
        attempt.setRedactedResponse(result.redactedResponse());
    }

    private void saveApiLog(UUID orgId, String gstin, UUID docId, String providerCode,
                            GstComplianceEnvironment env, GstComplianceOperationType opType,
                            GspOperationResult result, UUID actorUserId, String actorEmail) {
        GstComplianceApiLog log = new GstComplianceApiLog();
        log.setOrganizationId(orgId);
        log.setGstin(gstin != null ? gstin : "UNKNOWN");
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

    private GstEwayBillAttempt loadPendingAttempt(UUID organizationId, UUID documentId, UUID attemptId) {
        GstEwayBillAttempt attempt = attemptRepository.findById(attemptId)
                .filter(a -> a.getOrganizationId().equals(organizationId) && a.getDocumentId().equals(documentId))
                .orElseThrow(() -> new ResourceNotFoundException("E-Way Bill attempt not found"));
        return attempt.getOutcome() == GstEInvoiceAttemptOutcome.PENDING ? attempt : null;
    }

    private static boolean hasPartB(GstEwayBill ewb) {
        return ewb.getVehicleNo() != null || (ewb.getTransDocNo() != null && ewb.getTransMode() != null);
    }

    private static GstEwayBillStatus restorePreOpStatus(GstEwayBill ewb) {
        if (ewb.getValidUntil() != null && OffsetDateTime.now().isAfter(ewb.getValidUntil())) {
            return GstEwayBillStatus.EXPIRED;
        }
        return hasPartB(ewb) ? GstEwayBillStatus.ACTIVE : GstEwayBillStatus.GENERATED;
    }

    private static String trimToNull(String v) {
        return (v == null || v.isBlank()) ? null : v.trim();
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return v.trim();
        }
        return null;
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
