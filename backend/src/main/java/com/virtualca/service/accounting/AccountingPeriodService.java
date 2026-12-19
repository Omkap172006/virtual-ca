package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.AccountingPeriodRequest;
import com.virtualca.dto.accounting.AccountingPeriodResponse;
import com.virtualca.dto.accounting.FinancialYearRequest;
import com.virtualca.dto.accounting.FinancialYearResponse;
import com.virtualca.dto.accounting.PeriodCloseChecklistResponse;
import com.virtualca.dto.accounting.PeriodReopenLogResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.AccountingPeriod;
import com.virtualca.model.accounting.FinancialYear;
import com.virtualca.model.accounting.PeriodCloseItemStatus;
import com.virtualca.model.accounting.PeriodCloseSeverity;
import com.virtualca.model.accounting.PeriodReopenLog;
import com.virtualca.repository.accounting.AccountingPeriodRepository;
import com.virtualca.repository.accounting.FinancialYearRepository;
import com.virtualca.repository.accounting.PeriodReopenLogRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.TextStyle;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AccountingPeriodService {

    private final FinancialYearRepository fyRepository;
    private final AccountingPeriodRepository periodRepository;
    private final PeriodReopenLogRepository reopenLogRepository;
    private final PeriodCloseChecklistService checklistService;
    private final AuditLogService auditLogService;

    public AccountingPeriodService(FinancialYearRepository fyRepository,
                                   AccountingPeriodRepository periodRepository,
                                   PeriodReopenLogRepository reopenLogRepository,
                                   PeriodCloseChecklistService checklistService,
                                   AuditLogService auditLogService) {
        this.fyRepository = fyRepository;
        this.periodRepository = periodRepository;
        this.reopenLogRepository = reopenLogRepository;
        this.checklistService = checklistService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public FinancialYear initializeDefaultFinancialYear(UUID organizationId, String country) {
        LocalDate now = LocalDate.now();
        LocalDate startDate;
        LocalDate endDate;
        String name;

        boolean isIndia = country == null || country.trim().equalsIgnoreCase("India");
        if (isIndia) {
            int startYear = now.getMonthValue() >= 4 ? now.getYear() : now.getYear() - 1;
            startDate = LocalDate.of(startYear, 4, 1);
            endDate = LocalDate.of(startYear + 1, 3, 31);
            name = "FY " + startYear + "-" + String.valueOf(startYear + 1).substring(2);
        } else {
            startDate = LocalDate.of(now.getYear(), 1, 1);
            endDate = LocalDate.of(now.getYear(), 12, 31);
            name = "FY " + now.getYear();
        }

        Optional<FinancialYear> existing = fyRepository.findByOrganizationIdAndName(organizationId, name);
        if (existing.isPresent()) {
            return existing.get();
        }

        FinancialYear fy = FinancialYear.builder()
                .organizationId(organizationId)
                .name(name)
                .startDate(startDate)
                .endDate(endDate)
                .isClosed(false)
                .build();
        FinancialYear saved = fyRepository.save(fy);

        generateMonthlyPeriods(organizationId, saved);
        return saved;
    }

    private void generateMonthlyPeriods(UUID organizationId, FinancialYear fy) {
        LocalDate current = fy.getStartDate();
        int periodNum = 1;
        while (!current.isAfter(fy.getEndDate())) {
            LocalDate periodEnd = current.withDayOfMonth(current.lengthOfMonth());
            if (periodEnd.isAfter(fy.getEndDate())) {
                periodEnd = fy.getEndDate();
            }
            String periodName = current.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + current.getYear();

            AccountingPeriod period = AccountingPeriod.builder()
                    .organizationId(organizationId)
                    .financialYearId(fy.getId())
                    .periodNumber(periodNum++)
                    .periodName(periodName)
                    .startDate(current)
                    .endDate(periodEnd)
                    .isClosed(false)
                    .build();
            periodRepository.save(period);
            current = periodEnd.plusDays(1);
        }
    }

    @Transactional(readOnly = true)
    public List<FinancialYearResponse> getFinancialYears(UUID organizationId) {
        List<FinancialYear> years = fyRepository.findByOrganizationIdOrderByStartDateDesc(organizationId);
        return years.stream().map(fy -> {
            List<AccountingPeriod> periods = periodRepository
                    .findByOrganizationIdAndFinancialYearIdOrderByPeriodNumberAsc(organizationId, fy.getId());
            List<FinancialYearResponse.PeriodItem> periodItems = periods.stream()
                    .map(p -> new FinancialYearResponse.PeriodItem(
                            p.getId(), p.getPeriodNumber(), p.getPeriodName(), p.getStartDate(), p.getEndDate(), p.isClosed()))
                    .collect(Collectors.toList());
            FinancialYearResponse resp = new FinancialYearResponse(
                    fy.getId(), fy.getOrganizationId(), fy.getName(), fy.getStartDate(), fy.getEndDate(), fy.isClosed(), periodItems);
            resp.setClosedAt(fy.getClosedAt());
            resp.setClosedBy(fy.getClosedBy());
            resp.setRetainedEarningsAccountId(fy.getRetainedEarningsAccountId());
            resp.setClosingJournalEntryId(fy.getClosingJournalEntryId());
            return resp;
        }).collect(Collectors.toList());
    }

    @Transactional
    public FinancialYearResponse createFinancialYear(UUID organizationId, FinancialYearRequest request,
                                                     UUID actorUserId, String actorEmail) {
        if (request.getStartDate().isAfter(request.getEndDate())) {
            throw new IllegalArgumentException("Financial year start date cannot be after end date");
        }

        validateNoFinancialYearOverlap(organizationId, null, request.getStartDate(), request.getEndDate());

        FinancialYear fy = FinancialYear.builder()
                .organizationId(organizationId)
                .name(request.getName().trim())
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .isClosed(false)
                .build();
        FinancialYear saved = fyRepository.save(fy);
        generateMonthlyPeriods(organizationId, saved);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "FINANCIAL_YEAR_CREATED",
                "Created financial year: " + saved.getName());

        List<AccountingPeriod> periods = periodRepository
                .findByOrganizationIdAndFinancialYearIdOrderByPeriodNumberAsc(organizationId, saved.getId());
        List<FinancialYearResponse.PeriodItem> periodItems = periods.stream()
                .map(p -> new FinancialYearResponse.PeriodItem(
                        p.getId(), p.getPeriodNumber(), p.getPeriodName(), p.getStartDate(), p.getEndDate(), p.isClosed()))
                .collect(Collectors.toList());

        return new FinancialYearResponse(
                saved.getId(), saved.getOrganizationId(), saved.getName(), saved.getStartDate(), saved.getEndDate(), saved.isClosed(), periodItems);
    }

    @Transactional
    public FinancialYearResponse updateFinancialYear(UUID organizationId, UUID fyId, FinancialYearRequest request,
                                                     UUID actorUserId, String actorEmail) {
        FinancialYear fy = fyRepository.findById(fyId)
                .filter(f -> f.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Financial year not found with id: " + fyId));

        if (request.getStartDate().isAfter(request.getEndDate())) {
            throw new IllegalArgumentException("Financial year start date cannot be after end date");
        }

        validateNoFinancialYearOverlap(organizationId, fyId, request.getStartDate(), request.getEndDate());

        fy.setName(request.getName().trim());
        fy.setStartDate(request.getStartDate());
        fy.setEndDate(request.getEndDate());

        FinancialYear saved = fyRepository.save(fy);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "FINANCIAL_YEAR_UPDATED",
                "Updated financial year: " + saved.getName());

        List<AccountingPeriod> periods = periodRepository
                .findByOrganizationIdAndFinancialYearIdOrderByPeriodNumberAsc(organizationId, saved.getId());
        List<FinancialYearResponse.PeriodItem> periodItems = periods.stream()
                .map(p -> new FinancialYearResponse.PeriodItem(
                        p.getId(), p.getPeriodNumber(), p.getPeriodName(), p.getStartDate(), p.getEndDate(), p.isClosed()))
                .collect(Collectors.toList());

        return new FinancialYearResponse(
                saved.getId(), saved.getOrganizationId(), saved.getName(), saved.getStartDate(), saved.getEndDate(), saved.isClosed(), periodItems);
    }

    private void validateNoFinancialYearOverlap(UUID organizationId, UUID excludeFyId, LocalDate startDate, LocalDate endDate) {
        List<FinancialYear> existingYears = fyRepository.findByOrganizationIdOrderByStartDateDesc(organizationId);
        for (FinancialYear existing : existingYears) {
            if (excludeFyId != null && existing.getId().equals(excludeFyId)) {
                continue;
            }
            boolean overlaps = !(endDate.isBefore(existing.getStartDate()) || startDate.isAfter(existing.getEndDate()));
            if (overlaps) {
                throw new IllegalArgumentException(String.format(
                        "Financial year dates (%s to %s) overlap with existing financial year '%s' (%s to %s)",
                        startDate, endDate, existing.getName(), existing.getStartDate(), existing.getEndDate()));
            }
        }
    }

    @Transactional(readOnly = true)
    public List<AccountingPeriodResponse> getPeriods(UUID organizationId, UUID financialYearId) {
        List<AccountingPeriod> periods;
        if (financialYearId != null) {
            periods = periodRepository.findByOrganizationIdAndFinancialYearIdOrderByPeriodNumberAsc(organizationId, financialYearId);
        } else {
            periods = periodRepository.findByOrganizationIdOrderByStartDateAsc(organizationId);
        }
        return periods.stream()
                .map(p -> new AccountingPeriodResponse(
                        p.getId(), p.getOrganizationId(), p.getFinancialYearId(),
                        p.getPeriodNumber(), p.getPeriodName(), p.getStartDate(), p.getEndDate(), p.isClosed()))
                .collect(Collectors.toList());
    }

    @Transactional
    public AccountingPeriodResponse createPeriod(UUID organizationId, AccountingPeriodRequest request,
                                                 UUID actorUserId, String actorEmail) {
        if (request.getStartDate().isAfter(request.getEndDate())) {
            throw new IllegalArgumentException("Period start date cannot be after end date");
        }

        FinancialYear fy = fyRepository.findById(request.getFinancialYearId())
                .filter(f -> f.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Financial year not found with id: " + request.getFinancialYearId()));

        if (request.getStartDate().isBefore(fy.getStartDate()) || request.getEndDate().isAfter(fy.getEndDate())) {
            throw new IllegalArgumentException(String.format(
                    "Period dates (%s to %s) must fall within parent financial year '%s' (%s to %s)",
                    request.getStartDate(), request.getEndDate(), fy.getName(), fy.getStartDate(), fy.getEndDate()));
        }

        AccountingPeriod period = AccountingPeriod.builder()
                .organizationId(organizationId)
                .financialYearId(fy.getId())
                .periodNumber(request.getPeriodNumber())
                .periodName(request.getPeriodName().trim())
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .isClosed(false)
                .build();

        AccountingPeriod saved = periodRepository.save(period);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "PERIOD_CREATED",
                "Created accounting period: " + saved.getPeriodName() + " for FY " + fy.getName());

        return new AccountingPeriodResponse(
                saved.getId(), saved.getOrganizationId(), saved.getFinancialYearId(),
                saved.getPeriodNumber(), saved.getPeriodName(), saved.getStartDate(), saved.getEndDate(), saved.isClosed());
    }

    @Transactional
    public void closePeriod(UUID organizationId, UUID periodId, UUID actorUserId, String actorEmail) {
        UUID fyId = periodRepository.findFinancialYearIdByIdAndOrganizationId(periodId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Period not found with id: " + periodId));

        // Deterministic lock order: financial_year -> accounting_period -> period_close_checklist
        // Scalar projection above avoids populating L1 cache before acquiring row locks.
        FinancialYear fy = fyRepository.findByIdAndOrganizationIdForUpdate(fyId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Financial year not found with id: " + fyId));
        AccountingPeriod period = periodRepository.findByIdAndOrganizationIdForUpdate(periodId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Period not found with id: " + periodId));

        if (fy.isClosed()) {
            throw new IllegalStateException("Cannot close accounting period '" + period.getPeriodName() +
                    "' because parent financial year '" + fy.getName() + "' is already closed.");
        }

        if (period.isClosed()) {
            return;
        }

        PeriodCloseChecklistResponse checklist = checklistService.evaluate(organizationId, periodId, actorUserId, actorEmail);
        if (checklist.getBlockerFailCount() > 0) {
            String blockingCodes = checklist.getItems().stream()
                    .filter(i -> i.getSeverity() == PeriodCloseSeverity.BLOCKER && i.getStatus() == PeriodCloseItemStatus.FAIL)
                    .map(PeriodCloseChecklistResponse.ItemDto::getCheckCode)
                    .collect(Collectors.joining(", "));
            throw new IllegalStateException("Cannot close accounting period '" + period.getPeriodName() +
                    "': " + checklist.getBlockerFailCount() + " hard blocker(s) failed [" + blockingCodes + "].");
        }

        if (checklist.getUnacknowledgedWarningCount() > 0) {
            String warningCodes = checklist.getItems().stream()
                    .filter(i -> i.getSeverity() == PeriodCloseSeverity.WARNING && i.getStatus() == PeriodCloseItemStatus.WARNING)
                    .map(PeriodCloseChecklistResponse.ItemDto::getCheckCode)
                    .collect(Collectors.joining(", "));
            throw new IllegalStateException("Cannot close accounting period '" + period.getPeriodName() +
                    "': " + checklist.getUnacknowledgedWarningCount() + " warning(s) must be acknowledged before closing [" + warningCodes + "].");
        }

        period.setClosed(true);
        periodRepository.save(period);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "PERIOD_CLOSED",
                "Closed accounting period: " + period.getPeriodName() +
                        " (checklistId=" + checklist.getId() +
                        ", status=" + checklist.getStatus() +
                        ", acknowledgedWarnings=" + checklist.getAcknowledgedWarningCount() + ")");
    }

    @Transactional
    public void reopenPeriod(UUID organizationId, UUID periodId, String reason, UUID actorUserId, String actorEmail) {
        if (reason == null || reason.trim().length() < 5) {
            throw new IllegalArgumentException("Reopen reason is required (minimum 5 characters)");
        }
        String trimmedReason = reason.trim();
        if (trimmedReason.length() > 1000) {
            throw new IllegalArgumentException("Reopen reason must not exceed 1000 characters");
        }

        UUID fyId = periodRepository.findFinancialYearIdByIdAndOrganizationId(periodId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Period not found with id: " + periodId));

        // Deterministic lock order: financial_year -> accounting_period
        // Scalar projection above avoids populating L1 cache before acquiring row locks.
        FinancialYear fy = fyRepository.findByIdAndOrganizationIdForUpdate(fyId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Financial year not found with id: " + fyId));
        AccountingPeriod period = periodRepository.findByIdAndOrganizationIdForUpdate(periodId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Period not found with id: " + periodId));

        if (fy.isClosed()) {
            throw new IllegalStateException("Cannot reopen accounting period '" + period.getPeriodName() +
                    "' because parent financial year '" + fy.getName() + "' is closed.");
        }

        if (!period.isClosed()) {
            return;
        }

        period.setClosed(false);
        periodRepository.save(period);

        PeriodReopenLog reopenLog = new PeriodReopenLog();
        reopenLog.setOrganizationId(organizationId);
        reopenLog.setAccountingPeriodId(period.getId());
        reopenLog.setReopenedBy(actorUserId);
        reopenLog.setReason(trimmedReason);
        reopenLog.setReopenedAt(OffsetDateTime.now());
        reopenLogRepository.save(reopenLog);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "PERIOD_REOPENED",
                "Reopened accounting period: " + period.getPeriodName() + " (reason: " + trimmedReason + ")");
    }

    @Transactional(readOnly = true)
    public List<PeriodReopenLogResponse> getReopenLogs(UUID organizationId, UUID periodId) {
        periodRepository.findById(periodId)
                .filter(p -> p.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Period not found with id: " + periodId));

        return reopenLogRepository.findByOrganizationIdAndAccountingPeriodIdOrderByReopenedAtDesc(organizationId, periodId)
                .stream()
                .map(log -> new PeriodReopenLogResponse(
                        log.getId(),
                        log.getOrganizationId(),
                        log.getAccountingPeriodId(),
                        log.getReopenedBy(),
                        log.getReason(),
                        log.getReopenedAt()))
                .collect(Collectors.toList());
    }

    @Transactional
    public void validatePeriodIsOpenForDate(UUID organizationId, LocalDate date) {
        boolean readOnly = TransactionSynchronizationManager.isCurrentTransactionReadOnly();
        Optional<FinancialYear> fyOpt = readOnly
                ? fyRepository.findByOrganizationIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(organizationId, date, date)
                : fyRepository.findByOrganizationIdAndDateForShare(organizationId, date);
        if (fyOpt.isPresent() && fyOpt.get().isClosed()) {
            throw new IllegalStateException("Accounting transaction date " + date +
                    " falls into a closed financial year: " + fyOpt.get().getName() +
                    ". Transactions are locked.");
        }

        Optional<AccountingPeriod> periodOpt = readOnly
                ? periodRepository.findByOrganizationIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(organizationId, date, date)
                : periodRepository.findByOrganizationIdAndDateForShare(organizationId, date);
        if (periodOpt.isPresent() && periodOpt.get().isClosed()) {
            throw new IllegalStateException("Accounting transaction date " + date +
                    " falls into a closed accounting period: " + periodOpt.get().getPeriodName() +
                    ". Posting is locked.");
        }
    }

    @Transactional(readOnly = true)
    public Optional<UUID> findFinancialYearIdForDate(UUID organizationId, LocalDate date) {
        return fyRepository
                .findByOrganizationIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(organizationId, date, date)
                .map(FinancialYear::getId);
    }

    @Transactional(readOnly = true)
    public Optional<UUID> findPeriodIdForDate(UUID organizationId, LocalDate date) {
        return periodRepository
                .findByOrganizationIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(organizationId, date, date)
                .map(AccountingPeriod::getId);
    }
}

