package com.virtualca.service.hr;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.hr.LeaveApplicationRequest;
import com.virtualca.dto.hr.LeaveApplicationResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.hr.*;
import com.virtualca.repository.hr.EmployeeRepository;
import com.virtualca.repository.hr.LeaveApplicationRepository;
import com.virtualca.repository.hr.LeaveTypeRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class LeaveApplicationService {

    private final LeaveApplicationRepository applicationRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final EmployeeRepository employeeRepository;
    private final LeavePolicyService policyService;
    private final LeaveBalanceService balanceService;
    private final LeaveDayCalculator dayCalculator;
    private final AuditLogService auditLogService;
    private HolidayCalendarService holidayCalendarService;

    @Autowired(required = false)
    public void setHolidayCalendarService(HolidayCalendarService holidayCalendarService) {
        this.holidayCalendarService = holidayCalendarService;
    }

    public LeaveApplicationService(LeaveApplicationRepository applicationRepository,
                                   LeaveTypeRepository leaveTypeRepository,
                                   EmployeeRepository employeeRepository,
                                   LeavePolicyService policyService,
                                   LeaveBalanceService balanceService,
                                   LeaveDayCalculator dayCalculator,
                                   AuditLogService auditLogService) {
        this.applicationRepository = applicationRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.employeeRepository = employeeRepository;
        this.policyService = policyService;
        this.balanceService = balanceService;
        this.dayCalculator = dayCalculator;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<LeaveApplicationResponse> search(UUID orgId, UUID employeeId, UUID leaveTypeId,
                                                              LeaveApplicationStatus status,
                                                              LocalDate fromDate, LocalDate toDate,
                                                              int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(200, Math.max(1, size)));
        Page<LeaveApplication> appPage = applicationRepository.searchApplications(
                orgId, employeeId, leaveTypeId, status, fromDate, toDate, pageable);
        Map<UUID, Employee> empMap = employeeRepository.findByOrganizationIdOrderByEmployeeCodeAsc(orgId)
                .stream().collect(Collectors.toMap(Employee::getId, e -> e));
        Map<UUID, LeaveType> typeMap = leaveTypeRepository.findByOrganizationIdOrderByCodeAsc(orgId)
                .stream().collect(Collectors.toMap(LeaveType::getId, t -> t));

        List<LeaveApplicationResponse> content = appPage.getContent().stream()
                .map(a -> toResponse(a, empMap.get(a.getEmployeeId()), typeMap.get(a.getLeaveTypeId())))
                .toList();
        return new PaginatedResponse<>(content, appPage.getNumber(), appPage.getSize(),
                appPage.getTotalElements(), appPage.getTotalPages(), appPage.isLast());
    }

    @Transactional(readOnly = true)
    public List<LeaveApplicationResponse> listForEmployee(UUID orgId, UUID employeeId) {
        Employee emp = employeeRepository.findByIdAndOrganizationId(employeeId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        Map<UUID, LeaveType> typeMap = leaveTypeRepository.findByOrganizationIdOrderByCodeAsc(orgId)
                .stream().collect(Collectors.toMap(LeaveType::getId, t -> t));
        return applicationRepository.findByOrganizationIdAndEmployeeIdOrderByStartDateDescCreatedAtDesc(orgId, employeeId)
                .stream().map(a -> toResponse(a, emp, typeMap.get(a.getLeaveTypeId()))).toList();
    }

    @Transactional(readOnly = true)
    public LeaveApplicationResponse getById(UUID orgId, UUID appId) {
        LeaveApplication app = applicationRepository.findByIdAndOrganizationId(appId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave application not found"));
        Employee emp = employeeRepository.findByIdAndOrganizationId(app.getEmployeeId(), orgId).orElse(null);
        LeaveType lt = leaveTypeRepository.findByIdAndOrganizationId(app.getLeaveTypeId(), orgId).orElse(null);
        return toResponse(app, emp, lt);
    }

    @Transactional
    public LeaveApplicationResponse createDraft(UUID orgId, UUID targetEmployeeId, LeaveApplicationRequest request,
                                                UUID actorId, String actorEmail) {
        Employee emp = employeeRepository.findByIdAndOrganizationIdForUpdate(targetEmployeeId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        LeaveType lt = leaveTypeRepository.findByIdAndOrganizationId(request.getLeaveTypeId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave type not found"));
        if (!lt.isActive()) {
            throw new IllegalArgumentException("Leave type " + lt.getCode() + " is inactive");
        }

        Set<LocalDate> holidays = holidayCalendarService != null
                ? holidayCalendarService.getMandatoryHolidaysForEmployee(orgId, emp, request.getStartDate(), request.getEndDate())
                : Set.of();
        BigDecimal totalDays = dayCalculator.calculateDays(
                request.getStartDate(), request.getEndDate(),
                request.getStartSession(), request.getEndSession(),
                lt.isAllowHalfDay(), Set.of(), holidays);

        validateMaxConsecutive(orgId, emp, lt, request.getStartDate(), totalDays);

        LeaveApplication app = new LeaveApplication();
        app.setOrganizationId(orgId);
        app.setEmployeeId(emp.getId());
        app.setLeaveTypeId(lt.getId());
        app.setApplicationNumber(generateNumber(orgId, request.getStartDate()));
        app.setStartDate(request.getStartDate());
        app.setEndDate(request.getEndDate());
        app.setStartSession(request.getStartSession());
        app.setEndSession(request.getEndSession());
        app.setTotalDays(totalDays);
        app.setReason(request.getReason() != null ? request.getReason().trim() : null);
        app.setStatus(LeaveApplicationStatus.DRAFT);
        app.setCreatedBy(actorId);

        LeaveApplication saved = applicationRepository.save(app);
        auditLogService.logEvent(orgId, actorId, actorEmail, "LEAVE_APPLICATION_DRAFT_CREATED",
                "Created draft leave application " + saved.getApplicationNumber() + " (" + totalDays + " days)");
        return toResponse(saved, emp, lt);
    }

    @Transactional
    public LeaveApplicationResponse updateDraft(UUID orgId, UUID appId, LeaveApplicationRequest request,
                                                UUID expectedEmployeeId, UUID actorId, String actorEmail) {
        LeaveApplication app = applicationRepository.findByIdAndOrganizationIdForUpdate(appId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave application not found"));
        if (expectedEmployeeId != null && !expectedEmployeeId.equals(app.getEmployeeId())) {
            throw new ResourceNotFoundException("Leave application not found");
        }
        if (app.getStatus() != LeaveApplicationStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT leave applications can be modified (current: " + app.getStatus() + ")");
        }

        Employee emp = employeeRepository.findByIdAndOrganizationIdForUpdate(app.getEmployeeId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        LeaveType lt = leaveTypeRepository.findByIdAndOrganizationId(request.getLeaveTypeId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave type not found"));
        if (!lt.isActive()) {
            throw new IllegalArgumentException("Leave type " + lt.getCode() + " is inactive");
        }

        Set<LocalDate> holidays = holidayCalendarService != null
                ? holidayCalendarService.getMandatoryHolidaysForEmployee(orgId, emp, request.getStartDate(), request.getEndDate())
                : Set.of();
        BigDecimal totalDays = dayCalculator.calculateDays(
                request.getStartDate(), request.getEndDate(),
                request.getStartSession(), request.getEndSession(),
                lt.isAllowHalfDay(), Set.of(), holidays);
        validateMaxConsecutive(orgId, emp, lt, request.getStartDate(), totalDays);

        app.setLeaveTypeId(lt.getId());
        app.setStartDate(request.getStartDate());
        app.setEndDate(request.getEndDate());
        app.setStartSession(request.getStartSession());
        app.setEndSession(request.getEndSession());
        app.setTotalDays(totalDays);
        app.setReason(request.getReason() != null ? request.getReason().trim() : null);

        LeaveApplication saved = applicationRepository.save(app);
        auditLogService.logEvent(orgId, actorId, actorEmail, "LEAVE_APPLICATION_DRAFT_UPDATED",
                "Updated draft leave application " + saved.getApplicationNumber());
        return toResponse(saved, emp, lt);
    }

    @Transactional
    public LeaveApplicationResponse submitApplication(UUID orgId, UUID appId, UUID expectedEmployeeId,
                                                      UUID actorId, String actorEmail) {
        // Lock employee row first (consistent lock order: employee -> application -> balance) to serialize overlapping submissions
        LeaveApplication preview = applicationRepository.findByIdAndOrganizationId(appId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave application not found"));
        if (expectedEmployeeId != null && !expectedEmployeeId.equals(preview.getEmployeeId())) {
            throw new ResourceNotFoundException("Leave application not found");
        }

        Employee emp = employeeRepository.findByIdAndOrganizationIdForUpdate(preview.getEmployeeId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        LeaveApplication app = applicationRepository.findByIdAndOrganizationIdForUpdate(appId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave application not found"));

        if (app.getStatus() != LeaveApplicationStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT leave applications can be submitted (current: " + app.getStatus() + ")");
        }

        LeaveType lt = leaveTypeRepository.findByIdAndOrganizationId(app.getLeaveTypeId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave type not found"));
        if (!lt.isActive()) {
            throw new IllegalArgumentException("Leave type " + lt.getCode() + " is inactive");
        }

        if (applicationRepository.existsOverlappingActiveApplication(
                orgId, emp.getId(), app.getStartDate(), app.getEndDate(), app.getId())) {
            throw new IllegalStateException("Overlapping SUBMITTED or APPROVED leave application exists for these dates");
        }

        Set<LocalDate> holidays = holidayCalendarService != null
                ? holidayCalendarService.getMandatoryHolidaysForEmployee(orgId, emp, app.getStartDate(), app.getEndDate())
                : Set.of();
        BigDecimal totalDays = dayCalculator.calculateDays(
                app.getStartDate(), app.getEndDate(),
                app.getStartSession(), app.getEndSession(),
                lt.isAllowHalfDay(), Set.of(), holidays);
        validateMaxConsecutive(orgId, emp, lt, app.getStartDate(), totalDays);

        // Reserve pending days ONLY; do not deduct usedDays until Stage 15C approval
        balanceService.reservePending(orgId, emp, lt, app.getStartDate().getYear(), totalDays);

        app.setTotalDays(totalDays);
        app.setStatus(LeaveApplicationStatus.SUBMITTED);
        app.setSubmittedAt(OffsetDateTime.now());
        LeaveApplication saved = applicationRepository.save(app);

        auditLogService.logEvent(orgId, actorId, actorEmail, "LEAVE_APPLICATION_SUBMITTED",
                "Submitted leave application " + saved.getApplicationNumber() + " (" + totalDays + " days)");
        return toResponse(saved, emp, lt);
    }

    @Transactional
    public LeaveApplicationResponse approveApplication(UUID orgId, UUID appId, UUID actorId, String actorEmail) {
        LeaveApplication preview = applicationRepository.findByIdAndOrganizationId(appId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave application not found"));
        Employee emp = employeeRepository.findByIdAndOrganizationIdForUpdate(preview.getEmployeeId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        LeaveApplication app = applicationRepository.findByIdAndOrganizationIdForUpdate(appId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave application not found"));

        if (app.getStatus() != LeaveApplicationStatus.SUBMITTED) {
            throw new IllegalStateException("Only SUBMITTED leave applications can be approved (current: " + app.getStatus() + ")");
        }
        if (actorId != null && actorId.equals(emp.getUserId())) {
            throw new IllegalArgumentException("Employees cannot approve their own leave applications");
        }
        LeaveType lt = leaveTypeRepository.findByIdAndOrganizationId(app.getLeaveTypeId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave type not found"));

        balanceService.commitApprovalDebit(orgId, emp, lt, app.getStartDate().getYear(),
                app.getTotalDays(), app.getId(), actorId);

        app.setStatus(LeaveApplicationStatus.APPROVED);
        app.setApprovedBy(actorId);
        app.setApprovedAt(OffsetDateTime.now());
        LeaveApplication saved = applicationRepository.save(app);

        auditLogService.logEvent(orgId, actorId, actorEmail, "LEAVE_APPLICATION_APPROVED",
                "Approved leave application " + saved.getApplicationNumber() + " (" + saved.getTotalDays() + " days)");
        return toResponse(saved, emp, lt);
    }

    @Transactional
    public LeaveApplicationResponse rejectApplication(UUID orgId, UUID appId, String reason,
                                                      UUID actorId, String actorEmail) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Rejection reason is required");
        }
        LeaveApplication preview = applicationRepository.findByIdAndOrganizationId(appId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave application not found"));
        Employee emp = employeeRepository.findByIdAndOrganizationIdForUpdate(preview.getEmployeeId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        LeaveApplication app = applicationRepository.findByIdAndOrganizationIdForUpdate(appId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave application not found"));

        if (app.getStatus() != LeaveApplicationStatus.SUBMITTED) {
            throw new IllegalStateException("Only SUBMITTED leave applications can be rejected (current: " + app.getStatus() + ")");
        }
        LeaveType lt = leaveTypeRepository.findByIdAndOrganizationId(app.getLeaveTypeId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave type not found"));

        balanceService.releasePending(orgId, emp, lt, app.getStartDate().getYear(), app.getTotalDays());

        app.setStatus(LeaveApplicationStatus.REJECTED);
        app.setRejectedBy(actorId);
        app.setRejectedAt(OffsetDateTime.now());
        app.setRejectionReason(reason.trim());
        LeaveApplication saved = applicationRepository.save(app);

        auditLogService.logEvent(orgId, actorId, actorEmail, "LEAVE_APPLICATION_REJECTED",
                "Rejected leave application " + saved.getApplicationNumber() + " (Reason: " + reason.trim() + ")");
        return toResponse(saved, emp, lt);
    }

    @Transactional
    public LeaveApplicationResponse cancelApplication(UUID orgId, UUID appId, String reason,
                                                      UUID expectedEmployeeId, UUID actorId, String actorEmail) {
        LeaveApplication preview = applicationRepository.findByIdAndOrganizationId(appId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave application not found"));
        if (expectedEmployeeId != null && !expectedEmployeeId.equals(preview.getEmployeeId())) {
            throw new ResourceNotFoundException("Leave application not found");
        }
        Employee emp = employeeRepository.findByIdAndOrganizationIdForUpdate(preview.getEmployeeId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        LeaveApplication app = applicationRepository.findByIdAndOrganizationIdForUpdate(appId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave application not found"));
        LeaveType lt = leaveTypeRepository.findByIdAndOrganizationId(app.getLeaveTypeId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave type not found"));

        if (app.getStatus() == LeaveApplicationStatus.REJECTED || app.getStatus() == LeaveApplicationStatus.CANCELLED) {
            throw new IllegalStateException("Leave application cannot be cancelled from status " + app.getStatus());
        }
        if (app.getStatus() == LeaveApplicationStatus.SUBMITTED) {
            balanceService.releasePending(orgId, emp, lt, app.getStartDate().getYear(), app.getTotalDays());
        } else if (app.getStatus() == LeaveApplicationStatus.APPROVED) {
            if (!app.getStartDate().isAfter(LocalDate.now())) {
                throw new IllegalStateException("Approved leave cannot be cancelled on or after its start date (" + app.getStartDate() + ")");
            }
            balanceService.reverseApprovedDebit(orgId, emp, lt, app.getStartDate().getYear(),
                    app.getTotalDays(), app.getId(), reason, actorId);
        }

        app.setStatus(LeaveApplicationStatus.CANCELLED);
        app.setCancelledBy(actorId);
        app.setCancelledAt(OffsetDateTime.now());
        app.setCancellationReason(reason != null && !reason.isBlank() ? reason.trim() : null);
        LeaveApplication saved = applicationRepository.save(app);

        auditLogService.logEvent(orgId, actorId, actorEmail, "LEAVE_APPLICATION_CANCELLED",
                "Cancelled leave application " + saved.getApplicationNumber());
        return toResponse(saved, emp, lt);
    }

    private void validateMaxConsecutive(UUID orgId, Employee emp, LeaveType lt, LocalDate asOfDate, BigDecimal totalDays) {
        policyService.resolveApplicablePolicy(orgId, lt.getId(), emp, asOfDate).ifPresent(policy -> {
            if (policy.getMaxConsecutiveDays() != null && totalDays.compareTo(policy.getMaxConsecutiveDays()) > 0) {
                throw new IllegalArgumentException(
                        "Requested leave days (" + totalDays + ") exceed max consecutive days (" + policy.getMaxConsecutiveDays() + ")");
            }
        });
    }

    private String generateNumber(UUID orgId, LocalDate startDate) {
        long seq = applicationRepository.countByOrganizationId(orgId) + 1;
        return String.format("LV-%d%02d-%04d-%s",
                startDate.getYear(), startDate.getMonthValue(), seq,
                UUID.randomUUID().toString().substring(0, 4).toUpperCase());
    }

    private LeaveApplicationResponse toResponse(LeaveApplication a, Employee emp, LeaveType lt) {
        LeaveApplicationResponse r = new LeaveApplicationResponse();
        r.setId(a.getId());
        r.setOrganizationId(a.getOrganizationId());
        r.setEmployeeId(a.getEmployeeId());
        r.setEmployeeCode(emp != null ? emp.getEmployeeCode() : null);
        r.setEmployeeName(emp != null ? emp.getFirstName() + " " + emp.getLastName() : null);
        r.setLeaveTypeId(a.getLeaveTypeId());
        r.setLeaveTypeCode(lt != null ? lt.getCode() : null);
        r.setLeaveTypeName(lt != null ? lt.getName() : null);
        r.setPaid(lt != null && lt.isPaid());
        r.setApplicationNumber(a.getApplicationNumber());
        r.setStartDate(a.getStartDate());
        r.setEndDate(a.getEndDate());
        r.setStartSession(a.getStartSession());
        r.setEndSession(a.getEndSession());
        r.setTotalDays(a.getTotalDays());
        r.setReason(a.getReason());
        r.setStatus(a.getStatus());
        r.setSubmittedAt(a.getSubmittedAt());
        r.setApprovedBy(a.getApprovedBy());
        r.setApprovedAt(a.getApprovedAt());
        r.setRejectedBy(a.getRejectedBy());
        r.setRejectedAt(a.getRejectedAt());
        r.setRejectionReason(a.getRejectionReason());
        r.setCancelledBy(a.getCancelledBy());
        r.setCancelledAt(a.getCancelledAt());
        r.setCancellationReason(a.getCancellationReason());
        r.setVersion(a.getVersion());
        r.setCreatedAt(a.getCreatedAt());
        r.setUpdatedAt(a.getUpdatedAt());
        return r;
    }
}
