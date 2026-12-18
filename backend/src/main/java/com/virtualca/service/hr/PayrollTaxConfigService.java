package com.virtualca.service.hr;

import com.virtualca.dto.hr.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.hr.*;
import com.virtualca.repository.hr.PayrollTaxConfigRepository;
import com.virtualca.repository.hr.PayrollTaxRuleRepository;
import com.virtualca.repository.hr.PayrollTaxSlabRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.*;

@Service
public class PayrollTaxConfigService {

    private final PayrollTaxConfigRepository configRepository;
    private final PayrollTaxSlabRepository slabRepository;
    private final PayrollTaxRuleRepository ruleRepository;
    private final AuditLogService auditLogService;

    public PayrollTaxConfigService(PayrollTaxConfigRepository configRepository,
                                   PayrollTaxSlabRepository slabRepository,
                                   PayrollTaxRuleRepository ruleRepository,
                                   AuditLogService auditLogService) {
        this.configRepository = configRepository;
        this.slabRepository = slabRepository;
        this.ruleRepository = ruleRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public PayrollTaxConfigResponse createDraft(UUID organizationId, PayrollTaxConfigRequest request,
                                              UUID actorUserId, String actorEmail) {
        validateRequest(request);
        int nextVersion = configRepository.findMaxVersion(organizationId, request.getFinancialYear().trim(), request.getRegime()) + 1;

        PayrollTaxConfig cfg = new PayrollTaxConfig();
        cfg.setOrganizationId(organizationId);
        cfg.setFinancialYear(request.getFinancialYear().trim());
        cfg.setAssessmentYear(request.getAssessmentYear() != null ? request.getAssessmentYear().trim() : null);
        cfg.setRegime(request.getRegime());
        cfg.setConfigVersion(nextVersion);
        cfg.setStatus(TaxConfigStatus.DRAFT);
        cfg.setCreatedBy(actorUserId);
        applyFields(cfg, request);

        PayrollTaxConfig saved = configRepository.save(cfg);
        List<PayrollTaxSlab> slabs = saveSlabs(organizationId, saved.getId(), request.getSlabs());
        List<PayrollTaxRule> rules = saveRules(organizationId, saved.getId(), request.getRules());

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_TAX_CONFIG_DRAFT_CREATED",
                "Created draft tax config " + saved.getFinancialYear() + " " + saved.getRegime() + " v" + saved.getConfigVersion());
        return toResponse(saved, slabs, rules);
    }

    @Transactional
    public PayrollTaxConfigResponse updateDraft(UUID organizationId, UUID configId, PayrollTaxConfigRequest request,
                                              UUID actorUserId, String actorEmail) {
        PayrollTaxConfig cfg = configRepository.findByIdAndOrganizationIdForUpdate(configId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Tax configuration not found"));
        if (cfg.getStatus() != TaxConfigStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT tax configurations can be edited; create a new version instead");
        }
        validateRequest(request);

        cfg.setAssessmentYear(request.getAssessmentYear() != null ? request.getAssessmentYear().trim() : null);
        applyFields(cfg, request);
        PayrollTaxConfig saved = configRepository.save(cfg);

        slabRepository.deleteByOrganizationIdAndTaxConfigId(organizationId, saved.getId());
        ruleRepository.deleteByOrganizationIdAndTaxConfigId(organizationId, saved.getId());
        slabRepository.flush();
        ruleRepository.flush();

        List<PayrollTaxSlab> slabs = saveSlabs(organizationId, saved.getId(), request.getSlabs());
        List<PayrollTaxRule> rules = saveRules(organizationId, saved.getId(), request.getRules());

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_TAX_CONFIG_DRAFT_UPDATED",
                "Updated draft tax config " + saved.getId() + " v" + saved.getConfigVersion());
        return toResponse(saved, slabs, rules);
    }

    @Transactional
    public PayrollTaxConfigResponse publish(UUID organizationId, UUID configId, UUID actorUserId, String actorEmail) {
        PayrollTaxConfig cfg = configRepository.findByIdAndOrganizationIdForUpdate(configId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Tax configuration not found"));
        if (cfg.getStatus() != TaxConfigStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT tax configurations can be published (current: " + cfg.getStatus() + ")");
        }
        List<PayrollTaxSlab> slabs = slabRepository.findByOrganizationIdAndTaxConfigIdOrderByDisplayOrderAscLowerBoundAsc(organizationId, cfg.getId());
        validateSlabsEntity(slabs);

        configRepository.findByOrganizationIdAndFinancialYearAndRegimeAndStatus(
                organizationId, cfg.getFinancialYear(), cfg.getRegime(), TaxConfigStatus.ACTIVE)
                .ifPresent(existing -> {
                    existing.setStatus(TaxConfigStatus.ARCHIVED);
                    existing.setArchivedAt(OffsetDateTime.now());
                    configRepository.saveAndFlush(existing);
                });

        cfg.setStatus(TaxConfigStatus.ACTIVE);
        cfg.setApprovedBy(actorUserId);
        cfg.setApprovedAt(OffsetDateTime.now());
        PayrollTaxConfig saved = configRepository.save(cfg);

        List<PayrollTaxRule> rules = ruleRepository.findByOrganizationIdAndTaxConfigIdOrderByDisplayOrderAsc(organizationId, cfg.getId());
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_TAX_CONFIG_PUBLISHED",
                "Published tax config " + saved.getFinancialYear() + " " + saved.getRegime() + " v" + saved.getConfigVersion());
        return toResponse(saved, slabs, rules);
    }

    @Transactional(readOnly = true)
    public List<PayrollTaxConfigResponse> list(UUID organizationId, String financialYear) {
        List<PayrollTaxConfig> list = (financialYear != null && !financialYear.isBlank())
                ? configRepository.findByOrganizationIdAndFinancialYearOrderByRegimeAscConfigVersionDesc(organizationId, financialYear.trim())
                : configRepository.findByOrganizationIdOrderByFinancialYearDescRegimeAscConfigVersionDesc(organizationId);
        return list.stream().map(c -> toResponse(
                c,
                slabRepository.findByOrganizationIdAndTaxConfigIdOrderByDisplayOrderAscLowerBoundAsc(organizationId, c.getId()),
                ruleRepository.findByOrganizationIdAndTaxConfigIdOrderByDisplayOrderAsc(organizationId, c.getId())
        )).toList();
    }

    @Transactional(readOnly = true)
    public PayrollTaxConfigResponse getById(UUID organizationId, UUID configId) {
        PayrollTaxConfig c = configRepository.findByIdAndOrganizationId(configId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Tax configuration not found"));
        return toResponse(
                c,
                slabRepository.findByOrganizationIdAndTaxConfigIdOrderByDisplayOrderAscLowerBoundAsc(organizationId, c.getId()),
                ruleRepository.findByOrganizationIdAndTaxConfigIdOrderByDisplayOrderAsc(organizationId, c.getId())
        );
    }

    private void applyFields(PayrollTaxConfig cfg, PayrollTaxConfigRequest req) {
        cfg.setEffectiveStartDate(req.getEffectiveStartDate());
        cfg.setEffectiveEndDate(req.getEffectiveEndDate());
        cfg.setStandardDeduction(req.getStandardDeduction());
        cfg.setRebateEnabled(req.isRebateEnabled());
        cfg.setRebateIncomeLimit(req.getRebateIncomeLimit());
        cfg.setRebateMaxAmount(req.getRebateMaxAmount());
        cfg.setSurchargeEnabled(req.isSurchargeEnabled());
        cfg.setMarginalReliefEnabled(req.isMarginalReliefEnabled());
        cfg.setCessRatePercent(req.getCessRatePercent());
        cfg.setRoundingMode(req.getRoundingMode() != null ? req.getRoundingMode().trim().toUpperCase() : "HALF_UP");
        cfg.setRoundingScale(req.getRoundingScale());
        cfg.setSampleConfig(req.isSampleConfig());
        cfg.setUnsupportedRuleFlag(req.isUnsupportedRuleFlag());
        cfg.setUnsupportedRuleNote(req.getUnsupportedRuleNote() != null ? req.getUnsupportedRuleNote().trim() : null);
    }

    private void validateRequest(PayrollTaxConfigRequest req) {
        if (req.getEffectiveEndDate().isBefore(req.getEffectiveStartDate())) {
            throw new IllegalArgumentException("Effective end date cannot be before effective start date");
        }
        try {
            RoundingMode.valueOf(req.getRoundingMode() != null ? req.getRoundingMode().trim().toUpperCase() : "HALF_UP");
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid rounding mode: " + req.getRoundingMode());
        }
        if (req.isRebateEnabled() && (req.getRebateIncomeLimit() == null || req.getRebateMaxAmount() == null)) {
            throw new IllegalArgumentException("Rebate income limit and maximum rebate amount are required when rebate is enabled");
        }
        validateSlabsDto(req.getSlabs());
    }

    private void validateSlabsDto(List<TaxSlabDto> slabs) {
        if (slabs == null || slabs.isEmpty()) {
            throw new IllegalArgumentException("At least one tax slab is required");
        }
        List<TaxSlabDto> sorted = slabs.stream()
                .sorted(Comparator.comparing(TaxSlabDto::getLowerBound))
                .toList();
        for (int i = 0; i < sorted.size(); i++) {
            TaxSlabDto cur = sorted.get(i);
            if (cur.getLowerBound().compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Tax slab lower bound cannot be negative");
            }
            if (cur.getUpperBound() != null && cur.getUpperBound().compareTo(cur.getLowerBound()) <= 0) {
                throw new IllegalArgumentException("Tax slab upper bound must exceed lower bound");
            }
            if (cur.getUpperBound() == null && i < sorted.size() - 1) {
                throw new IllegalArgumentException("Only the highest tax slab may have an unbounded upper limit");
            }
            if (i > 0) {
                TaxSlabDto prev = sorted.get(i - 1);
                if (prev.getUpperBound() == null || cur.getLowerBound().compareTo(prev.getUpperBound()) < 0) {
                    throw new IllegalArgumentException("Tax slabs must not overlap");
                }
            }
        }
    }

    private void validateSlabsEntity(List<PayrollTaxSlab> slabs) {
        if (slabs.isEmpty()) {
            throw new IllegalArgumentException("Cannot publish a tax configuration with no slabs");
        }
    }

    private List<PayrollTaxSlab> saveSlabs(UUID orgId, UUID cfgId, List<TaxSlabDto> dtos) {
        List<PayrollTaxSlab> out = new ArrayList<>();
        int idx = 1;
        for (TaxSlabDto dto : dtos) {
            PayrollTaxSlab s = new PayrollTaxSlab();
            s.setOrganizationId(orgId);
            s.setTaxConfigId(cfgId);
            s.setLowerBound(dto.getLowerBound());
            s.setUpperBound(dto.getUpperBound());
            s.setTaxRatePercent(dto.getTaxRatePercent());
            s.setDisplayOrder(dto.getDisplayOrder() > 0 ? dto.getDisplayOrder() : idx++);
            out.add(slabRepository.save(s));
        }
        return out;
    }

    private List<PayrollTaxRule> saveRules(UUID orgId, UUID cfgId, List<TaxRuleDto> dtos) {
        if (dtos == null || dtos.isEmpty()) return List.of();
        List<PayrollTaxRule> out = new ArrayList<>();
        int idx = 1;
        for (TaxRuleDto dto : dtos) {
            PayrollTaxRule r = new PayrollTaxRule();
            r.setOrganizationId(orgId);
            r.setTaxConfigId(cfgId);
            r.setRuleType(dto.getRuleType());
            r.setCategoryCode(dto.getCategoryCode().trim().toUpperCase());
            r.setCategoryName(dto.getCategoryName() != null ? dto.getCategoryName().trim() : null);
            r.setThresholdFrom(dto.getThresholdFrom());
            r.setThresholdTo(dto.getThresholdTo());
            r.setRatePercent(dto.getRatePercent());
            r.setMaxLimitAmount(dto.getMaxLimitAmount());
            r.setRequiresApproval(dto.isRequiresApproval());
            r.setDisplayOrder(dto.getDisplayOrder() > 0 ? dto.getDisplayOrder() : idx++);
            out.add(ruleRepository.save(r));
        }
        return out;
    }

    private PayrollTaxConfigResponse toResponse(PayrollTaxConfig c, List<PayrollTaxSlab> slabs, List<PayrollTaxRule> rules) {
        PayrollTaxConfigResponse r = new PayrollTaxConfigResponse();
        r.setId(c.getId());
        r.setOrganizationId(c.getOrganizationId());
        r.setFinancialYear(c.getFinancialYear());
        r.setAssessmentYear(c.getAssessmentYear());
        r.setRegime(c.getRegime());
        r.setConfigVersion(c.getConfigVersion());
        r.setEffectiveStartDate(c.getEffectiveStartDate());
        r.setEffectiveEndDate(c.getEffectiveEndDate());
        r.setStatus(c.getStatus());
        r.setStandardDeduction(c.getStandardDeduction());
        r.setRebateEnabled(c.isRebateEnabled());
        r.setRebateIncomeLimit(c.getRebateIncomeLimit());
        r.setRebateMaxAmount(c.getRebateMaxAmount());
        r.setSurchargeEnabled(c.isSurchargeEnabled());
        r.setMarginalReliefEnabled(c.isMarginalReliefEnabled());
        r.setCessRatePercent(c.getCessRatePercent());
        r.setRoundingMode(c.getRoundingMode());
        r.setRoundingScale(c.getRoundingScale());
        r.setSampleConfig(c.isSampleConfig());
        r.setUnsupportedRuleFlag(c.isUnsupportedRuleFlag());
        r.setUnsupportedRuleNote(c.getUnsupportedRuleNote());
        r.setCreatedBy(c.getCreatedBy());
        r.setApprovedBy(c.getApprovedBy());
        r.setApprovedAt(c.getApprovedAt());
        r.setArchivedAt(c.getArchivedAt());
        r.setCreatedAt(c.getCreatedAt());
        r.setUpdatedAt(c.getUpdatedAt());
        r.setSlabs(slabs.stream().map(s -> {
            TaxSlabDto dto = new TaxSlabDto();
            dto.setId(s.getId());
            dto.setLowerBound(s.getLowerBound());
            dto.setUpperBound(s.getUpperBound());
            dto.setTaxRatePercent(s.getTaxRatePercent());
            dto.setDisplayOrder(s.getDisplayOrder());
            return dto;
        }).toList());
        r.setRules(rules.stream().map(ru -> {
            TaxRuleDto dto = new TaxRuleDto();
            dto.setId(ru.getId());
            dto.setRuleType(ru.getRuleType());
            dto.setCategoryCode(ru.getCategoryCode());
            dto.setCategoryName(ru.getCategoryName());
            dto.setThresholdFrom(ru.getThresholdFrom());
            dto.setThresholdTo(ru.getThresholdTo());
            dto.setRatePercent(ru.getRatePercent());
            dto.setMaxLimitAmount(ru.getMaxLimitAmount());
            dto.setRequiresApproval(ru.isRequiresApproval());
            dto.setDisplayOrder(ru.getDisplayOrder());
            return dto;
        }).toList());
        return r;
    }
}
