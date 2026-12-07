package com.virtualca.service.inventory;

import com.virtualca.dto.inventory.InventorySettingsRequest;
import com.virtualca.dto.inventory.InventorySettingsResponse;
import com.virtualca.model.inventory.InventoryCostingMethod;
import com.virtualca.model.inventory.InventoryMovementStatus;
import com.virtualca.model.inventory.InventorySettings;
import com.virtualca.repository.inventory.InventorySettingsRepository;
import com.virtualca.repository.inventory.InventoryStockMovementRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class InventorySettingsService {

    private final InventorySettingsRepository settingsRepository;
    private final InventoryStockMovementRepository movementRepository;
    private final InventoryAccountValidator accountValidator;
    private final AuditLogService auditLogService;

    public InventorySettingsService(InventorySettingsRepository settingsRepository,
                                    InventoryAccountValidator accountValidator,
                                    AuditLogService auditLogService) {
        this(settingsRepository, null, accountValidator, auditLogService);
    }

    @Autowired
    public InventorySettingsService(InventorySettingsRepository settingsRepository,
                                    InventoryStockMovementRepository movementRepository,
                                    InventoryAccountValidator accountValidator,
                                    AuditLogService auditLogService) {
        this.settingsRepository = settingsRepository;
        this.movementRepository = movementRepository;
        this.accountValidator = accountValidator;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public InventorySettingsResponse getSettings(UUID organizationId) {
        InventorySettings settings = settingsRepository.findByOrganizationId(organizationId)
                .orElseGet(() -> {
                    InventorySettings defaults = new InventorySettings();
                    defaults.setOrganizationId(organizationId);
                    defaults.setCostingMethod(InventoryCostingMethod.WEIGHTED_AVERAGE);
                    defaults.setAllowNegativeStock(false);
                    return defaults;
                });
        return toResponse(settings);
    }

    @Transactional
    public InventorySettingsResponse upsertSettings(UUID organizationId, InventorySettingsRequest request,
                                                    UUID actorUserId, String actorEmail) {
        accountValidator.validateAccount(organizationId, request.getDefaultInventoryAccountId(),
                "Default Inventory", InventoryAccountValidator.assetOnly());
        accountValidator.validateAccount(organizationId, request.getDefaultCogsAccountId(),
                "Default COGS", InventoryAccountValidator.expenseOnly());
        accountValidator.validateAccount(organizationId, request.getDefaultAdjustmentAccountId(),
                "Default Adjustment", InventoryAccountValidator.adjustmentAllowed());

        InventorySettings settings = settingsRepository.findByOrganizationId(organizationId)
                .orElseGet(() -> {
                    InventorySettings created = new InventorySettings();
                    created.setOrganizationId(organizationId);
                    created.setCreatedBy(actorUserId);
                    return created;
                });

        if (settings.getCostingMethod() != request.getCostingMethod() && hasPostedStockMovements(organizationId)) {
            throw new IllegalStateException("Costing method cannot be changed after posted stock movements exist");
        }

        settings.setCostingMethod(request.getCostingMethod());
        settings.setAllowNegativeStock(request.isAllowNegativeStock());
        settings.setDefaultInventoryAccountId(request.getDefaultInventoryAccountId());
        settings.setDefaultCogsAccountId(request.getDefaultCogsAccountId());
        settings.setDefaultAdjustmentAccountId(request.getDefaultAdjustmentAccountId());
        settings.setUpdatedBy(actorUserId);

        InventorySettings saved = settingsRepository.save(settings);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_SETTINGS_UPDATED",
                "Updated inventory settings (costingMethod=" + saved.getCostingMethod()
                        + ", allowNegativeStock=" + saved.isAllowNegativeStock() + ")");
        return toResponse(saved);
    }

    protected boolean hasPostedStockMovements(UUID organizationId) {
        return movementRepository != null
                && movementRepository.existsByOrganizationIdAndStatus(organizationId, InventoryMovementStatus.POSTED);
    }

    private InventorySettingsResponse toResponse(InventorySettings settings) {
        InventorySettingsResponse res = new InventorySettingsResponse();
        res.setOrganizationId(settings.getOrganizationId());
        res.setCostingMethod(settings.getCostingMethod());
        res.setAllowNegativeStock(settings.isAllowNegativeStock());
        res.setCostingMethodLocked(hasPostedStockMovements(settings.getOrganizationId()));
        res.setDefaultInventoryAccountId(settings.getDefaultInventoryAccountId());
        res.setDefaultCogsAccountId(settings.getDefaultCogsAccountId());
        res.setDefaultAdjustmentAccountId(settings.getDefaultAdjustmentAccountId());
        res.setUpdatedAt(settings.getUpdatedAt());
        res.setVersion(settings.getVersion());
        return res;
    }
}
