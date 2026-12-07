package com.virtualca.service.inventory;

import com.virtualca.dto.inventory.InventoryWarehouseRequest;
import com.virtualca.dto.inventory.InventoryWarehouseResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.inventory.InventoryWarehouse;
import com.virtualca.repository.inventory.InventoryStockBalanceRepository;
import com.virtualca.repository.inventory.InventoryWarehouseRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class InventoryWarehouseService {

    private final InventoryWarehouseRepository warehouseRepository;
    private final InventoryStockBalanceRepository balanceRepository;
    private final AuditLogService auditLogService;

    public InventoryWarehouseService(InventoryWarehouseRepository warehouseRepository,
                                     InventoryStockBalanceRepository balanceRepository,
                                     AuditLogService auditLogService) {
        this.warehouseRepository = warehouseRepository;
        this.balanceRepository = balanceRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<InventoryWarehouseResponse> getWarehouses(UUID organizationId, Boolean activeOnly) {
        List<InventoryWarehouse> warehouses = Boolean.TRUE.equals(activeOnly)
                ? warehouseRepository.findByOrganizationIdAndIsActiveTrueOrderByNameAsc(organizationId)
                : warehouseRepository.findByOrganizationIdOrderByNameAsc(organizationId);
        return warehouses.stream().map(this::toResponse).toList();
    }

    @Transactional
    public InventoryWarehouseResponse createWarehouse(UUID organizationId, InventoryWarehouseRequest request,
                                                      UUID actorUserId, String actorEmail) {
        String code = normalizeCode(request.getCode());
        if (warehouseRepository.existsByOrganizationIdAndCodeIgnoreCase(organizationId, code)) {
            throw new IllegalArgumentException("Warehouse code already exists in this organization: " + code);
        }

        if (request.isDefault()) {
            clearExistingDefault(organizationId);
        }

        InventoryWarehouse warehouse = new InventoryWarehouse();
        warehouse.setOrganizationId(organizationId);
        warehouse.setCode(code);
        warehouse.setName(request.getName().trim());
        warehouse.setAddress(trimToNull(request.getAddress()));
        warehouse.setDescription(trimToNull(request.getDescription()));
        warehouse.setDefault(request.isDefault());
        warehouse.setActive(true);
        warehouse.setCreatedBy(actorUserId);
        warehouse.setUpdatedBy(actorUserId);

        InventoryWarehouse saved = warehouseRepository.save(warehouse);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_WAREHOUSE_CREATED",
                "Created warehouse " + saved.getCode() + " (" + saved.getName() + ")");
        return toResponse(saved);
    }

    @Transactional
    public InventoryWarehouseResponse updateWarehouse(UUID organizationId, UUID warehouseId,
                                                      InventoryWarehouseRequest request,
                                                      UUID actorUserId, String actorEmail) {
        InventoryWarehouse warehouse = warehouseRepository.findByIdAndOrganizationId(warehouseId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found"));

        String code = normalizeCode(request.getCode());
        if (warehouseRepository.existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(organizationId, code, warehouseId)) {
            throw new IllegalArgumentException("Warehouse code already exists in this organization: " + code);
        }

        if (request.isDefault() && !warehouse.isDefault()) {
            if (!warehouse.isActive()) {
                throw new IllegalStateException("Inactive warehouse cannot be marked as default");
            }
            clearExistingDefault(organizationId);
        }

        warehouse.setCode(code);
        warehouse.setName(request.getName().trim());
        warehouse.setAddress(trimToNull(request.getAddress()));
        warehouse.setDescription(trimToNull(request.getDescription()));
        warehouse.setDefault(request.isDefault());
        warehouse.setUpdatedBy(actorUserId);

        InventoryWarehouse saved = warehouseRepository.save(warehouse);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_WAREHOUSE_UPDATED",
                "Updated warehouse " + saved.getCode());
        return toResponse(saved);
    }

    @Transactional
    public InventoryWarehouseResponse setWarehouseStatus(UUID organizationId, UUID warehouseId, boolean active,
                                                         UUID actorUserId, String actorEmail) {
        InventoryWarehouse warehouse = warehouseRepository.findByIdAndOrganizationId(warehouseId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found"));

        if (!active) {
            if (balanceRepository.existsNonZeroBalanceForWarehouse(organizationId, warehouseId, BigDecimal.ZERO)) {
                throw new IllegalStateException("Cannot deactivate a warehouse with existing non-zero stock balances");
            }
            if (warehouse.isDefault()) {
                warehouse.setDefault(false);
            }
        }

        warehouse.setActive(active);
        warehouse.setUpdatedBy(actorUserId);
        InventoryWarehouse saved = warehouseRepository.save(warehouse);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_WAREHOUSE_STATUS_CHANGED",
                "Set warehouse " + saved.getCode() + " active=" + active);
        return toResponse(saved);
    }

    @Transactional
    public InventoryWarehouseResponse setDefaultWarehouse(UUID organizationId, UUID warehouseId,
                                                          UUID actorUserId, String actorEmail) {
        InventoryWarehouse warehouse = warehouseRepository.findByIdAndOrganizationId(warehouseId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found"));

        if (!warehouse.isActive()) {
            throw new IllegalStateException("Inactive warehouse cannot be set as default");
        }

        if (!warehouse.isDefault()) {
            clearExistingDefault(organizationId);
            warehouse.setDefault(true);
            warehouse.setUpdatedBy(actorUserId);
            warehouse = warehouseRepository.saveAndFlush(warehouse);
            auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_WAREHOUSE_DEFAULT_CHANGED",
                    "Set default warehouse to " + warehouse.getCode());
        }
        return toResponse(warehouse);
    }

    private void clearExistingDefault(UUID organizationId) {
        warehouseRepository.findByOrganizationIdAndIsDefaultTrue(organizationId).ifPresent(existing -> {
            existing.setDefault(false);
            warehouseRepository.saveAndFlush(existing);
        });
    }

    private String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private InventoryWarehouseResponse toResponse(InventoryWarehouse w) {
        InventoryWarehouseResponse res = new InventoryWarehouseResponse();
        res.setId(w.getId());
        res.setOrganizationId(w.getOrganizationId());
        res.setCode(w.getCode());
        res.setName(w.getName());
        res.setAddress(w.getAddress());
        res.setDescription(w.getDescription());
        res.setDefault(w.isDefault());
        res.setActive(w.isActive());
        res.setCreatedAt(w.getCreatedAt());
        res.setUpdatedAt(w.getUpdatedAt());
        res.setVersion(w.getVersion());
        return res;
    }
}
