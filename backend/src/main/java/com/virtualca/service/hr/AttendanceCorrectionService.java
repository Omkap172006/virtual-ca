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
public class AttendanceCorrectionService {

    private final AttendanceRecordRepository attendanceRepository;
    private final AttendanceCorrectionHistoryRepository historyRepository;
    private final EmployeeRepository employeeRepository;
    private final WorkShiftRepository workShiftRepository;
    private final EmployeeShiftAssignmentService shiftAssignmentService;
    private final AttendanceCalculator calculator;
    private final AuditLogService auditLogService;

    public AttendanceCorrectionService(AttendanceRecordRepository attendanceRepository,
                                       AttendanceCorrectionHistoryRepository historyRepository,
                                       EmployeeRepository employeeRepository,
                                       WorkShiftRepository workShiftRepository,
                                       EmployeeShiftAssignmentService shiftAssignmentService,
                                       AttendanceCalculator calculator,
                                       AuditLogService auditLogService) {
        this.attendanceRepository = attendanceRepository;
        this.historyRepository = historyRepository;
        this.employeeRepository = employeeRepository;
        this.workShiftRepository = workShiftRepository;
        this.shiftAssignmentService = shiftAssignmentService;
        this.calculator = calculator;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public Map<String, Object> correctAttendance(UUID orgId, UUID recordId,
                                                 AttendanceStatus newStatus,
                                                 UUID newShiftId,
                                                 OffsetDateTime newCheckInAt,
                                                 OffsetDateTime newCheckOutAt,
                                                 String timezone,
                                                 String newRemarks,
                                                 String reason,
                                                 boolean deriveStatusFromHours,
                                                 UUID actorId,
                                                 String actorEmail) {
        if (reason == null || reason.trim().length() < 5) {
            throw new IllegalArgumentException("Correction reason is mandatory and must be at least 5 characters");
        }

        // Pessimistic write lock prevents concurrent corrections from losing updates
        AttendanceRecord rec = attendanceRepository.findByIdAndOrganizationIdForUpdate(recordId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance record not found in this organization"));

        if (rec.getPayrollRunId() != null) {
            throw new IllegalStateException("Cannot correct payroll-locked attendance record (payrollRunId=" + rec.getPayrollRunId() + ")");
        }

        Employee emp = employeeRepository.findByIdAndOrganizationId(rec.getEmployeeId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found in this organization"));

        WorkShift shift = newShiftId != null
                ? workShiftRepository.findByIdAndOrganizationId(newShiftId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Work shift not found in this organization"))
                : (rec.getShiftId() != null
                ? workShiftRepository.findByIdAndOrganizationId(rec.getShiftId(), orgId).orElse(null)
                : shiftAssignmentService.resolveEffectiveShift(orgId, emp.getId(), rec.getAttendanceDate()).orElse(null));

        // Always recalculate derived minutes server-side
        AttendanceCalculator.CalculationResult calc = calculator.calculate(
                rec.getAttendanceDate(), newCheckInAt, newCheckOutAt, shift, timezone);

        AttendanceStatus finalStatus = deriveStatusFromHours || newStatus == null
                ? calc.suggestedStatus()
                : newStatus;

        // Append-only immutable history snapshot BEFORE mutating record
        AttendanceCorrectionHistory h = new AttendanceCorrectionHistory();
        h.setOrganizationId(orgId);
        h.setAttendanceRecordId(rec.getId());
        h.setEmployeeId(emp.getId());
        h.setAttendanceDate(rec.getAttendanceDate());
        h.setOriginalShiftId(rec.getShiftId());
        h.setOriginalStatus(rec.getStatus());
        h.setOriginalCheckInAt(rec.getCheckInAt());
        h.setOriginalCheckOutAt(rec.getCheckOutAt());
        h.setOriginalWorkedMinutes(rec.getWorkedMinutes());
        h.setOriginalLateMinutes(rec.getLateMinutes());
        h.setOriginalEarlyDepartureMinutes(rec.getEarlyDepartureMinutes());
        h.setOriginalSource(rec.getSource().name());
        h.setOriginalRemarks(rec.getRemarks());

        h.setCorrectedShiftId(shift != null ? shift.getId() : null);
        h.setCorrectedStatus(finalStatus);
        h.setCorrectedCheckInAt(newCheckInAt);
        h.setCorrectedCheckOutAt(newCheckOutAt);
        h.setCorrectedWorkedMinutes(calc.workedMinutes());
        h.setCorrectedLateMinutes(calc.lateMinutes());
        h.setCorrectedEarlyDepartureMinutes(calc.earlyDepartureMinutes());
        h.setCorrectedRemarks(newRemarks != null ? newRemarks.trim() : null);
        h.setReason(reason.trim());
        h.setCorrectedBy(actorId);
        h.setCorrectedByEmail(actorEmail);
        AttendanceCorrectionHistory savedHistory = historyRepository.save(h);

        // Apply correction
        rec.setShiftId(shift != null ? shift.getId() : null);
        rec.setStatus(finalStatus);
        rec.setCheckInAt(newCheckInAt);
        rec.setCheckOutAt(newCheckOutAt);
        rec.setWorkedMinutes(calc.workedMinutes());
        rec.setLateMinutes(calc.lateMinutes());
        rec.setEarlyDepartureMinutes(calc.earlyDepartureMinutes());
        rec.setSource(AttendanceSource.MANUAL);
        rec.setSourceReferenceId(null);
        rec.setRemarks(newRemarks != null ? newRemarks.trim() : null);
        rec.setUpdatedBy(actorId);
        attendanceRepository.save(rec);

        auditLogService.logEvent(orgId, actorId, actorEmail, "ATTENDANCE_CORRECTED",
                "Corrected attendance " + rec.getId() + " for " + emp.getEmployeeCode()
                        + " on " + rec.getAttendanceDate() + " from " + savedHistory.getOriginalStatus()
                        + " to " + savedHistory.getCorrectedStatus() + " (reason: " + savedHistory.getReason() + ")");
        return toDto(savedHistory, emp);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listForRecord(UUID orgId, UUID recordId) {
        attendanceRepository.findByIdAndOrganizationId(recordId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Attendance record not found in this organization"));
        return historyRepository.findByOrganizationIdAndAttendanceRecordIdOrderByCorrectedAtDesc(orgId, recordId)
                .stream()
                .map(h -> toDto(h, employeeRepository.findByIdAndOrganizationId(h.getEmployeeId(), orgId).orElse(null)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> searchHistory(UUID orgId, UUID employeeId, LocalDate startDate, LocalDate endDate) {
        Map<UUID, Employee> empMap = new HashMap<>();
        for (Employee e : employeeRepository.findByOrganizationIdOrderByEmployeeCodeAsc(orgId)) {
            empMap.put(e.getId(), e);
        }
        return historyRepository.searchHistory(orgId, employeeId, startDate, endDate).stream()
                .map(h -> toDto(h, empMap.get(h.getEmployeeId())))
                .toList();
    }

    private Map<String, Object> toDto(AttendanceCorrectionHistory h, Employee emp) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", h.getId());
        m.put("attendanceRecordId", h.getAttendanceRecordId());
        m.put("employeeId", h.getEmployeeId());
        m.put("employeeCode", emp != null ? emp.getEmployeeCode() : null);
        m.put("employeeName", emp != null ? emp.getFirstName() + " " + emp.getLastName() : null);
        m.put("attendanceDate", h.getAttendanceDate());
        m.put("originalStatus", h.getOriginalStatus());
        m.put("originalCheckInAt", h.getOriginalCheckInAt());
        m.put("originalCheckOutAt", h.getOriginalCheckOutAt());
        m.put("originalWorkedMinutes", h.getOriginalWorkedMinutes());
        m.put("originalLateMinutes", h.getOriginalLateMinutes());
        m.put("originalEarlyDepartureMinutes", h.getOriginalEarlyDepartureMinutes());
        m.put("originalSource", h.getOriginalSource());
        m.put("originalRemarks", h.getOriginalRemarks());
        m.put("correctedStatus", h.getCorrectedStatus());
        m.put("correctedCheckInAt", h.getCorrectedCheckInAt());
        m.put("correctedCheckOutAt", h.getCorrectedCheckOutAt());
        m.put("correctedWorkedMinutes", h.getCorrectedWorkedMinutes());
        m.put("correctedLateMinutes", h.getCorrectedLateMinutes());
        m.put("correctedEarlyDepartureMinutes", h.getCorrectedEarlyDepartureMinutes());
        m.put("correctedRemarks", h.getCorrectedRemarks());
        m.put("reason", h.getReason());
        m.put("correctedBy", h.getCorrectedBy());
        m.put("correctedByEmail", h.getCorrectedByEmail());
        m.put("correctedAt", h.getCorrectedAt());
        return m;
    }
}
