package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.JournalEntryLineRequest;
import com.virtualca.dto.accounting.JournalEntryRequest;
import com.virtualca.dto.accounting.JournalEntryResponse;
import com.virtualca.dto.accounting.fixedassets.DepreciationPostRequest;
import com.virtualca.dto.accounting.fixedassets.DepreciationPostingPreviewResponse;
import com.virtualca.dto.accounting.fixedassets.DepreciationPostingResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.accounting.*;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class FixedAssetDepreciationPostingService {

    private static final int SCALE = 4;

    private final FixedAssetRepository assetRepository;
    private final FixedAssetCategoryRepository categoryRepository;
    private final FixedAssetDepreciationScheduleRepository scheduleRepository;
    private final ChartOfAccountRepository accountRepository;
    private final JournalEntryRepository journalEntryRepository;
    private final AccountingPeriodRepository periodRepository;
    private final AccountingPeriodService periodService;
    private final DoubleEntryAccountingEngine doubleEntryEngine;
    private final AuditLogService auditLogService;

    public FixedAssetDepreciationPostingService(
            FixedAssetRepository assetRepository,
            FixedAssetCategoryRepository categoryRepository,
            FixedAssetDepreciationScheduleRepository scheduleRepository,
            ChartOfAccountRepository accountRepository,
            JournalEntryRepository journalEntryRepository,
            AccountingPeriodRepository periodRepository,
            AccountingPeriodService periodService,
            DoubleEntryAccountingEngine doubleEntryEngine,
            AuditLogService auditLogService) {
        this.assetRepository = assetRepository;
        this.categoryRepository = categoryRepository;
        this.scheduleRepository = scheduleRepository;
        this.accountRepository = accountRepository;
        this.journalEntryRepository = journalEntryRepository;
        this.periodRepository = periodRepository;
        this.periodService = periodService;
        this.doubleEntryEngine = doubleEntryEngine;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public DepreciationPostingPreviewResponse previewPosting(UUID organizationId, DepreciationPostRequest request) {
        if (request == null || request.getScheduleLineIds() == null || request.getScheduleLineIds().isEmpty()) {
            throw new IllegalArgumentException("At least one schedule line ID is required");
        }
        List<UUID> uniqueIds = request.getScheduleLineIds().stream().distinct().toList();
        List<FixedAssetDepreciationSchedule> lines = new ArrayList<>();
        for (UUID id : uniqueIds) {
            FixedAssetDepreciationSchedule line = scheduleRepository.findByIdAndOrganizationId(id, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Depreciation schedule line not found: " + id));
            lines.add(line);
        }

        LocalDate postingDate = request.getPostingDate() != null
                ? request.getPostingDate()
                : lines.stream().map(FixedAssetDepreciationSchedule::getPeriodEndDate)
                        .max(LocalDate::compareTo).orElse(LocalDate.now());
        periodService.validatePeriodIsOpenForDate(organizationId, postingDate);
        UUID periodId = periodService.findPeriodIdForDate(organizationId, postingDate).orElse(null);
        String periodName = periodId != null
                ? periodRepository.findById(periodId).map(AccountingPeriod::getPeriodName).orElse(null)
                : null;

        List<DepreciationPostingPreviewResponse.PreviewLine> previewLines = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY);

        for (FixedAssetDepreciationSchedule line : lines) {
            FixedAsset asset = assetRepository.findByIdAndOrganizationId(line.getAssetId(), organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Fixed asset not found: " + line.getAssetId()));
            FixedAssetCategory cat = categoryRepository.findByIdAndOrganizationId(asset.getCategoryId(), organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Fixed asset category not found: " + asset.getCategoryId()));
            validateLineEligibleForPosting(organizationId, asset, line);

            ChartOfAccount expAcc = requireActiveAccount(organizationId, cat.getDeprExpenseAccountId(), "Depreciation expense");
            ChartOfAccount accumAcc = requireActiveAccount(organizationId, cat.getAccumDeprAccountId(), "Accumulated depreciation");

            DepreciationPostingPreviewResponse.PreviewLine pl = new DepreciationPostingPreviewResponse.PreviewLine();
            pl.setScheduleLineId(line.getId());
            pl.setAssetId(asset.getId());
            pl.setAssetCode(asset.getAssetCode());
            pl.setAssetName(asset.getName());
            pl.setPeriodNumber(line.getPeriodNumber());
            pl.setPeriodStartDate(line.getPeriodStartDate());
            pl.setPeriodEndDate(line.getPeriodEndDate());
            pl.setDepreciationAmount(line.getDepreciationAmount());
            pl.setDebitAccountId(expAcc.getId());
            pl.setDebitAccountName(expAcc.getAccountCode() + " — " + expAcc.getAccountName());
            pl.setCreditAccountId(accumAcc.getId());
            pl.setCreditAccountName(accumAcc.getAccountCode() + " — " + accumAcc.getAccountName());
            previewLines.add(pl);
            total = total.add(line.getDepreciationAmount());
        }

        DepreciationPostingPreviewResponse resp = new DepreciationPostingPreviewResponse();
        resp.setPostingDate(postingDate);
        resp.setAccountingPeriodId(periodId);
        resp.setAccountingPeriodName(periodName);
        resp.setTotalDepreciation(total.setScale(SCALE, RoundingMode.HALF_UP));
        resp.setLines(previewLines);
        return resp;
    }

    @Transactional
    public List<DepreciationPostingResponse> postDepreciation(
            UUID organizationId,
            DepreciationPostRequest request,
            UUID actorUserId,
            String actorEmail) {
        if (request == null || request.getScheduleLineIds() == null || request.getScheduleLineIds().isEmpty()) {
            throw new IllegalArgumentException("At least one schedule line ID is required");
        }
        String idemKey = trimToNull(request.getIdempotencyKey());
        if (idemKey != null) {
            Optional<FixedAssetDepreciationSchedule> replayAnchor = scheduleRepository
                    .findByOrganizationIdAndPostingIdempotencyKey(organizationId, idemKey);
            if (replayAnchor.isPresent()) {
                FixedAssetDepreciationSchedule anchor = replayAnchor.get();
                if (!request.getScheduleLineIds().contains(anchor.getId())) {
                    throw new IllegalStateException("Idempotency key has already been used for another depreciation posting");
                }
                return buildResponsesForIds(organizationId, request.getScheduleLineIds(), true);
            }
        }

        List<UUID> sortedLineIds = request.getScheduleLineIds().stream().distinct().sorted().toList();
        // Pre-resolve asset IDs and lock assets in deterministic ascending UUID order
        Set<UUID> assetIds = new TreeSet<>();
        for (UUID lineId : sortedLineIds) {
            FixedAssetDepreciationSchedule s = scheduleRepository.findByIdAndOrganizationId(lineId, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Depreciation schedule line not found: " + lineId));
            assetIds.add(s.getAssetId());
        }
        Map<UUID, FixedAsset> lockedAssets = new HashMap<>();
        for (UUID assetId : assetIds) {
            FixedAsset a = assetRepository.findByIdAndOrganizationIdForUpdate(assetId, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Fixed asset not found: " + assetId));
            lockedAssets.put(assetId, a);
        }

        List<FixedAssetDepreciationSchedule> lockedLines = new ArrayList<>();
        for (UUID lineId : sortedLineIds) {
            FixedAssetDepreciationSchedule line = scheduleRepository.findByIdAndOrganizationIdForUpdate(lineId, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Depreciation schedule line not found: " + lineId));
            lockedLines.add(line);
        }
        lockedLines.sort(Comparator.comparing(FixedAssetDepreciationSchedule::getAssetId)
                .thenComparingInt(FixedAssetDepreciationSchedule::getPeriodNumber));

        List<DepreciationPostingResponse> responses = new ArrayList<>();
        for (int i = 0; i < lockedLines.size(); i++) {
            FixedAssetDepreciationSchedule line = lockedLines.get(i);
            FixedAsset asset = lockedAssets.get(line.getAssetId());
            FixedAssetCategory cat = categoryRepository.findByIdAndOrganizationId(asset.getCategoryId(), organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Fixed asset category not found: " + asset.getCategoryId()));

            validateLineEligibleForPosting(organizationId, asset, line);

            int maxPosted = scheduleRepository.findMaxPostedPeriodNumber(organizationId, asset.getId());
            if (line.getPeriodNumber() != maxPosted + 1) {
                throw new IllegalStateException(
                        "Depreciation periods must be posted sequentially; next expected period is #" + (maxPosted + 1));
            }

            LocalDate postingDate = request.getPostingDate() != null ? request.getPostingDate() : line.getPeriodEndDate();
            periodService.validatePeriodIsOpenForDate(organizationId, postingDate);

            ChartOfAccount expAcc = requireActiveAccount(organizationId, cat.getDeprExpenseAccountId(), "Depreciation expense");
            ChartOfAccount accumAcc = requireActiveAccount(organizationId, cat.getAccumDeprAccountId(), "Accumulated depreciation");

            BigDecimal amount = line.getDepreciationAmount().setScale(SCALE, RoundingMode.HALF_UP);
            String desc = trimToNull(request.getDescription()) != null
                    ? trimToNull(request.getDescription())
                    : "Depreciation for " + asset.getAssetCode() + " (" + asset.getName() + ") Period #" + line.getPeriodNumber();

            JournalEntryRequest jeReq = new JournalEntryRequest();
            jeReq.setEntryDate(postingDate);
            jeReq.setReferenceNumber("DEP-" + asset.getAssetCode() + "-P" + line.getPeriodNumber());
            jeReq.setDescription(desc);
            jeReq.setAutoPost(true);
            jeReq.setLines(List.of(
                    new JournalEntryLineRequest(expAcc.getId(), amount, BigDecimal.ZERO, desc),
                    new JournalEntryLineRequest(accumAcc.getId(), BigDecimal.ZERO, amount, desc)
            ));

            JournalEntryResponse postedJe = doubleEntryEngine.createJournalEntry(organizationId, jeReq, actorUserId, actorEmail);

            line.setStatus(DepreciationScheduleStatus.POSTED);
            line.setJournalEntryId(postedJe.getId());
            line.setPostingDate(postingDate);
            line.setPostingIdempotencyKey(idemKey != null ? (i == 0 ? idemKey : idemKey + "#" + i) : null);
            line.setPostedBy(actorUserId);
            line.setPostedAt(OffsetDateTime.now());
            scheduleRepository.saveAndFlush(line);

            BigDecimal newAccum = asset.getAccumulatedDepreciation().add(amount).setScale(SCALE, RoundingMode.HALF_UP);
            asset.setAccumulatedDepreciation(newAccum);
            BigDecimal remainingDepreciable = asset.getCost().subtract(asset.getResidualValue()).subtract(newAccum);
            if (remainingDepreciable.compareTo(BigDecimal.ZERO) <= 0) {
                asset.setStatus(FixedAssetStatus.FULLY_DEPRECIATED);
            }
            assetRepository.saveAndFlush(asset);

            auditLogService.logEvent(
                    organizationId,
                    actorUserId,
                    actorEmail,
                    "FIXED_ASSET_DEPRECIATION_POSTED",
                    "Posted depreciation for " + asset.getAssetCode() + " Period #" + line.getPeriodNumber()
                            + " (Amount: " + amount + ", JE: " + postedJe.getEntryNumber() + ")");

            responses.add(mapToResponse(line, asset, postedJe.getEntryNumber(), false));
        }

        return responses;
    }

    @Transactional(readOnly = true)
    public List<DepreciationPostingResponse> getPostings(UUID organizationId, UUID assetId) {
        List<DepreciationScheduleStatus> statuses = List.of(
                DepreciationScheduleStatus.POSTED,
                DepreciationScheduleStatus.REVERSED);
        List<FixedAssetDepreciationSchedule> list = assetId != null
                ? scheduleRepository.findByOrganizationIdAndAssetIdAndStatusInOrderByPostedAtDescPeriodNumberDesc(
                        organizationId, assetId, statuses)
                : scheduleRepository.findByOrganizationIdAndStatusInOrderByPostedAtDescPeriodNumberDesc(
                        organizationId, statuses);
        if (list.isEmpty()) return List.of();

        Set<UUID> assetIds = list.stream().map(FixedAssetDepreciationSchedule::getAssetId).collect(Collectors.toSet());
        Map<UUID, FixedAsset> assetMap = assetRepository.findAllById(assetIds).stream()
                .filter(a -> organizationId.equals(a.getOrganizationId()))
                .collect(Collectors.toMap(FixedAsset::getId, a -> a));

        Set<UUID> jeIds = list.stream().map(FixedAssetDepreciationSchedule::getJournalEntryId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<UUID, String> jeNumMap = jeIds.isEmpty()
                ? Map.of()
                : journalEntryRepository.findAllById(jeIds).stream()
                        .filter(je -> organizationId.equals(je.getOrganizationId()))
                        .collect(Collectors.toMap(JournalEntry::getId, JournalEntry::getEntryNumber));

        return list.stream().map(s -> mapToResponse(
                s,
                assetMap.get(s.getAssetId()),
                s.getJournalEntryId() != null ? jeNumMap.get(s.getJournalEntryId()) : null,
                false)).toList();
    }

    @Transactional
    public DepreciationPostingResponse reverseDepreciationPosting(
            UUID organizationId,
            UUID scheduleLineId,
            String reason,
            UUID actorUserId,
            String actorEmail) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Reversal reason is required");
        }
        FixedAssetDepreciationSchedule initial = scheduleRepository.findByIdAndOrganizationId(scheduleLineId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Depreciation schedule line not found: " + scheduleLineId));

        FixedAsset asset = assetRepository.findByIdAndOrganizationIdForUpdate(initial.getAssetId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset not found: " + initial.getAssetId()));

        FixedAssetDepreciationSchedule line = scheduleRepository.findByIdAndOrganizationIdForUpdate(scheduleLineId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Depreciation schedule line not found: " + scheduleLineId));

        if (line.getStatus() != DepreciationScheduleStatus.POSTED || line.getJournalEntryId() == null) {
            throw new IllegalStateException("Only POSTED depreciation schedule lines can be reversed");
        }
        if (line.getReversalJournalEntryId() != null) {
            throw new IllegalStateException("Depreciation schedule line has already been reversed");
        }

        int maxPostedPeriod = scheduleRepository.findMaxPostedPeriodNumber(organizationId, asset.getId());
        if (line.getPeriodNumber() != maxPostedPeriod) {
            throw new IllegalStateException("Only the latest posted depreciation period (#" + maxPostedPeriod + ") can be reversed");
        }

        // Transition to REVERSED first inside the same transaction so DoubleEntryAccountingEngine allows reversal,
        // and any failure rolls back atomically.
        line.setStatus(DepreciationScheduleStatus.REVERSED);
        line.setReversedBy(actorUserId);
        line.setReversedAt(OffsetDateTime.now());
        line.setReversalReason(reason.trim());
        scheduleRepository.saveAndFlush(line);

        JournalEntryResponse revJe = doubleEntryEngine.reverseJournalEntry(
                organizationId, line.getJournalEntryId(), reason.trim(), actorUserId, actorEmail);

        line.setReversalJournalEntryId(revJe.getId());
        scheduleRepository.saveAndFlush(line);

        // Restore a PLANNED line for this period in the next schedule version so history is preserved
        int nextVersion = scheduleRepository.findMaxScheduleVersion(organizationId, asset.getId()) + 1;
        FixedAssetDepreciationSchedule restored = new FixedAssetDepreciationSchedule();
        restored.setOrganizationId(organizationId);
        restored.setAssetId(asset.getId());
        restored.setScheduleVersion(nextVersion);
        restored.setPeriodNumber(line.getPeriodNumber());
        restored.setPeriodYear(line.getPeriodYear());
        restored.setPeriodMonth(line.getPeriodMonth());
        restored.setPeriodStartDate(line.getPeriodStartDate());
        restored.setPeriodEndDate(line.getPeriodEndDate());
        restored.setOpeningNbv(line.getOpeningNbv());
        restored.setDepreciationAmount(line.getDepreciationAmount());
        restored.setClosingAccumulatedDepreciation(line.getClosingAccumulatedDepreciation());
        restored.setClosingNbv(line.getClosingNbv());
        restored.setCalculationMethod(line.getCalculationMethod());
        restored.setStatus(DepreciationScheduleStatus.PLANNED);
        restored.setCreatedBy(actorUserId);
        scheduleRepository.saveAndFlush(restored);

        BigDecimal newAccum = asset.getAccumulatedDepreciation()
                .subtract(line.getDepreciationAmount())
                .max(BigDecimal.ZERO)
                .setScale(SCALE, RoundingMode.HALF_UP);
        asset.setAccumulatedDepreciation(newAccum);
        if (asset.getStatus() == FixedAssetStatus.FULLY_DEPRECIATED
                && asset.getCost().subtract(newAccum).compareTo(asset.getResidualValue()) > 0) {
            asset.setStatus(FixedAssetStatus.ACTIVE);
        }
        assetRepository.saveAndFlush(asset);

        auditLogService.logEvent(
                organizationId,
                actorUserId,
                actorEmail,
                "FIXED_ASSET_DEPRECIATION_REVERSED",
                "Reversed depreciation for " + asset.getAssetCode() + " Period #" + line.getPeriodNumber()
                        + " (Reversal JE: " + revJe.getEntryNumber() + ", Reason: " + reason.trim() + ")");

        return mapToResponse(line, asset, revJe.getEntryNumber(), false);
    }

    private void validateLineEligibleForPosting(UUID organizationId, FixedAsset asset, FixedAssetDepreciationSchedule line) {
        if (line.getStatus() != DepreciationScheduleStatus.PLANNED || line.getJournalEntryId() != null) {
            throw new IllegalStateException("Depreciation schedule line #" + line.getPeriodNumber() + " is not in PLANNED state");
        }
        if (asset.getStatus() != FixedAssetStatus.ACTIVE) {
            throw new IllegalStateException("Depreciation can only be posted for ACTIVE fixed assets (current: " + asset.getStatus() + ")");
        }
        if (line.getDepreciationAmount() == null || line.getDepreciationAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("Depreciation amount must be positive to post");
        }
        BigDecimal maxAccumAllowed = asset.getCost().subtract(asset.getResidualValue());
        BigDecimal projectedAccum = asset.getAccumulatedDepreciation().add(line.getDepreciationAmount());
        if (projectedAccum.compareTo(maxAccumAllowed) > 0) {
            throw new IllegalStateException("Posting would depreciate asset below its residual value");
        }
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

    private List<DepreciationPostingResponse> buildResponsesForIds(UUID organizationId, List<UUID> ids, boolean replay) {
        return ids.stream().distinct()
                .map(id -> scheduleRepository.findByIdAndOrganizationId(id, organizationId).orElse(null))
                .filter(Objects::nonNull)
                .map(s -> {
                    FixedAsset a = assetRepository.findByIdAndOrganizationId(s.getAssetId(), organizationId).orElse(null);
                    String jeNum = s.getJournalEntryId() != null
                            ? journalEntryRepository.findById(s.getJournalEntryId()).map(JournalEntry::getEntryNumber).orElse(null)
                            : null;
                    return mapToResponse(s, a, jeNum, replay);
                })
                .toList();
    }

    private DepreciationPostingResponse mapToResponse(
            FixedAssetDepreciationSchedule s, FixedAsset asset, String jeNumber, boolean replay) {
        DepreciationPostingResponse r = new DepreciationPostingResponse();
        r.setScheduleLineId(s.getId());
        r.setAssetId(s.getAssetId());
        if (asset != null) {
            r.setAssetCode(asset.getAssetCode());
            r.setAssetName(asset.getName());
        }
        r.setScheduleVersion(s.getScheduleVersion());
        r.setPeriodNumber(s.getPeriodNumber());
        r.setPeriodStartDate(s.getPeriodStartDate());
        r.setPeriodEndDate(s.getPeriodEndDate());
        r.setDepreciationAmount(s.getDepreciationAmount());
        r.setStatus(s.getStatus());
        r.setPostingDate(s.getPostingDate());
        r.setJournalEntryId(s.getJournalEntryId());
        r.setJournalEntryNumber(jeNumber);
        r.setReversalJournalEntryId(s.getReversalJournalEntryId());
        r.setReversalReason(s.getReversalReason());
        r.setPostedAt(s.getPostedAt());
        r.setReversedAt(s.getReversedAt());
        r.setIdempotentReplay(replay);
        return r;
    }

    private static String trimToNull(String s) {
        return (s != null && !s.isBlank()) ? s.trim() : null;
    }
}
