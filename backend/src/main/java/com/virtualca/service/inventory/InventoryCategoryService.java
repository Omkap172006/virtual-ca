package com.virtualca.service.inventory;

import com.virtualca.dto.inventory.InventoryCategoryRequest;
import com.virtualca.dto.inventory.InventoryCategoryResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.inventory.InventoryCategory;
import com.virtualca.repository.inventory.InventoryCategoryRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class InventoryCategoryService {

    private final InventoryCategoryRepository categoryRepository;
    private final AuditLogService auditLogService;

    public InventoryCategoryService(InventoryCategoryRepository categoryRepository,
                                    AuditLogService auditLogService) {
        this.categoryRepository = categoryRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public List<InventoryCategoryResponse> getCategories(UUID organizationId, Boolean activeOnly) {
        List<InventoryCategory> categories = Boolean.TRUE.equals(activeOnly)
                ? categoryRepository.findByOrganizationIdAndIsActiveTrueOrderByNameAsc(organizationId)
                : categoryRepository.findByOrganizationIdOrderByNameAsc(organizationId);
        Map<UUID, String> namesById = categories.stream()
                .collect(Collectors.toMap(InventoryCategory::getId, InventoryCategory::getName, (a, b) -> a));
        return categories.stream().map(c -> toResponse(c, namesById)).toList();
    }

    @Transactional
    public InventoryCategoryResponse createCategory(UUID organizationId, InventoryCategoryRequest request,
                                                    UUID actorUserId, String actorEmail) {
        String name = request.getName().trim();
        if (categoryRepository.existsByOrganizationIdAndNameIgnoreCase(organizationId, name)) {
            throw new IllegalArgumentException("Category name already exists in this organization: " + name);
        }

        UUID parentId = request.getParentCategoryId();
        InventoryCategory parent = validateParentCategory(organizationId, null, parentId);

        InventoryCategory category = new InventoryCategory();
        category.setOrganizationId(organizationId);
        category.setName(name);
        category.setDescription(trimToNull(request.getDescription()));
        category.setParentCategoryId(parentId);
        category.setActive(true);
        category.setCreatedBy(actorUserId);
        category.setUpdatedBy(actorUserId);

        InventoryCategory saved = categoryRepository.save(category);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_CATEGORY_CREATED",
                "Created inventory category " + saved.getName());

        Map<UUID, String> parentMap = parent != null ? Map.of(parent.getId(), parent.getName()) : Collections.emptyMap();
        return toResponse(saved, parentMap);
    }

    @Transactional
    public InventoryCategoryResponse updateCategory(UUID organizationId, UUID categoryId, InventoryCategoryRequest request,
                                                    UUID actorUserId, String actorEmail) {
        InventoryCategory category = categoryRepository.findByIdAndOrganizationId(categoryId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory category not found"));

        String name = request.getName().trim();
        if (categoryRepository.existsByOrganizationIdAndNameIgnoreCaseAndIdNot(organizationId, name, categoryId)) {
            throw new IllegalArgumentException("Category name already exists in this organization: " + name);
        }

        UUID parentId = request.getParentCategoryId();
        InventoryCategory parent = validateParentCategory(organizationId, categoryId, parentId);

        category.setName(name);
        category.setDescription(trimToNull(request.getDescription()));
        category.setParentCategoryId(parentId);
        category.setUpdatedBy(actorUserId);

        InventoryCategory saved = categoryRepository.save(category);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_CATEGORY_UPDATED",
                "Updated inventory category " + saved.getName());

        Map<UUID, String> parentMap = parent != null ? Map.of(parent.getId(), parent.getName()) : Collections.emptyMap();
        return toResponse(saved, parentMap);
    }

    @Transactional
    public InventoryCategoryResponse setCategoryStatus(UUID organizationId, UUID categoryId, boolean active,
                                                       UUID actorUserId, String actorEmail) {
        InventoryCategory category = categoryRepository.findByIdAndOrganizationId(categoryId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory category not found"));

        category.setActive(active);
        category.setUpdatedBy(actorUserId);
        InventoryCategory saved = categoryRepository.save(category);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_CATEGORY_STATUS_CHANGED",
                "Set inventory category " + saved.getName() + " active=" + active);

        Map<UUID, String> parentMap = Collections.emptyMap();
        if (saved.getParentCategoryId() != null) {
            parentMap = categoryRepository.findByIdAndOrganizationId(saved.getParentCategoryId(), organizationId)
                    .map(p -> Map.of(p.getId(), p.getName()))
                    .orElse(Collections.emptyMap());
        }
        return toResponse(saved, parentMap);
    }

    private InventoryCategory validateParentCategory(UUID organizationId, UUID selfId, UUID parentId) {
        if (parentId == null) {
            return null;
        }
        if (selfId != null && selfId.equals(parentId)) {
            throw new IllegalArgumentException("Category cannot be its own parent");
        }
        InventoryCategory parent = categoryRepository.findByIdAndOrganizationId(parentId, organizationId)
                .orElseThrow(() -> new IllegalArgumentException("Parent category does not exist in this organization"));

        if (selfId != null) {
            Set<UUID> visited = new HashSet<>();
            visited.add(selfId);
            UUID cursor = parent.getParentCategoryId();
            while (cursor != null) {
                if (!visited.add(cursor)) {
                    throw new IllegalArgumentException("Circular category hierarchy is not allowed");
                }
                cursor = categoryRepository.findByIdAndOrganizationId(cursor, organizationId)
                        .map(InventoryCategory::getParentCategoryId)
                        .orElse(null);
            }
        }
        return parent;
    }

    private InventoryCategoryResponse toResponse(InventoryCategory c, Map<UUID, String> namesById) {
        InventoryCategoryResponse res = new InventoryCategoryResponse();
        res.setId(c.getId());
        res.setOrganizationId(c.getOrganizationId());
        res.setName(c.getName());
        res.setDescription(c.getDescription());
        res.setParentCategoryId(c.getParentCategoryId());
        if (c.getParentCategoryId() != null) {
            res.setParentCategoryName(namesById.get(c.getParentCategoryId()));
        }
        res.setActive(c.isActive());
        res.setCreatedAt(c.getCreatedAt());
        res.setUpdatedAt(c.getUpdatedAt());
        res.setVersion(c.getVersion());
        return res;
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
