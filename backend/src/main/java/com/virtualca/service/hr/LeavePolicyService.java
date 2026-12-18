package com.virtualca.service.hr;

import com.virtualca.dto.hr.LeavePolicyRequest;
import com.virtualca.dto.hr.LeavePolicyResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.hr.Department;
import com.virtualca.model.hr.Employee;
import com.virtualca.model.hr.LeavePolicy;
import com.virtualca.model.hr.LeaveType;
import com.virtualca.repository.hr.DepartmentRepository;
import com.virtualca.repository.hr.LeavePolicyRepository;
import com.virtualca.repository.hr.LeaveTypeRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class LeavePolicyService {

    private final LeavePolicyRepository policyRepository;
    private final LeaveTypeRepository leaveTypeRepository;
    private final DepartmentRepository departmentRepository;
    private final AuditLogService auditLogService;

    public LeavePolicyService(LeavePolicyRepository policyRepository,
                              LeaveTypeRepository leaveTypeRepository,
                              DepartmentRepository departmentRepository,
                              AuditLogService auditLogService) {
        this.policyRepository = policyRepository;
        this.leaveTypeRepository = leaveTypeRepository;
        this.departmentRepository = departmentRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<LeavePolicyResponse> list(UUID organizationId) {
        List<LeavePolicy> policies = policyRepository.findByOrganizationIdOrderByEffectiveFromDesc(organizationId);
        Map<UUID, LeaveType> typeMap = leaveTypeRepository.findByOrganizationIdOrderByCodeAsc(organizationId)
                .stream().collect(Collectors.toMap(LeaveType::getId, t -> t));
        Map<UUID, Department> deptMap = departmentRepository.findByOrganizationIdOrderByNameAsc(organizationId)
                .stream().collect(Collectors.toMap(Department::getId, d -> d));
        return policies.stream()
                .map(p -> toResponse(p, typeMap.get(p.getLeaveTypeId()),
                        p.getDepartmentId() != null ? deptMap.get(p.getDepartmentId()) : null))
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<LeavePolicy> resolveApplicablePolicy(UUID organizationId, UUID leaveTypeId, Employee employee, LocalDate asOfDate) {
        List<LeavePolicy> matches = policyRepository.findApplicablePolicies(
                organizationId, leaveTypeId, employee.getEmploymentType(), employee.getDepartmentId(), asOfDate);
        return matches.isEmpty() ? Optional.empty() : Optional.of(matches.get(0));
    }

    @Transactional
    public LeavePolicyResponse create(UUID organizationId, LeavePolicyRequest request, UUID actorId, String actorEmail) {
        validatePolicyRequest(organizationId, request, null);

        LeaveType lt = leaveTypeRepository.findByIdAndOrganizationId(request.getLeaveTypeId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave type not found"));
        Department dept = request.getDepartmentId() != null
                ? departmentRepository.findByIdAndOrganizationId(request.getDepartmentId(), organizationId)
                        .orElseThrow(() -> new ResourceNotFoundException("Department not found"))
                : null;

        LeavePolicy p = new LeavePolicy();
        p.setOrganizationId(organizationId);
        applyRequest(p, request);
        p.setCreatedBy(actorId);
        p.setUpdatedBy(actorId);
        LeavePolicy saved = policyRepository.save(p);

        auditLogService.logEvent(organizationId, actorId, actorEmail, "LEAVE_POLICY_CREATED",
                "Created leave policy '" + saved.getPolicyName() + "' for leave type " + lt.getCode());
        return toResponse(saved, lt, dept);
    }

    @Transactional
    public LeavePolicyResponse update(UUID organizationId, UUID id, LeavePolicyRequest request, UUID actorId, String actorEmail) {
        LeavePolicy p = policyRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave policy not found"));
        validatePolicyRequest(organizationId, request, id);

        LeaveType lt = leaveTypeRepository.findByIdAndOrganizationId(request.getLeaveTypeId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave type not found"));
        Department dept = request.getDepartmentId() != null
                ? departmentRepository.findByIdAndOrganizationId(request.getDepartmentId(), organizationId)
                        .orElseThrow(() -> new ResourceNotFoundException("Department not found"))
                : null;

        applyRequest(p, request);
        p.setUpdatedBy(actorId);
        LeavePolicy saved = policyRepository.save(p);

        auditLogService.logEvent(organizationId, actorId, actorEmail, "LEAVE_POLICY_UPDATED",
                "Updated leave policy '" + saved.getPolicyName() + "'");
        return toResponse(saved, lt, dept);
    }

    private void validatePolicyRequest(UUID organizationId, LeavePolicyRequest req, UUID excludeId) {
        if (req.getEffectiveTo() != null && req.getEffectiveTo().isBefore(req.getEffectiveFrom())) {
            throw new IllegalArgumentException("Effective-to date cannot be before effective-from date");
        }
        if (req.getAnnualEntitlementDays().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Annual entitlement days cannot be negative");
        }
        if (req.isCarryForwardAllowed() && req.getMaxCarryForwardDays() != null
                && req.getMaxCarryForwardDays().compareTo(req.getAnnualEntitlementDays()) > 0) {
            throw new IllegalArgumentException("Max carry-forward days cannot exceed annual entitlement days");
        }
        if (req.isActive()) {
            List<LeavePolicy> overlaps = policyRepository.findOverlappingPolicies(
                    organizationId, req.getLeaveTypeId(), req.getEmploymentType(), req.getDepartmentId(),
                    req.getEffectiveFrom(), req.getEffectiveTo(), excludeId);
            if (!overlaps.isEmpty()) {
                throw new IllegalArgumentException("Overlapping active leave policy already exists for this leave type and applicability scope");
            }
        }
    }

    private void applyRequest(LeavePolicy p, LeavePolicyRequest req) {
        p.setLeaveTypeId(req.getLeaveTypeId());
        p.setPolicyName(req.getPolicyName().trim());
        p.setEffectiveFrom(req.getEffectiveFrom());
        p.setEffectiveTo(req.getEffectiveTo());
        p.setAnnualEntitlementDays(req.getAnnualEntitlementDays().setScale(2, RoundingMode.HALF_UP));
        p.setAccrualFrequency(req.getAccrualFrequency());
        p.setMaxConsecutiveDays(req.getMaxConsecutiveDays() != null
                ? req.getMaxConsecutiveDays().setScale(2, RoundingMode.HALF_UP) : null);
        p.setEmploymentType(req.getEmploymentType());
        p.setDepartmentId(req.getDepartmentId());
        p.setCarryForwardAllowed(req.isCarryForwardAllowed());
        p.setMaxCarryForwardDays(req.isCarryForwardAllowed() && req.getMaxCarryForwardDays() != null
                ? req.getMaxCarryForwardDays().setScale(2, RoundingMode.HALF_UP) : null);
        p.setActive(req.isActive());
    }

    private LeavePolicyResponse toResponse(LeavePolicy p, LeaveType lt, Department dept) {
        LeavePolicyResponse r = new LeavePolicyResponse();
        r.setId(p.getId());
        r.setOrganizationId(p.getOrganizationId());
        r.setLeaveTypeId(p.getLeaveTypeId());
        r.setLeaveTypeCode(lt != null ? lt.getCode() : null);
        r.setLeaveTypeName(lt != null ? lt.getName() : null);
        r.setPolicyName(p.getPolicyName());
        r.setEffectiveFrom(p.getEffectiveFrom());
        r.setEffectiveTo(p.getEffectiveTo());
        r.setAnnualEntitlementDays(p.getAnnualEntitlementDays());
        r.setAccrualFrequency(p.getAccrualFrequency());
        r.setMaxConsecutiveDays(p.getMaxConsecutiveDays());
        r.setEmploymentType(p.getEmploymentType());
        r.setDepartmentId(p.getDepartmentId());
        r.setDepartmentName(dept != null ? dept.getName() : null);
        r.setCarryForwardAllowed(p.isCarryForwardAllowed());
        r.setMaxCarryForwardDays(p.getMaxCarryForwardDays());
        r.setActive(p.isActive());
        r.setVersion(p.getVersion());
        r.setCreatedAt(p.getCreatedAt());
        return r;
    }
}
