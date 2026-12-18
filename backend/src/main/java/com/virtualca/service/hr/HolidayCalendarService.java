package com.virtualca.service.hr;

import com.virtualca.dto.hr.HolidayCalendarEntryRequest;
import com.virtualca.dto.hr.HolidayCalendarRequest;
import com.virtualca.dto.hr.HolidayCalendarResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.hr.Employee;
import com.virtualca.model.hr.HolidayCalendar;
import com.virtualca.model.hr.HolidayCalendarEntry;
import com.virtualca.repository.hr.HolidayCalendarEntryRepository;
import com.virtualca.repository.hr.HolidayCalendarRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class HolidayCalendarService {

    private final HolidayCalendarRepository calendarRepository;
    private final HolidayCalendarEntryRepository entryRepository;
    private final AuditLogService auditLogService;

    public HolidayCalendarService(HolidayCalendarRepository calendarRepository,
                                  HolidayCalendarEntryRepository entryRepository,
                                  AuditLogService auditLogService) {
        this.calendarRepository = calendarRepository;
        this.entryRepository = entryRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<HolidayCalendarResponse> listCalendars(UUID orgId) {
        return calendarRepository.findByOrganizationIdOrderByCodeAsc(orgId).stream()
                .map(c -> toResponse(c, entryRepository.findByOrganizationIdAndCalendarIdOrderByHolidayDateAsc(orgId, c.getId())))
                .toList();
    }

    @Transactional
    public HolidayCalendarResponse createCalendar(UUID orgId, HolidayCalendarRequest req, UUID actorId, String actorEmail) {
        String code = req.getCode().trim().toUpperCase();
        if (calendarRepository.existsByOrganizationIdAndCodeIgnoreCase(orgId, code)) {
            throw new IllegalArgumentException("Holiday calendar code '" + code + "' already exists in this organization");
        }
        if (req.getEffectiveTo() != null && req.getEffectiveTo().isBefore(req.getEffectiveFrom())) {
            throw new IllegalArgumentException("Effective-to date cannot be before effective-from date");
        }
        HolidayCalendar cal = new HolidayCalendar();
        cal.setOrganizationId(orgId);
        cal.setCode(code);
        cal.setName(req.getName().trim());
        cal.setDescription(req.getDescription() != null ? req.getDescription().trim() : null);
        cal.setLocation(req.getLocation() != null ? req.getLocation().trim() : null);
        cal.setDepartmentId(req.getDepartmentId());
        cal.setEffectiveFrom(req.getEffectiveFrom());
        cal.setEffectiveTo(req.getEffectiveTo());
        cal.setActive(req.isActive());
        cal.setCreatedBy(actorId);
        cal.setUpdatedBy(actorId);
        HolidayCalendar saved = calendarRepository.save(cal);
        auditLogService.logEvent(orgId, actorId, actorEmail, "HOLIDAY_CALENDAR_CREATED",
                "Created holiday calendar " + saved.getCode());
        return toResponse(saved, List.of());
    }

    @Transactional
    public HolidayCalendarResponse.EntryDto addEntry(UUID orgId, UUID calendarId, HolidayCalendarEntryRequest req,
                                                     UUID actorId, String actorEmail) {
        HolidayCalendar cal = calendarRepository.findByIdAndOrganizationId(calendarId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Holiday calendar not found"));
        if (entryRepository.existsByOrganizationIdAndCalendarIdAndHolidayDate(orgId, calendarId, req.getHolidayDate())) {
            throw new IllegalArgumentException("Holiday entry already exists for date " + req.getHolidayDate());
        }
        HolidayCalendarEntry e = new HolidayCalendarEntry();
        e.setOrganizationId(orgId);
        e.setCalendarId(cal.getId());
        e.setHolidayDate(req.getHolidayDate());
        e.setHolidayName(req.getHolidayName().trim());
        e.setHolidayType(req.getHolidayType());
        e.setDescription(req.getDescription() != null ? req.getDescription().trim() : null);
        e.setCreatedBy(actorId);
        HolidayCalendarEntry saved = entryRepository.save(e);
        auditLogService.logEvent(orgId, actorId, actorEmail, "HOLIDAY_ENTRY_ADDED",
                "Added holiday '" + saved.getHolidayName() + "' on " + saved.getHolidayDate() + " to " + cal.getCode());
        return toEntryDto(saved);
    }

    @Transactional
    public void deleteEntry(UUID orgId, UUID entryId, UUID actorId, String actorEmail) {
        HolidayCalendarEntry e = entryRepository.findByIdAndOrganizationId(entryId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Holiday entry not found"));
        entryRepository.delete(e);
        auditLogService.logEvent(orgId, actorId, actorEmail, "HOLIDAY_ENTRY_DELETED",
                "Deleted holiday '" + e.getHolidayName() + "' on " + e.getHolidayDate());
    }

    @Transactional(readOnly = true)
    public Set<LocalDate> getMandatoryHolidaysForEmployee(UUID orgId, Employee emp, LocalDate startDate, LocalDate endDate) {
        List<HolidayCalendar> calendars = calendarRepository.findApplicableCalendars(
                orgId, emp != null ? emp.getDepartmentId() : null, startDate, endDate);
        if (calendars.isEmpty()) {
            return Set.of();
        }
        List<UUID> calIds = calendars.stream().map(HolidayCalendar::getId).toList();
        return entryRepository.findMandatoryHolidaysInRange(orgId, calIds, startDate, endDate)
                .stream()
                .map(HolidayCalendarEntry::getHolidayDate)
                .collect(Collectors.toSet());
    }

    private HolidayCalendarResponse toResponse(HolidayCalendar c, List<HolidayCalendarEntry> entries) {
        HolidayCalendarResponse r = new HolidayCalendarResponse();
        r.setId(c.getId());
        r.setOrganizationId(c.getOrganizationId());
        r.setCode(c.getCode());
        r.setName(c.getName());
        r.setDescription(c.getDescription());
        r.setLocation(c.getLocation());
        r.setDepartmentId(c.getDepartmentId());
        r.setEffectiveFrom(c.getEffectiveFrom());
        r.setEffectiveTo(c.getEffectiveTo());
        r.setActive(c.isActive());
        r.setEntries(entries.stream().map(this::toEntryDto).toList());
        return r;
    }

    private HolidayCalendarResponse.EntryDto toEntryDto(HolidayCalendarEntry e) {
        HolidayCalendarResponse.EntryDto d = new HolidayCalendarResponse.EntryDto();
        d.setId(e.getId());
        d.setHolidayDate(e.getHolidayDate());
        d.setHolidayName(e.getHolidayName());
        d.setHolidayType(e.getHolidayType());
        d.setDescription(e.getDescription());
        return d;
    }
}
