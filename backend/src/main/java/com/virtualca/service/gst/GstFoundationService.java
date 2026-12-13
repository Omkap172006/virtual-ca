package com.virtualca.service.gst;

import com.virtualca.dto.gst.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.gst.*;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.gst.GstHsnSacCodeRepository;
import com.virtualca.repository.gst.GstSettingsRepository;
import com.virtualca.repository.gst.GstTaxRateRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class GstFoundationService {

    private static final Pattern HSN_SAC_PATTERN = Pattern.compile("^[0-9A-Z]{2,16}$");

    private final GstSettingsRepository settingsRepository;
    private final GstTaxRateRepository taxRateRepository;
    private final GstHsnSacCodeRepository hsnSacRepository;
    private final ChartOfAccountRepository accountRepository;

    public GstFoundationService(GstSettingsRepository settingsRepository,
                                GstTaxRateRepository taxRateRepository,
                                GstHsnSacCodeRepository hsnSacRepository,
                                ChartOfAccountRepository accountRepository) {
        this.settingsRepository = settingsRepository;
        this.taxRateRepository = taxRateRepository;
        this.hsnSacRepository = hsnSacRepository;
        this.accountRepository = accountRepository;
    }

    // ==================== GSTIN Validation ====================

    public GstinValidationResponse validateGstin(String gstin) {
        try {
            String normalized = GstinValidator.validateAndNormalize(gstin);
            return new GstinValidationResponse(
                    true,
                    normalized,
                    GstinValidator.extractStateCode(normalized),
                    GstinValidator.extractPan(normalized),
                    "Valid Indian GSTIN"
            );
        } catch (IllegalArgumentException ex) {
            return new GstinValidationResponse(false, null, null, null, ex.getMessage());
        }
    }

    // ==================== GST Settings ====================

    @Transactional(readOnly = true)
    public GstSettingsResponse getSettings(UUID organizationId) {
        return settingsRepository.findByOrganizationId(organizationId)
                .map(this::toSettingsResponse)
                .orElse(null);
    }

    @Transactional
    public GstSettingsResponse upsertSettings(UUID organizationId, GstSettingsRequest request, UUID userId) {
        String normalizedGstin = GstinValidator.validateAndNormalize(request.getGstin());
        String gstinStateCode = GstinValidator.extractStateCode(normalizedGstin);
        String stateCode = (request.getStateCode() != null && !request.getStateCode().isBlank())
                ? request.getStateCode().trim()
                : gstinStateCode;

        if (!GstinValidator.isValidStateCode(stateCode)) {
            throw new IllegalArgumentException("Invalid Indian state code: " + stateCode);
        }
        if (!stateCode.equals(gstinStateCode)) {
            throw new IllegalArgumentException(
                    "State code (" + stateCode + ") does not match GSTIN state code (" + gstinStateCode + ").");
        }

        validateOrgAccount(organizationId, request.getOutputCgstAccountId(), "Output CGST account");
        validateOrgAccount(organizationId, request.getOutputSgstAccountId(), "Output SGST account");
        validateOrgAccount(organizationId, request.getOutputIgstAccountId(), "Output IGST account");
        validateOrgAccount(organizationId, request.getOutputCessAccountId(), "Output Cess account");
        validateOrgAccount(organizationId, request.getInputCgstAccountId(), "Input CGST account");
        validateOrgAccount(organizationId, request.getInputSgstAccountId(), "Input SGST account");
        validateOrgAccount(organizationId, request.getInputIgstAccountId(), "Input IGST account");
        validateOrgAccount(organizationId, request.getInputCessAccountId(), "Input Cess account");

        GstSettings settings = settingsRepository.findByOrganizationId(organizationId)
                .orElseGet(() -> {
                    GstSettings created = new GstSettings();
                    created.setOrganizationId(organizationId);
                    created.setCreatedBy(userId);
                    return created;
                });

        settings.setGstin(normalizedGstin);
        settings.setLegalName(request.getLegalName().trim());
        settings.setTradeName(trimToNull(request.getTradeName()));
        settings.setStateCode(stateCode);
        settings.setAddressLine1(trimToNull(request.getAddressLine1()));
        settings.setAddressLine2(trimToNull(request.getAddressLine2()));
        settings.setCity(trimToNull(request.getCity()));
        settings.setPincode(IndianAddressValidator.normalizeAndValidatePincode(
                request.getPincode(), "GST settings PIN code"));
        settings.setRegistrationType(request.getRegistrationType());
        settings.setEffectiveFrom(request.getEffectiveFrom());
        settings.setFilingFrequency(request.getFilingFrequency() != null
                ? request.getFilingFrequency()
                : GstFilingFrequency.MONTHLY);
        settings.setOutputCgstAccountId(request.getOutputCgstAccountId());
        settings.setOutputSgstAccountId(request.getOutputSgstAccountId());
        settings.setOutputIgstAccountId(request.getOutputIgstAccountId());
        settings.setOutputCessAccountId(request.getOutputCessAccountId());
        settings.setInputCgstAccountId(request.getInputCgstAccountId());
        settings.setInputSgstAccountId(request.getInputSgstAccountId());
        settings.setInputIgstAccountId(request.getInputIgstAccountId());
        settings.setInputCessAccountId(request.getInputCessAccountId());
        if (request.getIsActive() != null) {
            settings.setActive(request.getIsActive());
        }
        settings.setUpdatedBy(userId);

        return toSettingsResponse(settingsRepository.save(settings));
    }

    // ==================== Tax Rate Master ====================

    @Transactional(readOnly = true)
    public List<GstTaxRateResponse> getTaxRates(UUID organizationId, Boolean activeOnly) {
        List<GstTaxRate> rates = Boolean.TRUE.equals(activeOnly)
                ? taxRateRepository.findByOrganizationIdAndIsActiveTrueOrderByRatePercentAsc(organizationId)
                : taxRateRepository.findByOrganizationIdOrderByNameAscEffectiveFromDesc(organizationId);
        return rates.stream().map(this::toTaxRateResponse).toList();
    }

    @Transactional
    public GstTaxRateResponse createTaxRate(UUID organizationId, GstTaxRateRequest request, UUID userId) {
        validateTaxRateDatesAndAmounts(request);
        boolean active = request.getIsActive() == null || request.getIsActive();
        String normalizedName = request.getName().trim();

        if (active) {
            checkNoOverlappingActiveRate(organizationId, normalizedName, request.getEffectiveFrom(), request.getEffectiveTo(), null);
        }

        GstTaxRate rate = new GstTaxRate();
        rate.setOrganizationId(organizationId);
        rate.setName(normalizedName);
        rate.setDescription(trimToNull(request.getDescription()));
        rate.setRatePercent(request.getRatePercent());
        rate.setCessPercent(request.getCessPercent() != null ? request.getCessPercent() : BigDecimal.ZERO);
        rate.setEffectiveFrom(request.getEffectiveFrom());
        rate.setEffectiveTo(request.getEffectiveTo());
        rate.setActive(active);
        rate.setCreatedBy(userId);
        rate.setUpdatedBy(userId);

        return toTaxRateResponse(taxRateRepository.save(rate));
    }

    @Transactional
    public GstTaxRateResponse updateTaxRate(UUID organizationId, UUID rateId, GstTaxRateRequest request, UUID userId) {
        validateTaxRateDatesAndAmounts(request);
        GstTaxRate rate = taxRateRepository.findByIdAndOrganizationId(rateId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST tax rate not found"));

        boolean active = request.getIsActive() != null ? request.getIsActive() : rate.isActive();
        String normalizedName = request.getName().trim();

        if (active) {
            checkNoOverlappingActiveRate(organizationId, normalizedName, request.getEffectiveFrom(), request.getEffectiveTo(), rateId);
        }

        rate.setName(normalizedName);
        rate.setDescription(trimToNull(request.getDescription()));
        rate.setRatePercent(request.getRatePercent());
        rate.setCessPercent(request.getCessPercent() != null ? request.getCessPercent() : BigDecimal.ZERO);
        rate.setEffectiveFrom(request.getEffectiveFrom());
        rate.setEffectiveTo(request.getEffectiveTo());
        rate.setActive(active);
        rate.setUpdatedBy(userId);

        return toTaxRateResponse(taxRateRepository.save(rate));
    }

    @Transactional
    public GstTaxRateResponse setTaxRateStatus(UUID organizationId, UUID rateId, boolean active, UUID userId) {
        GstTaxRate rate = taxRateRepository.findByIdAndOrganizationId(rateId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST tax rate not found"));

        if (active) {
            checkNoOverlappingActiveRate(organizationId, rate.getName(), rate.getEffectiveFrom(), rate.getEffectiveTo(), rateId);
        }
        rate.setActive(active);
        rate.setUpdatedBy(userId);
        return toTaxRateResponse(taxRateRepository.save(rate));
    }

    // ==================== HSN/SAC Master ====================

    @Transactional(readOnly = true)
    public List<GstHsnSacResponse> getHsnSacCodes(UUID organizationId, GstCodeType codeType) {
        List<GstHsnSacCode> codes = codeType != null
                ? hsnSacRepository.findByOrganizationIdAndCodeTypeOrderByCodeAsc(organizationId, codeType)
                : hsnSacRepository.findByOrganizationIdOrderByCodeAsc(organizationId);
        return codes.stream().map(c -> toHsnSacResponse(organizationId, c)).toList();
    }

    @Transactional
    public GstHsnSacResponse createHsnSacCode(UUID organizationId, GstHsnSacRequest request, UUID userId) {
        String normalizedCode = normalizeAndValidateHsnSacCode(request.getCode());
        if (hsnSacRepository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, normalizedCode)) {
            throw new IllegalArgumentException("HSN/SAC code '" + normalizedCode + "' already exists in this organization.");
        }
        validateDefaultTaxRate(organizationId, request.getDefaultTaxRateId());

        GstHsnSacCode entity = new GstHsnSacCode();
        entity.setOrganizationId(organizationId);
        entity.setCode(normalizedCode);
        entity.setCodeType(request.getCodeType());
        entity.setDescription(request.getDescription().trim());
        entity.setDefaultTaxRateId(request.getDefaultTaxRateId());
        entity.setActive(request.getIsActive() == null || request.getIsActive());
        entity.setCreatedBy(userId);
        entity.setUpdatedBy(userId);

        return toHsnSacResponse(organizationId, hsnSacRepository.save(entity));
    }

    @Transactional
    public GstHsnSacResponse updateHsnSacCode(UUID organizationId, UUID hsnId, GstHsnSacRequest request, UUID userId) {
        GstHsnSacCode entity = hsnSacRepository.findByIdAndOrganizationId(hsnId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("HSN/SAC code not found"));

        String normalizedCode = normalizeAndValidateHsnSacCode(request.getCode());
        if (hsnSacRepository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(organizationId, normalizedCode, hsnId)) {
            throw new IllegalArgumentException("HSN/SAC code '" + normalizedCode + "' already exists in this organization.");
        }
        validateDefaultTaxRate(organizationId, request.getDefaultTaxRateId());

        entity.setCode(normalizedCode);
        entity.setCodeType(request.getCodeType());
        entity.setDescription(request.getDescription().trim());
        entity.setDefaultTaxRateId(request.getDefaultTaxRateId());
        if (request.getIsActive() != null) {
            entity.setActive(request.getIsActive());
        }
        entity.setUpdatedBy(userId);

        return toHsnSacResponse(organizationId, hsnSacRepository.save(entity));
    }

    @Transactional
    public GstHsnSacResponse setHsnSacStatus(UUID organizationId, UUID hsnId, boolean active, UUID userId) {
        GstHsnSacCode entity = hsnSacRepository.findByIdAndOrganizationId(hsnId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("HSN/SAC code not found"));
        entity.setActive(active);
        entity.setUpdatedBy(userId);
        return toHsnSacResponse(organizationId, hsnSacRepository.save(entity));
    }

    // ==================== Helpers ====================

    private void validateOrgAccount(UUID organizationId, UUID accountId, String label) {
        if (accountId == null) return;
        accountRepository.findById(accountId)
                .filter(acc -> organizationId.equals(acc.getOrganizationId()))
                .orElseThrow(() -> new IllegalArgumentException(label + " does not belong to this organization."));
    }

    private void validateDefaultTaxRate(UUID organizationId, UUID taxRateId) {
        if (taxRateId == null) return;
        taxRateRepository.findByIdAndOrganizationId(taxRateId, organizationId)
                .orElseThrow(() -> new IllegalArgumentException("Default tax rate does not belong to this organization."));
    }

    private void validateTaxRateDatesAndAmounts(GstTaxRateRequest request) {
        if (request.getEffectiveTo() != null && request.getEffectiveTo().isBefore(request.getEffectiveFrom())) {
            throw new IllegalArgumentException("Effective-to date cannot be before effective-from date.");
        }
        if (request.getRatePercent().compareTo(BigDecimal.ZERO) < 0 || request.getRatePercent().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new IllegalArgumentException("Tax rate percentage must be between 0 and 100.");
        }
        BigDecimal cess = request.getCessPercent() != null ? request.getCessPercent() : BigDecimal.ZERO;
        if (cess.compareTo(BigDecimal.ZERO) < 0 || cess.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new IllegalArgumentException("Cess percentage must be between 0 and 100.");
        }
    }

    private void checkNoOverlappingActiveRate(UUID organizationId, String name, LocalDate newStart, LocalDate newEnd, UUID excludeId) {
        List<GstTaxRate> existing = taxRateRepository.findByOrganizationIdAndNameIgnoreCase(organizationId, name);
        for (GstTaxRate other : existing) {
            if (!other.isActive()) continue;
            if (excludeId != null && excludeId.equals(other.getId())) continue;
            if (datesOverlap(newStart, newEnd, other.getEffectiveFrom(), other.getEffectiveTo())) {
                throw new IllegalArgumentException(
                        "Overlapping effective date range for active GST rate '" + name + "'.");
            }
        }
    }

    private boolean datesOverlap(LocalDate aStart, LocalDate aEnd, LocalDate bStart, LocalDate bEnd) {
        boolean aEndsBeforeBStarts = aEnd != null && aEnd.isBefore(bStart);
        boolean bEndsBeforeAStarts = bEnd != null && bEnd.isBefore(aStart);
        return !aEndsBeforeBStarts && !bEndsBeforeAStarts;
    }

    private String normalizeAndValidateHsnSacCode(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("HSN/SAC code is required");
        }
        String normalized = code.trim().toUpperCase(Locale.ROOT);
        if (!HSN_SAC_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException("Invalid HSN/SAC code format. Expected 2-16 alphanumeric characters.");
        }
        return normalized;
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private GstSettingsResponse toSettingsResponse(GstSettings s) {
        GstSettingsResponse r = new GstSettingsResponse();
        r.setId(s.getId());
        r.setOrganizationId(s.getOrganizationId());
        r.setGstin(s.getGstin());
        r.setLegalName(s.getLegalName());
        r.setTradeName(s.getTradeName());
        r.setStateCode(s.getStateCode());
        r.setAddressLine1(s.getAddressLine1());
        r.setAddressLine2(s.getAddressLine2());
        r.setCity(s.getCity());
        r.setPincode(s.getPincode());
        r.setRegistrationType(s.getRegistrationType());
        r.setEffectiveFrom(s.getEffectiveFrom());
        r.setFilingFrequency(s.getFilingFrequency());
        r.setOutputCgstAccountId(s.getOutputCgstAccountId());
        r.setOutputSgstAccountId(s.getOutputSgstAccountId());
        r.setOutputIgstAccountId(s.getOutputIgstAccountId());
        r.setOutputCessAccountId(s.getOutputCessAccountId());
        r.setInputCgstAccountId(s.getInputCgstAccountId());
        r.setInputSgstAccountId(s.getInputSgstAccountId());
        r.setInputIgstAccountId(s.getInputIgstAccountId());
        r.setInputCessAccountId(s.getInputCessAccountId());
        r.setActive(s.isActive());
        r.setCreatedAt(s.getCreatedAt());
        r.setUpdatedAt(s.getUpdatedAt());
        return r;
    }

    private GstTaxRateResponse toTaxRateResponse(GstTaxRate t) {
        GstTaxRateResponse r = new GstTaxRateResponse();
        r.setId(t.getId());
        r.setOrganizationId(t.getOrganizationId());
        r.setName(t.getName());
        r.setDescription(t.getDescription());
        r.setRatePercent(t.getRatePercent());
        r.setCessPercent(t.getCessPercent());
        r.setEffectiveFrom(t.getEffectiveFrom());
        r.setEffectiveTo(t.getEffectiveTo());
        r.setActive(t.isActive());
        r.setCreatedAt(t.getCreatedAt());
        r.setUpdatedAt(t.getUpdatedAt());
        return r;
    }

    private GstHsnSacResponse toHsnSacResponse(UUID organizationId, GstHsnSacCode c) {
        GstHsnSacResponse r = new GstHsnSacResponse();
        r.setId(c.getId());
        r.setOrganizationId(c.getOrganizationId());
        r.setCode(c.getCode());
        r.setCodeType(c.getCodeType());
        r.setDescription(c.getDescription());
        r.setDefaultTaxRateId(c.getDefaultTaxRateId());
        if (c.getDefaultTaxRateId() != null) {
            taxRateRepository.findByIdAndOrganizationId(c.getDefaultTaxRateId(), organizationId)
                    .ifPresent(rate -> r.setDefaultTaxRateName(rate.getName()));
        }
        r.setActive(c.isActive());
        r.setCreatedAt(c.getCreatedAt());
        r.setUpdatedAt(c.getUpdatedAt());
        return r;
    }
}
