package com.virtualca.service.hr;

import com.virtualca.dto.hr.DesignationRequest;
import com.virtualca.dto.hr.DesignationResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.Organization;
import com.virtualca.model.hr.Designation;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.hr.DesignationRepository;
import com.virtualca.repository.hr.EmployeeRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class DesignationService {

    private final DesignationRepository designationRepository;
    private final EmployeeRepository employeeRepository;
    private final OrganizationRepository organizationRepository;
    private final AuditLogService auditLogService;

    public DesignationService(DesignationRepository designationRepository,
                              EmployeeRepository employeeRepository,
                              OrganizationRepository organizationRepository,
                              AuditLogService auditLogService) {
        this.designationRepository = designationRepository;
        this.employeeRepository = employeeRepository;
        this.organizationRepository = organizationRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<DesignationResponse> listDesignations(UUID organizationId, Boolean activeOnly) {
        ensureActiveOrg(organizationId);
        List<Designation> list = Boolean.TRUE.equals(activeOnly)
                ? designationRepository.findByOrganizationIdAndActiveTrueOrderByNameAsc(organizationId)
                : designationRepository.findByOrganizationIdOrderByNameAsc(organizationId);
        return list.stream().map(DesignationService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public DesignationResponse getDesignation(UUID organizationId, UUID id) {
        ensureActiveOrg(organizationId);
        Designation d = designationRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Designation not found"));
        return toResponse(d);
    }

    @Transactional
    public DesignationResponse createDesignation(UUID organizationId, DesignationRequest request,
                                                 UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        String code = normalizeCode(request.getCode());
        if (designationRepository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, code)) {
            throw new IllegalArgumentException("Designation code already exists: " + code);
        }

        Designation d = new Designation();
        d.setOrganizationId(organizationId);
        d.setCode(code);
        d.setName(request.getName().trim());
        d.setDescription(trimToNull(request.getDescription()));
        d.setActive(request.getActive() == null || request.getActive());
        d.setCreatedBy(actorUserId);
        d.setUpdatedBy(actorUserId);

        Designation saved = designationRepository.save(d);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_DESIGNATION_CREATED",
                "Created designation " + saved.getCode() + " (" + saved.getName() + ")");
        return toResponse(saved);
    }

    @Transactional
    public DesignationResponse updateDesignation(UUID organizationId, UUID id, DesignationRequest request,
                                                 UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        Designation d = designationRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Designation not found"));

        String code = normalizeCode(request.getCode());
        if (designationRepository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(organizationId, code, id)) {
            throw new IllegalArgumentException("Designation code already exists: " + code);
        }

        d.setCode(code);
        d.setName(request.getName().trim());
        d.setDescription(trimToNull(request.getDescription()));
        if (request.getActive() != null) {
            d.setActive(request.getActive());
        }
        d.setUpdatedBy(actorUserId);

        Designation saved = designationRepository.save(d);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_DESIGNATION_UPDATED",
                "Updated designation " + saved.getCode() + " (active=" + saved.isActive() + ")");
        return toResponse(saved);
    }

    @Transactional
    public void deleteDesignation(UUID organizationId, UUID id, UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        Designation d = designationRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Designation not found"));

        if (employeeRepository.existsByOrganizationIdAndDesignationId(organizationId, id)) {
            throw new IllegalStateException(
                    "Cannot delete designation while employees are assigned to it; deactivate it instead");
        }

        designationRepository.delete(d);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_DESIGNATION_DELETED",
                "Deleted designation " + d.getCode() + " (" + d.getName() + ")");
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
            throw new IllegalArgumentException("Designation code is required");
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    private static String trimToNull(String v) {
        return (v == null || v.isBlank()) ? null : v.trim();
    }

    public static DesignationResponse toResponse(Designation d) {
        DesignationResponse r = new DesignationResponse();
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
