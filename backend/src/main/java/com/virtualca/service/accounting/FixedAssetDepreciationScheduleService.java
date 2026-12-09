package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.fixedassets.DepreciationScheduleGenerateRequest;
import com.virtualca.dto.accounting.fixedassets.DepreciationScheduleLineResponse;
import com.virtualca.dto.accounting.fixedassets.DepreciationScheduleSummaryResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.accounting.FixedAssetDepreciationScheduleRepository;
import com.virtualca.repository.accounting.FixedAssetRepository;
import com.virtualca.service.AuditLogService;
import com.virtualca.service.accounting.DepreciationCalculationService.CalculatedPeriod;
import com.virtualca.service.accounting.DepreciationCalculationService.CalculationInput;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
public class FixedAssetDepreciationScheduleService {

    private static final int SCALE = 4;

    private final FixedAssetRepository assetRepository;
    private final FixedAssetDepreciationScheduleRepository scheduleRepository;
    private final DepreciationCalculationService calculationService;
    private final AuditLogService auditLogService;

    public FixedAssetDepreciationScheduleService(
            FixedAssetRepository assetRepository,
            FixedAssetDepreciationScheduleRepository scheduleRepository,
            DepreciationCalculationService calculationService,
            AuditLogService auditLogService) {
        this.assetRepository = assetRepository;
        this.scheduleRepository = scheduleRepository;
        this.calculationService = calculationService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public List<DepreciationScheduleLineResponse> generateSchedule(
            UUID organizationId,
            UUID assetId,
            DepreciationScheduleGenerateRequest request,
            UUID actorUserId,
            String actorEmail) {
        if (request == null || request.getEndDate() == null) {
            throw new IllegalArgumentException("Schedule endDate is required");
        }

        FixedAsset asset = assetRepository.findByIdAndOrganizationIdForUpdate(assetId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset not found: " + assetId));

        validateAssetEligibleForSchedule(asset);

        DepreciationMethod effectiveMethod = request.getMethod() != null ? request.getMethod() : asset.getDepreciationMethod();
        int effectiveLife = request.getUsefulLifeMonths() != null ? request.getUsefulLifeMonths() : asset.getUsefulLifeMonths();
        BigDecimal effectiveResidual = request.getResidualValue() != null
                ? request.getResidualValue().setScale(SCALE, RoundingMode.HALF_UP)
                : asset.getResidualValue().setScale(SCALE, RoundingMode.HALF_UP);
        BigDecimal effectiveWdvRate = request.getWdvAnnualRate() != null
                ? request.getWdvAnnualRate().setScale(SCALE, RoundingMode.HALF_UP)
                : asset.getWdvAnnualRate();

        List<FixedAssetDepreciationSchedule> postedLines = scheduleRepository
                .findByOrganizationIdAndAssetIdAndStatusOrderByPeriodNumberAsc(
                        organizationId, assetId, DepreciationScheduleStatus.POSTED);

        LocalDate startDate;
        BigDecimal openingNbv;
        BigDecimal priorAccum;
        int startingPeriodNumber;

        if (postedLines.isEmpty()) {
            startDate = asset.getCapitalizationDate();
            openingNbv = asset.getCost().setScale(SCALE, RoundingMode.HALF_UP);
            priorAccum = BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY);
            startingPeriodNumber = 1;
        } else {
            FixedAssetDepreciationSchedule lastPosted = postedLines.get(postedLines.size() - 1);
            startDate = lastPosted.getPeriodEndDate().plusDays(1);
            openingNbv = lastPosted.getClosingNbv().setScale(SCALE, RoundingMode.HALF_UP);
            priorAccum = lastPosted.getClosingAccumulatedDepreciation().setScale(SCALE, RoundingMode.HALF_UP);
            startingPeriodNumber = lastPosted.getPeriodNumber() + 1;
        }

        if (effectiveResidual.compareTo(openingNbv) > 0) {
            throw new IllegalArgumentException("Prospective residual value cannot exceed current opening NBV (" + openingNbv + ")");
        }

        CalculationInput input = new CalculationInput(
                asset.getCost(),
                effectiveResidual,
                effectiveLife,
                effectiveMethod,
                effectiveWdvRate,
                asset.getCapitalizationDate(),
                startDate,
                request.getEndDate(),
                openingNbv,
                priorAccum,
                startingPeriodNumber
        );

        List<CalculatedPeriod> calculated = calculationService.calculateSchedule(input);
        int maxVersion = scheduleRepository.findMaxScheduleVersion(organizationId, assetId);
        int targetVersion = maxVersion + 1;

        if (request.isPreviewOnly()) {
            List<DepreciationScheduleLineResponse> preview = new ArrayList<>();
            for (FixedAssetDepreciationSchedule p : postedLines) {
                preview.add(mapToResponse(p));
            }
            for (CalculatedPeriod cp : calculated) {
                DepreciationScheduleLineResponse r = new DepreciationScheduleLineResponse();
                r.setAssetId(assetId);
                r.setScheduleVersion(targetVersion);
                r.setPeriodNumber(cp.periodNumber());
                r.setPeriodYear(cp.periodYear());
                r.setPeriodMonth(cp.periodMonth());
                r.setPeriodStartDate(cp.periodStartDate());
                r.setPeriodEndDate(cp.periodEndDate());
                r.setOpeningNbv(cp.openingNbv());
                r.setDepreciationAmount(cp.depreciationAmount());
                r.setClosingAccumulatedDepreciation(cp.closingAccumulatedDepreciation());
                r.setClosingNbv(cp.closingNbv());
                r.setCalculationMethod(cp.calculationMethod());
                r.setStatus(DepreciationScheduleStatus.PLANNED);
                preview.add(r);
            }
            return preview;
        }

        // Persist prospective assumption updates if requested
        if (request.getMethod() != null) asset.setDepreciationMethod(effectiveMethod);
        if (request.getUsefulLifeMonths() != null) asset.setUsefulLifeMonths(effectiveLife);
        if (request.getResidualValue() != null) asset.setResidualValue(effectiveResidual);
        if (request.getWdvAnnualRate() != null) asset.setWdvAnnualRate(effectiveWdvRate);
        assetRepository.saveAndFlush(asset);

        // Supersede existing PLANNED lines before inserting new version
        List<FixedAssetDepreciationSchedule> existingPlanned = scheduleRepository
                .findByOrganizationIdAndAssetIdAndStatusOrderByPeriodNumberAsc(
                        organizationId, assetId, DepreciationScheduleStatus.PLANNED);
        if (!existingPlanned.isEmpty()) {
            for (FixedAssetDepreciationSchedule old : existingPlanned) {
                old.setStatus(DepreciationScheduleStatus.SUPERSEDED);
            }
            scheduleRepository.saveAllAndFlush(existingPlanned);
        }

        List<FixedAssetDepreciationSchedule> toSave = new ArrayList<>();
        for (CalculatedPeriod cp : calculated) {
            FixedAssetDepreciationSchedule row = new FixedAssetDepreciationSchedule();
            row.setOrganizationId(organizationId);
            row.setAssetId(assetId);
            row.setScheduleVersion(targetVersion);
            row.setPeriodNumber(cp.periodNumber());
            row.setPeriodYear(cp.periodYear());
            row.setPeriodMonth(cp.periodMonth());
            row.setPeriodStartDate(cp.periodStartDate());
            row.setPeriodEndDate(cp.periodEndDate());
            row.setOpeningNbv(cp.openingNbv());
            row.setDepreciationAmount(cp.depreciationAmount());
            row.setClosingAccumulatedDepreciation(cp.closingAccumulatedDepreciation());
            row.setClosingNbv(cp.closingNbv());
            row.setCalculationMethod(cp.calculationMethod());
            row.setStatus(DepreciationScheduleStatus.PLANNED);
            row.setCreatedBy(actorUserId);
            toSave.add(row);
        }

        List<FixedAssetDepreciationSchedule> saved = toSave.isEmpty()
                ? List.of()
                : scheduleRepository.saveAllAndFlush(toSave);

        auditLogService.logEvent(
                organizationId,
                actorUserId,
                actorEmail,
                "FIXED_ASSET_SCHEDULE_GENERATED",
                "Generated depreciation schedule v" + targetVersion + " for asset " + asset.getAssetCode()
                        + " (" + saved.size() + " planned periods through " + request.getEndDate() + ")");

        List<DepreciationScheduleLineResponse> result = new ArrayList<>();
        for (FixedAssetDepreciationSchedule p : postedLines) {
            result.add(mapToResponse(p));
        }
        for (FixedAssetDepreciationSchedule s : saved) {
            result.add(mapToResponse(s));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<DepreciationScheduleLineResponse> getSchedule(
            UUID organizationId, UUID assetId, boolean includeSuperseded) {
        assetRepository.findByIdAndOrganizationId(assetId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset not found: " + assetId));

        return scheduleRepository
                .findByOrganizationIdAndAssetIdOrderByScheduleVersionAscPeriodNumberAsc(organizationId, assetId)
                .stream()
                .filter(s -> includeSuperseded || s.getStatus() != DepreciationScheduleStatus.SUPERSEDED)
                .sorted(Comparator.comparingInt(FixedAssetDepreciationSchedule::getPeriodNumber)
                        .thenComparingInt(FixedAssetDepreciationSchedule::getScheduleVersion))
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public DepreciationScheduleSummaryResponse getScheduleSummary(UUID organizationId, UUID assetId) {
        FixedAsset asset = assetRepository.findByIdAndOrganizationId(assetId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Fixed asset not found: " + assetId));

        List<FixedAssetDepreciationSchedule> all = scheduleRepository
                .findByOrganizationIdAndAssetIdOrderByScheduleVersionAscPeriodNumberAsc(organizationId, assetId);

        int activeVersion = all.stream()
                .filter(s -> s.getStatus() == DepreciationScheduleStatus.PLANNED || s.getStatus() == DepreciationScheduleStatus.POSTED)
                .mapToInt(FixedAssetDepreciationSchedule::getScheduleVersion)
                .max()
                .orElse(0);

        List<FixedAssetDepreciationSchedule> planned = all.stream()
                .filter(s -> s.getStatus() == DepreciationScheduleStatus.PLANNED)
                .toList();
        List<FixedAssetDepreciationSchedule> posted = all.stream()
                .filter(s -> s.getStatus() == DepreciationScheduleStatus.POSTED)
                .toList();

        BigDecimal totalPlanned = planned.stream()
                .map(FixedAssetDepreciationSchedule::getDepreciationAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(SCALE, RoundingMode.HALF_UP);
        BigDecimal totalPosted = posted.stream()
                .map(FixedAssetDepreciationSchedule::getDepreciationAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(SCALE, RoundingMode.HALF_UP);

        BigDecimal cost = asset.getCost().setScale(SCALE, RoundingMode.HALF_UP);
        BigDecimal accum = asset.getAccumulatedDepreciation().setScale(SCALE, RoundingMode.HALF_UP);

        DepreciationScheduleSummaryResponse resp = new DepreciationScheduleSummaryResponse();
        resp.setAssetId(asset.getId());
        resp.setAssetCode(asset.getAssetCode());
        resp.setAssetName(asset.getName());
        resp.setAssetStatus(asset.getStatus());
        resp.setMethod(asset.getDepreciationMethod());
        resp.setUsefulLifeMonths(asset.getUsefulLifeMonths());
        resp.setWdvAnnualRate(asset.getWdvAnnualRate());
        resp.setCost(cost);
        resp.setResidualValue(asset.getResidualValue().setScale(SCALE, RoundingMode.HALF_UP));
        resp.setCapitalizationDate(asset.getCapitalizationDate());
        resp.setActiveScheduleVersion(activeVersion);
        resp.setPlannedPeriodCount(planned.size());
        resp.setPostedPeriodCount(posted.size());
        resp.setTotalPlannedDepreciation(totalPlanned);
        resp.setTotalPostedDepreciation(totalPosted);
        resp.setRemainingNbv(cost.subtract(accum).setScale(SCALE, RoundingMode.HALF_UP));
        return resp;
    }

    private void validateAssetEligibleForSchedule(FixedAsset asset) {
        if (asset.getStatus() == FixedAssetStatus.DRAFT
                || asset.getStatus() == FixedAssetStatus.DISPOSED
                || asset.getStatus() == FixedAssetStatus.WRITTEN_OFF) {
            throw new IllegalStateException("Depreciation schedule cannot be generated for asset in status: " + asset.getStatus());
        }
        if (asset.getCapitalizationDate() == null || asset.getCapitalizationJournalEntryId() == null) {
            throw new IllegalStateException("Asset must be capitalized before generating a depreciation schedule");
        }
    }

    private DepreciationScheduleLineResponse mapToResponse(FixedAssetDepreciationSchedule s) {
        DepreciationScheduleLineResponse r = new DepreciationScheduleLineResponse();
        r.setId(s.getId());
        r.setAssetId(s.getAssetId());
        r.setScheduleVersion(s.getScheduleVersion());
        r.setPeriodNumber(s.getPeriodNumber());
        r.setPeriodYear(s.getPeriodYear());
        r.setPeriodMonth(s.getPeriodMonth());
        r.setPeriodStartDate(s.getPeriodStartDate());
        r.setPeriodEndDate(s.getPeriodEndDate());
        r.setOpeningNbv(s.getOpeningNbv());
        r.setDepreciationAmount(s.getDepreciationAmount());
        r.setClosingAccumulatedDepreciation(s.getClosingAccumulatedDepreciation());
        r.setClosingNbv(s.getClosingNbv());
        r.setCalculationMethod(s.getCalculationMethod());
        r.setStatus(s.getStatus());
        r.setJournalEntryId(s.getJournalEntryId());
        return r;
    }
}
