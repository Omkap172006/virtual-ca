package com.virtualca.service.accounting;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.fixedassets.*;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.accounting.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class FixedAssetReportService {

    private static final int SCALE = 4;

    private final FixedAssetRepository assetRepository;
    private final FixedAssetCategoryRepository categoryRepository;
    private final FixedAssetDepreciationScheduleRepository scheduleRepository;
    private final FixedAssetDisposalRepository disposalRepository;
    private final SupplierRepository supplierRepository;
    private final JournalEntryRepository journalEntryRepository;
    private final FixedAssetDisposalService disposalService;

    @PersistenceContext
    private EntityManager em;

    public FixedAssetReportService(
            FixedAssetRepository assetRepository,
            FixedAssetCategoryRepository categoryRepository,
            FixedAssetDepreciationScheduleRepository scheduleRepository,
            FixedAssetDisposalRepository disposalRepository,
            SupplierRepository supplierRepository,
            JournalEntryRepository journalEntryRepository,
            FixedAssetDisposalService disposalService) {
        this.assetRepository = assetRepository;
        this.categoryRepository = categoryRepository;
        this.scheduleRepository = scheduleRepository;
        this.disposalRepository = disposalRepository;
        this.supplierRepository = supplierRepository;
        this.journalEntryRepository = journalEntryRepository;
        this.disposalService = disposalService;
    }

    @Transactional(readOnly = true)
    public FixedAssetSummaryReportResponse getSummary(UUID organizationId, LocalDate fromDate, LocalDate toDate) {
        List<Object[]> statusAgg = em.createQuery(
                        "SELECT a.status, COUNT(a), COALESCE(SUM(a.cost), 0), COALESCE(SUM(a.accumulatedDepreciation), 0) " +
                        "FROM FixedAsset a WHERE a.organizationId = :orgId GROUP BY a.status", Object[].class)
                .setParameter("orgId", organizationId)
                .getResultList();

        long totalCount = 0, draftCount = 0, activeCount = 0, fullyDeprCount = 0, disposedCount = 0, writtenOffCount = 0;
        BigDecimal onBookCost = BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY);
        BigDecimal onBookAccum = BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY);

        for (Object[] row : statusAgg) {
            FixedAssetStatus st = (FixedAssetStatus) row[0];
            long cnt = ((Number) row[1]).longValue();
            BigDecimal sumCost = scaleMoney((BigDecimal) row[2]);
            BigDecimal sumAccum = scaleMoney((BigDecimal) row[3]);
            totalCount += cnt;
            switch (st) {
                case DRAFT -> draftCount += cnt;
                case ACTIVE -> {
                    activeCount += cnt;
                    onBookCost = onBookCost.add(sumCost);
                    onBookAccum = onBookAccum.add(sumAccum);
                }
                case FULLY_DEPRECIATED -> {
                    fullyDeprCount += cnt;
                    onBookCost = onBookCost.add(sumCost);
                    onBookAccum = onBookAccum.add(sumAccum);
                }
                case DISPOSED -> disposedCount += cnt;
                case WRITTEN_OFF -> writtenOffCount += cnt;
            }
        }

        StringBuilder depSql = new StringBuilder(
                "SELECT COALESCE(SUM(s.depreciationAmount), 0) FROM FixedAssetDepreciationSchedule s " +
                "WHERE s.organizationId = :orgId AND s.status = :st");
        if (fromDate != null) depSql.append(" AND s.postingDate >= :fromDate");
        if (toDate != null) depSql.append(" AND s.postingDate <= :toDate");
        var depQuery = em.createQuery(depSql.toString(), BigDecimal.class)
                .setParameter("orgId", organizationId)
                .setParameter("st", DepreciationScheduleStatus.POSTED);
        if (fromDate != null) depQuery.setParameter("fromDate", fromDate);
        if (toDate != null) depQuery.setParameter("toDate", toDate);
        BigDecimal periodDep = scaleMoney(depQuery.getSingleResult());

        StringBuilder dispSql = new StringBuilder(
                "SELECT COALESCE(SUM(d.proceedsAmount), 0), COALESCE(SUM(d.gainLossAmount), 0) FROM FixedAssetDisposal d " +
                "WHERE d.organizationId = :orgId AND d.status = :st");
        if (fromDate != null) dispSql.append(" AND d.disposalDate >= :fromDate");
        if (toDate != null) dispSql.append(" AND d.disposalDate <= :toDate");
        var dispQuery = em.createQuery(dispSql.toString(), Object[].class)
                .setParameter("orgId", organizationId)
                .setParameter("st", DisposalStatus.POSTED);
        if (fromDate != null) dispQuery.setParameter("fromDate", fromDate);
        if (toDate != null) dispQuery.setParameter("toDate", toDate);
        Object[] dispRow = dispQuery.getSingleResult();

        FixedAssetSummaryReportResponse resp = new FixedAssetSummaryReportResponse();
        resp.setFromDate(fromDate);
        resp.setToDate(toDate);
        resp.setTotalAssetCost(onBookCost.setScale(SCALE, RoundingMode.HALF_UP));
        resp.setTotalAccumulatedDepreciation(onBookAccum.setScale(SCALE, RoundingMode.HALF_UP));
        resp.setTotalNetBookValue(onBookCost.subtract(onBookAccum).setScale(SCALE, RoundingMode.HALF_UP));
        resp.setTotalCount(totalCount);
        resp.setDraftCount(draftCount);
        resp.setActiveCount(activeCount);
        resp.setFullyDepreciatedCount(fullyDeprCount);
        resp.setDisposedCount(disposedCount);
        resp.setWrittenOffCount(writtenOffCount);
        resp.setPeriodDepreciationPosted(periodDep);
        resp.setPeriodDisposalProceeds(scaleMoney((BigDecimal) dispRow[0]));
        resp.setPeriodDisposalGainLoss(scaleMoney((BigDecimal) dispRow[1]));
        return resp;
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<FixedAssetResponse> getRegisterReport(
            UUID organizationId,
            UUID categoryId,
            FixedAssetStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            String search,
            String sortBy,
            String sortDir,
            int page,
            int size) {
        Specification<FixedAsset> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("organizationId"), organizationId));
            if (categoryId != null) predicates.add(cb.equal(root.get("categoryId"), categoryId));
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            if (fromDate != null) predicates.add(cb.greaterThanOrEqualTo(root.get("acquisitionDate"), fromDate));
            if (toDate != null) predicates.add(cb.lessThanOrEqualTo(root.get("acquisitionDate"), toDate));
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

        String safeSort = switch (sortBy != null ? sortBy : "assetCode") {
            case "name", "acquisitionDate", "capitalizationDate", "cost", "status" -> sortBy;
            default -> "assetCode";
        };
        Sort.Direction dir = "desc".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC;
        PageRequest pageable = PageRequest.of(
                Math.max(0, page),
                Math.min(Math.max(1, size), 100),
                Sort.by(new Sort.Order(dir, safeSort), Sort.Order.asc("id")));

        Page<FixedAsset> pageObj = assetRepository.findAll(spec, pageable);
        List<FixedAsset> assets = pageObj.getContent();
        if (assets.isEmpty()) {
            return new PaginatedResponse<>(List.of(), pageObj.getNumber(), pageObj.getSize(), pageObj.getTotalElements(), pageObj.getTotalPages(), pageObj.isLast());
        }

        Set<UUID> catIds = assets.stream().map(FixedAsset::getCategoryId).collect(Collectors.toSet());
        Map<UUID, FixedAssetCategory> catMap = categoryRepository.findAllById(catIds).stream()
                .filter(c -> organizationId.equals(c.getOrganizationId()))
                .collect(Collectors.toMap(FixedAssetCategory::getId, c -> c));
        Set<UUID> supIds = assets.stream().map(FixedAsset::getSupplierId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<UUID, Supplier> supMap = supIds.isEmpty() ? Map.of() : supplierRepository.findAllById(supIds).stream()
                .filter(s -> organizationId.equals(s.getOrganizationId()))
                .collect(Collectors.toMap(Supplier::getId, s -> s));

        List<FixedAssetResponse> content = assets.stream().map(a -> {
            FixedAssetResponse r = new FixedAssetResponse();
            r.setId(a.getId());
            r.setOrganizationId(a.getOrganizationId());
            r.setCategoryId(a.getCategoryId());
            FixedAssetCategory c = catMap.get(a.getCategoryId());
            if (c != null) {
                r.setCategoryCode(c.getCode());
                r.setCategoryName(c.getName());
            }
            r.setAssetCode(a.getAssetCode());
            r.setName(a.getName());
            r.setDescription(a.getDescription());
            r.setSerialNumber(a.getSerialNumber());
            r.setSupplierId(a.getSupplierId());
            if (a.getSupplierId() != null && supMap.containsKey(a.getSupplierId())) {
                r.setSupplierName(supMap.get(a.getSupplierId()).getName());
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
            return r;
        }).toList();

        return new PaginatedResponse<>(content, pageObj.getNumber(), pageObj.getSize(), pageObj.getTotalElements(), pageObj.getTotalPages(), pageObj.isLast());
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<FixedAssetDepreciationReportItem> getDepreciationReport(
            UUID organizationId,
            UUID assetId,
            UUID categoryId,
            DepreciationScheduleStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            int page,
            int size) {
        Set<UUID> categoryAssetIds = null;
        if (categoryId != null) {
            categoryAssetIds = assetRepository.findAll((root, q, cb) -> cb.and(
                    cb.equal(root.get("organizationId"), organizationId),
                    cb.equal(root.get("categoryId"), categoryId)))
                    .stream().map(FixedAsset::getId).collect(Collectors.toSet());
            if (categoryAssetIds.isEmpty()) {
                return new PaginatedResponse<>(List.of(), Math.max(0, page), Math.min(Math.max(1, size), 100), 0, 0, true);
            }
        }
        final Set<UUID> filterAssetIds = categoryAssetIds;

        Specification<FixedAssetDepreciationSchedule> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("organizationId"), organizationId));
            if (assetId != null) predicates.add(cb.equal(root.get("assetId"), assetId));
            if (filterAssetIds != null) predicates.add(root.get("assetId").in(filterAssetIds));
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            if (fromDate != null) predicates.add(cb.greaterThanOrEqualTo(root.get("periodEndDate"), fromDate));
            if (toDate != null) predicates.add(cb.lessThanOrEqualTo(root.get("periodStartDate"), toDate));
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        PageRequest pageable = PageRequest.of(
                Math.max(0, page),
                Math.min(Math.max(1, size), 100),
                Sort.by(Sort.Order.desc("periodStartDate"), Sort.Order.asc("assetId"), Sort.Order.asc("periodNumber"), Sort.Order.desc("scheduleVersion")));

        Page<FixedAssetDepreciationSchedule> pageObj = scheduleRepository.findAll(spec, pageable);
        List<FixedAssetDepreciationSchedule> rows = pageObj.getContent();
        if (rows.isEmpty()) {
            return new PaginatedResponse<>(List.of(), pageObj.getNumber(), pageObj.getSize(), pageObj.getTotalElements(), pageObj.getTotalPages(), pageObj.isLast());
        }

        Set<UUID> assetIds = rows.stream().map(FixedAssetDepreciationSchedule::getAssetId).collect(Collectors.toSet());
        Map<UUID, FixedAsset> assetMap = assetRepository.findAllById(assetIds).stream()
                .filter(a -> organizationId.equals(a.getOrganizationId()))
                .collect(Collectors.toMap(FixedAsset::getId, a -> a));
        Set<UUID> catIds = assetMap.values().stream().map(FixedAsset::getCategoryId).collect(Collectors.toSet());
        Map<UUID, String> catNameMap = categoryRepository.findAllById(catIds).stream()
                .filter(c -> organizationId.equals(c.getOrganizationId()))
                .collect(Collectors.toMap(FixedAssetCategory::getId, FixedAssetCategory::getName));
        Set<UUID> jeIds = rows.stream().map(FixedAssetDepreciationSchedule::getJournalEntryId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<UUID, String> jeMap = jeIds.isEmpty() ? Map.of() : journalEntryRepository.findAllById(jeIds).stream()
                .filter(je -> organizationId.equals(je.getOrganizationId()))
                .collect(Collectors.toMap(JournalEntry::getId, JournalEntry::getEntryNumber));

        List<FixedAssetDepreciationReportItem> content = rows.stream().map(s -> {
            FixedAssetDepreciationReportItem item = new FixedAssetDepreciationReportItem();
            item.setScheduleLineId(s.getId());
            item.setAssetId(s.getAssetId());
            FixedAsset a = assetMap.get(s.getAssetId());
            if (a != null) {
                item.setAssetCode(a.getAssetCode());
                item.setAssetName(a.getName());
                item.setCategoryName(catNameMap.get(a.getCategoryId()));
            }
            item.setScheduleVersion(s.getScheduleVersion());
            item.setPeriodNumber(s.getPeriodNumber());
            item.setPeriodStartDate(s.getPeriodStartDate());
            item.setPeriodEndDate(s.getPeriodEndDate());
            item.setMethod(s.getCalculationMethod());
            item.setScheduledAmount(s.getDepreciationAmount());
            item.setPostedAmount(s.getStatus() == DepreciationScheduleStatus.POSTED
                    ? s.getDepreciationAmount()
                    : BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY));
            item.setClosingAccumulatedDepreciation(s.getClosingAccumulatedDepreciation());
            item.setRemainingBookValue(s.getClosingNbv());
            item.setStatus(s.getStatus());
            item.setJournalEntryId(s.getJournalEntryId());
            if (s.getJournalEntryId() != null) item.setJournalEntryNumber(jeMap.get(s.getJournalEntryId()));
            item.setPostingDate(s.getPostingDate());
            return item;
        }).toList();

        return new PaginatedResponse<>(content, pageObj.getNumber(), pageObj.getSize(), pageObj.getTotalElements(), pageObj.getTotalPages(), pageObj.isLast());
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<FixedAssetMovementReportItem> getMovementReport(
            UUID organizationId,
            UUID assetId,
            String movementType,
            LocalDate fromDate,
            LocalDate toDate,
            int page,
            int size) {
        List<FixedAssetMovementReportItem> all = new ArrayList<>();

        // 1. Capitalizations
        if (movementType == null || movementType.isBlank() || "CAPITALIZATION".equalsIgnoreCase(movementType)) {
            List<FixedAsset> capAssets = assetRepository.findAll((root, q, cb) -> {
                List<Predicate> p = new ArrayList<>();
                p.add(cb.equal(root.get("organizationId"), organizationId));
                p.add(cb.isNotNull(root.get("capitalizationDate")));
                p.add(cb.notEqual(root.get("status"), FixedAssetStatus.DRAFT));
                if (assetId != null) p.add(cb.equal(root.get("id"), assetId));
                if (fromDate != null) p.add(cb.greaterThanOrEqualTo(root.get("capitalizationDate"), fromDate));
                if (toDate != null) p.add(cb.lessThanOrEqualTo(root.get("capitalizationDate"), toDate));
                return cb.and(p.toArray(new Predicate[0]));
            });
            for (FixedAsset a : capAssets) {
                FixedAssetMovementReportItem m = new FixedAssetMovementReportItem();
                m.setMovementType("CAPITALIZATION");
                m.setTransactionDate(a.getCapitalizationDate());
                m.setAssetId(a.getId());
                m.setAssetCode(a.getAssetCode());
                m.setAssetName(a.getName());
                m.setAmount(scaleMoney(a.getCost()));
                m.setStatus("POSTED");
                m.setJournalEntryId(a.getCapitalizationJournalEntryId());
                m.setDescription("Capitalized via " + (a.getCapitalizationSource() != null ? a.getCapitalizationSource() : "DIRECT"));
                all.add(m);
            }
        }

        // 2. Depreciation Postings & Reversals (exclude SUPERSEDED and PLANNED)
        List<FixedAssetDepreciationSchedule> depRows = scheduleRepository.findAll((root, q, cb) -> {
            List<Predicate> p = new ArrayList<>();
            p.add(cb.equal(root.get("organizationId"), organizationId));
            p.add(root.get("status").in(DepreciationScheduleStatus.POSTED, DepreciationScheduleStatus.REVERSED));
            if (assetId != null) p.add(cb.equal(root.get("assetId"), assetId));
            if (fromDate != null) p.add(cb.greaterThanOrEqualTo(root.get("postingDate"), fromDate));
            if (toDate != null) p.add(cb.lessThanOrEqualTo(root.get("postingDate"), toDate));
            return cb.and(p.toArray(new Predicate[0]));
        });
        Map<UUID, FixedAsset> assetLookup = depRows.isEmpty() && all.isEmpty() ? Map.of() :
                assetRepository.findAll((r, q, cb) -> cb.equal(r.get("organizationId"), organizationId))
                        .stream().collect(Collectors.toMap(FixedAsset::getId, a -> a));

        for (FixedAssetDepreciationSchedule s : depRows) {
            FixedAsset a = assetLookup.get(s.getAssetId());
            String type = s.getStatus() == DepreciationScheduleStatus.REVERSED ? "DEPRECIATION_REVERSED" : "DEPRECIATION_POSTED";
            if (movementType == null || movementType.isBlank() || type.equalsIgnoreCase(movementType)) {
                FixedAssetMovementReportItem m = new FixedAssetMovementReportItem();
                m.setMovementType(type);
                m.setTransactionDate(s.getPostingDate() != null ? s.getPostingDate() : s.getPeriodEndDate());
                m.setAssetId(s.getAssetId());
                if (a != null) {
                    m.setAssetCode(a.getAssetCode());
                    m.setAssetName(a.getName());
                }
                m.setAmount(s.getDepreciationAmount());
                m.setStatus(s.getStatus().name());
                m.setJournalEntryId(s.getStatus() == DepreciationScheduleStatus.REVERSED
                        ? s.getReversalJournalEntryId() : s.getJournalEntryId());
                m.setDescription("Period #" + s.getPeriodNumber() + (s.getReversalReason() != null ? " (" + s.getReversalReason() + ")" : ""));
                all.add(m);
            }
        }

        // 3. Disposals & Write-offs & Reversals
        List<FixedAssetDisposal> dispRows = disposalRepository.findAll((root, q, cb) -> {
            List<Predicate> p = new ArrayList<>();
            p.add(cb.equal(root.get("organizationId"), organizationId));
            if (assetId != null) p.add(cb.equal(root.get("assetId"), assetId));
            if (fromDate != null) p.add(cb.greaterThanOrEqualTo(root.get("disposalDate"), fromDate));
            if (toDate != null) p.add(cb.lessThanOrEqualTo(root.get("disposalDate"), toDate));
            return cb.and(p.toArray(new Predicate[0]));
        });
        for (FixedAssetDisposal d : dispRows) {
            FixedAsset a = assetLookup.get(d.getAssetId());
            String type = d.getStatus() == DisposalStatus.REVERSED
                    ? "DISPOSAL_REVERSED"
                    : (d.getDisposalType() == DisposalType.SALE ? "DISPOSAL_SALE" : "DISPOSAL_WRITE_OFF");
            if (movementType == null || movementType.isBlank() || type.equalsIgnoreCase(movementType)) {
                FixedAssetMovementReportItem m = new FixedAssetMovementReportItem();
                m.setMovementType(type);
                m.setTransactionDate(d.getDisposalDate());
                m.setAssetId(d.getAssetId());
                if (a != null) {
                    m.setAssetCode(a.getAssetCode());
                    m.setAssetName(a.getName());
                }
                m.setAmount(d.getNetBookValue());
                m.setStatus(d.getStatus().name());
                m.setJournalEntryId(d.getStatus() == DisposalStatus.REVERSED
                        ? d.getReversalJournalEntryId() : d.getJournalEntryId());
                m.setDescription(d.getReason());
                all.add(m);
            }
        }

        // Enrich JE numbers
        Set<UUID> jeIds = all.stream().map(FixedAssetMovementReportItem::getJournalEntryId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<UUID, String> jeMap = jeIds.isEmpty() ? Map.of() : journalEntryRepository.findAllById(jeIds).stream()
                .filter(je -> organizationId.equals(je.getOrganizationId()))
                .collect(Collectors.toMap(JournalEntry::getId, JournalEntry::getEntryNumber));
        for (FixedAssetMovementReportItem m : all) {
            if (m.getJournalEntryId() != null) m.setJournalEntryNumber(jeMap.get(m.getJournalEntryId()));
        }

        all.sort(Comparator.comparing(FixedAssetMovementReportItem::getTransactionDate, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(FixedAssetMovementReportItem::getAssetCode, Comparator.nullsLast(String::compareTo))
                .thenComparing(FixedAssetMovementReportItem::getMovementType));

        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        int start = safePage * safeSize;
        int end = Math.min(start + safeSize, all.size());
        List<FixedAssetMovementReportItem> slice = start < all.size() ? all.subList(start, end) : List.of();
        int totalPages = all.isEmpty() ? 0 : (int) Math.ceil((double) all.size() / safeSize);
        return new PaginatedResponse<>(slice, safePage, safeSize, all.size(), totalPages, safePage + 1 >= totalPages);
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<FixedAssetDisposalResponse> getDisposalReport(
            UUID organizationId,
            DisposalType disposalType,
            DisposalStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            int page,
            int size) {
        return disposalService.listDisposals(organizationId, disposalType, status, fromDate, toDate, page, size);
    }

    private static BigDecimal scaleMoney(BigDecimal raw) {
        if (raw == null) return BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY);
        return raw.setScale(SCALE, RoundingMode.HALF_UP);
    }
}
