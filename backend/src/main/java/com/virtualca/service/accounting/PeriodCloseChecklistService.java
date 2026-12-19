package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.PeriodCloseChecklistResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.accounting.AccountingPeriodRepository;
import com.virtualca.repository.accounting.PeriodCloseChecklistRepository;
import com.virtualca.repository.accounting.PeriodCloseItemRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.*;

@Service
public class PeriodCloseChecklistService {

    private final AccountingPeriodRepository periodRepository;
    private final PeriodCloseChecklistRepository checklistRepository;
    private final PeriodCloseItemRepository itemRepository;
    private final PeriodCloseChecks checks;
    private final AuditLogService auditLogService;

    public PeriodCloseChecklistService(AccountingPeriodRepository periodRepository,
                                       PeriodCloseChecklistRepository checklistRepository,
                                       PeriodCloseItemRepository itemRepository,
                                       PeriodCloseChecks checks,
                                       AuditLogService auditLogService) {
        this.periodRepository = periodRepository;
        this.checklistRepository = checklistRepository;
        this.itemRepository = itemRepository;
        this.checks = checks;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public PeriodCloseChecklistResponse evaluate(UUID orgId, UUID periodId, UUID actorId, String actorEmail) {
        AccountingPeriod period = periodRepository.findById(periodId)
                .filter(p -> p.getOrganizationId().equals(orgId))
                .orElseThrow(() -> new ResourceNotFoundException("Accounting period not found in this organization"));

        OffsetDateTime now = OffsetDateTime.now();
        PeriodCloseChecklist checklist = checklistRepository.findByOrgAndPeriodForUpdate(orgId, periodId)
                .orElseGet(() -> {
                    PeriodCloseChecklist c = new PeriodCloseChecklist();
                    c.setOrganizationId(orgId);
                    c.setFinancialYearId(period.getFinancialYearId());
                    c.setAccountingPeriodId(period.getId());
                    c.setStatus(PeriodCloseChecklistStatus.GENERATED);
                    c.setGeneratedAt(now);
                    c.setLastEvaluatedAt(now);
                    c.setGeneratedBy(actorId);
                    return checklistRepository.saveAndFlush(c);
                });

        Map<String, PeriodCloseItem> existingByCode = new HashMap<>();
        for (PeriodCloseItem existing : itemRepository
                .findByOrganizationIdAndChecklistIdOrderByCategoryAscCheckCodeAsc(orgId, checklist.getId())) {
            existingByCode.put(existing.getCheckCode(), existing);
        }

        for (PeriodCloseCheck check : checks.allChecks()) {
            PeriodCloseCheck.CheckResult res = check.evaluate(orgId, period);
            PeriodCloseItem item = existingByCode.getOrDefault(res.checkCode(), new PeriodCloseItem());
            boolean wasAcknowledged = item.getId() != null
                    && item.getStatus() == PeriodCloseItemStatus.ACKNOWLEDGED
                    && item.getSeverity() == PeriodCloseSeverity.WARNING;

            item.setOrganizationId(orgId);
            item.setChecklistId(checklist.getId());
            item.setCheckCode(res.checkCode());
            item.setTitle(res.title());
            item.setDescription(res.description());
            item.setCategory(res.category());
            item.setSeverity(res.severity());
            item.setAffectedRecordCount(res.affectedRecordCount());
            item.setEvaluationDetails(res.evaluationDetails());
            item.setEvaluatedAt(now);

            // Preserve warning acknowledgement when re-evaluating an unresolved WARNING
            if (res.status() == PeriodCloseItemStatus.WARNING && wasAcknowledged) {
                item.setStatus(PeriodCloseItemStatus.ACKNOWLEDGED);
            } else {
                item.setStatus(res.status());
                if (res.status() == PeriodCloseItemStatus.PASS) {
                    item.setAcknowledgedBy(null);
                    item.setAcknowledgedAt(null);
                    item.setAcknowledgementReason(null);
                }
            }
            itemRepository.save(item);
        }

        List<PeriodCloseItem> items = itemRepository
                .findByOrganizationIdAndChecklistIdOrderByCategoryAscCheckCodeAsc(orgId, checklist.getId());
        checklist.setLastEvaluatedAt(now);
        checklist.setStatus(deriveChecklistStatus(items));
        PeriodCloseChecklist saved = checklistRepository.save(checklist);

        auditLogService.logEvent(orgId, actorId, actorEmail, "PERIOD_CLOSE_CHECKLIST_EVALUATED",
                "Evaluated close checklist for period " + period.getPeriodName() + " (status=" + saved.getStatus() + ")");
        return toResponse(saved, period, items);
    }

    @Transactional(readOnly = true)
    public PeriodCloseChecklistResponse getById(UUID orgId, UUID checklistId) {
        PeriodCloseChecklist checklist = checklistRepository.findByIdAndOrganizationId(checklistId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Period-close checklist not found"));
        AccountingPeriod period = periodRepository.findById(checklist.getAccountingPeriodId())
                .filter(p -> p.getOrganizationId().equals(orgId))
                .orElseThrow(() -> new ResourceNotFoundException("Accounting period not found"));
        List<PeriodCloseItem> items = itemRepository
                .findByOrganizationIdAndChecklistIdOrderByCategoryAscCheckCodeAsc(orgId, checklist.getId());
        return toResponse(checklist, period, items);
    }

    @Transactional(readOnly = true)
    public PeriodCloseChecklistResponse getByPeriod(UUID orgId, UUID periodId) {
        PeriodCloseChecklist checklist = checklistRepository.findByOrganizationIdAndAccountingPeriodId(orgId, periodId)
                .orElseThrow(() -> new ResourceNotFoundException("No period-close checklist exists for this accounting period"));
        AccountingPeriod period = periodRepository.findById(periodId)
                .filter(p -> p.getOrganizationId().equals(orgId))
                .orElseThrow(() -> new ResourceNotFoundException("Accounting period not found"));
        List<PeriodCloseItem> items = itemRepository
                .findByOrganizationIdAndChecklistIdOrderByCategoryAscCheckCodeAsc(orgId, checklist.getId());
        return toResponse(checklist, period, items);
    }

    @Transactional
    public PeriodCloseChecklistResponse acknowledgeItem(UUID orgId, UUID checklistId, UUID itemId,
                                                        String reason, UUID actorId, String actorEmail) {
        if (reason == null || reason.trim().length() < 5) {
            throw new IllegalArgumentException("Acknowledgement reason is required (minimum 5 characters)");
        }
        PeriodCloseChecklist checklist = checklistRepository.findByIdAndOrganizationId(checklistId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Period-close checklist not found"));
        PeriodCloseItem item = itemRepository.findByIdAndOrganizationIdAndChecklistId(itemId, orgId, checklistId)
                .orElseThrow(() -> new ResourceNotFoundException("Checklist item not found"));

        if (item.getSeverity() == PeriodCloseSeverity.BLOCKER) {
            throw new IllegalStateException("Blocker items cannot be bypassed via warning acknowledgement");
        }
        if (item.getSeverity() != PeriodCloseSeverity.WARNING) {
            throw new IllegalStateException("Only WARNING items can be acknowledged");
        }
        if (item.getStatus() == PeriodCloseItemStatus.PASS) {
            throw new IllegalStateException("Passing checklist items do not require acknowledgement");
        }

        item.setStatus(PeriodCloseItemStatus.ACKNOWLEDGED);
        item.setAcknowledgedBy(actorId);
        item.setAcknowledgedAt(OffsetDateTime.now());
        item.setAcknowledgementReason(reason.trim());
        itemRepository.save(item);

        List<PeriodCloseItem> items = itemRepository
                .findByOrganizationIdAndChecklistIdOrderByCategoryAscCheckCodeAsc(orgId, checklistId);
        checklist.setStatus(deriveChecklistStatus(items));
        PeriodCloseChecklist saved = checklistRepository.save(checklist);

        AccountingPeriod period = periodRepository.findById(checklist.getAccountingPeriodId())
                .filter(p -> p.getOrganizationId().equals(orgId))
                .orElseThrow(() -> new ResourceNotFoundException("Accounting period not found"));

        auditLogService.logEvent(orgId, actorId, actorEmail, "PERIOD_CLOSE_WARNING_ACKNOWLEDGED",
                "Acknowledged warning " + item.getCheckCode() + " for period " + period.getPeriodName());
        return toResponse(saved, period, items);
    }

    private PeriodCloseChecklistStatus deriveChecklistStatus(List<PeriodCloseItem> items) {
        boolean hasBlockerFail = items.stream()
                .anyMatch(i -> i.getSeverity() == PeriodCloseSeverity.BLOCKER && i.getStatus() == PeriodCloseItemStatus.FAIL);
        if (hasBlockerFail) {
            return PeriodCloseChecklistStatus.BLOCKED;
        }
        boolean hasUnackWarning = items.stream()
                .anyMatch(i -> i.getSeverity() == PeriodCloseSeverity.WARNING && i.getStatus() == PeriodCloseItemStatus.WARNING);
        if (hasUnackWarning) {
            return PeriodCloseChecklistStatus.IN_PROGRESS;
        }
        return PeriodCloseChecklistStatus.READY;
    }

    private PeriodCloseChecklistResponse toResponse(PeriodCloseChecklist c, AccountingPeriod p, List<PeriodCloseItem> items) {
        PeriodCloseChecklistResponse r = new PeriodCloseChecklistResponse();
        r.setId(c.getId());
        r.setOrganizationId(c.getOrganizationId());
        r.setFinancialYearId(c.getFinancialYearId());
        r.setAccountingPeriodId(c.getAccountingPeriodId());
        r.setPeriodName(p.getPeriodName());
        r.setStartDate(p.getStartDate());
        r.setEndDate(p.getEndDate());
        r.setPeriodClosed(p.isClosed());
        r.setStatus(c.getStatus());
        r.setGeneratedAt(c.getGeneratedAt());
        r.setLastEvaluatedAt(c.getLastEvaluatedAt());
        r.setGeneratedBy(c.getGeneratedBy());

        int blockerFail = 0, unackWarn = 0, ackWarn = 0, pass = 0, info = 0;
        List<PeriodCloseChecklistResponse.ItemDto> dtos = new ArrayList<>();
        for (PeriodCloseItem i : items) {
            if (i.getSeverity() == PeriodCloseSeverity.BLOCKER && i.getStatus() == PeriodCloseItemStatus.FAIL) blockerFail++;
            else if (i.getSeverity() == PeriodCloseSeverity.WARNING && i.getStatus() == PeriodCloseItemStatus.WARNING) unackWarn++;
            else if (i.getSeverity() == PeriodCloseSeverity.WARNING && i.getStatus() == PeriodCloseItemStatus.ACKNOWLEDGED) ackWarn++;
            else if (i.getSeverity() == PeriodCloseSeverity.INFO) info++;
            else if (i.getStatus() == PeriodCloseItemStatus.PASS) pass++;

            PeriodCloseChecklistResponse.ItemDto d = new PeriodCloseChecklistResponse.ItemDto();
            d.setId(i.getId());
            d.setCheckCode(i.getCheckCode());
            d.setTitle(i.getTitle());
            d.setDescription(i.getDescription());
            d.setCategory(i.getCategory());
            d.setSeverity(i.getSeverity());
            d.setStatus(i.getStatus());
            d.setAffectedRecordCount(i.getAffectedRecordCount());
            d.setEvaluationDetails(i.getEvaluationDetails());
            d.setEvaluatedAt(i.getEvaluatedAt());
            d.setAcknowledgedBy(i.getAcknowledgedBy());
            d.setAcknowledgedAt(i.getAcknowledgedAt());
            d.setAcknowledgementReason(i.getAcknowledgementReason());
            dtos.add(d);
        }
        r.setBlockerFailCount(blockerFail);
        r.setUnacknowledgedWarningCount(unackWarn);
        r.setAcknowledgedWarningCount(ackWarn);
        r.setPassCount(pass);
        r.setInfoCount(info);
        r.setItems(dtos);
        return r;
    }
}
