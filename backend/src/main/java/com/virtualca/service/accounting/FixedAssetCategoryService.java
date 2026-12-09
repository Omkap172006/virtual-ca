package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.fixedassets.FixedAssetCategoryRequest;
import com.virtualca.dto.accounting.fixedassets.FixedAssetCategoryResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.accounting.FixedAssetCategoryRepository;
import com.virtualca.repository.accounting.FixedAssetRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class FixedAssetCategoryService {

    private final FixedAssetCategoryRepository categoryRepository;
    private final FixedAssetRepository assetRepository;
    private final ChartOfAccountRepository accountRepository;
    private final AuditLogService auditLogService;

    public FixedAssetCategoryService(
            FixedAssetCategoryRepository categoryRepository,
            FixedAssetRepository assetRepository,
            ChartOfAccountRepository accountRepository,
            AuditLogService auditLogService) {
        this.categoryRepository = categoryRepository;
        this.assetRepository = assetRepository;
        this.accountRepository = accountRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<FixedAssetCategoryResponse> listCategories(UUID organizationId, boolean activeOnly) {
        List<FixedAssetCategory> list = activeOnly
                ? categoryRepository.findByOrganizationIdAndIsActiveTrueOrderByNameAsc(organizationId)
                : categoryRepository.findByOrganizationIdOrderByNameAsc(organizationId);
        return enrichList(organizationId, list);
    }

    @Transactional(readOnly = true)
    public FixedAssetCategoryResponse getCategory(UUID organizationId, UUID id) {
        FixedAssetCategory cat = categoryRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset category not found: " + id));
        return enrichList(organizationId, List.of(cat)).get(0);
    }

    @Transactional
    public FixedAssetCategoryResponse createCategory(
            UUID organizationId,
            FixedAssetCategoryRequest request,
            UUID actorUserId,
            String actorEmail) {
        validateCategoryRequest(request);
        String code = request.getCode().trim().toUpperCase(Locale.ROOT);
        if (categoryRepository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, code)) {
            throw new IllegalArgumentException("Fixed asset category code already exists in organization: " + code);
        }

        validateAccountMappings(organizationId, request);

        FixedAssetCategory cat = new FixedAssetCategory();
        cat.setOrganizationId(organizationId);
        cat.setCode(code);
        cat.setName(request.getName().trim());
        cat.setDescription(trimToNull(request.getDescription()));
        cat.setDefaultMethod(request.getDefaultMethod() != null ? request.getDefaultMethod() : DepreciationMethod.SLM);
        cat.setDefaultUsefulLifeMonths(request.getDefaultUsefulLifeMonths());
        cat.setDefaultResidualPercent(scalePercent(request.getDefaultResidualPercent()));
        cat.setAssetAccountId(request.getAssetAccountId());
        cat.setAccumDeprAccountId(request.getAccumDeprAccountId());
        cat.setDeprExpenseAccountId(request.getDeprExpenseAccountId());
        cat.setDisposalGainLossAccountId(request.getDisposalGainLossAccountId());
        cat.setActive(request.getIsActive() == null || request.getIsActive());
        cat.setCreatedBy(actorUserId);

        FixedAssetCategory saved = categoryRepository.saveAndFlush(cat);
        auditLogService.logEvent(
                organizationId,
                actorUserId,
                actorEmail,
                "FIXED_ASSET_CATEGORY_CREATED",
                "Created fixed asset category " + saved.getCode() + " (" + saved.getName() + ")");

        return enrichList(organizationId, List.of(saved)).get(0);
    }

    @Transactional
    public FixedAssetCategoryResponse updateCategory(
            UUID organizationId,
            UUID id,
            FixedAssetCategoryRequest request,
            UUID actorUserId,
            String actorEmail) {
        validateCategoryRequest(request);
        FixedAssetCategory cat = categoryRepository.findByIdAndOrganizationIdForUpdate(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset category not found: " + id));

        if (request.getVersion() != null && !Objects.equals(request.getVersion(), cat.getVersion())) {
            throw new OptimisticLockingFailureException("Fixed asset category was modified concurrently");
        }

        String code = request.getCode().trim().toUpperCase(Locale.ROOT);
        if (categoryRepository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(organizationId, code, id)) {
            throw new IllegalArgumentException("Fixed asset category code already exists in organization: " + code);
        }

        validateAccountMappings(organizationId, request);

        boolean referenced = assetRepository.existsByOrganizationIdAndCategoryId(organizationId, id);
        if (referenced) {
            if (!Objects.equals(cat.getAssetAccountId(), request.getAssetAccountId())
                    || !Objects.equals(cat.getAccumDeprAccountId(), request.getAccumDeprAccountId())
                    || !Objects.equals(cat.getDeprExpenseAccountId(), request.getDeprExpenseAccountId())
                    || !Objects.equals(cat.getDisposalGainLossAccountId(), request.getDisposalGainLossAccountId())) {
                throw new IllegalStateException("Cannot change GL account mappings for a category referenced by existing fixed assets");
            }
            if (Boolean.FALSE.equals(request.getIsActive())) {
                throw new IllegalStateException("Cannot deactivate a category referenced by existing fixed assets");
            }
        }

        cat.setCode(code);
        cat.setName(request.getName().trim());
        cat.setDescription(trimToNull(request.getDescription()));
        cat.setDefaultMethod(request.getDefaultMethod() != null ? request.getDefaultMethod() : DepreciationMethod.SLM);
        cat.setDefaultUsefulLifeMonths(request.getDefaultUsefulLifeMonths());
        cat.setDefaultResidualPercent(scalePercent(request.getDefaultResidualPercent()));
        cat.setAssetAccountId(request.getAssetAccountId());
        cat.setAccumDeprAccountId(request.getAccumDeprAccountId());
        cat.setDeprExpenseAccountId(request.getDeprExpenseAccountId());
        cat.setDisposalGainLossAccountId(request.getDisposalGainLossAccountId());
        if (request.getIsActive() != null) {
            cat.setActive(request.getIsActive());
        }

        FixedAssetCategory saved = categoryRepository.saveAndFlush(cat);
        auditLogService.logEvent(
                organizationId,
                actorUserId,
                actorEmail,
                "FIXED_ASSET_CATEGORY_UPDATED",
                "Updated fixed asset category " + saved.getCode() + " (" + saved.getName() + ")");

        return enrichList(organizationId, List.of(saved)).get(0);
    }

    private void validateCategoryRequest(FixedAssetCategoryRequest req) {
        if (req == null) throw new IllegalArgumentException("Category request is required");
        if (req.getCode() == null || req.getCode().isBlank()) throw new IllegalArgumentException("Category code is required");
        if (req.getName() == null || req.getName().isBlank()) throw new IllegalArgumentException("Category name is required");
        if (req.getDefaultUsefulLifeMonths() == null || req.getDefaultUsefulLifeMonths() <= 0) {
            throw new IllegalArgumentException("Default useful life in months must be positive");
        }
        BigDecimal resPct = req.getDefaultResidualPercent() != null ? req.getDefaultResidualPercent() : BigDecimal.ZERO;
        if (resPct.compareTo(BigDecimal.ZERO) < 0 || resPct.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("Default residual percent must be between 0 and 100");
        }
        if (req.getAssetAccountId() == null || req.getAccumDeprAccountId() == null
                || req.getDeprExpenseAccountId() == null || req.getDisposalGainLossAccountId() == null) {
            throw new IllegalArgumentException("All four GL account mappings are required");
        }
    }

    private void validateAccountMappings(UUID organizationId, FixedAssetCategoryRequest req) {
        ChartOfAccount assetAcc = requireActiveOrgAccount(organizationId, req.getAssetAccountId(), "Fixed asset");
        if (assetAcc.getAccountType() != AccountType.ASSET) {
            throw new IllegalArgumentException("Fixed asset account must be an ASSET ledger");
        }
        ChartOfAccount accumAcc = requireActiveOrgAccount(organizationId, req.getAccumDeprAccountId(), "Accumulated depreciation");
        if (accumAcc.getAccountType() != AccountType.ASSET) {
            throw new IllegalArgumentException("Accumulated depreciation account must be an ASSET contra-ledger");
        }
        if (assetAcc.getId().equals(accumAcc.getId())) {
            throw new IllegalArgumentException("Accumulated depreciation account must be distinct from the fixed asset account");
        }
        ChartOfAccount expAcc = requireActiveOrgAccount(organizationId, req.getDeprExpenseAccountId(), "Depreciation expense");
        if (expAcc.getAccountType() != AccountType.EXPENSE) {
            throw new IllegalArgumentException("Depreciation expense account must be an EXPENSE ledger");
        }
        ChartOfAccount dispAcc = requireActiveOrgAccount(organizationId, req.getDisposalGainLossAccountId(), "Disposal gain/loss");
        if (dispAcc.getAccountType() != AccountType.REVENUE && dispAcc.getAccountType() != AccountType.EXPENSE) {
            throw new IllegalArgumentException("Disposal gain/loss account must be a REVENUE or EXPENSE ledger");
        }
    }

    private ChartOfAccount requireActiveOrgAccount(UUID organizationId, UUID accountId, String label) {
        ChartOfAccount acc = accountRepository.findById(accountId)
                .filter(a -> organizationId.equals(a.getOrganizationId()))
                .orElseThrow(() -> new ResourceNotFoundException(label + " GL account not found in organization: " + accountId));
        if (!acc.isActive()) {
            throw new IllegalArgumentException(label + " GL account is inactive");
        }
        return acc;
    }

    private List<FixedAssetCategoryResponse> enrichList(UUID organizationId, List<FixedAssetCategory> categories) {
        if (categories.isEmpty()) return List.of();
        Set<UUID> coaIds = new HashSet<>();
        for (FixedAssetCategory c : categories) {
            coaIds.add(c.getAssetAccountId());
            coaIds.add(c.getAccumDeprAccountId());
            coaIds.add(c.getDeprExpenseAccountId());
            coaIds.add(c.getDisposalGainLossAccountId());
        }
        Map<UUID, ChartOfAccount> coaMap = accountRepository.findAllById(coaIds).stream()
                .filter(a -> organizationId.equals(a.getOrganizationId()))
                .collect(Collectors.toMap(ChartOfAccount::getId, a -> a));

        return categories.stream().map(c -> {
            FixedAssetCategoryResponse r = new FixedAssetCategoryResponse();
            r.setId(c.getId());
            r.setOrganizationId(c.getOrganizationId());
            r.setCode(c.getCode());
            r.setName(c.getName());
            r.setDescription(c.getDescription());
            r.setDefaultMethod(c.getDefaultMethod());
            r.setDefaultUsefulLifeMonths(c.getDefaultUsefulLifeMonths());
            r.setDefaultResidualPercent(c.getDefaultResidualPercent());
            r.setAssetAccountId(c.getAssetAccountId());
            r.setAssetAccountName(accountLabel(coaMap.get(c.getAssetAccountId())));
            r.setAccumDeprAccountId(c.getAccumDeprAccountId());
            r.setAccumDeprAccountName(accountLabel(coaMap.get(c.getAccumDeprAccountId())));
            r.setDeprExpenseAccountId(c.getDeprExpenseAccountId());
            r.setDeprExpenseAccountName(accountLabel(coaMap.get(c.getDeprExpenseAccountId())));
            r.setDisposalGainLossAccountId(c.getDisposalGainLossAccountId());
            r.setDisposalGainLossAccountName(accountLabel(coaMap.get(c.getDisposalGainLossAccountId())));
            r.setActive(c.isActive());
            r.setVersion(c.getVersion());
            r.setCreatedAt(c.getCreatedAt());
            r.setUpdatedAt(c.getUpdatedAt());
            return r;
        }).toList();
    }

    private static String accountLabel(ChartOfAccount acc) {
        if (acc == null) return null;
        return acc.getAccountCode() + " - " + acc.getAccountName();
    }

    private static BigDecimal scalePercent(BigDecimal raw) {
        BigDecimal v = raw != null ? raw : new BigDecimal("5.0000");
        return v.setScale(4, RoundingMode.HALF_UP);
    }

    private static String trimToNull(String s) {
        return (s != null && !s.isBlank()) ? s.trim() : null;
    }
}
