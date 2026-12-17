package com.virtualca.service.hr;

import com.virtualca.dto.hr.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.Organization;
import com.virtualca.model.hr.*;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.hr.*;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class EmployeeSalaryAssignmentService {

    private final EmployeeSalaryAssignmentRepository assignmentRepository;
    private final EmployeeSalaryAssignmentLineRepository assignmentLineRepository;
    private final EmployeeRepository employeeRepository;
    private final SalaryStructureRepository structureRepository;
    private final SalaryStructureLineRepository structureLineRepository;
    private final SalaryComponentRepository componentRepository;
    private final OrganizationRepository organizationRepository;
    private final AuditLogService auditLogService;

    public EmployeeSalaryAssignmentService(EmployeeSalaryAssignmentRepository assignmentRepository,
                                           EmployeeSalaryAssignmentLineRepository assignmentLineRepository,
                                           EmployeeRepository employeeRepository,
                                           SalaryStructureRepository structureRepository,
                                           SalaryStructureLineRepository structureLineRepository,
                                           SalaryComponentRepository componentRepository,
                                           OrganizationRepository organizationRepository,
                                           AuditLogService auditLogService) {
        this.assignmentRepository = assignmentRepository;
        this.assignmentLineRepository = assignmentLineRepository;
        this.employeeRepository = employeeRepository;
        this.structureRepository = structureRepository;
        this.structureLineRepository = structureLineRepository;
        this.componentRepository = componentRepository;
        this.organizationRepository = organizationRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<EmployeeSalaryAssignmentResponse> listAssignments(UUID organizationId, UUID employeeId) {
        ensureActiveOrg(organizationId);
        employeeRepository.findByIdAndOrganizationId(employeeId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));

        List<EmployeeSalaryAssignment> assignments = assignmentRepository
                .findByOrganizationIdAndEmployeeIdOrderByEffectiveFromDesc(organizationId, employeeId);
        return assignments.stream().map(a -> {
            List<EmployeeSalaryAssignmentLine> lines = assignmentLineRepository
                    .findByOrganizationIdAndAssignmentIdOrderByDisplayOrderAsc(organizationId, a.getId());
            return toResponse(a, lines);
        }).toList();
    }

    @Transactional
    public EmployeeSalaryAssignmentResponse createAssignment(UUID organizationId,
                                                           UUID employeeId,
                                                           EmployeeSalaryAssignmentRequest request,
                                                           UUID actorUserId,
                                                           String actorEmail) {
        ensureActiveOrg(organizationId);
        // Pessimistic write lock on parent employee row serializes concurrent assignment creation
        Employee employee = employeeRepository.findByIdAndOrganizationIdForUpdate(employeeId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));

        SalaryStructure structure = structureRepository
                .findByIdAndOrganizationId(request.getSalaryStructureId(), organizationId)
                .orElseThrow(() -> new IllegalArgumentException("Salary structure does not belong to active organization"));
        if (!structure.isActive()) {
            throw new IllegalStateException("Cannot assign inactive salary structure: " + structure.getCode());
        }

        LocalDate start = request.getEffectiveFrom();
        LocalDate end = request.getEffectiveTo();
        if (end != null && end.isBefore(start)) {
            throw new IllegalArgumentException("Effective end date cannot precede effective start date");
        }

        List<EmployeeSalaryAssignment> existing = assignmentRepository
                .findByOrganizationIdAndEmployeeIdAndStatusNot(organizationId, employeeId, SalaryAssignmentStatus.CANCELLED);
        for (EmployeeSalaryAssignment other : existing) {
            if (datesOverlap(start, end, other.getEffectiveFrom(), other.getEffectiveTo())) {
                throw new IllegalStateException(
                        "Effective dates overlap with existing salary assignment starting " + other.getEffectiveFrom());
            }
        }

        List<SalaryStructureLine> structureLines = structureLineRepository
                .findByOrganizationIdAndSalaryStructureIdOrderByDisplayOrderAsc(organizationId, structure.getId());
        if (structureLines.isEmpty()) {
            throw new IllegalStateException("Salary structure has no component lines");
        }
        Map<UUID, SalaryComponent> compMap = componentRepository.findByOrganizationIdOrderByCodeAsc(organizationId)
                .stream().collect(Collectors.toMap(SalaryComponent::getId, c -> c, (a, b) -> a));

        EmployeeSalaryAssignment assignment = new EmployeeSalaryAssignment();
        assignment.setOrganizationId(organizationId);
        assignment.setEmployeeId(employee.getId());
        assignment.setSalaryStructureId(structure.getId());
        assignment.setStructureCodeSnapshot(structure.getCode());
        assignment.setStructureNameSnapshot(structure.getName());
        assignment.setEffectiveFrom(start);
        assignment.setEffectiveTo(end);
        assignment.setStatus(SalaryAssignmentStatus.ACTIVE);
        assignment.setNotes(trimToNull(request.getNotes()));
        assignment.setCreatedBy(actorUserId);
        assignment.setUpdatedBy(actorUserId);
        EmployeeSalaryAssignment saved = assignmentRepository.save(assignment);

        // Snapshot structure lines & component terms so future structure edits never alter historical assignments
        List<EmployeeSalaryAssignmentLine> snapshotLines = new ArrayList<>();
        for (SalaryStructureLine sl : structureLines) {
            SalaryComponent comp = compMap.get(sl.getSalaryComponentId());
            if (comp == null) {
                throw new IllegalStateException("Missing salary component for structure line");
            }
            EmployeeSalaryAssignmentLine al = new EmployeeSalaryAssignmentLine();
            al.setOrganizationId(organizationId);
            al.setAssignmentId(saved.getId());
            al.setSalaryComponentId(comp.getId());
            al.setComponentCode(comp.getCode());
            al.setComponentName(comp.getName());
            al.setCategory(comp.getCategory());
            al.setCalculationMethod(sl.getCalculationMethod());
            al.setTaxable(comp.isTaxable());
            al.setAmount(sl.getAmount());
            al.setPercentage(sl.getPercentage());
            al.setDisplayOrder(sl.getDisplayOrder());
            al.setGlAccountId(comp.getGlAccountId());
            snapshotLines.add(al);
        }
        List<EmployeeSalaryAssignmentLine> savedLines = assignmentLineRepository.saveAll(snapshotLines);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_SALARY_ASSIGNMENT_CREATED",
                "Assigned salary structure " + structure.getCode() + " to employee "
                        + employee.getEmployeeCode() + " effective " + start);
        return toResponse(saved, savedLines);
    }

    @Transactional
    public EmployeeSalaryAssignmentResponse endAssignment(UUID organizationId,
                                                        UUID employeeId,
                                                        UUID assignmentId,
                                                        LocalDate effectiveTo,
                                                        UUID actorUserId,
                                                        String actorEmail) {
        ensureActiveOrg(organizationId);
        Employee employee = employeeRepository.findByIdAndOrganizationIdForUpdate(employeeId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));

        EmployeeSalaryAssignment assignment = assignmentRepository
                .findByIdAndOrganizationIdAndEmployeeId(assignmentId, organizationId, employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Salary assignment not found"));

        if (assignment.getStatus() == SalaryAssignmentStatus.CANCELLED) {
            throw new IllegalStateException("Cannot end a cancelled salary assignment");
        }
        if (effectiveTo.isBefore(assignment.getEffectiveFrom())) {
            throw new IllegalArgumentException("Effective end date cannot precede effective start date");
        }

        List<EmployeeSalaryAssignment> others = assignmentRepository
                .findByOrganizationIdAndEmployeeIdAndStatusNot(organizationId, employeeId, SalaryAssignmentStatus.CANCELLED);
        for (EmployeeSalaryAssignment other : others) {
            if (!other.getId().equals(assignmentId)
                    && datesOverlap(assignment.getEffectiveFrom(), effectiveTo, other.getEffectiveFrom(), other.getEffectiveTo())) {
                throw new IllegalStateException(
                        "Ending date overlaps with another assignment starting " + other.getEffectiveFrom());
            }
        }

        assignment.setEffectiveTo(effectiveTo);
        assignment.setStatus(SalaryAssignmentStatus.ENDED);
        assignment.setUpdatedBy(actorUserId);
        EmployeeSalaryAssignment saved = assignmentRepository.save(assignment);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_SALARY_ASSIGNMENT_ENDED",
                "Ended salary assignment for employee " + employee.getEmployeeCode() + " on " + effectiveTo);

        List<EmployeeSalaryAssignmentLine> lines = assignmentLineRepository
                .findByOrganizationIdAndAssignmentIdOrderByDisplayOrderAsc(organizationId, saved.getId());
        return toResponse(saved, lines);
    }

    @Transactional
    public EmployeeSalaryAssignmentResponse cancelAssignment(UUID organizationId,
                                                           UUID employeeId,
                                                           UUID assignmentId,
                                                           UUID actorUserId,
                                                           String actorEmail) {
        ensureActiveOrg(organizationId);
        Employee employee = employeeRepository.findByIdAndOrganizationIdForUpdate(employeeId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));

        EmployeeSalaryAssignment assignment = assignmentRepository
                .findByIdAndOrganizationIdAndEmployeeId(assignmentId, organizationId, employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Salary assignment not found"));

        if (assignment.getStatus() == SalaryAssignmentStatus.CANCELLED) {
            throw new IllegalStateException("Salary assignment is already cancelled");
        }

        assignment.setStatus(SalaryAssignmentStatus.CANCELLED);
        assignment.setUpdatedBy(actorUserId);
        EmployeeSalaryAssignment saved = assignmentRepository.save(assignment);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_SALARY_ASSIGNMENT_CANCELLED",
                "Cancelled salary assignment for employee " + employee.getEmployeeCode()
                        + " effective " + saved.getEffectiveFrom());

        List<EmployeeSalaryAssignmentLine> lines = assignmentLineRepository
                .findByOrganizationIdAndAssignmentIdOrderByDisplayOrderAsc(organizationId, saved.getId());
        return toResponse(saved, lines);
    }

    static boolean datesOverlap(LocalDate aStart, LocalDate aEnd, LocalDate bStart, LocalDate bEnd) {
        boolean aEndsBeforeBStarts = aEnd != null && aEnd.isBefore(bStart);
        boolean bEndsBeforeAStarts = bEnd != null && bEnd.isBefore(aStart);
        return !aEndsBeforeBStarts && !bEndsBeforeAStarts;
    }

    private void ensureActiveOrg(UUID organizationId) {
        boolean active = organizationRepository.findById(organizationId)
                .map(Organization::isActive)
                .orElse(false);
        if (!active) {
            throw new ResourceNotFoundException("Organization not found or inactive");
        }
    }

    private static String trimToNull(String v) {
        return (v == null || v.isBlank()) ? null : v.trim();
    }

    public static EmployeeSalaryAssignmentResponse toResponse(EmployeeSalaryAssignment a,
                                                              List<EmployeeSalaryAssignmentLine> lines) {
        EmployeeSalaryAssignmentResponse r = new EmployeeSalaryAssignmentResponse();
        r.setId(a.getId());
        r.setOrganizationId(a.getOrganizationId());
        r.setEmployeeId(a.getEmployeeId());
        r.setSalaryStructureId(a.getSalaryStructureId());
        r.setStructureCode(a.getStructureCodeSnapshot());
        r.setStructureName(a.getStructureNameSnapshot());
        r.setEffectiveFrom(a.getEffectiveFrom());
        r.setEffectiveTo(a.getEffectiveTo());
        r.setStatus(a.getStatus());
        r.setNotes(a.getNotes());
        r.setCreatedAt(a.getCreatedAt());
        r.setUpdatedAt(a.getUpdatedAt());
        r.setLines(lines.stream().map(l -> {
            EmployeeSalaryAssignmentLineResponse lr = new EmployeeSalaryAssignmentLineResponse();
            lr.setId(l.getId());
            lr.setSalaryComponentId(l.getSalaryComponentId());
            lr.setComponentCode(l.getComponentCode());
            lr.setComponentName(l.getComponentName());
            lr.setCategory(l.getCategory());
            lr.setCalculationMethod(l.getCalculationMethod());
            lr.setTaxable(l.isTaxable());
            lr.setAmount(l.getAmount());
            lr.setPercentage(l.getPercentage());
            lr.setDisplayOrder(l.getDisplayOrder());
            lr.setGlAccountId(l.getGlAccountId());
            return lr;
        }).toList());
        return r;
    }
}
