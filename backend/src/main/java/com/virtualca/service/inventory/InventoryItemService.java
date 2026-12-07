package com.virtualca.service.inventory;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.inventory.InventoryItemRequest;
import com.virtualca.dto.inventory.InventoryItemResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.gst.GstTaxRate;
import com.virtualca.model.inventory.InventoryCategory;
import com.virtualca.model.inventory.InventoryItem;
import com.virtualca.model.inventory.InventoryItemType;
import com.virtualca.model.inventory.InventoryUnit;
import com.virtualca.repository.gst.GstTaxRateRepository;
import com.virtualca.repository.inventory.InventoryCategoryRepository;
import com.virtualca.repository.inventory.InventoryItemRepository;
import com.virtualca.repository.inventory.InventoryUnitRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class InventoryItemService {

    private final InventoryItemRepository itemRepository;
    private final InventoryCategoryRepository categoryRepository;
    private final InventoryUnitRepository unitRepository;
    private final GstTaxRateRepository taxRateRepository;
    private final InventoryAccountValidator accountValidator;
    private final AuditLogService auditLogService;

    public InventoryItemService(InventoryItemRepository itemRepository,
                                InventoryCategoryRepository categoryRepository,
                                InventoryUnitRepository unitRepository,
                                GstTaxRateRepository taxRateRepository,
                                InventoryAccountValidator accountValidator,
                                AuditLogService auditLogService) {
        this.itemRepository = itemRepository;
        this.categoryRepository = categoryRepository;
        this.unitRepository = unitRepository;
        this.taxRateRepository = taxRateRepository;
        this.accountValidator = accountValidator;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<InventoryItemResponse> searchItems(
            UUID organizationId, InventoryItemType itemType, UUID categoryId,
            Boolean activeOnly, String search, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        String normalizedSearch = trimToNull(search);

        Page<InventoryItem> itemsPage = itemRepository.searchItems(
                organizationId, itemType, categoryId, activeOnly, normalizedSearch, PageRequest.of(safePage, safeSize));

        Map<UUID, InventoryCategory> catMap = categoryRepository.findByOrganizationIdOrderByNameAsc(organizationId)
                .stream().collect(Collectors.toMap(InventoryCategory::getId, c -> c, (a, b) -> a));
        Map<UUID, InventoryUnit> unitMap = unitRepository.findByOrganizationIdOrderByCodeAsc(organizationId)
                .stream().collect(Collectors.toMap(InventoryUnit::getId, u -> u, (a, b) -> a));
        Map<UUID, GstTaxRate> taxMap = taxRateRepository.findByOrganizationIdOrderByNameAscEffectiveFromDesc(organizationId)
                .stream().collect(Collectors.toMap(GstTaxRate::getId, r -> r, (a, b) -> a));

        List<InventoryItemResponse> content = itemsPage.getContent().stream()
                .map(i -> toResponse(i, catMap.get(i.getCategoryId()), unitMap.get(i.getBaseUnitId()), taxMap.get(i.getDefaultTaxRateId())))
                .toList();

        return new PaginatedResponse<>(content, itemsPage.getNumber(), itemsPage.getSize(),
                itemsPage.getTotalElements(), itemsPage.getTotalPages(), itemsPage.isLast());
    }

    @Transactional(readOnly = true)
    public InventoryItemResponse getItem(UUID organizationId, UUID itemId) {
        InventoryItem item = itemRepository.findByIdAndOrganizationId(itemId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory item not found"));
        return loadRefsAndMap(organizationId, item);
    }

    @Transactional
    public InventoryItemResponse createItem(UUID organizationId, InventoryItemRequest request,
                                            UUID actorUserId, String actorEmail) {
        String sku = normalizeSku(request.getSku());
        if (sku != null && itemRepository.existsByOrganizationIdAndSkuIgnoreCase(organizationId, sku)) {
            throw new IllegalArgumentException("SKU already exists in this organization: " + sku);
        }

        validateItemRequest(organizationId, request, true);

        InventoryItem item = new InventoryItem();
        item.setOrganizationId(organizationId);
        applyRequest(item, sku, request);
        item.setActive(true);
        item.setCreatedBy(actorUserId);
        item.setUpdatedBy(actorUserId);

        InventoryItem saved = itemRepository.save(item);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_ITEM_CREATED",
                "Created inventory item " + saved.getName() + (saved.getSku() != null ? " (SKU: " + saved.getSku() + ")" : ""));
        return loadRefsAndMap(organizationId, saved);
    }

    @Transactional
    public InventoryItemResponse updateItem(UUID organizationId, UUID itemId, InventoryItemRequest request,
                                            UUID actorUserId, String actorEmail) {
        InventoryItem item = itemRepository.findByIdAndOrganizationId(itemId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory item not found"));

        String sku = normalizeSku(request.getSku());
        if (sku != null && itemRepository.existsByOrganizationIdAndSkuIgnoreCaseAndIdNot(organizationId, sku, itemId)) {
            throw new IllegalArgumentException("SKU already exists in this organization: " + sku);
        }

        validateItemRequest(organizationId, request, false);

        applyRequest(item, sku, request);
        item.setUpdatedBy(actorUserId);

        InventoryItem saved = itemRepository.save(item);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_ITEM_UPDATED",
                "Updated inventory item " + saved.getName());
        return loadRefsAndMap(organizationId, saved);
    }

    @Transactional
    public InventoryItemResponse setItemStatus(UUID organizationId, UUID itemId, boolean active,
                                               UUID actorUserId, String actorEmail) {
        InventoryItem item = itemRepository.findByIdAndOrganizationId(itemId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory item not found"));

        item.setActive(active);
        item.setUpdatedBy(actorUserId);
        InventoryItem saved = itemRepository.save(item);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_ITEM_STATUS_CHANGED",
                "Set inventory item " + saved.getName() + " active=" + active);
        return loadRefsAndMap(organizationId, saved);
    }

    private void validateItemRequest(UUID organizationId, InventoryItemRequest request, boolean isCreate) {
        if (request.getPurchasePrice().compareTo(BigDecimal.ZERO) < 0
                || request.getSellingPrice().compareTo(BigDecimal.ZERO) < 0
                || request.getReorderLevel().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Prices and reorder level must be non-negative");
        }

        InventoryUnit unit = unitRepository.findByIdAndOrganizationId(request.getBaseUnitId(), organizationId)
                .orElseThrow(() -> new IllegalArgumentException("Base unit does not exist in this organization"));
        if (isCreate && !unit.isActive()) {
            throw new IllegalArgumentException("Base unit is inactive");
        }

        if (request.getCategoryId() != null) {
            InventoryCategory cat = categoryRepository.findByIdAndOrganizationId(request.getCategoryId(), organizationId)
                    .orElseThrow(() -> new IllegalArgumentException("Category does not exist in this organization"));
            if (isCreate && !cat.isActive()) {
                throw new IllegalArgumentException("Category is inactive");
            }
        }

        if (request.getDefaultTaxRateId() != null) {
            taxRateRepository.findByIdAndOrganizationId(request.getDefaultTaxRateId(), organizationId)
                    .orElseThrow(() -> new IllegalArgumentException("Default tax rate does not exist in this organization"));
        }

        if (request.getItemType() == InventoryItemType.SERVICE && request.getInventoryAccountId() != null) {
            throw new IllegalArgumentException("SERVICE items cannot specify an inventory asset account");
        }

        accountValidator.validateAccount(organizationId, request.getInventoryAccountId(),
                "Inventory", InventoryAccountValidator.assetOnly());
        accountValidator.validateAccount(organizationId, request.getCogsAccountId(),
                "COGS", InventoryAccountValidator.expenseOnly());
        accountValidator.validateAccount(organizationId, request.getSalesAccountId(),
                "Sales", InventoryAccountValidator.revenueOnly());
        accountValidator.validateAccount(organizationId, request.getPurchaseAccountId(),
                "Purchase", InventoryAccountValidator.purchaseAllowed());
    }

    private void applyRequest(InventoryItem item, String normalizedSku, InventoryItemRequest request) {
        item.setSku(normalizedSku);
        item.setName(request.getName().trim());
        item.setDescription(trimToNull(request.getDescription()));
        item.setItemType(request.getItemType());
        item.setCategoryId(request.getCategoryId());
        item.setBaseUnitId(request.getBaseUnitId());
        item.setHsnSacCode(trimToNull(request.getHsnSacCode()));
        item.setDefaultTaxRateId(request.getDefaultTaxRateId());
        item.setPurchasePrice(request.getPurchasePrice());
        item.setSellingPrice(request.getSellingPrice());
        item.setReorderLevel(request.getReorderLevel());
        item.setInventoryAccountId(request.getItemType() == InventoryItemType.SERVICE ? null : request.getInventoryAccountId());
        item.setCogsAccountId(request.getCogsAccountId());
        item.setSalesAccountId(request.getSalesAccountId());
        item.setPurchaseAccountId(request.getPurchaseAccountId());
    }

    private InventoryItemResponse loadRefsAndMap(UUID organizationId, InventoryItem item) {
        InventoryCategory cat = item.getCategoryId() != null
                ? categoryRepository.findByIdAndOrganizationId(item.getCategoryId(), organizationId).orElse(null)
                : null;
        InventoryUnit unit = unitRepository.findByIdAndOrganizationId(item.getBaseUnitId(), organizationId).orElse(null);
        GstTaxRate taxRate = item.getDefaultTaxRateId() != null
                ? taxRateRepository.findByIdAndOrganizationId(item.getDefaultTaxRateId(), organizationId).orElse(null)
                : null;
        return toResponse(item, cat, unit, taxRate);
    }

    private InventoryItemResponse toResponse(InventoryItem i, InventoryCategory cat, InventoryUnit unit, GstTaxRate taxRate) {
        InventoryItemResponse res = new InventoryItemResponse();
        res.setId(i.getId());
        res.setOrganizationId(i.getOrganizationId());
        res.setSku(i.getSku());
        res.setName(i.getName());
        res.setDescription(i.getDescription());
        res.setItemType(i.getItemType());
        res.setCategoryId(i.getCategoryId());
        if (cat != null) res.setCategoryName(cat.getName());
        res.setBaseUnitId(i.getBaseUnitId());
        if (unit != null) {
            res.setBaseUnitCode(unit.getCode());
            res.setBaseUnitName(unit.getName());
        }
        res.setHsnSacCode(i.getHsnSacCode());
        res.setDefaultTaxRateId(i.getDefaultTaxRateId());
        if (taxRate != null) res.setDefaultTaxRateName(taxRate.getName());
        res.setPurchasePrice(i.getPurchasePrice());
        res.setSellingPrice(i.getSellingPrice());
        res.setReorderLevel(i.getReorderLevel());
        res.setInventoryAccountId(i.getInventoryAccountId());
        res.setCogsAccountId(i.getCogsAccountId());
        res.setSalesAccountId(i.getSalesAccountId());
        res.setPurchaseAccountId(i.getPurchaseAccountId());
        res.setActive(i.isActive());
        res.setCreatedAt(i.getCreatedAt());
        res.setUpdatedAt(i.getUpdatedAt());
        res.setVersion(i.getVersion());
        return res;
    }

    private String normalizeSku(String sku) {
        String trimmed = trimToNull(sku);
        return trimmed != null ? trimmed.toUpperCase(Locale.ROOT) : null;
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
