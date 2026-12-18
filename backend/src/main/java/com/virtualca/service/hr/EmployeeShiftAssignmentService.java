package com.virtualca.service.hr;

import com.virtualca.dto.hr.EmployeeShiftAssignmentRequest;
import com.virtualca.dto.hr.EmployeeShiftAssignmentResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.hr.Employee;
import com.virtualca.model.hr.EmployeeShiftAssignment;
import com.virtualca.model.hr.WorkShift;
import com.virtualca.repository.hr.EmployeeRepository;
import com.virtualca.repository.hr.EmployeeShiftAssignmentRepository;
import com.virtualca.repository.hr.WorkShiftRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class EmployeeShiftAssignmentService {

    private final EmployeeShiftAssignmentRepository assignmentRepository;
    private final EmployeeRepository employeeRepository;
    private final WorkShiftRepository workShiftRepository;
    private final AuditLogService auditLogService;

    public EmployeeShiftAssignmentService(EmployeeShiftAssignmentRepository assignmentRepository,
                                          EmployeeRepository employeeRepository,
                                          WorkShiftRepository workShiftRepository,
                                          AuditLogService auditLogService) {
        this.assignmentRepository = assignmentRepository;
        this.employeeRepository = employeeRepository;
        this.workShiftRepository = workShiftRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<EmployeeShiftAssignmentResponse> listForEmployee(UUID orgId, UUID employeeId) {
        Employee emp = employeeRepository.findByIdAndOrganizationId(employeeId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        return assignmentRepository
                .findByOrganizationIdAndEmployeeIdOrderByEffectiveFromDescCreatedAtDesc(orgId, employeeId)
                .stream()
                .map(a -> toResponse(a, emp, workShiftRepository.findByIdAndOrganizationId(a.getShiftId(), orgId).orElse(null)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<EmployeeShiftAssignmentResponse> listActiveForOrg(UUID orgId) {
        return assignmentRepository.findByOrganizationIdAndActiveTrueOrderByEffectiveFromDesc(orgId)
                .stream()
                .map(a -> {
                    Employee emp = employeeRepository.findByIdAndOrganizationId(a.getEmployeeId(), orgId).orElse(null);
                    WorkShift shift = workShiftRepository.findByIdAndOrganizationId(a.getShiftId(), orgId).orElse(null);
                    return toResponse(a, emp, shift);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<WorkShift> resolveEffectiveShift(UUID orgId, UUID employeeId, LocalDate date) {
        List<EmployeeShiftAssignment> list = assignmentRepository.findEffectiveAssignmentsForDate(orgId, employeeId, date);
        if (list.isEmpty()) {
            return Optional.empty();
        }
        return workShiftRepository.findByIdAndOrganizationId(list.get(0).getShiftId(), orgId);
    }

    @Transactional(readOnly = true)
    public Optional<EmployeeShiftAssignmentResponse> getEffectiveAssignmentResponse(UUID orgId, UUID employeeId, LocalDate date) {
        List<EmployeeShiftAssignment> list = assignmentRepository.findEffectiveAssignmentsForDate(orgId, employeeId, date);
        if (list.isEmpty()) {
            return Optional.empty();
        }
        EmployeeShiftAssignment a = list.get(0);
        Employee emp = employeeRepository.findByIdAndOrganizationId(employeeId, orgId).orElse(null);
        WorkShift shift = workShiftRepository.findByIdAndOrganizationId(a.getShiftId(), orgId).orElse(null);
        return Optional.of(toResponse(a, emp, shift));
    }

    @Transactional
    public EmployeeShiftAssignmentResponse assign(UUID orgId, EmployeeShiftAssignmentRequest req, UUID actorId, String actorEmail) {
        if (req.getEffectiveTo() != null && req.getEffectiveTo().isBefore(req.getEffectiveFrom())) {
            throw new IllegalArgumentException("Effective-to date cannot be before effective-from date");
        }

        // Lock employee row to prevent concurrent overlapping assignments
        Employee emp = employeeRepository.findByIdAndOrganizationIdForUpdate(req.getEmployeeId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found in this organization"));

        WorkShift shift = workShiftRepository.findByIdAndOrganizationId(req.getShiftId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Work shift not found in this organization"));
        if (!shift.isActive()) {
            throw new IllegalArgumentException("Cannot assign an inactive work shift");
        }

        if (req.isEndPreviousAssignment()) {
            List<EmployeeShiftAssignment> existing = assignmentRepository
                    .findByOrganizationIdAndEmployeeIdOrderByEffectiveFromDescCreatedAtDesc(orgId, emp.getId());
            LocalDate closeDate = req.getEffectiveFrom().minusDays(1);
            for (EmployeeShiftAssignment prev : existing) {
                if (!prev.isActive()) continue;
                boolean overlaps = (prev.getEffectiveTo() == null || !prev.getEffectiveTo().isBefore(req.getEffectiveFrom()))
                        && (req.getEffectiveTo() == null || !prev.getEffectiveFrom().isAfter(req.getEffectiveTo()));
                if (overlaps && prev.getEffectiveFrom().isBefore(req.getEffectiveFrom())) {
                    prev.setEffectiveTo(closeDate);
                    prev.setUpdatedBy(actorId);
                    assignmentRepository.save(prev);
                }
            }
            assignmentRepository.flush();
        }

        if (assignmentRepository.existsOverlappingActiveAssignment(
                orgId, emp.getId(), req.getEffectiveFrom(), req.getEffectiveTo(), null)) {
            throw new IllegalStateException("Overlapping active shift assignment exists for employee " + emp.getEmployeeCode());
        }

        EmployeeShiftAssignment assignment = new EmployeeShiftAssignment();
        assignment.setOrganizationId(orgId);
        assignment.setEmployeeId(emp.getId());
        assignment.setShiftId(shift.getId());
        assignment.setEffectiveFrom(req.getEffectiveFrom());
        assignment.setEffectiveTo(req.getEffectiveTo());
        assignment.setActive(true);
        assignment.setRemarks(req.getRemarks() != null ? req.getRemarks().trim() : null);
        assignment.setCreatedBy(actorId);
        assignment.setUpdatedBy(actorId);

        EmployeeShiftAssignment saved = assignmentRepository.save(assignment);
        auditLogService.logEvent(orgId, actorId, actorEmail, "SHIFT_ASSIGNED",
                "Assigned shift " + shift.getCode() + " to employee " + emp.getEmployeeCode()
                        + " from " + saved.getEffectiveFrom() + (saved.getEffectiveTo() != null ? " to " + saved.getEffectiveTo() : ""));
        return toResponse(saved, emp, shift);
    }

    @Transactional
    public EmployeeShiftAssignmentResponse endAssignment(UUID orgId, UUID assignmentId, LocalDate effectiveTo, UUID actorId, String actorEmail) {
        EmployeeShiftAssignment assignment = assignmentRepository.findByIdAndOrganizationId(assignmentId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Shift assignment not found"));
        Employee emp = employeeRepository.findByIdAndOrganizationIdForUpdate(assignment.getEmployeeId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        if (effectiveTo == null || effectiveTo.isBefore(assignment.getEffectiveFrom())) {
            throw new IllegalArgumentException("Effective-to date cannot be before effective-from date");
        }
        assignment.setEffectiveTo(effectiveTo);
        assignment.setUpdatedBy(actorId);
        EmployeeShiftAssignment saved = assignmentRepository.save(assignment);
        WorkShift shift = workShiftRepository.findByIdAndOrganizationId(saved.getShiftId(), orgId).orElse(null);
        auditLogService.logEvent(orgId, actorId, actorEmail, "SHIFT_ASSIGNMENT_ENDED",
                "Ended shift assignment " + saved.getId() + " for employee " + emp.getEmployeeCode() + " on " + effectiveTo);
        return toResponse(saved, emp, shift);
    }

    private EmployeeShiftAssignmentResponse toResponse(EmployeeShiftAssignment a, Employee emp, WorkShift shift) {
        EmployeeShiftAssignmentResponse r = new EmployeeShiftAssignmentResponse();
        r.setId(a.getId());
        r.setOrganizationId(a.getOrganizationId());
        r.setEmployeeId(a.getEmployeeId());
        if (emp != null) {
            r.setEmployeeCode(emp.getEmployeeCode());
            r.setEmployeeName(emp.getFirstName() + " " + emp.getLastName());
        }
        r.setShiftId(a.getShiftId());
        if (shift != null) {
            r.setShiftCode(shift.getCode());
            r.setShiftName(shift.getName());
            r.setShiftStartTime(shift.getStartTime());
            r.setShiftEndTime(shift.getEndTime());
            r.setShiftOvernight(shift.isOvernight());
            r.setShiftTimezone(shift.getTimezone());
            r.setWeeklyOffDays(WorkShiftService.parseWeeklyOffDays(shift.getWeeklyOffDays()));
        }
        r.setEffectiveFrom(a.getEffectiveFrom());
        r.setEffectiveTo(a.getEffectiveTo());
        r.setActive(a.isActive());
        r.setRemarks(a.getRemarks());
        r.setVersion(a.getVersion());
        r.setCreatedAt(a.getCreatedAt());
        r.setUpdatedAt(a.getUpdatedAt());
        return r;
    }
}
