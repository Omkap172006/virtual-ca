package com.virtualca.service.hr;

import com.virtualca.dto.hr.DepartmentRequest;
import com.virtualca.dto.hr.DepartmentResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.Organization;
import com.virtualca.model.hr.Department;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.hr.DepartmentRepository;
import com.virtualca.repository.hr.EmployeeRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class DepartmentService {

    private final DepartmentRepository departmentRepository;
    private final EmployeeRepository employeeRepository;
    private final OrganizationRepository organizationRepository;
    private final AuditLogService auditLogService;

    public DepartmentService(DepartmentRepository departmentRepository,
                             EmployeeRepository employeeRepository,
                             OrganizationRepository organizationRepository,
                             AuditLogService auditLogService) {
        this.departmentRepository = departmentRepository;
        this.employeeRepository = employeeRepository;
        this.organizationRepository = organizationRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<DepartmentResponse> listDepartments(UUID organizationId, Boolean activeOnly) {
        ensureActiveOrg(organizationId);
        List<Department> list = Boolean.TRUE.equals(activeOnly)
                ? departmentRepository.findByOrganizationIdAndActiveTrueOrderByNameAsc(organizationId)
                : departmentRepository.findByOrganizationIdOrderByNameAsc(organizationId);
        return list.stream().map(DepartmentService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public DepartmentResponse getDepartment(UUID organizationId, UUID id) {
        ensureActiveOrg(organizationId);
        Department d = departmentRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found"));
        return toResponse(d);
    }

    @Transactional
    public DepartmentResponse createDepartment(UUID organizationId, DepartmentRequest request,
                                               UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        String code = normalizeCode(request.getCode());
        if (departmentRepository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, code)) {
            throw new IllegalArgumentException("Department code already exists: " + code);
        }

        Department d = new Department();
        d.setOrganizationId(organizationId);
        d.setCode(code);
        d.setName(request.getName().trim());
        d.setDescription(trimToNull(request.getDescription()));
        d.setActive(request.getActive() == null || request.getActive());
        d.setCreatedBy(actorUserId);
        d.setUpdatedBy(actorUserId);

        Department saved = departmentRepository.save(d);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_DEPARTMENT_CREATED",
                "Created department " + saved.getCode() + " (" + saved.getName() + ")");
        return toResponse(saved);
    }

    @Transactional
    public DepartmentResponse updateDepartment(UUID organizationId, UUID id, DepartmentRequest request,
                                               UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        Department d = departmentRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found"));

        String code = normalizeCode(request.getCode());
        if (departmentRepository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(organizationId, code, id)) {
            throw new IllegalArgumentException("Department code already exists: " + code);
        }

        d.setCode(code);
        d.setName(request.getName().trim());
        d.setDescription(trimToNull(request.getDescription()));
        if (request.getActive() != null) {
            d.setActive(request.getActive());
        }
        d.setUpdatedBy(actorUserId);

        Department saved = departmentRepository.save(d);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_DEPARTMENT_UPDATED",
                "Updated department " + saved.getCode() + " (active=" + saved.isActive() + ")");
        return toResponse(saved);
    }

    @Transactional
    public void deleteDepartment(UUID organizationId, UUID id, UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        Department d = departmentRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Department not found"));

        if (employeeRepository.existsByOrganizationIdAndDepartmentId(organizationId, id)) {
            throw new IllegalStateException(
                    "Cannot delete department while employees are assigned to it; deactivate it instead");
        }

        departmentRepository.delete(d);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_DEPARTMENT_DELETED",
                "Deleted department " + d.getCode() + " (" + d.getName() + ")");
    }

    private void ensureActiveOrg(UUID organizationId) {
        boolean active = organizationRepository.findById(organizationId)
                .map(Organization::isActive)
                .orElse(false);
        if (!active) {
            throw new ResourceNotFoundException("Organization not found or inactive");
        }
    }

    private static String normalizeCode(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Department code is required");
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    private static String trimToNull(String v) {
        return (v == null || v.isBlank()) ? null : v.trim();
    }

    public static DepartmentResponse toResponse(Department d) {
        DepartmentResponse r = new DepartmentResponse();
        r.setId(d.getId());
        r.setOrganizationId(d.getOrganizationId());
        r.setCode(d.getCode());
        r.setName(d.getName());
        r.setDescription(d.getDescription());
        r.setActive(d.isActive());
        r.setCreatedAt(d.getCreatedAt());
        r.setUpdatedAt(d.getUpdatedAt());
        return r;
    }
}
