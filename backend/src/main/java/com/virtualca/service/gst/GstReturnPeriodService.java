package com.virtualca.service.gst;

import com.virtualca.dto.gst.GstReturnPeriodResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.FinancialYear;
import com.virtualca.model.gst.*;
import com.virtualca.repository.accounting.FinancialYearRepository;
import com.virtualca.repository.gst.GstReturnPeriodRepository;
import com.virtualca.repository.gst.GstReturnSubmissionRepository;
import com.virtualca.repository.gst.GstSettingsRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class GstReturnPeriodService {

    private final GstReturnPeriodRepository periodRepository;
    private final GstReturnSubmissionRepository submissionRepository;
    private final GstSettingsRepository settingsRepository;
    private final FinancialYearRepository financialYearRepository;
    private final AuditLogService auditLogService;

    public GstReturnPeriodService(GstReturnPeriodRepository periodRepository,
                                  GstReturnSubmissionRepository submissionRepository,
                                  GstSettingsRepository settingsRepository,
                                  FinancialYearRepository financialYearRepository,
                                  AuditLogService auditLogService) {
        this.periodRepository = periodRepository;
        this.submissionRepository = submissionRepository;
        this.settingsRepository = settingsRepository;
        this.financialYearRepository = financialYearRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public List<GstReturnPeriodResponse> generatePeriodsForFinancialYear(UUID organizationId,
                                                                       UUID financialYearId,
                                                                       UUID actorUserId,
                                                                       String actorEmail) {
        FinancialYear fy = financialYearRepository.findById(financialYearId)
                .filter(f -> organizationId.equals(f.getOrganizationId()))
                .orElseThrow(() -> new ResourceNotFoundException("Financial year not found in organization"));

        GstSettings settings = settingsRepository.findByOrganizationId(organizationId)
                .orElseThrow(() -> new IllegalStateException("GST settings must be configured before generating GST return periods"));

        GstFilingFrequency frequency = settings.getFilingFrequency() != null
                ? settings.getFilingFrequency()
                : GstFilingFrequency.MONTHLY;

        List<GstReturnPeriod> created = new ArrayList<>();
        if (frequency == GstFilingFrequency.MONTHLY) {
            LocalDate cursor = fy.getStartDate().withDayOfMonth(1);
            while (!cursor.isAfter(fy.getEndDate())) {
                LocalDate periodStart = cursor.isBefore(fy.getStartDate()) ? fy.getStartDate() : cursor;
                LocalDate monthEnd = cursor.withDayOfMonth(cursor.lengthOfMonth());
                LocalDate periodEnd = monthEnd.isAfter(fy.getEndDate()) ? fy.getEndDate() : monthEnd;
                String code = String.format("%d-%02d", cursor.getYear(), cursor.getMonthValue());
                createIfAbsent(organizationId, fy.getId(), code, frequency, periodStart, periodEnd, actorUserId, created);
                cursor = cursor.plusMonths(1);
            }
        } else {
            int fyStartYear = fy.getStartDate().getYear();
            LocalDate cursor = fy.getStartDate();
            int quarterNum = 1;
            while (!cursor.isAfter(fy.getEndDate()) && quarterNum <= 4) {
                LocalDate qEndCandidate = cursor.plusMonths(3).minusDays(1);
                LocalDate periodEnd = qEndCandidate.isAfter(fy.getEndDate()) ? fy.getEndDate() : qEndCandidate;
                String code = String.format("%d-Q%d", fyStartYear, quarterNum);
                createIfAbsent(organizationId, fy.getId(), code, frequency, cursor, periodEnd, actorUserId, created);
                cursor = periodEnd.plusDays(1);
                quarterNum++;
            }
        }

        if (!created.isEmpty()) {
            auditLogService.logEvent(organizationId, actorUserId, actorEmail, "GST_RETURN_PERIODS_GENERATED",
                    "Generated " + created.size() + " " + frequency + " GST return periods for " + fy.getName());
        }

        return listPeriods(organizationId);
    }

    private void createIfAbsent(UUID organizationId, UUID fyId, String code, GstFilingFrequency freq,
                                LocalDate start, LocalDate end, UUID actorUserId, List<GstReturnPeriod> created) {
        if (periodRepository.existsByOrganizationIdAndPeriodCode(organizationId, code)) {
            return;
        }
        GstReturnPeriod period = new GstReturnPeriod();
        period.setOrganizationId(organizationId);
        period.setFinancialYearId(fyId);
        period.setPeriodCode(code);
        period.setFilingFrequency(freq);
        period.setStartDate(start);
        period.setEndDate(end);
        period.setStatus(GstReturnPeriodStatus.OPEN);
        period.setCreatedBy(actorUserId);
        created.add(periodRepository.save(period));
    }

    @Transactional(readOnly = true)
    public List<GstReturnPeriodResponse> listPeriods(UUID organizationId) {
        return periodRepository.findByOrganizationIdOrderByStartDateDesc(organizationId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public GstReturnPeriodResponse getPeriodById(UUID organizationId, UUID periodId) {
        GstReturnPeriod period = periodRepository.findByIdAndOrganizationId(periodId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST return period not found"));
        return toResponse(period);
    }

    @Transactional(readOnly = true)
    public void validatePeriodOpenForPosting(UUID organizationId, LocalDate documentDate) {
        if (documentDate == null) return;
        List<GstReturnPeriod> periods = periodRepository.findByOrganizationIdAndDateWithin(organizationId, documentDate);
        for (GstReturnPeriod p : periods) {
            if (isPeriodLocked(organizationId, p)) {
                throw new IllegalStateException(
                        "GST return period " + p.getPeriodCode() + " is already finalized; posting or reversing into a finalized return period is not permitted");
            }
        }
    }

    public boolean isPeriodLocked(UUID organizationId, GstReturnPeriod period) {
        if (period.getStatus() == GstReturnPeriodStatus.FINALIZED || period.getStatus() == GstReturnPeriodStatus.FILED) {
            return true;
        }
        return submissionRepository.existsByOrganizationIdAndReturnPeriodIdAndStatusIn(
                organizationId,
                period.getId(),
                List.of(GstReturnSubmissionStatus.FINALIZED, GstReturnSubmissionStatus.FILED));
    }

    private GstReturnPeriodResponse toResponse(GstReturnPeriod p) {
        GstReturnSubmissionStatus gstr1Status = submissionRepository
                .findTopByOrganizationIdAndReturnPeriodIdAndReturnTypeOrderByRevisionNumberDesc(
                        p.getOrganizationId(), p.getId(), GstReturnType.GSTR1)
                .map(GstReturnSubmission::getStatus)
                .orElse(null);
        GstReturnSubmissionStatus gstr3bStatus = submissionRepository
                .findTopByOrganizationIdAndReturnPeriodIdAndReturnTypeOrderByRevisionNumberDesc(
                        p.getOrganizationId(), p.getId(), GstReturnType.GSTR3B)
                .map(GstReturnSubmission::getStatus)
                .orElse(null);

        return new GstReturnPeriodResponse(
                p.getId(),
                p.getOrganizationId(),
                p.getFinancialYearId(),
                p.getPeriodCode(),
                p.getFilingFrequency(),
                p.getStartDate(),
                p.getEndDate(),
                p.getDueDate(),
                p.getStatus(),
                p.getLockedAt(),
                gstr1Status,
                gstr3bStatus
        );
    }
}
