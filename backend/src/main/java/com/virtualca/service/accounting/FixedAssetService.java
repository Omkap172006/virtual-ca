package com.virtualca.service.accounting;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.fixedassets.FixedAssetRequest;
import com.virtualca.dto.accounting.fixedassets.FixedAssetResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.accounting.FixedAssetCategoryRepository;
import com.virtualca.repository.accounting.FixedAssetRepository;
import com.virtualca.repository.accounting.SupplierRepository;
import com.virtualca.service.AuditLogService;
import jakarta.persistence.criteria.Predicate;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class FixedAssetService {

    private static final int SCALE = 4;

    private final FixedAssetRepository assetRepository;
    private final FixedAssetCategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;
    private final AuditLogService auditLogService;

    public FixedAssetService(
            FixedAssetRepository assetRepository,
            FixedAssetCategoryRepository categoryRepository,
            SupplierRepository supplierRepository,
            AuditLogService auditLogService) {
        this.assetRepository = assetRepository;
        this.categoryRepository = categoryRepository;
        this.supplierRepository = supplierRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<FixedAssetResponse> listAssets(
            UUID organizationId,
            UUID categoryId,
            FixedAssetStatus status,
            String search,
            int page,
            int size) {
        Specification<FixedAsset> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("organizationId"), organizationId));
            if (categoryId != null) predicates.add(cb.equal(root.get("categoryId"), categoryId));
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("assetCode")), pattern),
                        cb.like(cb.lower(root.get("name")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("serialNumber"), "")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        PageRequest pageable = PageRequest.of(
                Math.max(0, page),
                Math.min(Math.max(1, size), 100),
                Sort.by(Sort.Order.asc("assetCode"), Sort.Order.asc("id")));
        Page<FixedAsset> pageObj = assetRepository.findAll(spec, pageable);
        List<FixedAssetResponse> content = enrichList(organizationId, pageObj.getContent());
        return new PaginatedResponse<>(
                content, pageObj.getNumber(), pageObj.getSize(), pageObj.getTotalElements(), pageObj.getTotalPages(), pageObj.isLast());
    }

    @Transactional(readOnly = true)
    public FixedAssetResponse getAsset(UUID organizationId, UUID id) {
        FixedAsset asset = assetRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset not found: " + id));
        return enrichList(organizationId, List.of(asset)).get(0);
    }

    @Transactional
    public FixedAssetResponse createAsset(
            UUID organizationId,
            FixedAssetRequest request,
            UUID actorUserId,
            String actorEmail) {
        validateBasicRequest(request);
        String code = request.getAssetCode().trim().toUpperCase(Locale.ROOT);
        if (assetRepository.existsByOrganizationIdAndAssetCodeIgnoreCase(organizationId, code)) {
            throw new IllegalArgumentException("Fixed asset code already exists in organization: " + code);
        }

        FixedAssetCategory cat = categoryRepository.findByIdAndOrganizationId(request.getCategoryId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset category not found: " + request.getCategoryId()));
        if (!cat.isActive()) {
            throw new IllegalStateException("Cannot create asset in an inactive category");
        }
        if (request.getSupplierId() != null) {
            supplierRepository.findById(request.getSupplierId())
                    .filter(s -> organizationId.equals(s.getOrganizationId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Supplier not found in organization: " + request.getSupplierId()));
        }

        BigDecimal cost = scaleMoney(request.getCost());
        BigDecimal residual = request.getResidualValue() != null
                ? scaleMoney(request.getResidualValue())
                : cost.multiply(cat.getDefaultResidualPercent()).divide(new BigDecimal("100"), SCALE, RoundingMode.HALF_UP);
        int lifeMonths = request.getUsefulLifeMonths() != null ? request.getUsefulLifeMonths() : cat.getDefaultUsefulLifeMonths();
        DepreciationMethod method = request.getDepreciationMethod() != null ? request.getDepreciationMethod() : cat.getDefaultMethod();

        validateFinancialParameters(cost, residual, lifeMonths, method, request.getWdvAnnualRate());

        FixedAsset asset = new FixedAsset();
        asset.setOrganizationId(organizationId);
        asset.setCategoryId(cat.getId());
        asset.setAssetCode(code);
        asset.setName(request.getName().trim());
        asset.setDescription(trimToNull(request.getDescription()));
        asset.setSerialNumber(trimToNull(request.getSerialNumber()));
        asset.setSupplierId(request.getSupplierId());
        asset.setAcquisitionDate(request.getAcquisitionDate());
        asset.setCapitalizationDate(request.getCapitalizationDate());
        asset.setCost(cost);
        asset.setResidualValue(residual);
        asset.setUsefulLifeMonths(lifeMonths);
        asset.setDepreciationMethod(method);
        asset.setWdvAnnualRate(request.getWdvAnnualRate() != null ? request.getWdvAnnualRate().setScale(4, RoundingMode.HALF_UP) : null);
        asset.setAccumulatedDepreciation(BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY));
        asset.setStatus(FixedAssetStatus.DRAFT);
        asset.setCreatedBy(actorUserId);

        FixedAsset saved = assetRepository.saveAndFlush(asset);
        auditLogService.logEvent(
                organizationId,
                actorUserId,
                actorEmail,
                "FIXED_ASSET_CREATED",
                "Created fixed asset " + saved.getAssetCode() + " (" + saved.getName() + ", Cost: " + saved.getCost() + ")");

        return enrichList(organizationId, List.of(saved)).get(0);
    }

    @Transactional
    public FixedAssetResponse updateAsset(
            UUID organizationId,
            UUID id,
            FixedAssetRequest request,
            UUID actorUserId,
            String actorEmail) {
        validateBasicRequest(request);
        FixedAsset asset = assetRepository.findByIdAndOrganizationIdForUpdate(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset not found: " + id));

        if (request.getVersion() != null && !Objects.equals(request.getVersion(), asset.getVersion())) {
            throw new OptimisticLockingFailureException("Fixed asset was modified concurrently");
        }
        if (asset.getStatus() != FixedAssetStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT fixed assets can be edited through asset master update");
        }

        String code = request.getAssetCode().trim().toUpperCase(Locale.ROOT);
        if (assetRepository.existsByOrganizationIdAndAssetCodeIgnoreCaseAndIdNot(organizationId, code, id)) {
            throw new IllegalArgumentException("Fixed asset code already exists in organization: " + code);
        }

        FixedAssetCategory cat = categoryRepository.findByIdAndOrganizationId(request.getCategoryId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset category not found: " + request.getCategoryId()));
        if (!cat.isActive()) {
            throw new IllegalStateException("Cannot assign asset to an inactive category");
        }
        if (request.getSupplierId() != null) {
            supplierRepository.findById(request.getSupplierId())
                    .filter(s -> organizationId.equals(s.getOrganizationId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Supplier not found in organization: " + request.getSupplierId()));
        }

        BigDecimal cost = scaleMoney(request.getCost());
        BigDecimal residual = request.getResidualValue() != null
                ? scaleMoney(request.getResidualValue())
                : cost.multiply(cat.getDefaultResidualPercent()).divide(new BigDecimal("100"), SCALE, RoundingMode.HALF_UP);
        int lifeMonths = request.getUsefulLifeMonths() != null ? request.getUsefulLifeMonths() : cat.getDefaultUsefulLifeMonths();
        DepreciationMethod method = request.getDepreciationMethod() != null ? request.getDepreciationMethod() : cat.getDefaultMethod();

        validateFinancialParameters(cost, residual, lifeMonths, method, request.getWdvAnnualRate());

        asset.setCategoryId(cat.getId());
        asset.setAssetCode(code);
        asset.setName(request.getName().trim());
        asset.setDescription(trimToNull(request.getDescription()));
        asset.setSerialNumber(trimToNull(request.getSerialNumber()));
        asset.setSupplierId(request.getSupplierId());
        asset.setAcquisitionDate(request.getAcquisitionDate());
        asset.setCapitalizationDate(request.getCapitalizationDate());
        asset.setCost(cost);
        asset.setResidualValue(residual);
        asset.setUsefulLifeMonths(lifeMonths);
        asset.setDepreciationMethod(method);
        asset.setWdvAnnualRate(request.getWdvAnnualRate() != null ? request.getWdvAnnualRate().setScale(4, RoundingMode.HALF_UP) : null);

        FixedAsset saved = assetRepository.saveAndFlush(asset);
        auditLogService.logEvent(
                organizationId,
                actorUserId,
                actorEmail,
                "FIXED_ASSET_UPDATED",
                "Updated fixed asset " + saved.getAssetCode() + " (" + saved.getName() + ")");

        return enrichList(organizationId, List.of(saved)).get(0);
    }

    private void validateBasicRequest(FixedAssetRequest req) {
        if (req == null) throw new IllegalArgumentException("Fixed asset request is required");
        if (req.getCategoryId() == null) throw new IllegalArgumentException("Asset category is required");
        if (req.getAssetCode() == null || req.getAssetCode().isBlank()) throw new IllegalArgumentException("Asset code is required");
        if (req.getName() == null || req.getName().isBlank()) throw new IllegalArgumentException("Asset name is required");
        if (req.getAcquisitionDate() == null) throw new IllegalArgumentException("Acquisition date is required");
        if (req.getCost() == null) throw new IllegalArgumentException("Original cost is required");
    }

    private void validateFinancialParameters(
            BigDecimal cost, BigDecimal residual, int lifeMonths, DepreciationMethod method, BigDecimal wdvRate) {
        if (cost.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Asset cost must be positive");
        }
        if (residual.compareTo(BigDecimal.ZERO) < 0 || residual.compareTo(cost) > 0) {
            throw new IllegalArgumentException("Residual value must be between 0 and original cost");
        }
        if (lifeMonths <= 0) {
            throw new IllegalArgumentException("Useful life in months must be positive");
        }
        if (wdvRate != null && (wdvRate.compareTo(BigDecimal.ZERO) <= 0 || wdvRate.compareTo(new BigDecimal("100")) > 0)) {
            throw new IllegalArgumentException("WDV annual rate must be between 0 and 100");
        }
    }

    private List<FixedAssetResponse> enrichList(UUID organizationId, List<FixedAsset> assets) {
        if (assets.isEmpty()) return List.of();
        Set<UUID> catIds = assets.stream().map(FixedAsset::getCategoryId).collect(Collectors.toSet());
        Set<UUID> supIds = assets.stream().map(FixedAsset::getSupplierId).filter(Objects::nonNull).collect(Collectors.toSet());

        Map<UUID, FixedAssetCategory> catMap = categoryRepository.findAllById(catIds).stream()
                .filter(c -> organizationId.equals(c.getOrganizationId()))
                .collect(Collectors.toMap(FixedAssetCategory::getId, c -> c));
        Map<UUID, Supplier> supMap = supIds.isEmpty()
                ? Map.of()
                : supplierRepository.findAllById(supIds).stream()
                        .filter(s -> organizationId.equals(s.getOrganizationId()))
                        .collect(Collectors.toMap(Supplier::getId, s -> s));

        return assets.stream().map(a -> {
            FixedAssetResponse r = new FixedAssetResponse();
            r.setId(a.getId());
            r.setOrganizationId(a.getOrganizationId());
            r.setCategoryId(a.getCategoryId());
            FixedAssetCategory cat = catMap.get(a.getCategoryId());
            if (cat != null) {
                r.setCategoryCode(cat.getCode());
                r.setCategoryName(cat.getName());
            }
            r.setAssetCode(a.getAssetCode());
            r.setName(a.getName());
            r.setDescription(a.getDescription());
            r.setSerialNumber(a.getSerialNumber());
            r.setSupplierId(a.getSupplierId());
            if (a.getSupplierId() != null) {
                Supplier s = supMap.get(a.getSupplierId());
                if (s != null) r.setSupplierName(s.getName());
            }
            r.setAcquisitionDate(a.getAcquisitionDate());
            r.setCapitalizationDate(a.getCapitalizationDate());
            BigDecimal cost = scaleMoney(a.getCost());
            BigDecimal accum = scaleMoney(a.getAccumulatedDepreciation());
            r.setCost(cost);
            r.setResidualValue(scaleMoney(a.getResidualValue()));
            r.setUsefulLifeMonths(a.getUsefulLifeMonths());
            r.setDepreciationMethod(a.getDepreciationMethod());
            r.setWdvAnnualRate(a.getWdvAnnualRate());
            r.setAccumulatedDepreciation(accum);
            r.setNetBookValue(cost.subtract(accum));
            r.setStatus(a.getStatus());
            r.setCapitalizationJournalEntryId(a.getCapitalizationJournalEntryId());
            r.setVersion(a.getVersion());
            r.setCreatedAt(a.getCreatedAt());
            r.setUpdatedAt(a.getUpdatedAt());
            return r;
        }).toList();
    }

    private static BigDecimal scaleMoney(BigDecimal raw) {
        if (raw == null) return BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY);
        return raw.setScale(SCALE, RoundingMode.HALF_UP);
    }

    private static String trimToNull(String s) {
        return (s != null && !s.isBlank()) ? s.trim() : null;
    }
}
