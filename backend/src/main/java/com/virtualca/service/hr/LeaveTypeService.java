package com.virtualca.service.hr;

import com.virtualca.dto.hr.LeaveTypeRequest;
import com.virtualca.dto.hr.LeaveTypeResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.hr.LeaveType;
import com.virtualca.repository.hr.LeaveTypeRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.UUID;

@Service
public class LeaveTypeService {

    private final LeaveTypeRepository leaveTypeRepository;
    private final AuditLogService auditLogService;

    public LeaveTypeService(LeaveTypeRepository leaveTypeRepository, AuditLogService auditLogService) {
        this.leaveTypeRepository = leaveTypeRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<LeaveTypeResponse> list(UUID organizationId, Boolean activeOnly) {
        List<LeaveType> items = Boolean.TRUE.equals(activeOnly)
                ? leaveTypeRepository.findByOrganizationIdAndActiveTrueOrderByCodeAsc(organizationId)
                : leaveTypeRepository.findByOrganizationIdOrderByCodeAsc(organizationId);
        return items.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public LeaveTypeResponse getById(UUID organizationId, UUID id) {
        LeaveType lt = leaveTypeRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave type not found"));
        return toResponse(lt);
    }

    @Transactional
    public LeaveTypeResponse create(UUID organizationId, LeaveTypeRequest request, UUID actorId, String actorEmail) {
        String code = request.getCode().trim().toUpperCase();
        if (leaveTypeRepository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, code)) {
            throw new IllegalArgumentException("Leave type code '" + code + "' already exists in this organization");
        }
        validateCarryForward(request);

        LeaveType lt = new LeaveType();
        lt.setOrganizationId(organizationId);
        applyRequest(lt, request, code);
        lt.setCreatedBy(actorId);
        lt.setUpdatedBy(actorId);
        LeaveType saved = leaveTypeRepository.save(lt);

        auditLogService.logEvent(organizationId, actorId, actorEmail, "LEAVE_TYPE_CREATED",
                "Created leave type " + saved.getCode() + " (" + saved.getName() + ")");
        return toResponse(saved);
    }

    @Transactional
    public LeaveTypeResponse update(UUID organizationId, UUID id, LeaveTypeRequest request, UUID actorId, String actorEmail) {
        LeaveType lt = leaveTypeRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave type not found"));
        String code = request.getCode().trim().toUpperCase();
        if (leaveTypeRepository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(organizationId, code, id)) {
            throw new IllegalArgumentException("Leave type code '" + code + "' already exists in this organization");
        }
        validateCarryForward(request);

        applyRequest(lt, request, code);
        lt.setUpdatedBy(actorId);
        LeaveType saved = leaveTypeRepository.save(lt);

        auditLogService.logEvent(organizationId, actorId, actorEmail, "LEAVE_TYPE_UPDATED",
                "Updated leave type " + saved.getCode());
        return toResponse(saved);
    }

    @Transactional
    public LeaveTypeResponse setActive(UUID organizationId, UUID id, boolean active, UUID actorId, String actorEmail) {
        LeaveType lt = leaveTypeRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave type not found"));
        lt.setActive(active);
        lt.setUpdatedBy(actorId);
        LeaveType saved = leaveTypeRepository.save(lt);

        auditLogService.logEvent(organizationId, actorId, actorEmail,
                active ? "LEAVE_TYPE_ACTIVATED" : "LEAVE_TYPE_DEACTIVATED",
                (active ? "Activated" : "Deactivated") + " leave type " + saved.getCode());
        return toResponse(saved);
    }

    private void validateCarryForward(LeaveTypeRequest req) {
        if (req.isCarryForwardAllowed() && req.getMaxCarryForwardDays() != null
                && req.getMaxCarryForwardDays().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Max carry-forward days cannot be negative");
        }
    }

    private void applyRequest(LeaveType lt, LeaveTypeRequest req, String code) {
        lt.setCode(code);
        lt.setName(req.getName().trim());
        lt.setDescription(req.getDescription() != null ? req.getDescription().trim() : null);
        lt.setPaid(req.isPaid());
        lt.setAllowHalfDay(req.isAllowHalfDay());
        lt.setRequiresApproval(req.isRequiresApproval());
        lt.setCarryForwardAllowed(req.isCarryForwardAllowed());
        lt.setMaxCarryForwardDays(req.isCarryForwardAllowed() && req.getMaxCarryForwardDays() != null
                ? req.getMaxCarryForwardDays().setScale(2, RoundingMode.HALF_UP) : null);
        lt.setEncashable(req.isEncashable());
        lt.setAllowNegativeBalance(req.isAllowNegativeBalance());
        lt.setActive(req.isActive());
    }

    private LeaveTypeResponse toResponse(LeaveType lt) {
        LeaveTypeResponse r = new LeaveTypeResponse();
        r.setId(lt.getId());
        r.setOrganizationId(lt.getOrganizationId());
        r.setCode(lt.getCode());
        r.setName(lt.getName());
        r.setDescription(lt.getDescription());
        r.setPaid(lt.isPaid());
        r.setAllowHalfDay(lt.isAllowHalfDay());
        r.setRequiresApproval(lt.isRequiresApproval());
        r.setCarryForwardAllowed(lt.isCarryForwardAllowed());
        r.setMaxCarryForwardDays(lt.getMaxCarryForwardDays());
        r.setEncashable(lt.isEncashable());
        r.setAllowNegativeBalance(lt.isAllowNegativeBalance());
        r.setActive(lt.isActive());
        r.setVersion(lt.getVersion());
        r.setCreatedAt(lt.getCreatedAt());
        r.setUpdatedAt(lt.getUpdatedAt());
        return r;
    }
}
