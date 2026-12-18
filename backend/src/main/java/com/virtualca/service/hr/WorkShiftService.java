package com.virtualca.service.hr;

import com.virtualca.dto.hr.WorkShiftRequest;
import com.virtualca.dto.hr.WorkShiftResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.hr.WorkShift;
import com.virtualca.repository.hr.WorkShiftRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class WorkShiftService {

    private final WorkShiftRepository workShiftRepository;
    private final AuditLogService auditLogService;

    public WorkShiftService(WorkShiftRepository workShiftRepository, AuditLogService auditLogService) {
        this.workShiftRepository = workShiftRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<WorkShiftResponse> list(UUID orgId, Boolean activeOnly) {
        List<WorkShift> shifts = Boolean.TRUE.equals(activeOnly)
                ? workShiftRepository.findByOrganizationIdAndActiveTrueOrderByCodeAsc(orgId)
                : workShiftRepository.findByOrganizationIdOrderByCodeAsc(orgId);
        return shifts.stream().map(WorkShiftService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public WorkShiftResponse getById(UUID orgId, UUID shiftId) {
        return workShiftRepository.findByIdAndOrganizationId(shiftId, orgId)
                .map(WorkShiftService::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Work shift not found"));
    }

    @Transactional
    public WorkShiftResponse create(UUID orgId, WorkShiftRequest req, UUID actorId, String actorEmail) {
        String code = req.getCode().trim().toUpperCase();
        if (workShiftRepository.existsByOrganizationIdAndCodeIgnoreCase(orgId, code)) {
            throw new IllegalArgumentException("Work shift code '" + code + "' already exists in this organization");
        }
        validateShiftDefinition(req);

        WorkShift shift = new WorkShift();
        shift.setOrganizationId(orgId);
        applyRequest(shift, req, code);
        shift.setCreatedBy(actorId);
        shift.setUpdatedBy(actorId);
        WorkShift saved = workShiftRepository.save(shift);
        auditLogService.logEvent(orgId, actorId, actorEmail, "WORK_SHIFT_CREATED",
                "Created work shift " + saved.getCode() + " (" + saved.getStartTime() + "-" + saved.getEndTime() + " " + saved.getTimezone() + ")");
        return toResponse(saved);
    }

    @Transactional
    public WorkShiftResponse update(UUID orgId, UUID shiftId, WorkShiftRequest req, UUID actorId, String actorEmail) {
        WorkShift shift = workShiftRepository.findByIdAndOrganizationId(shiftId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Work shift not found"));
        String code = req.getCode().trim().toUpperCase();
        if (workShiftRepository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(orgId, code, shiftId)) {
            throw new IllegalArgumentException("Work shift code '" + code + "' already exists in this organization");
        }
        validateShiftDefinition(req);
        applyRequest(shift, req, code);
        shift.setUpdatedBy(actorId);
        WorkShift saved = workShiftRepository.save(shift);
        auditLogService.logEvent(orgId, actorId, actorEmail, "WORK_SHIFT_UPDATED",
                "Updated work shift " + saved.getCode());
        return toResponse(saved);
    }

    @Transactional
    public WorkShiftResponse setActive(UUID orgId, UUID shiftId, boolean active, UUID actorId, String actorEmail) {
        WorkShift shift = workShiftRepository.findByIdAndOrganizationId(shiftId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Work shift not found"));
        shift.setActive(active);
        shift.setUpdatedBy(actorId);
        WorkShift saved = workShiftRepository.save(shift);
        auditLogService.logEvent(orgId, actorId, actorEmail, active ? "WORK_SHIFT_ACTIVATED" : "WORK_SHIFT_DEACTIVATED",
                (active ? "Activated" : "Deactivated") + " work shift " + saved.getCode());
        return toResponse(saved);
    }

    public static void validateShiftDefinition(WorkShiftRequest req) {
        if (req.getStartTime() == null || req.getEndTime() == null) {
            throw new IllegalArgumentException("Shift start time and end time are required");
        }
        if (req.isOvernight()) {
            if (req.getStartTime().equals(req.getEndTime())) {
                throw new IllegalArgumentException("Overnight shift start time and end time cannot be identical");
            }
        } else {
            if (!req.getEndTime().isAfter(req.getStartTime())) {
                throw new IllegalArgumentException("End time must be after start time for non-overnight shifts");
            }
        }
        if (req.getTimezone() == null || req.getTimezone().isBlank()) {
            throw new IllegalArgumentException("Timezone is required");
        }
        try {
            ZoneId.of(req.getTimezone().trim());
        } catch (DateTimeException ex) {
            throw new IllegalArgumentException("Invalid timezone: " + req.getTimezone());
        }
        if (req.getFullDayMinMinutes() <= 0 || req.getFullDayMinMinutes() > 1440) {
            throw new IllegalArgumentException("Full-day minimum minutes must be between 1 and 1440");
        }
        if (req.getHalfDayMinMinutes() <= 0 || req.getHalfDayMinMinutes() > req.getFullDayMinMinutes()) {
            throw new IllegalArgumentException("Half-day minimum minutes must be between 1 and full-day minimum minutes");
        }
        if (req.getGracePeriodMinutes() < 0 || req.getGracePeriodMinutes() > 240) {
            throw new IllegalArgumentException("Grace period minutes must be between 0 and 240");
        }
        if (req.getEarlyDepartureThresholdMinutes() < 0 || req.getEarlyDepartureThresholdMinutes() > 240) {
            throw new IllegalArgumentException("Early departure threshold minutes must be between 0 and 240");
        }
    }

    private void applyRequest(WorkShift shift, WorkShiftRequest req, String code) {
        shift.setCode(code);
        shift.setName(req.getName().trim());
        shift.setDescription(req.getDescription() != null ? req.getDescription().trim() : null);
        shift.setStartTime(req.getStartTime());
        shift.setEndTime(req.getEndTime());
        shift.setOvernight(req.isOvernight());
        shift.setTimezone(req.getTimezone().trim());
        shift.setGracePeriodMinutes(req.getGracePeriodMinutes());
        shift.setEarlyDepartureThresholdMinutes(req.getEarlyDepartureThresholdMinutes());
        shift.setFullDayMinMinutes(req.getFullDayMinMinutes());
        shift.setHalfDayMinMinutes(req.getHalfDayMinMinutes());
        shift.setWeeklyOffDays(formatWeeklyOffDays(req.getWeeklyOffDays()));
        shift.setActive(req.isActive());
    }

    public static String formatWeeklyOffDays(List<DayOfWeek> days) {
        if (days == null || days.isEmpty()) {
            return "";
        }
        return days.stream()
                .filter(Objects::nonNull)
                .distinct()
                .sorted(Comparator.comparingInt(DayOfWeek::getValue))
                .map(DayOfWeek::name)
                .collect(Collectors.joining(","));
    }

    public static List<DayOfWeek> parseWeeklyOffDays(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(DayOfWeek::valueOf)
                .distinct()
                .sorted(Comparator.comparingInt(DayOfWeek::getValue))
                .toList();
    }

    public static WorkShiftResponse toResponse(WorkShift s) {
        WorkShiftResponse r = new WorkShiftResponse();
        r.setId(s.getId());
        r.setOrganizationId(s.getOrganizationId());
        r.setCode(s.getCode());
        r.setName(s.getName());
        r.setDescription(s.getDescription());
        r.setStartTime(s.getStartTime());
        r.setEndTime(s.getEndTime());
        r.setOvernight(s.isOvernight());
        r.setTimezone(s.getTimezone());
        r.setGracePeriodMinutes(s.getGracePeriodMinutes());
        r.setEarlyDepartureThresholdMinutes(s.getEarlyDepartureThresholdMinutes());
        r.setFullDayMinMinutes(s.getFullDayMinMinutes());
        r.setHalfDayMinMinutes(s.getHalfDayMinMinutes());
        r.setWeeklyOffDays(parseWeeklyOffDays(s.getWeeklyOffDays()));
        r.setActive(s.isActive());
        r.setVersion(s.getVersion());
        r.setCreatedAt(s.getCreatedAt());
        r.setUpdatedAt(s.getUpdatedAt());
        return r;
    }
}
