package com.virtualca.service.inventory;

import com.virtualca.dto.inventory.InventoryUnitConversionRequest;
import com.virtualca.dto.inventory.InventoryUnitConversionResponse;
import com.virtualca.dto.inventory.InventoryUnitRequest;
import com.virtualca.dto.inventory.InventoryUnitResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.inventory.InventoryUnit;
import com.virtualca.model.inventory.InventoryUnitConversion;
import com.virtualca.repository.inventory.InventoryUnitConversionRepository;
import com.virtualca.repository.inventory.InventoryUnitRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class InventoryUnitService {

    private final InventoryUnitRepository unitRepository;
    private final InventoryUnitConversionRepository conversionRepository;
    private final AuditLogService auditLogService;

    public InventoryUnitService(InventoryUnitRepository unitRepository,
                                InventoryUnitConversionRepository conversionRepository,
                                AuditLogService auditLogService) {
        this.unitRepository = unitRepository;
        this.conversionRepository = conversionRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<InventoryUnitResponse> getUnits(UUID organizationId, Boolean activeOnly) {
        List<InventoryUnit> units = Boolean.TRUE.equals(activeOnly)
                ? unitRepository.findByOrganizationIdAndIsActiveTrueOrderByCodeAsc(organizationId)
                : unitRepository.findByOrganizationIdOrderByCodeAsc(organizationId);
        return units.stream().map(this::toUnitResponse).toList();
    }

    @Transactional
    public InventoryUnitResponse createUnit(UUID organizationId, InventoryUnitRequest request,
                                            UUID actorUserId, String actorEmail) {
        String code = normalizeCode(request.getCode());
        if (unitRepository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, code)) {
            throw new IllegalArgumentException("Unit code already exists in this organization: " + code);
        }

        InventoryUnit unit = new InventoryUnit();
        unit.setOrganizationId(organizationId);
        unit.setCode(code);
        unit.setName(request.getName().trim());
        unit.setDescription(trimToNull(request.getDescription()));
        unit.setActive(true);
        unit.setCreatedBy(actorUserId);
        unit.setUpdatedBy(actorUserId);

        InventoryUnit saved = unitRepository.save(unit);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_UNIT_CREATED",
                "Created inventory unit " + saved.getCode() + " (" + saved.getName() + ")");
        return toUnitResponse(saved);
    }

    @Transactional
    public InventoryUnitResponse updateUnit(UUID organizationId, UUID unitId, InventoryUnitRequest request,
                                            UUID actorUserId, String actorEmail) {
        InventoryUnit unit = unitRepository.findByIdAndOrganizationId(unitId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory unit not found"));

        String code = normalizeCode(request.getCode());
        if (unitRepository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(organizationId, code, unitId)) {
            throw new IllegalArgumentException("Unit code already exists in this organization: " + code);
        }

        unit.setCode(code);
        unit.setName(request.getName().trim());
        unit.setDescription(trimToNull(request.getDescription()));
        unit.setUpdatedBy(actorUserId);

        InventoryUnit saved = unitRepository.save(unit);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_UNIT_UPDATED",
                "Updated inventory unit " + saved.getCode());
        return toUnitResponse(saved);
    }

    @Transactional
    public InventoryUnitResponse setUnitStatus(UUID organizationId, UUID unitId, boolean active,
                                               UUID actorUserId, String actorEmail) {
        InventoryUnit unit = unitRepository.findByIdAndOrganizationId(unitId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory unit not found"));

        unit.setActive(active);
        unit.setUpdatedBy(actorUserId);
        InventoryUnit saved = unitRepository.save(unit);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_UNIT_STATUS_CHANGED",
                "Set inventory unit " + saved.getCode() + " active=" + active);
        return toUnitResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<InventoryUnitConversionResponse> getConversions(UUID organizationId) {
        List<InventoryUnitConversion> conversions = conversionRepository.findByOrganizationIdOrderByCreatedAtAsc(organizationId);
        Map<UUID, InventoryUnit> unitsById = unitRepository.findByOrganizationIdOrderByCodeAsc(organizationId).stream()
                .collect(Collectors.toMap(InventoryUnit::getId, u -> u, (a, b) -> a));
        return conversions.stream().map(c -> toConversionResponse(c, unitsById)).toList();
    }

    @Transactional
    public InventoryUnitConversionResponse createConversion(UUID organizationId, InventoryUnitConversionRequest request,
                                                            UUID actorUserId, String actorEmail) {
        validateConversionRequest(organizationId, null, request);

        InventoryUnitConversion conversion = new InventoryUnitConversion();
        conversion.setOrganizationId(organizationId);
        conversion.setFromUnitId(request.getFromUnitId());
        conversion.setToUnitId(request.getToUnitId());
        conversion.setConversionFactor(request.getConversionFactor());
        conversion.setCreatedBy(actorUserId);
        conversion.setUpdatedBy(actorUserId);

        InventoryUnitConversion saved = conversionRepository.save(conversion);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_UNIT_CONVERSION_CREATED",
                "Created unit conversion " + saved.getFromUnitId() + " -> " + saved.getToUnitId()
                        + " (factor=" + saved.getConversionFactor() + ")");

        Map<UUID, InventoryUnit> unitsById = unitRepository.findByOrganizationIdOrderByCodeAsc(organizationId).stream()
                .collect(Collectors.toMap(InventoryUnit::getId, u -> u, (a, b) -> a));
        return toConversionResponse(saved, unitsById);
    }

    @Transactional
    public InventoryUnitConversionResponse updateConversion(UUID organizationId, UUID conversionId,
                                                            InventoryUnitConversionRequest request,
                                                            UUID actorUserId, String actorEmail) {
        InventoryUnitConversion conversion = conversionRepository.findByIdAndOrganizationId(conversionId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Unit conversion not found"));

        validateConversionRequest(organizationId, conversionId, request);

        conversion.setFromUnitId(request.getFromUnitId());
        conversion.setToUnitId(request.getToUnitId());
        conversion.setConversionFactor(request.getConversionFactor());
        conversion.setUpdatedBy(actorUserId);

        InventoryUnitConversion saved = conversionRepository.save(conversion);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_UNIT_CONVERSION_UPDATED",
                "Updated unit conversion " + saved.getFromUnitId() + " -> " + saved.getToUnitId()
                        + " (factor=" + saved.getConversionFactor() + ")");

        Map<UUID, InventoryUnit> unitsById = unitRepository.findByOrganizationIdOrderByCodeAsc(organizationId).stream()
                .collect(Collectors.toMap(InventoryUnit::getId, u -> u, (a, b) -> a));
        return toConversionResponse(saved, unitsById);
    }

    private void validateConversionRequest(UUID organizationId, UUID selfId, InventoryUnitConversionRequest request) {
        if (request.getConversionFactor() == null || request.getConversionFactor().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Conversion factor must be positive");
        }
        if (request.getFromUnitId().equals(request.getToUnitId())) {
            throw new IllegalArgumentException("Cannot convert a unit to itself");
        }

        unitRepository.findByIdAndOrganizationId(request.getFromUnitId(), organizationId)
                .orElseThrow(() -> new IllegalArgumentException("Source unit does not exist in this organization"));
        unitRepository.findByIdAndOrganizationId(request.getToUnitId(), organizationId)
                .orElseThrow(() -> new IllegalArgumentException("Target unit does not exist in this organization"));

        boolean duplicate = selfId == null
                ? conversionRepository.existsByOrganizationIdAndFromUnitIdAndToUnitId(
                        organizationId, request.getFromUnitId(), request.getToUnitId())
                : conversionRepository.existsByOrganizationIdAndFromUnitIdAndToUnitIdAndIdNot(
                        organizationId, request.getFromUnitId(), request.getToUnitId(), selfId);
        if (duplicate) {
            throw new IllegalArgumentException("Conversion between these units already exists");
        }

        // Prevent reverse/circular conversions (reciprocal is calculated dynamically by dividing by conversionFactor)
        List<InventoryUnitConversion> existing = conversionRepository.findByOrganizationIdOrderByCreatedAtAsc(organizationId);
        Map<UUID, List<UUID>> adj = new HashMap<>();
        for (InventoryUnitConversion c : existing) {
            if (selfId != null && selfId.equals(c.getId())) {
                continue;
            }
            adj.computeIfAbsent(c.getFromUnitId(), k -> new ArrayList<>()).add(c.getToUnitId());
        }
        if (hasPath(adj, request.getToUnitId(), request.getFromUnitId())) {
            throw new IllegalArgumentException(
                    "Contradictory or circular unit conversion is not allowed (reciprocal conversions are calculated automatically)");
        }
    }

    private boolean hasPath(Map<UUID, List<UUID>> adj, UUID start, UUID target) {
        Set<UUID> visited = new HashSet<>();
        Deque<UUID> queue = new ArrayDeque<>();
        queue.add(start);
        while (!queue.isEmpty()) {
            UUID current = queue.poll();
            if (current.equals(target)) {
                return true;
            }
            if (!visited.add(current)) {
                continue;
            }
            for (UUID next : adj.getOrDefault(current, Collections.emptyList())) {
                if (!visited.contains(next)) {
                    queue.add(next);
                }
            }
        }
        return false;
    }

    private String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private InventoryUnitResponse toUnitResponse(InventoryUnit u) {
        InventoryUnitResponse res = new InventoryUnitResponse();
        res.setId(u.getId());
        res.setOrganizationId(u.getOrganizationId());
        res.setCode(u.getCode());
        res.setName(u.getName());
        res.setDescription(u.getDescription());
        res.setActive(u.isActive());
        res.setCreatedAt(u.getCreatedAt());
        res.setUpdatedAt(u.getUpdatedAt());
        res.setVersion(u.getVersion());
        return res;
    }

    private InventoryUnitConversionResponse toConversionResponse(InventoryUnitConversion c, Map<UUID, InventoryUnit> unitsById) {
        InventoryUnitConversionResponse res = new InventoryUnitConversionResponse();
        res.setId(c.getId());
        res.setOrganizationId(c.getOrganizationId());
        res.setFromUnitId(c.getFromUnitId());
        InventoryUnit from = unitsById.get(c.getFromUnitId());
        if (from != null) {
            res.setFromUnitCode(from.getCode());
            res.setFromUnitName(from.getName());
        }
        res.setToUnitId(c.getToUnitId());
        InventoryUnit to = unitsById.get(c.getToUnitId());
        if (to != null) {
            res.setToUnitCode(to.getCode());
            res.setToUnitName(to.getName());
        }
        res.setConversionFactor(c.getConversionFactor());
        res.setCreatedAt(c.getCreatedAt());
        res.setUpdatedAt(c.getUpdatedAt());
        res.setVersion(c.getVersion());
        return res;
    }
}
