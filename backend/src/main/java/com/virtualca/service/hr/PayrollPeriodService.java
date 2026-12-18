package com.virtualca.service.hr;

import com.virtualca.dto.hr.PayrollPeriodRequest;
import com.virtualca.dto.hr.PayrollPeriodResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.Organization;
import com.virtualca.model.hr.PayrollPeriod;
import com.virtualca.model.hr.PayrollPeriodStatus;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.hr.PayrollPeriodRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class PayrollPeriodService {

    private final PayrollPeriodRepository periodRepository;
    private final OrganizationRepository organizationRepository;
    private final AuditLogService auditLogService;

    public PayrollPeriodService(PayrollPeriodRepository periodRepository,
                                OrganizationRepository organizationRepository,
                                AuditLogService auditLogService) {
        this.periodRepository = periodRepository;
        this.organizationRepository = organizationRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<PayrollPeriodResponse> listPeriods(UUID organizationId) {
        ensureActiveOrg(organizationId);
        return periodRepository.findByOrganizationIdOrderByPeriodStartDesc(organizationId)
                .stream().map(PayrollPeriodService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public PayrollPeriodResponse getPeriod(UUID organizationId, UUID periodId) {
        ensureActiveOrg(organizationId);
        PayrollPeriod p = periodRepository.findByIdAndOrganizationId(periodId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll period not found"));
        return toResponse(p);
    }

    @Transactional
    public PayrollPeriodResponse createPeriod(UUID organizationId, PayrollPeriodRequest request,
                                            UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        if (request.getPeriodEnd().isBefore(request.getPeriodStart())) {
            throw new IllegalArgumentException("Period end date cannot precede period start date");
        }
        if (periodRepository.existsByOrganizationIdAndPayrollYearAndPayrollMonth(
                organizationId, request.getPayrollYear(), request.getPayrollMonth())) {
            throw new IllegalArgumentException(
                    "Payroll period already exists for " + request.getPayrollYear() + "-" + request.getPayrollMonth());
        }

        List<PayrollPeriod> existing = periodRepository.findByOrganizationIdOrderByPeriodStartDesc(organizationId);
        for (PayrollPeriod other : existing) {
            boolean overlaps = !request.getPeriodEnd().isBefore(other.getPeriodStart())
                    && !other.getPeriodEnd().isBefore(request.getPeriodStart());
            if (overlaps) {
                throw new IllegalStateException(
                        "Payroll period dates overlap with existing period " + other.getPeriodName());
            }
        }

        PayrollPeriod p = new PayrollPeriod();
        p.setOrganizationId(organizationId);
        p.setPeriodName(request.getPeriodName().trim());
        p.setPayrollYear(request.getPayrollYear());
        p.setPayrollMonth(request.getPayrollMonth());
        p.setPeriodStart(request.getPeriodStart());
        p.setPeriodEnd(request.getPeriodEnd());
        p.setStatus(PayrollPeriodStatus.OPEN);
        p.setCreatedBy(actorUserId);
        p.setUpdatedBy(actorUserId);

        PayrollPeriod saved = periodRepository.save(p);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_PAYROLL_PERIOD_CREATED",
                "Created payroll period " + saved.getPeriodName()
                        + " (" + saved.getPeriodStart() + " to " + saved.getPeriodEnd() + ")");
        return toResponse(saved);
    }

    @Transactional
    public PayrollPeriodResponse closePeriod(UUID organizationId, UUID periodId,
                                           UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        PayrollPeriod p = periodRepository.findByIdAndOrganizationIdForUpdate(periodId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll period not found"));
        if (p.getStatus() == PayrollPeriodStatus.CLOSED) {
            throw new IllegalStateException("Payroll period is already closed");
        }
        p.setStatus(PayrollPeriodStatus.CLOSED);
        p.setUpdatedBy(actorUserId);
        PayrollPeriod saved = periodRepository.save(p);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_PAYROLL_PERIOD_CLOSED",
                "Closed payroll period " + saved.getPeriodName());
        return toResponse(saved);
    }

    private void ensureActiveOrg(UUID organizationId) {
        boolean active = organizationRepository.findById(organizationId)
                .map(Organization::isActive)
                .orElse(false);
        if (!active) {
            throw new ResourceNotFoundException("Organization not found or inactive");
        }
    }

    public static PayrollPeriodResponse toResponse(PayrollPeriod p) {
        PayrollPeriodResponse r = new PayrollPeriodResponse();
        r.setId(p.getId());
        r.setOrganizationId(p.getOrganizationId());
        r.setPeriodName(p.getPeriodName());
        r.setPayrollYear(p.getPayrollYear());
        r.setPayrollMonth(p.getPayrollMonth());
        r.setPeriodStart(p.getPeriodStart());
        r.setPeriodEnd(p.getPeriodEnd());
        r.setStatus(p.getStatus());
        r.setCreatedAt(p.getCreatedAt());
        r.setUpdatedAt(p.getUpdatedAt());
        return r;
    }
}
