package com.virtualca.service.accounting;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.JournalEntryLineRequest;
import com.virtualca.dto.accounting.JournalEntryRequest;
import com.virtualca.dto.accounting.JournalEntryResponse;
import com.virtualca.dto.accounting.fixedassets.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.accounting.*;
import com.virtualca.service.AuditLogService;
import jakarta.persistence.criteria.Predicate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class FixedAssetService {

    private static final int SCALE = 4;

    private final FixedAssetRepository assetRepository;
    private final FixedAssetCategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;
    private final AuditLogService auditLogService;

    @Autowired(required = false)
    private ChartOfAccountRepository accountRepository;
    @Autowired(required = false)
    private AccountingVoucherRepository voucherRepository;
    @Autowired(required = false)
    private JournalEntryRepository journalEntryRepository;
    @Autowired(required = false)
    private JournalEntryLineRepository journalEntryLineRepository;
    @Autowired(required = false)
    private AccountingPeriodService periodService;
    @Autowired(required = false)
    private DoubleEntryAccountingEngine doubleEntryEngine;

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

    @Autowired
    public FixedAssetService(
            FixedAssetRepository assetRepository,
            FixedAssetCategoryRepository categoryRepository,
            SupplierRepository supplierRepository,
            AuditLogService auditLogService,
            ChartOfAccountRepository accountRepository,
            AccountingVoucherRepository voucherRepository,
            JournalEntryRepository journalEntryRepository,
            JournalEntryLineRepository journalEntryLineRepository,
            AccountingPeriodService periodService,
            DoubleEntryAccountingEngine doubleEntryEngine) {
        this(assetRepository, categoryRepository, supplierRepository, auditLogService);
        this.accountRepository = accountRepository;
        this.voucherRepository = voucherRepository;
        this.journalEntryRepository = journalEntryRepository;
        this.journalEntryLineRepository = journalEntryLineRepository;
        this.periodService = periodService;
        this.doubleEntryEngine = doubleEntryEngine;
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
            r.setCapitalizationSource(a.getCapitalizationSource());
            r.setCapitalizationVoucherId(a.getCapitalizationVoucherId());
            r.setVersion(a.getVersion());
            r.setCreatedAt(a.getCreatedAt());
            r.setUpdatedAt(a.getUpdatedAt());
            return r;
        }).toList();
    }

    @Transactional(readOnly = true)
    public FixedAssetCapitalizationOptionsResponse getCapitalizationOptions(UUID organizationId, UUID assetId) {
        FixedAsset asset = assetRepository.findByIdAndOrganizationId(assetId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset not found: " + assetId));
        FixedAssetCategory cat = categoryRepository.findByIdAndOrganizationId(asset.getCategoryId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset category not found: " + asset.getCategoryId()));

        ChartOfAccount assetAcc = accountRepository.findById(cat.getAssetAccountId())
                .filter(a -> organizationId.equals(a.getOrganizationId()))
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset GL account not found"));

        List<ChartOfAccount> activeAccounts = accountRepository.findByOrganizationIdAndIsActiveTrueOrderByAccountCodeAsc(organizationId);
        List<FixedAssetCapitalizationOptionsResponse.FundingAccountOption> fundingOptions = activeAccounts.stream()
                .filter(a -> a.getAccountType() == AccountType.ASSET || a.getAccountType() == AccountType.LIABILITY)
                .filter(a -> !a.getId().equals(cat.getAssetAccountId()) && !a.getId().equals(cat.getAccumDeprAccountId()))
                .map(a -> {
                    FixedAssetCapitalizationOptionsResponse.FundingAccountOption opt =
                            new FixedAssetCapitalizationOptionsResponse.FundingAccountOption();
                    opt.setId(a.getId());
                    opt.setAccountCode(a.getAccountCode());
                    opt.setAccountName(a.getAccountName());
                    opt.setAccountType(a.getAccountType().name());
                    opt.setAccountSubtype(a.getAccountSubtype());
                    return opt;
                })
                .toList();

        List<AccountingVoucher> postedVouchers = voucherRepository
                .findByOrganizationIdAndStatusOrderByVoucherDateDescCreatedAtDesc(organizationId, "POSTED");
        List<FixedAssetCapitalizationOptionsResponse.EligibleTransactionOption> voucherOptions = new ArrayList<>();
        for (AccountingVoucher v : postedVouchers) {
            if (v.getReversedByVoucherId() != null || v.getReversalOfVoucherId() != null || v.getJournalEntryId() == null) {
                continue;
            }
            if (asset.getSupplierId() != null && v.getSupplierId() != null && !asset.getSupplierId().equals(v.getSupplierId())) {
                continue;
            }
            if (assetRepository.existsByOrganizationIdAndCapitalizationVoucherId(organizationId, v.getId())
                    || assetRepository.existsByOrganizationIdAndCapitalizationJournalEntryId(organizationId, v.getJournalEntryId())) {
                continue;
            }
            BigDecimal debitToAsset = sumDebitForAccount(v.getJournalEntryId(), cat.getAssetAccountId());
            if (debitToAsset.compareTo(scaleMoney(asset.getCost())) < 0) {
                continue;
            }
            FixedAssetCapitalizationOptionsResponse.EligibleTransactionOption opt =
                    new FixedAssetCapitalizationOptionsResponse.EligibleTransactionOption();
            opt.setId(v.getId());
            opt.setNumber(v.getVoucherNumber());
            opt.setDate(v.getVoucherDate());
            opt.setAmount(v.getAmount());
            opt.setReferenceNumber(v.getReferenceNumber());
            opt.setDescription(v.getNarration() != null ? v.getNarration() : v.getDescription());
            opt.setJournalEntryId(v.getJournalEntryId());
            opt.setSupplierId(v.getSupplierId());
            voucherOptions.add(opt);
        }

        List<JournalEntry> postedEntries = journalEntryRepository
                .findByOrganizationIdAndStatusOrderByEntryDateDescCreatedAtDesc(organizationId, JournalEntryStatus.POSTED);
        List<FixedAssetCapitalizationOptionsResponse.EligibleTransactionOption> jeOptions = new ArrayList<>();
        for (JournalEntry je : postedEntries) {
            if (je.getReversedByEntryId() != null || je.getReversalOfEntryId() != null) {
                continue;
            }
            if (assetRepository.existsByOrganizationIdAndCapitalizationJournalEntryId(organizationId, je.getId())) {
                continue;
            }
            BigDecimal debitToAsset = sumDebitForAccount(je.getId(), cat.getAssetAccountId());
            if (debitToAsset.compareTo(scaleMoney(asset.getCost())) < 0) {
                continue;
            }
            FixedAssetCapitalizationOptionsResponse.EligibleTransactionOption opt =
                    new FixedAssetCapitalizationOptionsResponse.EligibleTransactionOption();
            opt.setId(je.getId());
            opt.setNumber(je.getEntryNumber());
            opt.setDate(je.getEntryDate());
            opt.setAmount(je.getTotalDebit());
            opt.setReferenceNumber(je.getReferenceNumber());
            opt.setDescription(je.getDescription());
            opt.setJournalEntryId(je.getId());
            jeOptions.add(opt);
        }

        FixedAssetCapitalizationOptionsResponse resp = new FixedAssetCapitalizationOptionsResponse();
        resp.setAssetId(asset.getId());
        resp.setAssetCode(asset.getAssetCode());
        resp.setAssetName(asset.getName());
        resp.setAssetCost(scaleMoney(asset.getCost()));
        resp.setAssetAccountId(assetAcc.getId());
        resp.setAssetAccountCode(assetAcc.getAccountCode());
        resp.setAssetAccountName(assetAcc.getAccountName());
        resp.setEligibleVouchers(voucherOptions);
        resp.setEligibleJournalEntries(jeOptions);
        resp.setFundingAccounts(fundingOptions);
        return resp;
    }

    @Transactional(readOnly = true)
    public FixedAssetCapitalizationResponse getCapitalization(UUID organizationId, UUID assetId) {
        FixedAsset asset = assetRepository.findByIdAndOrganizationId(assetId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset not found: " + assetId));
        if (asset.getStatus() == FixedAssetStatus.DRAFT || asset.getCapitalizationJournalEntryId() == null) {
            throw new ResourceNotFoundException("Fixed asset is not yet capitalized: " + assetId);
        }
        FixedAssetCategory cat = categoryRepository.findByIdAndOrganizationId(asset.getCategoryId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset category not found: " + asset.getCategoryId()));
        return buildCapitalizationResponse(organizationId, asset, cat, false);
    }

    @Transactional
    public FixedAssetCapitalizationResponse capitalizeAsset(
            UUID organizationId,
            UUID assetId,
            FixedAssetCapitalizeRequest request,
            UUID actorUserId,
            String actorEmail) {
        if (request == null || request.getSourceType() == null) {
            throw new IllegalArgumentException("Capitalization sourceType is required");
        }
        String idemKey = trimToNull(request.getIdempotencyKey());
        if (idemKey != null) {
            Optional<FixedAsset> existingByIdem = assetRepository
                    .findByOrganizationIdAndCapitalizationIdempotencyKey(organizationId, idemKey);
            if (existingByIdem.isPresent()) {
                FixedAsset existing = existingByIdem.get();
                if (!existing.getId().equals(assetId)) {
                    throw new IllegalStateException("Idempotency key has already been used for another fixed asset");
                }
                FixedAssetCategory cat = categoryRepository.findByIdAndOrganizationId(existing.getCategoryId(), organizationId)
                        .orElseThrow(() -> new ResourceNotFoundException("Fixed asset category not found"));
                return buildCapitalizationResponse(organizationId, existing, cat, true);
            }
        }

        FixedAsset asset = assetRepository.findByIdAndOrganizationIdForUpdate(assetId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset not found: " + assetId));

        if (asset.getStatus() != FixedAssetStatus.DRAFT) {
            if (idemKey != null && idemKey.equals(asset.getCapitalizationIdempotencyKey())) {
                FixedAssetCategory cat = categoryRepository.findByIdAndOrganizationId(asset.getCategoryId(), organizationId)
                        .orElseThrow(() -> new ResourceNotFoundException("Fixed asset category not found"));
                return buildCapitalizationResponse(organizationId, asset, cat, true);
            }
            throw new IllegalStateException("Only DRAFT fixed assets can be capitalized");
        }
        if (asset.getCapitalizationJournalEntryId() != null) {
            throw new IllegalStateException("Fixed asset is already capitalized");
        }

        FixedAssetCategory cat = categoryRepository.findByIdAndOrganizationId(asset.getCategoryId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset category not found: " + asset.getCategoryId()));

        LocalDate capDate = request.getCapitalizationDate() != null
                ? request.getCapitalizationDate()
                : asset.getCapitalizationDate();
        if (capDate == null) {
            throw new IllegalArgumentException("Capitalization date is required");
        }
        periodService.validatePeriodIsOpenForDate(organizationId, capDate);

        BigDecimal assetCost = scaleMoney(asset.getCost());
        BigDecimal capAmount = request.getCapitalizationAmount() != null
                ? scaleMoney(request.getCapitalizationAmount())
                : assetCost;
        if (capAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Capitalization amount must be positive");
        }
        if (capAmount.compareTo(assetCost) != 0) {
            throw new IllegalArgumentException("Capitalization amount must equal asset cost (" + assetCost + ")");
        }

        UUID linkedVoucherId = null;
        UUID linkedJournalEntryId;
        UUID linkedFundingAccountId = null;

        if (request.getSourceType() == CapitalizationSource.EXISTING_TRANSACTION) {
            if (request.getVoucherId() == null && request.getJournalEntryId() == null) {
                throw new IllegalArgumentException("Voucher ID or Journal Entry ID is required for existing transaction capitalization");
            }
            UUID jeId;
            if (request.getVoucherId() != null) {
                AccountingVoucher voucher = voucherRepository.findByIdAndOrganizationIdForUpdate(request.getVoucherId(), organizationId)
                        .orElseThrow(() -> new ResourceNotFoundException("Voucher not found in organization: " + request.getVoucherId()));
                if (!"POSTED".equals(voucher.getStatus()) || voucher.getReversedByVoucherId() != null || voucher.getReversalOfVoucherId() != null) {
                    throw new IllegalStateException("Only active POSTED vouchers can be capitalized");
                }
                if (voucher.getJournalEntryId() == null) {
                    throw new IllegalStateException("Voucher has no linked posted journal entry");
                }
                if (asset.getSupplierId() != null && voucher.getSupplierId() != null
                        && !asset.getSupplierId().equals(voucher.getSupplierId())) {
                    throw new IllegalArgumentException("Selected voucher supplier does not match asset supplier");
                }
                if (assetRepository.existsByOrganizationIdAndCapitalizationVoucherId(organizationId, voucher.getId())) {
                    throw new IllegalStateException("Selected voucher has already been capitalized");
                }
                linkedVoucherId = voucher.getId();
                jeId = voucher.getJournalEntryId();
            } else {
                jeId = request.getJournalEntryId();
            }

            JournalEntry je = journalEntryRepository.findByIdAndOrganizationIdForUpdate(jeId, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Journal entry not found in organization: " + jeId));
            if (je.getStatus() != JournalEntryStatus.POSTED || je.getReversedByEntryId() != null || je.getReversalOfEntryId() != null) {
                throw new IllegalStateException("Only active POSTED journal entries can be capitalized");
            }
            if (assetRepository.existsByOrganizationIdAndCapitalizationJournalEntryId(organizationId, je.getId())) {
                throw new IllegalStateException("Selected journal entry has already been capitalized");
            }
            BigDecimal debitToAsset = sumDebitForAccount(je.getId(), cat.getAssetAccountId());
            if (debitToAsset.compareTo(capAmount) < 0) {
                throw new IllegalArgumentException("Selected transaction does not debit the category fixed asset account for the full capitalization amount");
            }
            linkedJournalEntryId = je.getId();
        } else {
            if (request.getFundingAccountId() == null) {
                throw new IllegalArgumentException("Funding account is required for direct acquisition");
            }
            ChartOfAccount fundingAcc = accountRepository.findById(request.getFundingAccountId())
                    .filter(a -> organizationId.equals(a.getOrganizationId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Funding account not found in organization: " + request.getFundingAccountId()));
            if (!fundingAcc.isActive()) {
                throw new IllegalArgumentException("Funding account is inactive");
            }
            if (fundingAcc.getAccountType() != AccountType.ASSET && fundingAcc.getAccountType() != AccountType.LIABILITY) {
                throw new IllegalArgumentException("Funding account must be an ASSET (Bank/Cash/Clearing) or LIABILITY (Payable) ledger");
            }
            if (fundingAcc.getId().equals(cat.getAssetAccountId()) || fundingAcc.getId().equals(cat.getAccumDeprAccountId())) {
                throw new IllegalArgumentException("Funding account must be distinct from the fixed asset and accumulated depreciation accounts");
            }

            String ref = trimToNull(request.getReferenceNumber()) != null
                    ? trimToNull(request.getReferenceNumber())
                    : "CAP-" + asset.getAssetCode();
            String desc = trimToNull(request.getDescription()) != null
                    ? trimToNull(request.getDescription())
                    : "Capitalization of fixed asset " + asset.getAssetCode() + " (" + asset.getName() + ")";

            JournalEntryRequest jeReq = new JournalEntryRequest();
            jeReq.setEntryDate(capDate);
            jeReq.setReferenceNumber(ref);
            jeReq.setDescription(desc);
            jeReq.setAutoPost(true);
            jeReq.setLines(List.of(
                    new JournalEntryLineRequest(cat.getAssetAccountId(), capAmount, BigDecimal.ZERO, desc),
                    new JournalEntryLineRequest(fundingAcc.getId(), BigDecimal.ZERO, capAmount, desc)
            ));

            JournalEntryResponse postedJe = doubleEntryEngine.createJournalEntry(organizationId, jeReq, actorUserId, actorEmail);
            linkedJournalEntryId = postedJe.getId();
            linkedFundingAccountId = fundingAcc.getId();
        }

        asset.setStatus(FixedAssetStatus.ACTIVE);
        asset.setCapitalizationDate(capDate);
        asset.setCapitalizationSource(request.getSourceType());
        asset.setCapitalizationVoucherId(linkedVoucherId);
        asset.setCapitalizationJournalEntryId(linkedJournalEntryId);
        asset.setCapitalizationFundingAccountId(linkedFundingAccountId);
        asset.setCapitalizationAmount(capAmount);
        asset.setCapitalizationIdempotencyKey(idemKey);
        asset.setCapitalizedBy(actorUserId);
        asset.setCapitalizedAt(OffsetDateTime.now());

        FixedAsset saved = assetRepository.saveAndFlush(asset);
        auditLogService.logEvent(
                organizationId,
                actorUserId,
                actorEmail,
                "FIXED_ASSET_CAPITALIZED",
                "Capitalized fixed asset " + saved.getAssetCode() + " via " + request.getSourceType()
                        + " (Amount: " + capAmount + ", JE: " + linkedJournalEntryId + ")");

        return buildCapitalizationResponse(organizationId, saved, cat, false);
    }

    private BigDecimal sumDebitForAccount(UUID journalEntryId, UUID accountId) {
        return journalEntryLineRepository.findByJournalEntryIdOrderByLineNumberAsc(journalEntryId).stream()
                .filter(l -> accountId.equals(l.getAccountId()) && l.getDebitAmount() != null)
                .map(JournalEntryLine::getDebitAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(SCALE, RoundingMode.HALF_UP);
    }

    private FixedAssetCapitalizationResponse buildCapitalizationResponse(
            UUID organizationId, FixedAsset asset, FixedAssetCategory cat, boolean replay) {
        FixedAssetCapitalizationResponse resp = new FixedAssetCapitalizationResponse();
        resp.setAssetId(asset.getId());
        resp.setAssetCode(asset.getAssetCode());
        resp.setAssetName(asset.getName());
        resp.setStatus(asset.getStatus());
        resp.setSourceType(asset.getCapitalizationSource());
        resp.setCapitalizationDate(asset.getCapitalizationDate());
        resp.setCapitalizationAmount(scaleMoney(asset.getCapitalizationAmount() != null ? asset.getCapitalizationAmount() : asset.getCost()));
        resp.setAssetAccountId(cat.getAssetAccountId());
        if (accountRepository != null) {
            accountRepository.findById(cat.getAssetAccountId())
                    .filter(a -> organizationId.equals(a.getOrganizationId()))
                    .ifPresent(a -> resp.setAssetAccountName(a.getAccountName()));
            if (asset.getCapitalizationFundingAccountId() != null) {
                resp.setFundingAccountId(asset.getCapitalizationFundingAccountId());
                accountRepository.findById(asset.getCapitalizationFundingAccountId())
                        .filter(a -> organizationId.equals(a.getOrganizationId()))
                        .ifPresent(a -> resp.setFundingAccountName(a.getAccountName()));
            }
        }
        if (asset.getCapitalizationVoucherId() != null) {
            resp.setVoucherId(asset.getCapitalizationVoucherId());
            if (voucherRepository != null) {
                voucherRepository.findById(asset.getCapitalizationVoucherId())
                        .filter(v -> organizationId.equals(v.getOrganizationId()))
                        .ifPresent(v -> resp.setVoucherNumber(v.getVoucherNumber()));
            }
        }
        if (asset.getCapitalizationJournalEntryId() != null) {
            resp.setJournalEntryId(asset.getCapitalizationJournalEntryId());
            if (journalEntryRepository != null) {
                journalEntryRepository.findById(asset.getCapitalizationJournalEntryId())
                        .filter(je -> organizationId.equals(je.getOrganizationId()))
                        .ifPresent(je -> resp.setJournalEntryNumber(je.getEntryNumber()));
            }
        }
        resp.setIdempotencyKey(asset.getCapitalizationIdempotencyKey());
        resp.setCapitalizedAt(asset.getCapitalizedAt());
        resp.setIdempotentReplay(replay);
        return resp;
    }

    private static BigDecimal scaleMoney(BigDecimal raw) {
        if (raw == null) return BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY);
        return raw.setScale(SCALE, RoundingMode.HALF_UP);
    }

    private static String trimToNull(String s) {
        return (s != null && !s.isBlank()) ? s.trim() : null;
    }
}
