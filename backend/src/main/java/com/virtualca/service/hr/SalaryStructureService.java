package com.virtualca.service.hr;

import com.virtualca.dto.hr.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.Organization;
import com.virtualca.model.hr.*;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.hr.SalaryComponentRepository;
import com.virtualca.repository.hr.SalaryStructureLineRepository;
import com.virtualca.repository.hr.SalaryStructureRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class SalaryStructureService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final SalaryStructureRepository structureRepository;
    private final SalaryStructureLineRepository lineRepository;
    private final SalaryComponentRepository componentRepository;
    private final OrganizationRepository organizationRepository;
    private final AuditLogService auditLogService;

    public SalaryStructureService(SalaryStructureRepository structureRepository,
                                  SalaryStructureLineRepository lineRepository,
                                  SalaryComponentRepository componentRepository,
                                  OrganizationRepository organizationRepository,
                                  AuditLogService auditLogService) {
        this.structureRepository = structureRepository;
        this.lineRepository = lineRepository;
        this.componentRepository = componentRepository;
        this.organizationRepository = organizationRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<SalaryStructureResponse> listStructures(UUID organizationId, Boolean activeOnly) {
        ensureActiveOrg(organizationId);
        List<SalaryStructure> structures = Boolean.TRUE.equals(activeOnly)
                ? structureRepository.findByOrganizationIdAndActiveTrueOrderByCodeAsc(organizationId)
                : structureRepository.findByOrganizationIdOrderByCodeAsc(organizationId);
        Map<UUID, SalaryComponent> compMap = componentRepository.findByOrganizationIdOrderByCodeAsc(organizationId)
                .stream().collect(Collectors.toMap(SalaryComponent::getId, c -> c, (a, b) -> a));

        return structures.stream().map(s -> {
            List<SalaryStructureLine> lines = lineRepository
                    .findByOrganizationIdAndSalaryStructureIdOrderByDisplayOrderAsc(organizationId, s.getId());
            return toResponse(s, lines, compMap);
        }).toList();
    }

    @Transactional(readOnly = true)
    public SalaryStructureResponse getStructure(UUID organizationId, UUID id) {
        ensureActiveOrg(organizationId);
        SalaryStructure s = structureRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Salary structure not found"));
        Map<UUID, SalaryComponent> compMap = componentRepository.findByOrganizationIdOrderByCodeAsc(organizationId)
                .stream().collect(Collectors.toMap(SalaryComponent::getId, c -> c, (a, b) -> a));
        List<SalaryStructureLine> lines = lineRepository
                .findByOrganizationIdAndSalaryStructureIdOrderByDisplayOrderAsc(organizationId, s.getId());
        return toResponse(s, lines, compMap);
    }

    @Transactional
    public SalaryStructureResponse createStructure(UUID organizationId, SalaryStructureRequest request,
                                                   UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        String code = normalizeCode(request.getCode());
        if (structureRepository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, code)) {
            throw new IllegalArgumentException("Salary structure code already exists: " + code);
        }

        SalaryStructure s = new SalaryStructure();
        s.setOrganizationId(organizationId);
        s.setCode(code);
        s.setName(request.getName().trim());
        s.setDescription(trimToNull(request.getDescription()));
        s.setActive(request.getActive() == null || request.getActive());
        s.setCreatedBy(actorUserId);
        s.setUpdatedBy(actorUserId);
        SalaryStructure saved = structureRepository.save(s);

        Map<UUID, SalaryComponent> compMap = validateAndBuildLines(
                organizationId, saved.getId(), request.getLines(), Set.of());
        List<SalaryStructureLine> savedLines = lineRepository
                .findByOrganizationIdAndSalaryStructureIdOrderByDisplayOrderAsc(organizationId, saved.getId());

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_SALARY_STRUCTURE_CREATED",
                "Created salary structure " + saved.getCode() + " with " + savedLines.size() + " lines");
        return toResponse(saved, savedLines, compMap);
    }

    @Transactional
    public SalaryStructureResponse updateStructure(UUID organizationId, UUID id, SalaryStructureRequest request,
                                                   UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        SalaryStructure s = structureRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Salary structure not found"));

        String code = normalizeCode(request.getCode());
        if (structureRepository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(organizationId, code, id)) {
            throw new IllegalArgumentException("Salary structure code already exists: " + code);
        }

        Set<UUID> existingCompIds = lineRepository
                .findByOrganizationIdAndSalaryStructureIdOrderByDisplayOrderAsc(organizationId, id)
                .stream().map(SalaryStructureLine::getSalaryComponentId).collect(Collectors.toSet());

        s.setCode(code);
        s.setName(request.getName().trim());
        s.setDescription(trimToNull(request.getDescription()));
        if (request.getActive() != null) {
            s.setActive(request.getActive());
        }
        s.setUpdatedBy(actorUserId);
        SalaryStructure saved = structureRepository.save(s);

        lineRepository.deleteByOrganizationIdAndSalaryStructureId(organizationId, id);
        lineRepository.flush();

        Map<UUID, SalaryComponent> compMap = validateAndBuildLines(
                organizationId, saved.getId(), request.getLines(), existingCompIds);
        List<SalaryStructureLine> savedLines = lineRepository
                .findByOrganizationIdAndSalaryStructureIdOrderByDisplayOrderAsc(organizationId, saved.getId());

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_SALARY_STRUCTURE_UPDATED",
                "Updated salary structure " + saved.getCode() + " (" + savedLines.size() + " lines)");
        return toResponse(saved, savedLines, compMap);
    }

    @Transactional
    public SalaryStructureResponse setActive(UUID organizationId, UUID id, boolean active,
                                             UUID actorUserId, String actorEmail) {
        ensureActiveOrg(organizationId);
        SalaryStructure s = structureRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Salary structure not found"));
        s.setActive(active);
        s.setUpdatedBy(actorUserId);
        SalaryStructure saved = structureRepository.save(s);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_SALARY_STRUCTURE_STATUS_CHANGED",
                "Set salary structure " + saved.getCode() + " active=" + active);
        return getStructure(organizationId, saved.getId());
    }

    private Map<UUID, SalaryComponent> validateAndBuildLines(UUID organizationId,
                                                             UUID structureId,
                                                             List<SalaryStructureLineRequest> lineRequests,
                                                             Set<UUID> existingComponentIds) {
        Set<UUID> seenComponents = new HashSet<>();
        Map<UUID, SalaryComponent> compMap = new HashMap<>();
        List<SalaryStructureLine> toSave = new ArrayList<>();

        int orderFallback = 1;
        for (SalaryStructureLineRequest req : lineRequests) {
            if (!seenComponents.add(req.getSalaryComponentId())) {
                throw new IllegalArgumentException("Duplicate salary component in structure: " + req.getSalaryComponentId());
            }
            SalaryComponent comp = componentRepository.findByIdAndOrganizationId(req.getSalaryComponentId(), organizationId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Salary component does not belong to active organization: " + req.getSalaryComponentId()));

            if (!comp.isActive() && !existingComponentIds.contains(comp.getId())) {
                throw new IllegalStateException("Cannot assign inactive salary component: " + comp.getCode());
            }
            if (req.getCalculationMethod() != comp.getCalculationMethod()) {
                throw new IllegalArgumentException(
                        "Calculation method mismatch for component " + comp.getCode()
                                + ": expected " + comp.getCalculationMethod());
            }

            if (req.getCalculationMethod() == SalaryCalculationMethod.FIXED) {
                if (req.getAmount() == null || req.getAmount().compareTo(BigDecimal.ZERO) < 0) {
                    throw new IllegalArgumentException("Non-negative amount is required for FIXED component " + comp.getCode());
                }
                if (req.getPercentage() != null) {
                    throw new IllegalArgumentException("Percentage must not be set for FIXED component " + comp.getCode());
                }
            } else {
                if (req.getPercentage() == null
                        || req.getPercentage().compareTo(BigDecimal.ZERO) < 0
                        || req.getPercentage().compareTo(HUNDRED) > 0) {
                    throw new IllegalArgumentException(
                            "Percentage between 0 and 100 is required for PERCENT_OF_BASIC component " + comp.getCode());
                }
                if (req.getAmount() != null) {
                    throw new IllegalArgumentException("Amount must not be set for PERCENT_OF_BASIC component " + comp.getCode());
                }
            }

            SalaryStructureLine line = new SalaryStructureLine();
            line.setOrganizationId(organizationId);
            line.setSalaryStructureId(structureId);
            line.setSalaryComponentId(comp.getId());
            line.setCalculationMethod(req.getCalculationMethod());
            line.setAmount(req.getCalculationMethod() == SalaryCalculationMethod.FIXED ? req.getAmount() : null);
            line.setPercentage(req.getCalculationMethod() == SalaryCalculationMethod.PERCENT_OF_BASIC ? req.getPercentage() : null);
            line.setDisplayOrder(req.getDisplayOrder() != null ? req.getDisplayOrder() : orderFallback);
            orderFallback++;

            compMap.put(comp.getId(), comp);
            toSave.add(line);
        }

        lineRepository.saveAll(toSave);
        return compMap;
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
            throw new IllegalArgumentException("Salary structure code is required");
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    private static String trimToNull(String v) {
        return (v == null || v.isBlank()) ? null : v.trim();
    }

    public static SalaryStructureResponse toResponse(SalaryStructure s,
                                                     List<SalaryStructureLine> lines,
                                                     Map<UUID, SalaryComponent> compMap) {
        SalaryStructureResponse r = new SalaryStructureResponse();
        r.setId(s.getId());
        r.setOrganizationId(s.getOrganizationId());
        r.setCode(s.getCode());
        r.setName(s.getName());
        r.setDescription(s.getDescription());
        r.setActive(s.isActive());
        r.setCreatedAt(s.getCreatedAt());
        r.setUpdatedAt(s.getUpdatedAt());
        r.setLines(lines.stream().map(l -> {
            SalaryStructureLineResponse lr = new SalaryStructureLineResponse();
            lr.setId(l.getId());
            lr.setSalaryComponentId(l.getSalaryComponentId());
            lr.setCalculationMethod(l.getCalculationMethod());
            lr.setAmount(l.getAmount());
            lr.setPercentage(l.getPercentage());
            lr.setDisplayOrder(l.getDisplayOrder());
            SalaryComponent c = compMap.get(l.getSalaryComponentId());
            if (c != null) {
                lr.setComponentCode(c.getCode());
                lr.setComponentName(c.getName());
                lr.setCategory(c.getCategory());
                lr.setComponentActive(c.isActive());
            }
            return lr;
        }).toList());
        return r;
    }
}
