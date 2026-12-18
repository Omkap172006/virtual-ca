package com.virtualca.service.hr;

import com.virtualca.dto.hr.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.hr.*;
import com.virtualca.repository.hr.EmployeeRepository;
import com.virtualca.repository.hr.EmployeeTaxDeclarationRepository;
import com.virtualca.repository.hr.EmployeeTaxRegimeSelectionRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class EmployeeTaxDeclarationService {

    private final EmployeeRepository employeeRepository;
    private final EmployeeTaxRegimeSelectionRepository regimeSelectionRepository;
    private final EmployeeTaxDeclarationRepository declarationRepository;
    private final AuditLogService auditLogService;

    public EmployeeTaxDeclarationService(EmployeeRepository employeeRepository,
                                         EmployeeTaxRegimeSelectionRepository regimeSelectionRepository,
                                         EmployeeTaxDeclarationRepository declarationRepository,
                                         AuditLogService auditLogService) {
        this.employeeRepository = employeeRepository;
        this.regimeSelectionRepository = regimeSelectionRepository;
        this.declarationRepository = declarationRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public EmployeeTaxRegimeSelectionResponse selectRegime(UUID organizationId,
                                                           EmployeeTaxRegimeSelectionRequest request,
                                                           UUID actorUserId, String actorEmail) {
        Employee emp = employeeRepository.findByIdAndOrganizationId(request.getEmployeeId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        String fy = request.getFinancialYear().trim();

        regimeSelectionRepository.findActiveForUpdate(organizationId, emp.getId(), fy)
                .ifPresent(existing -> {
                    existing.setStatus(TaxRegimeSelectionStatus.SUPERSEDED);
                    regimeSelectionRepository.saveAndFlush(existing);
                });

        EmployeeTaxRegimeSelection sel = new EmployeeTaxRegimeSelection();
        sel.setOrganizationId(organizationId);
        sel.setEmployeeId(emp.getId());
        sel.setFinancialYear(fy);
        sel.setRegime(request.getRegime());
        sel.setStatus(TaxRegimeSelectionStatus.ACTIVE);
        sel.setSubmittedBy(actorUserId);
        sel.setSelectedAt(OffsetDateTime.now());
        sel.setNotes(request.getNotes() != null ? request.getNotes().trim() : null);

        EmployeeTaxRegimeSelection saved = regimeSelectionRepository.save(sel);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_TAX_REGIME_SELECTED",
                "Selected " + saved.getRegime() + " for employee " + emp.getEmployeeCode() + " FY " + fy);
        return toRegimeResponse(saved, emp);
    }

    @Transactional(readOnly = true)
    public List<EmployeeTaxRegimeSelectionResponse> listRegimeSelections(UUID organizationId, UUID employeeId) {
        Employee emp = employeeRepository.findByIdAndOrganizationId(employeeId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        return regimeSelectionRepository
                .findByOrganizationIdAndEmployeeIdOrderByFinancialYearDescSelectedAtDesc(organizationId, employeeId)
                .stream()
                .map(s -> toRegimeResponse(s, emp))
                .toList();
    }

    @Transactional
    public EmployeeTaxDeclarationResponse createDeclaration(UUID organizationId, EmployeeTaxDeclarationRequest request,
                                                            UUID actorUserId, String actorEmail) {
        Employee emp = employeeRepository.findByIdAndOrganizationId(request.getEmployeeId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        if (request.getDeclaredAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Declared amount cannot be negative");
        }
        if (request.getPreviousEmployerTds() != null && request.getPreviousEmployerTds().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Previous employer TDS cannot be negative");
        }

        EmployeeTaxDeclaration decl = new EmployeeTaxDeclaration();
        decl.setOrganizationId(organizationId);
        decl.setEmployeeId(emp.getId());
        decl.setFinancialYear(request.getFinancialYear().trim());
        decl.setCategoryCode(request.getCategoryCode().trim().toUpperCase());
        decl.setCategoryType(request.getCategoryType());
        decl.setDeclaredAmount(request.getDeclaredAmount());
        decl.setPreviousEmployerTds(request.getPreviousEmployerTds());
        decl.setDescription(request.getDescription() != null ? request.getDescription().trim() : null);
        decl.setStatus(TaxDeclarationStatus.DRAFT);
        decl.setCreatedBy(actorUserId);

        EmployeeTaxDeclaration saved = declarationRepository.save(decl);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_TAX_DECLARATION_CREATED",
                "Created tax declaration " + saved.getId() + " (" + saved.getCategoryCode() + ") for employee " + emp.getEmployeeCode());
        return toDeclarationResponse(saved, emp);
    }

    @Transactional
    public EmployeeTaxDeclarationResponse submitDeclaration(UUID organizationId, UUID declarationId,
                                                            UUID actorUserId, String actorEmail) {
        EmployeeTaxDeclaration decl = declarationRepository.findByIdAndOrganizationIdForUpdate(declarationId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Tax declaration not found"));
        if (decl.getStatus() != TaxDeclarationStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT declarations can be submitted (current: " + decl.getStatus() + ")");
        }
        decl.setStatus(TaxDeclarationStatus.SUBMITTED);
        decl.setSubmittedAt(OffsetDateTime.now());
        EmployeeTaxDeclaration saved = declarationRepository.save(decl);

        Employee emp = employeeRepository.findByIdAndOrganizationId(saved.getEmployeeId(), organizationId).orElse(null);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_TAX_DECLARATION_SUBMITTED",
                "Submitted tax declaration " + saved.getId());
        return toDeclarationResponse(saved, emp);
    }

    @Transactional
    public EmployeeTaxDeclarationResponse approveDeclaration(UUID organizationId, UUID declarationId,
                                                             EmployeeTaxDeclarationApproveRequest request,
                                                             UUID actorUserId, String actorEmail) {
        EmployeeTaxDeclaration decl = declarationRepository.findByIdAndOrganizationIdForUpdate(declarationId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Tax declaration not found"));
        if (decl.getStatus() != TaxDeclarationStatus.SUBMITTED) {
            throw new IllegalStateException("Only SUBMITTED declarations can be approved (current: " + decl.getStatus() + ")");
        }
        BigDecimal approved = (request != null && request.getApprovedAmount() != null)
                ? request.getApprovedAmount()
                : decl.getDeclaredAmount();
        if (approved.compareTo(BigDecimal.ZERO) < 0 || approved.compareTo(decl.getDeclaredAmount()) > 0) {
            throw new IllegalArgumentException("Approved amount must be between 0 and the declared amount");
        }

        decl.setStatus(TaxDeclarationStatus.APPROVED);
        decl.setApprovedAmount(approved);
        decl.setReviewedBy(actorUserId);
        decl.setReviewedAt(OffsetDateTime.now());
        decl.setRejectionReason(null);
        EmployeeTaxDeclaration saved = declarationRepository.save(decl);

        Employee emp = employeeRepository.findByIdAndOrganizationId(saved.getEmployeeId(), organizationId).orElse(null);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_TAX_DECLARATION_APPROVED",
                "Approved tax declaration " + saved.getId());
        return toDeclarationResponse(saved, emp);
    }

    @Transactional
    public EmployeeTaxDeclarationResponse rejectDeclaration(UUID organizationId, UUID declarationId, String reason,
                                                            UUID actorUserId, String actorEmail) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Rejection reason is required");
        }
        EmployeeTaxDeclaration decl = declarationRepository.findByIdAndOrganizationIdForUpdate(declarationId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Tax declaration not found"));
        if (decl.getStatus() != TaxDeclarationStatus.SUBMITTED) {
            throw new IllegalStateException("Only SUBMITTED declarations can be rejected (current: " + decl.getStatus() + ")");
        }
        decl.setStatus(TaxDeclarationStatus.REJECTED);
        decl.setApprovedAmount(BigDecimal.ZERO);
        decl.setReviewedBy(actorUserId);
        decl.setReviewedAt(OffsetDateTime.now());
        decl.setRejectionReason(reason.trim());
        EmployeeTaxDeclaration saved = declarationRepository.save(decl);

        Employee emp = employeeRepository.findByIdAndOrganizationId(saved.getEmployeeId(), organizationId).orElse(null);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_TAX_DECLARATION_REJECTED",
                "Rejected tax declaration " + saved.getId());
        return toDeclarationResponse(saved, emp);
    }

    @Transactional(readOnly = true)
    public List<EmployeeTaxDeclarationResponse> listDeclarations(UUID organizationId, String financialYear, UUID employeeId) {
        List<EmployeeTaxDeclaration> list = (employeeId != null)
                ? declarationRepository.findByOrganizationIdAndEmployeeIdAndFinancialYearOrderByCreatedAtDesc(
                        organizationId, employeeId, financialYear.trim())
                : declarationRepository.findByOrganizationIdAndFinancialYearOrderByCreatedAtDesc(
                        organizationId, financialYear.trim());
        return list.stream().map(d -> {
            Employee emp = employeeRepository.findByIdAndOrganizationId(d.getEmployeeId(), organizationId).orElse(null);
            return toDeclarationResponse(d, emp);
        }).toList();
    }

    private EmployeeTaxRegimeSelectionResponse toRegimeResponse(EmployeeTaxRegimeSelection s, Employee emp) {
        EmployeeTaxRegimeSelectionResponse r = new EmployeeTaxRegimeSelectionResponse();
        r.setId(s.getId());
        r.setOrganizationId(s.getOrganizationId());
        r.setEmployeeId(s.getEmployeeId());
        r.setEmployeeCode(emp != null ? emp.getEmployeeCode() : null);
        r.setEmployeeName(emp != null ? emp.getFirstName() + " " + emp.getLastName() : null);
        r.setFinancialYear(s.getFinancialYear());
        r.setRegime(s.getRegime());
        r.setStatus(s.getStatus());
        r.setSubmittedBy(s.getSubmittedBy());
        r.setSelectedAt(s.getSelectedAt());
        r.setNotes(s.getNotes());
        return r;
    }

    private EmployeeTaxDeclarationResponse toDeclarationResponse(EmployeeTaxDeclaration d, Employee emp) {
        EmployeeTaxDeclarationResponse r = new EmployeeTaxDeclarationResponse();
        r.setId(d.getId());
        r.setOrganizationId(d.getOrganizationId());
        r.setEmployeeId(d.getEmployeeId());
        r.setEmployeeCode(emp != null ? emp.getEmployeeCode() : null);
        r.setEmployeeName(emp != null ? emp.getFirstName() + " " + emp.getLastName() : null);
        r.setFinancialYear(d.getFinancialYear());
        r.setCategoryCode(d.getCategoryCode());
        r.setCategoryType(d.getCategoryType());
        r.setDeclaredAmount(d.getDeclaredAmount());
        r.setApprovedAmount(d.getApprovedAmount());
        r.setPreviousEmployerTds(d.getPreviousEmployerTds());
        r.setDescription(d.getDescription());
        r.setStatus(d.getStatus());
        r.setSubmittedAt(d.getSubmittedAt());
        r.setReviewedBy(d.getReviewedBy());
        r.setReviewedAt(d.getReviewedAt());
        r.setRejectionReason(d.getRejectionReason());
        r.setCreatedAt(d.getCreatedAt());
        r.setUpdatedAt(d.getUpdatedAt());
        return r;
    }
}
