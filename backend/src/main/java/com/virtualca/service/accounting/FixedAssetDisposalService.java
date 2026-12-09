package com.virtualca.service.accounting;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.JournalEntryLineRequest;
import com.virtualca.dto.accounting.JournalEntryRequest;
import com.virtualca.dto.accounting.JournalEntryResponse;
import com.virtualca.dto.accounting.fixedassets.FixedAssetDisposalPreviewResponse;
import com.virtualca.dto.accounting.fixedassets.FixedAssetDisposalPreviewResponse.JournalLinePreview;
import com.virtualca.dto.accounting.fixedassets.FixedAssetDisposalRequest;
import com.virtualca.dto.accounting.fixedassets.FixedAssetDisposalResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.accounting.*;
import com.virtualca.service.AuditLogService;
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
import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class FixedAssetDisposalService {

    private static final int SCALE = 4;

    private final FixedAssetRepository assetRepository;
    private final FixedAssetCategoryRepository categoryRepository;
    private final FixedAssetDisposalRepository disposalRepository;
    private final FixedAssetDepreciationScheduleRepository scheduleRepository;
    private final ChartOfAccountRepository accountRepository;
    private final JournalEntryRepository journalEntryRepository;
    private final AccountingPeriodRepository periodRepository;
    private final AccountingPeriodService periodService;
    private final DoubleEntryAccountingEngine doubleEntryEngine;
    private final AuditLogService auditLogService;

    public FixedAssetDisposalService(
            FixedAssetRepository assetRepository,
            FixedAssetCategoryRepository categoryRepository,
            FixedAssetDisposalRepository disposalRepository,
            FixedAssetDepreciationScheduleRepository scheduleRepository,
            ChartOfAccountRepository accountRepository,
            JournalEntryRepository journalEntryRepository,
            AccountingPeriodRepository periodRepository,
            AccountingPeriodService periodService,
            DoubleEntryAccountingEngine doubleEntryEngine,
            AuditLogService auditLogService) {
        this.assetRepository = assetRepository;
        this.categoryRepository = categoryRepository;
        this.disposalRepository = disposalRepository;
        this.scheduleRepository = scheduleRepository;
        this.accountRepository = accountRepository;
        this.journalEntryRepository = journalEntryRepository;
        this.periodRepository = periodRepository;
        this.periodService = periodService;
        this.doubleEntryEngine = doubleEntryEngine;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public FixedAssetDisposalPreviewResponse previewDisposal(
            UUID organizationId, UUID assetId, FixedAssetDisposalRequest request) {
        FixedAsset asset = assetRepository.findByIdAndOrganizationId(assetId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset not found: " + assetId));
        FixedAssetCategory cat = categoryRepository.findByIdAndOrganizationId(asset.getCategoryId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset category not found: " + asset.getCategoryId()));

        ValidatedDisposalPlan plan = validateAndBuildPlan(organizationId, asset, cat, request);
        UUID periodId = periodService.findPeriodIdForDate(organizationId, plan.disposalDate).orElse(null);
        String periodName = periodId != null
                ? periodRepository.findById(periodId).map(AccountingPeriod::getPeriodName).orElse(null)
                : null;

        FixedAssetDisposalPreviewResponse resp = new FixedAssetDisposalPreviewResponse();
        resp.setAssetId(asset.getId());
        resp.setAssetCode(asset.getAssetCode());
        resp.setAssetName(asset.getName());
        resp.setDisposalType(plan.disposalType);
        resp.setDisposalDate(plan.disposalDate);
        resp.setAccountingPeriodId(periodId);
        resp.setAccountingPeriodName(periodName);
        resp.setAssetCost(plan.cost);
        resp.setAccumulatedDepreciation(plan.accumDepr);
        resp.setNetBookValue(plan.nbv);
        resp.setProceedsAmount(plan.proceeds);
        resp.setGainLossAmount(plan.gainLoss);
        if (plan.proceedsAccount != null) {
            resp.setProceedsAccountId(plan.proceedsAccount.getId());
            resp.setProceedsAccountName(plan.proceedsAccount.getAccountCode() + " — " + plan.proceedsAccount.getAccountName());
        }
        resp.setGainLossAccountId(plan.gainLossAccount.getId());
        resp.setGainLossAccountName(plan.gainLossAccount.getAccountCode() + " — " + plan.gainLossAccount.getAccountName());
        resp.setJournalLines(plan.previewLines);
        return resp;
    }

    @Transactional
    public FixedAssetDisposalResponse disposeAsset(
            UUID organizationId,
            UUID assetId,
            FixedAssetDisposalRequest request,
            UUID actorUserId,
            String actorEmail) {
        String idemKey = request != null ? trimToNull(request.getIdempotencyKey()) : null;
        if (idemKey != null) {
            Optional<FixedAssetDisposal> existing = disposalRepository
                    .findByOrganizationIdAndIdempotencyKey(organizationId, idemKey);
            if (existing.isPresent()) {
                FixedAssetDisposal d = existing.get();
                if (!d.getAssetId().equals(assetId)) {
                    throw new IllegalStateException("Idempotency key has already been used for another asset disposal");
                }
                return enrichList(organizationId, List.of(d), true).get(0);
            }
        }

        FixedAsset asset = assetRepository.findByIdAndOrganizationIdForUpdate(assetId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset not found: " + assetId));
        FixedAssetCategory cat = categoryRepository.findByIdAndOrganizationId(asset.getCategoryId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset category not found: " + asset.getCategoryId()));

        ValidatedDisposalPlan plan = validateAndBuildPlan(organizationId, asset, cat, request);
        UUID periodId = periodService.findPeriodIdForDate(organizationId, plan.disposalDate).orElse(null);

        JournalEntryRequest jeReq = new JournalEntryRequest();
        jeReq.setEntryDate(plan.disposalDate);
        jeReq.setReferenceNumber((plan.disposalType == DisposalType.SALE ? "SALE-" : "WO-") + asset.getAssetCode());
        jeReq.setDescription(plan.disposalType + " of fixed asset " + asset.getAssetCode() + " (" + asset.getName() + "): " + plan.reason);
        jeReq.setAutoPost(true);
        jeReq.setLines(plan.jeLines);

        JournalEntryResponse postedJe = doubleEntryEngine.createJournalEntry(organizationId, jeReq, actorUserId, actorEmail);

        // Supersede future PLANNED schedule lines
        List<FixedAssetDepreciationSchedule> plannedLines = scheduleRepository
                .findByOrganizationIdAndAssetIdAndStatusOrderByPeriodNumberAsc(
                        organizationId, assetId, DepreciationScheduleStatus.PLANNED);
        if (!plannedLines.isEmpty()) {
            for (FixedAssetDepreciationSchedule pl : plannedLines) {
                pl.setStatus(DepreciationScheduleStatus.SUPERSEDED);
            }
            scheduleRepository.saveAllAndFlush(plannedLines);
        }

        FixedAssetDisposal disposal = new FixedAssetDisposal();
        disposal.setOrganizationId(organizationId);
        disposal.setAssetId(assetId);
        disposal.setDisposalType(plan.disposalType);
        disposal.setStatus(DisposalStatus.POSTED);
        disposal.setPriorAssetStatus(asset.getStatus());
        disposal.setDisposalDate(plan.disposalDate);
        disposal.setAccountingPeriodId(periodId);
        disposal.setAssetCost(plan.cost);
        disposal.setAccumulatedDepreciation(plan.accumDepr);
        disposal.setNetBookValue(plan.nbv);
        disposal.setProceedsAmount(plan.proceeds);
        disposal.setGainLossAmount(plan.gainLoss);
        disposal.setProceedsAccountId(plan.proceedsAccount != null ? plan.proceedsAccount.getId() : null);
        disposal.setGainLossAccountId(plan.gainLossAccount.getId());
        disposal.setJournalEntryId(postedJe.getId());
        disposal.setReason(plan.reason);
        disposal.setNotes(trimToNull(request.getNotes()));
        disposal.setIdempotencyKey(idemKey);
        disposal.setCreatedBy(actorUserId);

        FixedAssetDisposal saved = disposalRepository.saveAndFlush(disposal);

        asset.setStatus(plan.disposalType == DisposalType.SALE ? FixedAssetStatus.DISPOSED : FixedAssetStatus.WRITTEN_OFF);
        assetRepository.saveAndFlush(asset);

        auditLogService.logEvent(
                organizationId,
                actorUserId,
                actorEmail,
                "FIXED_ASSET_DISPOSED",
                "Disposed fixed asset " + asset.getAssetCode() + " via " + plan.disposalType
                        + " (NBV: " + plan.nbv + ", Proceeds: " + plan.proceeds + ", Gain/Loss: " + plan.gainLoss
                        + ", JE: " + postedJe.getEntryNumber() + ")");

        return enrichList(organizationId, List.of(saved), false).get(0);
    }

    @Transactional(readOnly = true)
    public List<FixedAssetDisposalResponse> getAssetDisposals(UUID organizationId, UUID assetId) {
        assetRepository.findByIdAndOrganizationId(assetId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset not found: " + assetId));
        return enrichList(
                organizationId,
                disposalRepository.findByOrganizationIdAndAssetIdOrderByCreatedAtDesc(organizationId, assetId),
                false);
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<FixedAssetDisposalResponse> listDisposals(
            UUID organizationId,
            DisposalType disposalType,
            DisposalStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            int page,
            int size) {
        Specification<FixedAssetDisposal> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("organizationId"), organizationId));
            if (disposalType != null) predicates.add(cb.equal(root.get("disposalType"), disposalType));
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            if (fromDate != null) predicates.add(cb.greaterThanOrEqualTo(root.get("disposalDate"), fromDate));
            if (toDate != null) predicates.add(cb.lessThanOrEqualTo(root.get("disposalDate"), toDate));
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        PageRequest pageable = PageRequest.of(
                Math.max(0, page),
                Math.min(Math.max(1, size), 100),
                Sort.by(Sort.Order.desc("disposalDate"), Sort.Order.desc("createdAt")));
        Page<FixedAssetDisposal> pageObj = disposalRepository.findAll(spec, pageable);
        List<FixedAssetDisposalResponse> content = enrichList(organizationId, pageObj.getContent(), false);
        return new PaginatedResponse<>(
                content, pageObj.getNumber(), pageObj.getSize(), pageObj.getTotalElements(), pageObj.getTotalPages(), pageObj.isLast());
    }

    @Transactional
    public FixedAssetDisposalResponse reverseDisposal(
            UUID organizationId,
            UUID disposalId,
            String reason,
            UUID actorUserId,
            String actorEmail) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Reversal reason is required");
        }
        FixedAssetDisposal initial = disposalRepository.findByIdAndOrganizationId(disposalId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset disposal not found: " + disposalId));

        FixedAsset asset = assetRepository.findByIdAndOrganizationIdForUpdate(initial.getAssetId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset not found: " + initial.getAssetId()));

        FixedAssetDisposal disposal = disposalRepository.findByIdAndOrganizationIdForUpdate(disposalId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset disposal not found: " + disposalId));

        if (disposal.getStatus() != DisposalStatus.POSTED || disposal.getReversalJournalEntryId() != null) {
            throw new IllegalStateException("Disposal has already been reversed");
        }

        // Mark REVERSED first inside same transaction so DoubleEntryAccountingEngine allows reversal
        disposal.setStatus(DisposalStatus.REVERSED);
        disposal.setReversedBy(actorUserId);
        disposal.setReversedAt(OffsetDateTime.now());
        disposal.setReversalReason(reason.trim());
        disposalRepository.saveAndFlush(disposal);

        JournalEntryResponse revJe = doubleEntryEngine.reverseJournalEntry(
                organizationId, disposal.getJournalEntryId(), reason.trim(), actorUserId, actorEmail);

        disposal.setReversalJournalEntryId(revJe.getId());
        FixedAssetDisposal saved = disposalRepository.saveAndFlush(disposal);

        asset.setStatus(disposal.getPriorAssetStatus());
        assetRepository.saveAndFlush(asset);

        auditLogService.logEvent(
                organizationId,
                actorUserId,
                actorEmail,
                "FIXED_ASSET_DISPOSAL_REVERSED",
                "Reversed disposal of fixed asset " + asset.getAssetCode()
                        + " (Reversal JE: " + revJe.getEntryNumber() + ", Reason: " + reason.trim() + ")");

        return enrichList(organizationId, List.of(saved), false).get(0);
    }

    private ValidatedDisposalPlan validateAndBuildPlan(
            UUID organizationId, FixedAsset asset, FixedAssetCategory cat, FixedAssetDisposalRequest req) {
        if (req == null || req.getDisposalType() == null) {
            throw new IllegalArgumentException("Disposal type is required");
        }
        if (req.getDisposalDate() == null) {
            throw new IllegalArgumentException("Disposal date is required");
        }
        String reason = trimToNull(req.getReason());
        if (reason == null) {
            throw new IllegalArgumentException("Disposal reason is required");
        }
        if (asset.getStatus() != FixedAssetStatus.ACTIVE && asset.getStatus() != FixedAssetStatus.FULLY_DEPRECIATED) {
            throw new IllegalStateException("Asset in status " + asset.getStatus() + " cannot be disposed");
        }
        if (asset.getCapitalizationDate() == null || asset.getCapitalizationJournalEntryId() == null) {
            throw new IllegalStateException("Asset must be capitalized before disposal");
        }
        if (disposalRepository.existsByOrganizationIdAndAssetIdAndStatus(organizationId, asset.getId(), DisposalStatus.POSTED)) {
            throw new IllegalStateException("Asset already has an active disposal record");
        }
        if (req.getDisposalDate().isBefore(asset.getCapitalizationDate())) {
            throw new IllegalArgumentException("Disposal date cannot precede capitalization date (" + asset.getCapitalizationDate() + ")");
        }
        periodService.validatePeriodIsOpenForDate(organizationId, req.getDisposalDate());

        // Check posted and planned schedule history
        List<FixedAssetDepreciationSchedule> postedScheds = scheduleRepository
                .findByOrganizationIdAndAssetIdAndStatusOrderByPeriodNumberAsc(
                        organizationId, asset.getId(), DepreciationScheduleStatus.POSTED);
        if (!postedScheds.isEmpty()) {
            LocalDate lastPostedEnd = postedScheds.get(postedScheds.size() - 1).getPeriodEndDate();
            if (req.getDisposalDate().isBefore(lastPostedEnd)) {
                throw new IllegalStateException("Disposal date cannot precede already-posted depreciation period ending " + lastPostedEnd);
            }
        }
        List<FixedAssetDepreciationSchedule> plannedScheds = scheduleRepository
                .findByOrganizationIdAndAssetIdAndStatusOrderByPeriodNumberAsc(
                        organizationId, asset.getId(), DepreciationScheduleStatus.PLANNED);
        for (FixedAssetDepreciationSchedule pl : plannedScheds) {
            if (!pl.getPeriodEndDate().isAfter(req.getDisposalDate())
                    && pl.getDepreciationAmount().compareTo(BigDecimal.ZERO) > 0) {
                throw new IllegalStateException(
                        "Unposted planned depreciation exists through " + pl.getPeriodEndDate()
                                + "; post or regenerate schedule before disposing");
            }
        }

        BigDecimal cost = scaleMoney(asset.getCost());
        BigDecimal accumDepr = scaleMoney(asset.getAccumulatedDepreciation());
        BigDecimal nbv = cost.subtract(accumDepr).setScale(SCALE, RoundingMode.HALF_UP);
        if (nbv.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Asset accumulated depreciation exceeds original cost");
        }

        BigDecimal proceeds = req.getProceedsAmount() != null ? scaleMoney(req.getProceedsAmount()) : BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY);
        if (proceeds.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Sale proceeds cannot be negative");
        }
        if (req.getDisposalType() == DisposalType.WRITE_OFF && proceeds.compareTo(BigDecimal.ZERO) > 0) {
            throw new IllegalArgumentException("Write-off cannot accept sale proceeds");
        }

        ChartOfAccount assetAcc = requireActiveAccount(organizationId, cat.getAssetAccountId(), "Fixed asset");
        ChartOfAccount accumAcc = requireActiveAccount(organizationId, cat.getAccumDeprAccountId(), "Accumulated depreciation");

        ChartOfAccount proceedsAcc = null;
        if (req.getDisposalType() == DisposalType.SALE && proceeds.compareTo(BigDecimal.ZERO) > 0) {
            if (req.getProceedsAccountId() == null) {
                throw new IllegalArgumentException("Proceeds account is required when sale proceeds are positive");
            }
            proceedsAcc = requireActiveAccount(organizationId, req.getProceedsAccountId(), "Proceeds");
            if (proceedsAcc.getAccountType() != AccountType.ASSET) {
                throw new IllegalArgumentException("Proceeds account must be an ASSET ledger (Bank, Cash, or Receivable)");
            }
            if (proceedsAcc.getId().equals(assetAcc.getId()) || proceedsAcc.getId().equals(accumAcc.getId())) {
                throw new IllegalArgumentException("Proceeds account must be distinct from fixed asset and accumulated depreciation accounts");
            }
        }

        UUID gainLossAccId = req.getGainLossAccountId() != null ? req.getGainLossAccountId() : cat.getDisposalGainLossAccountId();
        ChartOfAccount gainLossAcc = requireActiveAccount(organizationId, gainLossAccId, "Disposal gain/loss");
        if (gainLossAcc.getAccountType() != AccountType.REVENUE && gainLossAcc.getAccountType() != AccountType.EXPENSE) {
            throw new IllegalArgumentException("Disposal gain/loss account must be a REVENUE or EXPENSE ledger");
        }

        BigDecimal gainLoss = proceeds.subtract(nbv).setScale(SCALE, RoundingMode.HALF_UP);

        List<JournalEntryLineRequest> jeLines = new ArrayList<>();
        List<JournalLinePreview> previewLines = new ArrayList<>();

        if (accumDepr.compareTo(BigDecimal.ZERO) > 0) {
            String desc = "Clear accumulated depreciation for " + asset.getAssetCode();
            jeLines.add(new JournalEntryLineRequest(accumAcc.getId(), accumDepr, BigDecimal.ZERO, desc));
            previewLines.add(previewLine(accumAcc, accumDepr, BigDecimal.ZERO, desc));
        }
        if (proceedsAcc != null && proceeds.compareTo(BigDecimal.ZERO) > 0) {
            String desc = "Sale proceeds for " + asset.getAssetCode();
            jeLines.add(new JournalEntryLineRequest(proceedsAcc.getId(), proceeds, BigDecimal.ZERO, desc));
            previewLines.add(previewLine(proceedsAcc, proceeds, BigDecimal.ZERO, desc));
        }

        String assetDesc = "Derecognize asset cost for " + asset.getAssetCode();
        jeLines.add(new JournalEntryLineRequest(assetAcc.getId(), BigDecimal.ZERO, cost, assetDesc));
        previewLines.add(previewLine(assetAcc, BigDecimal.ZERO, cost, assetDesc));

        if (gainLoss.compareTo(BigDecimal.ZERO) > 0) {
            String desc = "Gain on disposal of " + asset.getAssetCode();
            jeLines.add(new JournalEntryLineRequest(gainLossAcc.getId(), BigDecimal.ZERO, gainLoss, desc));
            previewLines.add(previewLine(gainLossAcc, BigDecimal.ZERO, gainLoss, desc));
        } else if (gainLoss.compareTo(BigDecimal.ZERO) < 0) {
            BigDecimal loss = gainLoss.abs();
            String desc = (req.getDisposalType() == DisposalType.WRITE_OFF ? "Write-off loss for " : "Loss on disposal of ") + asset.getAssetCode();
            jeLines.add(new JournalEntryLineRequest(gainLossAcc.getId(), loss, BigDecimal.ZERO, desc));
            previewLines.add(previewLine(gainLossAcc, loss, BigDecimal.ZERO, desc));
        }

        ValidatedDisposalPlan plan = new ValidatedDisposalPlan();
        plan.disposalType = req.getDisposalType();
        plan.disposalDate = req.getDisposalDate();
        plan.reason = reason;
        plan.cost = cost;
        plan.accumDepr = accumDepr;
        plan.nbv = nbv;
        plan.proceeds = proceeds;
        plan.gainLoss = gainLoss;
        plan.proceedsAccount = proceedsAcc;
        plan.gainLossAccount = gainLossAcc;
        plan.jeLines = jeLines;
        plan.previewLines = previewLines;
        return plan;
    }

    private JournalLinePreview previewLine(ChartOfAccount acc, BigDecimal debit, BigDecimal credit, String desc) {
        JournalLinePreview p = new JournalLinePreview();
        p.setAccountId(acc.getId());
        p.setAccountName(acc.getAccountCode() + " — " + acc.getAccountName());
        p.setDebitAmount(debit);
        p.setCreditAmount(credit);
        p.setDescription(desc);
        return p;
    }

    private ChartOfAccount requireActiveAccount(UUID organizationId, UUID accountId, String label) {
        ChartOfAccount acc = accountRepository.findById(accountId)
                .filter(a -> organizationId.equals(a.getOrganizationId()))
                .orElseThrow(() -> new ResourceNotFoundException(label + " GL account not found in organization: " + accountId));
        if (!acc.isActive()) {
            throw new IllegalStateException(label + " GL account is inactive");
        }
        return acc;
    }

    private List<FixedAssetDisposalResponse> enrichList(UUID organizationId, List<FixedAssetDisposal> list, boolean replay) {
        if (list.isEmpty()) return List.of();
        Set<UUID> assetIds = list.stream().map(FixedAssetDisposal::getAssetId).collect(Collectors.toSet());
        Map<UUID, FixedAsset> assetMap = assetRepository.findAllById(assetIds).stream()
                .filter(a -> organizationId.equals(a.getOrganizationId()))
                .collect(Collectors.toMap(FixedAsset::getId, a -> a));

        Set<UUID> jeIds = list.stream().map(FixedAssetDisposal::getJournalEntryId).collect(Collectors.toSet());
        Map<UUID, String> jeNumMap = journalEntryRepository.findAllById(jeIds).stream()
                .filter(je -> organizationId.equals(je.getOrganizationId()))
                .collect(Collectors.toMap(JournalEntry::getId, JournalEntry::getEntryNumber));

        Set<UUID> accIds = new HashSet<>();
        for (FixedAssetDisposal d : list) {
            if (d.getProceedsAccountId() != null) accIds.add(d.getProceedsAccountId());
            accIds.add(d.getGainLossAccountId());
        }
        Map<UUID, String> accMap = accountRepository.findAllById(accIds).stream()
                .filter(a -> organizationId.equals(a.getOrganizationId()))
                .collect(Collectors.toMap(ChartOfAccount::getId, a -> a.getAccountCode() + " — " + a.getAccountName()));

        return list.stream().map(d -> {
            FixedAssetDisposalResponse r = new FixedAssetDisposalResponse();
            r.setId(d.getId());
            r.setAssetId(d.getAssetId());
            FixedAsset a = assetMap.get(d.getAssetId());
            if (a != null) {
                r.setAssetCode(a.getAssetCode());
                r.setAssetName(a.getName());
            }
            r.setDisposalType(d.getDisposalType());
            r.setStatus(d.getStatus());
            r.setPriorAssetStatus(d.getPriorAssetStatus());
            r.setDisposalDate(d.getDisposalDate());
            r.setAccountingPeriodId(d.getAccountingPeriodId());
            r.setAssetCost(d.getAssetCost());
            r.setAccumulatedDepreciation(d.getAccumulatedDepreciation());
            r.setNetBookValue(d.getNetBookValue());
            r.setProceedsAmount(d.getProceedsAmount());
            r.setGainLossAmount(d.getGainLossAmount());
            r.setProceedsAccountId(d.getProceedsAccountId());
            if (d.getProceedsAccountId() != null) r.setProceedsAccountName(accMap.get(d.getProceedsAccountId()));
            r.setGainLossAccountId(d.getGainLossAccountId());
            r.setGainLossAccountName(accMap.get(d.getGainLossAccountId()));
            r.setJournalEntryId(d.getJournalEntryId());
            r.setJournalEntryNumber(jeNumMap.get(d.getJournalEntryId()));
            r.setReversalJournalEntryId(d.getReversalJournalEntryId());
            r.setReason(d.getReason());
            r.setNotes(d.getNotes());
            r.setCreatedAt(d.getCreatedAt());
            r.setReversedAt(d.getReversedAt());
            r.setReversalReason(d.getReversalReason());
            r.setIdempotentReplay(replay);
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

    private static class ValidatedDisposalPlan {
        DisposalType disposalType;
        LocalDate disposalDate;
        String reason;
        BigDecimal cost;
        BigDecimal accumDepr;
        BigDecimal nbv;
        BigDecimal proceeds;
        BigDecimal gainLoss;
        ChartOfAccount proceedsAccount;
        ChartOfAccount gainLossAccount;
        List<JournalEntryLineRequest> jeLines;
        List<JournalLinePreview> previewLines;
    }
}
