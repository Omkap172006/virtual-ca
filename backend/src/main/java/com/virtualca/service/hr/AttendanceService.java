package com.virtualca.service.hr;

import com.virtualca.dto.hr.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.hr.*;
import com.virtualca.repository.hr.*;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AttendanceService {

    private final AttendanceRecordRepository attendanceRepository;
    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;
    private final WorkShiftRepository workShiftRepository;
    private final EmployeeShiftAssignmentService shiftAssignmentService;
    private final LeaveApplicationRepository leaveApplicationRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final HolidayCalendarService holidayCalendarService;
    private final OptionalHolidayService optionalHolidayService;
    private final AttendanceCalculator calculator;
    private final AuditLogService auditLogService;

    public AttendanceService(AttendanceRecordRepository attendanceRepository,
                             EmployeeRepository employeeRepository,
                             DepartmentRepository departmentRepository,
                             WorkShiftRepository workShiftRepository,
                             EmployeeShiftAssignmentService shiftAssignmentService,
                             LeaveApplicationRepository leaveApplicationRepository,
                             LeaveTypeRepository leaveTypeRepository,
                             HolidayCalendarService holidayCalendarService,
                             OptionalHolidayService optionalHolidayService,
                             AttendanceCalculator calculator,
                             AuditLogService auditLogService) {
        this.attendanceRepository = attendanceRepository;
        this.employeeRepository = employeeRepository;
        this.departmentRepository = departmentRepository;
        this.workShiftRepository = workShiftRepository;
        this.shiftAssignmentService = shiftAssignmentService;
        this.leaveApplicationRepository = leaveApplicationRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.holidayCalendarService = holidayCalendarService;
        this.optionalHolidayService = optionalHolidayService;
        this.calculator = calculator;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public AttendanceRecordResponse create(UUID orgId, AttendanceRecordRequest req, UUID actorId, String actorEmail) {
        Employee emp = employeeRepository.findByIdAndOrganizationId(req.getEmployeeId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found in this organization"));

        if (attendanceRepository.findByOrganizationIdAndEmployeeIdAndAttendanceDate(
                orgId, emp.getId(), req.getAttendanceDate()).isPresent()) {
            throw new IllegalStateException("Attendance record already exists for employee "
                    + emp.getEmployeeCode() + " on " + req.getAttendanceDate());
        }

        WorkShift shift = resolveShift(orgId, emp.getId(), req.getShiftId(), req.getAttendanceDate());
        AttendanceCalculator.CalculationResult calc = calculator.calculate(
                req.getAttendanceDate(), req.getCheckInAt(), req.getCheckOutAt(), shift, req.getTimezone());

        AttendanceStatus status = req.isDeriveStatusFromHours() || req.getStatus() == null
                ? calc.suggestedStatus()
                : req.getStatus();

        AttendanceRecord rec = new AttendanceRecord();
        rec.setOrganizationId(orgId);
        rec.setEmployeeId(emp.getId());
        rec.setAttendanceDate(req.getAttendanceDate());
        rec.setShiftId(shift != null ? shift.getId() : null);
        rec.setStatus(status);
        rec.setCheckInAt(req.getCheckInAt());
        rec.setCheckOutAt(req.getCheckOutAt());
        rec.setWorkedMinutes(calc.workedMinutes());
        rec.setLateMinutes(calc.lateMinutes());
        rec.setEarlyDepartureMinutes(calc.earlyDepartureMinutes());
        rec.setSource(AttendanceSource.MANUAL);
        rec.setRemarks(req.getRemarks() != null ? req.getRemarks().trim() : null);
        rec.setCreatedBy(actorId);
        rec.setUpdatedBy(actorId);

        AttendanceRecord saved = attendanceRepository.save(rec);
        auditLogService.logEvent(orgId, actorId, actorEmail, "ATTENDANCE_CREATED",
                "Recorded " + saved.getStatus() + " for " + emp.getEmployeeCode() + " on " + saved.getAttendanceDate()
                        + " (worked=" + saved.getWorkedMinutes() + "m, late=" + saved.getLateMinutes() + "m)");
        return toResponse(saved, emp, shift);
    }

    @Transactional
    public AttendanceRecordResponse update(UUID orgId, UUID recordId, AttendanceRecordRequest req, UUID actorId, String actorEmail) {
        AttendanceRecord rec = attendanceRepository.findByIdAndOrganizationIdForUpdate(recordId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance record not found"));

        if (rec.getPayrollRunId() != null) {
            throw new IllegalStateException("Attendance record is locked by payroll run " + rec.getPayrollRunId());
        }

        Employee emp = employeeRepository.findByIdAndOrganizationId(rec.getEmployeeId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));

        AttendanceStatus previousStatus = rec.getStatus();
        int previousWorked = rec.getWorkedMinutes();

        WorkShift shift = req.getShiftId() != null
                ? workShiftRepository.findByIdAndOrganizationId(req.getShiftId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Work shift not found in this organization"))
                : (rec.getShiftId() != null
                ? workShiftRepository.findByIdAndOrganizationId(rec.getShiftId(), orgId).orElse(null)
                : shiftAssignmentService.resolveEffectiveShift(orgId, emp.getId(), rec.getAttendanceDate()).orElse(null));

        AttendanceCalculator.CalculationResult calc = calculator.calculate(
                rec.getAttendanceDate(), req.getCheckInAt(), req.getCheckOutAt(), shift, req.getTimezone());

        AttendanceStatus status = req.isDeriveStatusFromHours() || req.getStatus() == null
                ? calc.suggestedStatus()
                : req.getStatus();

        rec.setShiftId(shift != null ? shift.getId() : null);
        rec.setStatus(status);
        rec.setCheckInAt(req.getCheckInAt());
        rec.setCheckOutAt(req.getCheckOutAt());
        rec.setWorkedMinutes(calc.workedMinutes());
        rec.setLateMinutes(calc.lateMinutes());
        rec.setEarlyDepartureMinutes(calc.earlyDepartureMinutes());
        rec.setSource(AttendanceSource.MANUAL);
        rec.setSourceReferenceId(null);
        rec.setRemarks(req.getRemarks() != null ? req.getRemarks().trim() : null);
        rec.setUpdatedBy(actorId);

        AttendanceRecord saved = attendanceRepository.save(rec);
        auditLogService.logEvent(orgId, actorId, actorEmail, "ATTENDANCE_UPDATED",
                "Updated attendance for " + emp.getEmployeeCode() + " on " + saved.getAttendanceDate()
                        + " from " + previousStatus + " (" + previousWorked + "m) to "
                        + saved.getStatus() + " (" + saved.getWorkedMinutes() + "m)");
        return toResponse(saved, emp, shift);
    }

    @Transactional(readOnly = true)
    public List<AttendanceRecordResponse> getByEmployeeRange(UUID orgId, UUID employeeId, LocalDate startDate, LocalDate endDate) {
        validateRange(startDate, endDate);
        Employee emp = employeeRepository.findByIdAndOrganizationId(employeeId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        return attendanceRepository
                .findByOrganizationIdAndEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateAsc(orgId, employeeId, startDate, endDate)
                .stream()
                .map(r -> toResponse(r, emp, r.getShiftId() != null ? workShiftRepository.findByIdAndOrganizationId(r.getShiftId(), orgId).orElse(null) : null))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AttendanceRecordResponse> getDailyGrid(UUID orgId, LocalDate date, UUID departmentId) {
        Map<UUID, Employee> empMap = employeeRepository.findByOrganizationIdOrderByEmployeeCodeAsc(orgId).stream()
                .filter(e -> departmentId == null || departmentId.equals(e.getDepartmentId()))
                .collect(Collectors.toMap(Employee::getId, e -> e, (a, b) -> a, LinkedHashMap::new));
        return attendanceRepository.findByOrganizationIdAndAttendanceDateOrderByEmployeeIdAsc(orgId, date).stream()
                .filter(r -> empMap.containsKey(r.getEmployeeId()))
                .map(r -> {
                    Employee emp = empMap.get(r.getEmployeeId());
                    WorkShift shift = r.getShiftId() != null ? workShiftRepository.findByIdAndOrganizationId(r.getShiftId(), orgId).orElse(null) : null;
                    return toResponse(r, emp, shift);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AttendanceSummaryResponse> getMonthlySummaries(UUID orgId, int year, int month, UUID employeeId, UUID departmentId) {
        YearMonth ym = YearMonth.of(year, month);
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();

        List<Employee> employees = employeeRepository.findByOrganizationIdOrderByEmployeeCodeAsc(orgId).stream()
                .filter(e -> employeeId == null || employeeId.equals(e.getId()))
                .filter(e -> departmentId == null || departmentId.equals(e.getDepartmentId()))
                .toList();

        List<AttendanceRecord> records = attendanceRepository
                .findByOrganizationIdAndAttendanceDateBetweenOrderByAttendanceDateAscEmployeeIdAsc(orgId, start, end);
        Map<UUID, List<AttendanceRecord>> byEmp = records.stream()
                .collect(Collectors.groupingBy(AttendanceRecord::getEmployeeId));

        Map<UUID, String> deptNames = departmentRepository.findByOrganizationIdOrderByNameAsc(orgId).stream()
                .collect(Collectors.toMap(Department::getId, Department::getName, (a, b) -> a));

        List<AttendanceSummaryResponse> result = new ArrayList<>();
        for (Employee emp : employees) {
            AttendanceSummaryResponse s = new AttendanceSummaryResponse();
            s.setEmployeeId(emp.getId());
            s.setEmployeeCode(emp.getEmployeeCode());
            s.setEmployeeName(emp.getFirstName() + " " + emp.getLastName());
            s.setDepartmentId(emp.getDepartmentId());
            s.setDepartmentName(emp.getDepartmentId() != null ? deptNames.get(emp.getDepartmentId()) : null);
            s.setYear(year);
            s.setMonth(month);

            List<AttendanceRecord> empRecs = byEmp.getOrDefault(emp.getId(), List.of());
            for (AttendanceRecord r : empRecs) {
                switch (r.getStatus()) {
                    case PRESENT -> s.setPresentDays(s.getPresentDays() + 1);
                    case ABSENT -> s.setAbsentDays(s.getAbsentDays() + 1);
                    case HALF_DAY -> s.setHalfDays(s.getHalfDays() + 1);
                    case PAID_LEAVE -> s.setPaidLeaveDays(s.getPaidLeaveDays() + 1);
                    case UNPAID_LEAVE -> s.setUnpaidLeaveDays(s.getUnpaidLeaveDays() + 1);
                    case HOLIDAY -> s.setHolidayDays(s.getHolidayDays() + 1);
                    case WEEKLY_OFF -> s.setWeeklyOffDays(s.getWeeklyOffDays() + 1);
                }
                s.setTotalRecordedDays(s.getTotalRecordedDays() + 1);
                s.setTotalWorkedMinutes(s.getTotalWorkedMinutes() + r.getWorkedMinutes());
                s.setTotalLateMinutes(s.getTotalLateMinutes() + r.getLateMinutes());
                s.setTotalEarlyDepartureMinutes(s.getTotalEarlyDepartureMinutes() + r.getEarlyDepartureMinutes());
            }
            result.add(s);
        }
        return result;
    }

    /**
     * Idempotent synchronization of APPROVED leaves, mandatory holidays (PUBLIC/COMPANY),
     * and explicit shift weekly-offs into attendance_record.
     * - Never overwrites MANUAL or EXTERNAL records (reports conflict).
     * - Removes stale LEAVE_SYNC records if the referenced leave is no longer APPROVED.
     * - Skips partial-day leaves (0.50 day) safely and reports PARTIAL_DAY_LEAVE_UNSUPPORTED.
     * - Optional holidays are excluded because only mandatory holidays apply automatically.
     */
    @Transactional
    public AttendanceSyncResultResponse syncLeaveAndHolidays(UUID orgId, LocalDate startDate, LocalDate endDate,
                                                             UUID employeeId, UUID actorId, String actorEmail) {
        validateRange(startDate, endDate);
        AttendanceSyncResultResponse result = new AttendanceSyncResultResponse();
        result.setStartDate(startDate);
        result.setEndDate(endDate);

        List<Employee> employees = employeeId != null
                ? List.of(employeeRepository.findByIdAndOrganizationId(employeeId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found")))
                : employeeRepository.findByOrganizationIdOrderByEmployeeCodeAsc(orgId);

        Map<UUID, LeaveType> leaveTypeMap = leaveTypeRepository.findByOrganizationIdOrderByCodeAsc(orgId).stream()
                .collect(Collectors.toMap(LeaveType::getId, lt -> lt));

        for (Employee emp : employees) {
            List<LeaveApplication> empApps = leaveApplicationRepository
                    .findByOrganizationIdAndEmployeeIdOrderByStartDateDescCreatedAtDesc(orgId, emp.getId());
            Map<UUID, LeaveApplication> approvedById = empApps.stream()
                    .filter(a -> a.getStatus() == LeaveApplicationStatus.APPROVED)
                    .collect(Collectors.toMap(LeaveApplication::getId, a -> a));

            Set<LocalDate> mandatoryHolidays = holidayCalendarService.getMandatoryHolidaysForEmployee(orgId, emp, startDate, endDate);
            Map<LocalDate, UUID> approvedOptionalHolidays = optionalHolidayService
                    .getApprovedOptionalHolidaysForEmployee(orgId, emp.getId(), startDate, endDate);

            // Build date -> approved leave mapping (rechecking status)
            Map<LocalDate, LeaveApplication> leaveByDate = new HashMap<>();
            Set<LocalDate> partialLeaveDates = new HashSet<>();
            for (LeaveApplication app : approvedById.values()) {
                LocalDate d = app.getStartDate().isBefore(startDate) ? startDate : app.getStartDate();
                LocalDate last = app.getEndDate().isAfter(endDate) ? endDate : app.getEndDate();
                while (!d.isAfter(last)) {
                    boolean isPartial = (d.equals(app.getStartDate()) && app.getStartSession() != LeaveSession.FULL)
                            || (d.equals(app.getEndDate()) && app.getEndSession() != LeaveSession.FULL);
                    if (isPartial) {
                        partialLeaveDates.add(d);
                    } else {
                        leaveByDate.put(d, app);
                    }
                    d = d.plusDays(1);
                }
            }

            // 1. Remove stale LEAVE_SYNC records for this employee in range whose source leave or optional holiday is no longer APPROVED
            List<AttendanceRecord> existingRecs = attendanceRepository
                    .findByOrganizationIdAndEmployeeIdAndAttendanceDateBetweenOrderByAttendanceDateAsc(
                            orgId, emp.getId(), startDate, endDate);
            Map<LocalDate, AttendanceRecord> existingByDate = new HashMap<>();
            for (AttendanceRecord r : existingRecs) {
                existingByDate.put(r.getAttendanceDate(), r);
                if (r.getSource() == AttendanceSource.LEAVE_SYNC && r.getPayrollRunId() == null) {
                    if (r.getStatus() == AttendanceStatus.PAID_LEAVE || r.getStatus() == AttendanceStatus.UNPAID_LEAVE) {
                        LeaveApplication ref = r.getSourceReferenceId() != null ? approvedById.get(r.getSourceReferenceId()) : null;
                        if (ref == null || r.getAttendanceDate().isBefore(ref.getStartDate()) || r.getAttendanceDate().isAfter(ref.getEndDate())) {
                            attendanceRepository.delete(r);
                            existingByDate.remove(r.getAttendanceDate());
                            result.setRemovedStaleCount(result.getRemovedStaleCount() + 1);
                        }
                    } else if (r.getStatus() == AttendanceStatus.HOLIDAY && r.getSourceReferenceId() != null) {
                        UUID activeOptId = approvedOptionalHolidays.get(r.getAttendanceDate());
                        if (!Objects.equals(activeOptId, r.getSourceReferenceId())) {
                            attendanceRepository.delete(r);
                            existingByDate.remove(r.getAttendanceDate());
                            result.setRemovedStaleCount(result.getRemovedStaleCount() + 1);
                        }
                    }
                }
            }

            // 2. Iterate dates and synchronize idempotently
            LocalDate cursor = startDate;
            while (!cursor.isAfter(endDate)) {
                AttendanceRecord existing = existingByDate.get(cursor);
                WorkShift shift = shiftAssignmentService.resolveEffectiveShift(orgId, emp.getId(), cursor).orElse(null);

                if (partialLeaveDates.contains(cursor)) {
                    result.setSkippedPartialLeaveCount(result.getSkippedPartialLeaveCount() + 1);
                    result.getMessages().add(new AttendanceSyncResultResponse.SyncMessage(
                            emp.getId(), cursor, "PARTIAL_DAY_LEAVE_UNSUPPORTED",
                            "Partial-day approved leave cannot be represented as a single full-day attendance status"));
                    cursor = cursor.plusDays(1);
                    continue;
                }

                AttendanceStatus targetStatus = null;
                UUID refId = null;

                if (leaveByDate.containsKey(cursor)) {
                    LeaveApplication app = leaveByDate.get(cursor);
                    LeaveType lt = leaveTypeMap.get(app.getLeaveTypeId());
                    targetStatus = (lt != null && lt.isPaid()) ? AttendanceStatus.PAID_LEAVE : AttendanceStatus.UNPAID_LEAVE;
                    refId = app.getId();
                } else if (mandatoryHolidays.contains(cursor)) {
                    targetStatus = AttendanceStatus.HOLIDAY;
                } else if (approvedOptionalHolidays.containsKey(cursor)) {
                    targetStatus = AttendanceStatus.HOLIDAY;
                    refId = approvedOptionalHolidays.get(cursor);
                } else if (shift != null) {
                    List<DayOfWeek> weeklyOffs = WorkShiftService.parseWeeklyOffDays(shift.getWeeklyOffDays());
                    if (weeklyOffs.contains(cursor.getDayOfWeek())) {
                        targetStatus = AttendanceStatus.WEEKLY_OFF;
                    }
                }

                if (targetStatus != null) {
                    if (existing != null) {
                        if (existing.getSource() != AttendanceSource.LEAVE_SYNC) {
                            result.setSkippedManualConflictCount(result.getSkippedManualConflictCount() + 1);
                            result.getMessages().add(new AttendanceSyncResultResponse.SyncMessage(
                                    emp.getId(), cursor, "MANUAL_CONFLICT",
                                    "Skipped overwriting " + existing.getSource() + " record (" + existing.getStatus() + ")"));
                        } else if (existing.getPayrollRunId() == null
                                && (existing.getStatus() != targetStatus || !Objects.equals(existing.getSourceReferenceId(), refId))) {
                            existing.setStatus(targetStatus);
                            existing.setSourceReferenceId(refId);
                            existing.setShiftId(shift != null ? shift.getId() : null);
                            existing.setUpdatedBy(actorId);
                            attendanceRepository.save(existing);
                            result.setUpdatedCount(result.getUpdatedCount() + 1);
                        }
                    } else {
                        AttendanceRecord rec = new AttendanceRecord();
                        rec.setOrganizationId(orgId);
                        rec.setEmployeeId(emp.getId());
                        rec.setAttendanceDate(cursor);
                        rec.setShiftId(shift != null ? shift.getId() : null);
                        rec.setStatus(targetStatus);
                        rec.setSource(AttendanceSource.LEAVE_SYNC);
                        rec.setSourceReferenceId(refId);
                        rec.setRemarks("Synchronized from " + (refId != null ? "approved leave" : targetStatus.name().toLowerCase()));
                        rec.setCreatedBy(actorId);
                        rec.setUpdatedBy(actorId);
                        attendanceRepository.save(rec);
                        result.setCreatedCount(result.getCreatedCount() + 1);
                    }
                }
                cursor = cursor.plusDays(1);
            }
        }

        auditLogService.logEvent(orgId, actorId, actorEmail, "ATTENDANCE_SYNC_EXECUTED",
                "Synced leave/holidays " + startDate + " to " + endDate
                        + " (created=" + result.getCreatedCount()
                        + ", updated=" + result.getUpdatedCount()
                        + ", removedStale=" + result.getRemovedStaleCount()
                        + ", conflicts=" + result.getSkippedManualConflictCount() + ")");
        return result;
    }

    private WorkShift resolveShift(UUID orgId, UUID empId, UUID explicitShiftId, LocalDate date) {
        if (explicitShiftId != null) {
            return workShiftRepository.findByIdAndOrganizationId(explicitShiftId, orgId)
                    .orElseThrow(() -> new ResourceNotFoundException("Work shift not found in this organization"));
        }
        return shiftAssignmentService.resolveEffectiveShift(orgId, empId, date).orElse(null);
    }

    private void validateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Start date and end date are required");
        }
        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("End date cannot be before start date");
        }
    }

    private AttendanceRecordResponse toResponse(AttendanceRecord r, Employee emp, WorkShift shift) {
        AttendanceRecordResponse dto = new AttendanceRecordResponse();
        dto.setId(r.getId());
        dto.setOrganizationId(r.getOrganizationId());
        dto.setEmployeeId(r.getEmployeeId());
        if (emp != null) {
            dto.setEmployeeCode(emp.getEmployeeCode());
            dto.setEmployeeName(emp.getFirstName() + " " + emp.getLastName());
            dto.setDepartmentId(emp.getDepartmentId());
            if (emp.getDepartmentId() != null) {
                departmentRepository.findByIdAndOrganizationId(emp.getDepartmentId(), r.getOrganizationId())
                        .ifPresent(d -> dto.setDepartmentName(d.getName()));
            }
        }
        dto.setAttendanceDate(r.getAttendanceDate());
        dto.setShiftId(r.getShiftId());
        if (shift != null) {
            dto.setShiftCode(shift.getCode());
            dto.setShiftName(shift.getName());
        }
        dto.setStatus(r.getStatus());
        dto.setCheckInAt(r.getCheckInAt());
        dto.setCheckOutAt(r.getCheckOutAt());
        dto.setWorkedMinutes(r.getWorkedMinutes());
        dto.setLateMinutes(r.getLateMinutes());
        dto.setEarlyDepartureMinutes(r.getEarlyDepartureMinutes());
        dto.setSource(r.getSource());
        dto.setSourceReferenceId(r.getSourceReferenceId());
        dto.setRemarks(r.getRemarks());
        dto.setPayrollRunId(r.getPayrollRunId());
        dto.setVersion(r.getVersion());
        dto.setCreatedAt(r.getCreatedAt());
        dto.setUpdatedAt(r.getUpdatedAt());
        return dto;
    }
}
