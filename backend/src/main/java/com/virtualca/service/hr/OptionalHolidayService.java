package com.virtualca.service.hr;

import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.hr.*;
import com.virtualca.repository.hr.*;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;

@Service
public class OptionalHolidayService {

    private final OptionalHolidaySelectionRepository selectionRepository;
    private final HolidayCalendarEntryRepository entryRepository;
    private final EmployeeRepository employeeRepository;
    private final AuditLogService auditLogService;

    public OptionalHolidayService(OptionalHolidaySelectionRepository selectionRepository,
                                  HolidayCalendarEntryRepository entryRepository,
                                  EmployeeRepository employeeRepository,
                                  AuditLogService auditLogService) {
        this.selectionRepository = selectionRepository;
        this.entryRepository = entryRepository;
        this.employeeRepository = employeeRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public Map<String, Object> requestSelection(UUID orgId, UUID employeeId, UUID holidayEntryId,
                                                String remarks, UUID actorId, String actorEmail) {
        Employee emp = employeeRepository.findByIdAndOrganizationId(employeeId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found in this organization"));
        HolidayCalendarEntry entry = entryRepository.findByIdAndOrganizationId(holidayEntryId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Holiday entry not found in this organization"));
        if (entry.getHolidayType() != HolidayType.OPTIONAL) {
            throw new IllegalArgumentException("Only OPTIONAL holidays can be individually selected");
        }
        if (selectionRepository.findByOrganizationIdAndEmployeeIdAndHolidayEntryId(orgId, employeeId, holidayEntryId).isPresent()) {
            throw new IllegalStateException("Optional holiday selection already exists for this employee and holiday");
        }

        OptionalHolidaySelection sel = new OptionalHolidaySelection();
        sel.setOrganizationId(orgId);
        sel.setEmployeeId(emp.getId());
        sel.setHolidayEntryId(entry.getId());
        sel.setHolidayDate(entry.getHolidayDate());
        sel.setStatus("REQUESTED");
        sel.setRemarks(remarks != null ? remarks.trim() : null);
        sel.setCreatedBy(actorId);
        OptionalHolidaySelection saved = selectionRepository.save(sel);

        auditLogService.logEvent(orgId, actorId, actorEmail, "OPTIONAL_HOLIDAY_REQUESTED",
                "Employee " + emp.getEmployeeCode() + " requested optional holiday " + entry.getHolidayName() + " on " + entry.getHolidayDate());
        return toDto(saved, emp, entry);
    }

    @Transactional
    public Map<String, Object> decideSelection(UUID orgId, UUID selectionId, boolean approve,
                                               String reason, UUID actorId, String actorEmail) {
        OptionalHolidaySelection sel = selectionRepository.findByIdAndOrganizationId(selectionId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Optional holiday selection not found"));
        if (!"REQUESTED".equals(sel.getStatus())) {
            throw new IllegalStateException("Only REQUESTED optional holiday selections can be approved or rejected");
        }
        if (!approve && (reason == null || reason.isBlank())) {
            throw new IllegalArgumentException("Rejection reason is required");
        }
        sel.setStatus(approve ? "APPROVED" : "REJECTED");
        sel.setDecidedBy(actorId);
        sel.setDecidedAt(OffsetDateTime.now());
        sel.setDecisionReason(reason != null ? reason.trim() : null);
        OptionalHolidaySelection saved = selectionRepository.save(sel);

        Employee emp = employeeRepository.findByIdAndOrganizationId(sel.getEmployeeId(), orgId).orElse(null);
        HolidayCalendarEntry entry = entryRepository.findByIdAndOrganizationId(sel.getHolidayEntryId(), orgId).orElse(null);
        auditLogService.logEvent(orgId, actorId, actorEmail,
                approve ? "OPTIONAL_HOLIDAY_APPROVED" : "OPTIONAL_HOLIDAY_REJECTED",
                (approve ? "Approved" : "Rejected") + " optional holiday selection " + saved.getId());
        return toDto(saved, emp, entry);
    }

    @Transactional
    public Map<String, Object> cancelSelection(UUID orgId, UUID selectionId, UUID ownerEmployeeId,
                                               String reason, UUID actorId, String actorEmail) {
        OptionalHolidaySelection sel = selectionRepository.findByIdAndOrganizationId(selectionId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Optional holiday selection not found"));
        if (ownerEmployeeId != null && !ownerEmployeeId.equals(sel.getEmployeeId())) {
            throw new ResourceNotFoundException("Optional holiday selection not found");
        }
        if ("CANCELLED".equals(sel.getStatus()) || "REJECTED".equals(sel.getStatus())) {
            throw new IllegalStateException("Optional holiday selection is already " + sel.getStatus());
        }
        sel.setStatus("CANCELLED");
        sel.setDecidedBy(actorId);
        sel.setDecidedAt(OffsetDateTime.now());
        sel.setDecisionReason(reason != null ? reason.trim() : null);
        OptionalHolidaySelection saved = selectionRepository.save(sel);

        Employee emp = employeeRepository.findByIdAndOrganizationId(sel.getEmployeeId(), orgId).orElse(null);
        HolidayCalendarEntry entry = entryRepository.findByIdAndOrganizationId(sel.getHolidayEntryId(), orgId).orElse(null);
        auditLogService.logEvent(orgId, actorId, actorEmail, "OPTIONAL_HOLIDAY_CANCELLED",
                "Cancelled optional holiday selection " + saved.getId());
        return toDto(saved, emp, entry);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listForOrg(UUID orgId) {
        return selectionRepository.findByOrganizationIdOrderByHolidayDateDesc(orgId).stream()
                .map(s -> toDto(s,
                        employeeRepository.findByIdAndOrganizationId(s.getEmployeeId(), orgId).orElse(null),
                        entryRepository.findByIdAndOrganizationId(s.getHolidayEntryId(), orgId).orElse(null)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listForEmployee(UUID orgId, UUID employeeId) {
        Employee emp = employeeRepository.findByIdAndOrganizationId(employeeId, orgId).orElse(null);
        return selectionRepository.findByOrganizationIdAndEmployeeIdOrderByHolidayDateAsc(orgId, employeeId).stream()
                .map(s -> toDto(s, emp, entryRepository.findByIdAndOrganizationId(s.getHolidayEntryId(), orgId).orElse(null)))
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<LocalDate, UUID> getApprovedOptionalHolidaysForEmployee(UUID orgId, UUID employeeId,
                                                                       LocalDate startDate, LocalDate endDate) {
        Map<LocalDate, UUID> map = new HashMap<>();
        for (OptionalHolidaySelection s : selectionRepository
                .findByOrganizationIdAndEmployeeIdAndStatusAndHolidayDateBetween(
                        orgId, employeeId, "APPROVED", startDate, endDate)) {
            map.put(s.getHolidayDate(), s.getId());
        }
        return map;
    }

    private Map<String, Object> toDto(OptionalHolidaySelection s, Employee emp, HolidayCalendarEntry entry) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("employeeId", s.getEmployeeId());
        m.put("employeeCode", emp != null ? emp.getEmployeeCode() : null);
        m.put("employeeName", emp != null ? emp.getFirstName() + " " + emp.getLastName() : null);
        m.put("holidayEntryId", s.getHolidayEntryId());
        m.put("holidayName", entry != null ? entry.getHolidayName() : null);
        m.put("holidayDate", s.getHolidayDate());
        m.put("status", s.getStatus());
        m.put("remarks", s.getRemarks());
        m.put("decisionReason", s.getDecisionReason());
        m.put("createdAt", s.getCreatedAt());
        return m;
    }
}
