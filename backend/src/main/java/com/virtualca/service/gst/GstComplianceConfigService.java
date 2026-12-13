package com.virtualca.service.gst;

import com.virtualca.dto.gst.GstComplianceConfigRequest;
import com.virtualca.dto.gst.GstComplianceConfigResponse;
import com.virtualca.dto.gst.GstComplianceTestAuthRequest;
import com.virtualca.dto.gst.GstComplianceTestAuthResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.Organization;
import com.virtualca.model.gst.GstComplianceApiLog;
import com.virtualca.model.gst.GstComplianceConfig;
import com.virtualca.model.gst.GstComplianceEnvironment;
import com.virtualca.model.gst.GstComplianceOperationType;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.gst.GstComplianceApiLogRepository;
import com.virtualca.repository.gst.GstComplianceConfigRepository;
import com.virtualca.service.AuditLogService;
import com.virtualca.service.gst.compliance.GspClient;
import com.virtualca.service.gst.compliance.GspProviderFactory;
import com.virtualca.service.gst.compliance.GspSpiModels.GspAuthContext;
import com.virtualca.service.gst.compliance.GspSpiModels.GspOperationResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class GstComplianceConfigService {

    private final GstComplianceConfigRepository configRepository;
    private final GstComplianceApiLogRepository apiLogRepository;
    private final OrganizationRepository organizationRepository;
    private final CredentialEncryptionService encryptionService;
    private final GspProviderFactory providerFactory;
    private final AuditLogService auditLogService;

    public GstComplianceConfigService(GstComplianceConfigRepository configRepository,
                                      GstComplianceApiLogRepository apiLogRepository,
                                      OrganizationRepository organizationRepository,
                                      CredentialEncryptionService encryptionService,
                                      GspProviderFactory providerFactory,
                                      AuditLogService auditLogService) {
        this.configRepository = configRepository;
        this.apiLogRepository = apiLogRepository;
        this.organizationRepository = organizationRepository;
        this.encryptionService = encryptionService;
        this.providerFactory = providerFactory;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<GstComplianceConfigResponse> getConfigs(UUID organizationId, String gstin, GstComplianceEnvironment environment) {
        ensureActiveOrganization(organizationId);
        List<GstComplianceConfig> configs = configRepository.findByOrganizationIdOrderByGstinAscEnvironmentAsc(organizationId);
        String normalizedFilterGstin = (gstin != null && !gstin.isBlank())
                ? GstinValidator.validateAndNormalize(gstin)
                : null;
        return configs.stream()
                .filter(c -> normalizedFilterGstin == null || normalizedFilterGstin.equals(c.getGstin()))
                .filter(c -> environment == null || environment == c.getEnvironment())
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public GstComplianceConfigResponse upsertConfig(UUID organizationId,
                                                    GstComplianceConfigRequest request,
                                                    UUID actorUserId,
                                                    String actorEmail) {
        ensureActiveOrganization(organizationId);
        String normalizedGstin = GstinValidator.validateAndNormalize(request.getGstin());
        String providerCode = request.getProviderCode().trim().toUpperCase(Locale.ROOT);
        if (request.getEnvironment() == GstComplianceEnvironment.MOCK
                && !"MOCK".equals(providerCode)) {
            throw new IllegalArgumentException(
                    "MOCK environment requires providerCode 'MOCK' (got '" + providerCode + "')");
        }

        var existingOpt = configRepository.findByOrganizationIdAndGstinAndEnvironment(
                organizationId, normalizedGstin, request.getEnvironment());
        boolean isNew = existingOpt.isEmpty();

        GstComplianceConfig config = existingOpt.orElseGet(() -> {
            GstComplianceConfig created = new GstComplianceConfig();
            created.setOrganizationId(organizationId);
            created.setGstin(normalizedGstin);
            created.setEnvironment(request.getEnvironment());
            created.setCreatedBy(actorUserId);
            return created;
        });

        config.setProviderCode(providerCode);
        if (request.getClientId() != null) {
            config.setClientId(IndianAddressValidator.trimToNull(request.getClientId()));
        }

        if (Boolean.TRUE.equals(request.getClearCredentials())) {
            config.setClientSecretEnc(null);
            config.setApiUsernameEnc(null);
            config.setApiPasswordEnc(null);
        } else {
            if (request.getClientSecret() != null && !request.getClientSecret().isBlank()) {
                config.setClientSecretEnc(encryptionService.encrypt(request.getClientSecret().trim()));
            }
            if (request.getApiUsername() != null && !request.getApiUsername().isBlank()) {
                config.setApiUsernameEnc(encryptionService.encrypt(request.getApiUsername().trim()));
            }
            if (request.getApiPassword() != null && !request.getApiPassword().isBlank()) {
                config.setApiPasswordEnc(encryptionService.encrypt(request.getApiPassword().trim()));
            }
        }

        if (request.getEinvoiceEnabled() != null) {
            config.setEinvoiceEnabled(request.getEinvoiceEnabled());
        }
        if (request.getEwayBillEnabled() != null) {
            config.setEwayBillEnabled(request.getEwayBillEnabled());
        }
        if (request.getIsActive() != null) {
            config.setActive(request.getIsActive());
        }
        config.setUpdatedBy(actorUserId);

        GstComplianceConfig saved = configRepository.save(config);

        auditLogService.logEvent(
                organizationId,
                actorUserId,
                actorEmail,
                isNew ? "GST_COMPLIANCE_CONFIG_CREATED" : "GST_COMPLIANCE_CONFIG_UPDATED",
                (isNew ? "Created" : "Updated") + " GST compliance config for GSTIN " + normalizedGstin
                        + " (" + saved.getEnvironment() + ", provider " + saved.getProviderCode() + ")"
        );

        return toResponse(saved);
    }

    @Transactional
    public GstComplianceTestAuthResponse testAuth(UUID organizationId,
                                                  GstComplianceTestAuthRequest request,
                                                  UUID actorUserId,
                                                  String actorEmail) {
        ensureActiveOrganization(organizationId);
        String normalizedGstin = GstinValidator.validateAndNormalize(request.getGstin());

        GstComplianceConfig config = configRepository.findByOrganizationIdAndGstinAndEnvironment(
                        organizationId, normalizedGstin, request.getEnvironment())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "GST compliance configuration not found for GSTIN " + normalizedGstin
                                + " in environment " + request.getEnvironment()));

        if (!config.isActive()) {
            throw new IllegalStateException("GST compliance configuration is inactive");
        }

        GspClient client = providerFactory.getClient(config.getProviderCode(), config.getEnvironment());
        GspAuthContext authContext = new GspAuthContext(
                organizationId,
                config.getGstin(),
                config.getEnvironment(),
                config.getProviderCode(),
                config.getClientId(),
                decryptIfPresent(config.getClientSecretEnc()),
                decryptIfPresent(config.getApiUsernameEnc()),
                decryptIfPresent(config.getApiPasswordEnc())
        );

        GspOperationResult result = client.testAuthentication(authContext);

        GstComplianceApiLog logEntry = new GstComplianceApiLog();
        logEntry.setOrganizationId(organizationId);
        logEntry.setGstin(config.getGstin());
        logEntry.setProviderCode(config.getProviderCode());
        logEntry.setEnvironment(config.getEnvironment());
        logEntry.setOperationType(GstComplianceOperationType.AUTH_TEST);
        logEntry.setOutcome(result.outcome());
        logEntry.setHttpStatus(result.httpStatus());
        logEntry.setErrorCode(result.errorCode());
        logEntry.setErrorMessage(result.message());
        logEntry.setRedactedRequest(result.redactedRequest());
        logEntry.setRedactedResponse(result.redactedResponse());
        logEntry.setAttemptedAt(result.timestamp());
        logEntry.setActorUserId(actorUserId);
        logEntry.setActorEmail(actorEmail);
        apiLogRepository.save(logEntry);

        auditLogService.logEvent(
                organizationId,
                actorUserId,
                actorEmail,
                "GST_COMPLIANCE_AUTH_TESTED",
                "Tested GST compliance auth for GSTIN " + config.getGstin()
                        + " (" + config.getEnvironment() + ", simulated=" + result.simulated()
                        + ", outcome=" + result.outcome() + ")"
        );

        GstComplianceTestAuthResponse resp = new GstComplianceTestAuthResponse();
        resp.setGstin(config.getGstin());
        resp.setEnvironment(config.getEnvironment());
        resp.setProviderCode(config.getProviderCode());
        resp.setOutcome(result.outcome());
        resp.setSimulated(result.simulated());
        resp.setHttpStatus(result.httpStatus());
        resp.setErrorCode(result.errorCode());
        resp.setMessage(result.message());
        resp.setReferenceId(result.referenceId());
        resp.setAttemptedAt(result.timestamp());
        return resp;
    }

    private void ensureActiveOrganization(UUID organizationId) {
        boolean active = organizationRepository.findById(organizationId)
                .map(Organization::isActive)
                .orElse(false);
        if (!active) {
            throw new ResourceNotFoundException("Organization not found or inactive");
        }
    }

    private String decryptIfPresent(String encrypted) {
        if (encrypted == null || encrypted.isBlank()) {
            return null;
        }
        return encryptionService.decrypt(encrypted);
    }

    private GstComplianceConfigResponse toResponse(GstComplianceConfig c) {
        GstComplianceConfigResponse r = new GstComplianceConfigResponse();
        r.setId(c.getId());
        r.setOrganizationId(c.getOrganizationId());
        r.setGstin(c.getGstin());
        r.setEnvironment(c.getEnvironment());
        r.setProviderCode(c.getProviderCode());
        r.setClientId(c.getClientId());
        boolean hasSecret = c.getClientSecretEnc() != null && !c.getClientSecretEnc().isBlank();
        boolean hasUser = c.getApiUsernameEnc() != null && !c.getApiUsernameEnc().isBlank();
        boolean hasPass = c.getApiPasswordEnc() != null && !c.getApiPasswordEnc().isBlank();
        r.setHasClientSecret(hasSecret);
        r.setHasApiPassword(hasPass);
        r.setHasCredentials(hasSecret || hasUser || hasPass);
        if (hasUser && encryptionService.isConfigured()) {
            try {
                r.setMaskedApiUsername(CredentialEncryptionService.maskUsername(
                        encryptionService.decrypt(c.getApiUsernameEnc())));
            } catch (RuntimeException ex) {
                r.setMaskedApiUsername("****");
            }
        } else if (hasUser) {
            r.setMaskedApiUsername("****");
        }
        r.setEinvoiceEnabled(c.isEinvoiceEnabled());
        r.setEwayBillEnabled(c.isEwayBillEnabled());
        r.setActive(c.isActive());
        r.setCreatedAt(c.getCreatedAt());
        r.setUpdatedAt(c.getUpdatedAt());
        return r;
    }
}
