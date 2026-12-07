package com.virtualca.repository.inventory;

import com.virtualca.model.inventory.InventoryItem;
import com.virtualca.model.inventory.InventoryItemType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InventoryItemRepository extends JpaRepository<InventoryItem, UUID> {
    Optional<InventoryItem> findByIdAndOrganizationId(UUID id, UUID organizationId);
    List<InventoryItem> findByOrganizationIdOrderByNameAsc(UUID organizationId);
    List<InventoryItem> findByOrganizationIdAndItemTypeAndIsActiveTrueOrderByNameAsc(UUID organizationId, InventoryItemType itemType);
    boolean existsByOrganizationIdAndSkuIgnoreCase(UUID organizationId, String sku);
    boolean existsByOrganizationIdAndSkuIgnoreCaseAndIdNot(UUID organizationId, String sku, UUID id);
    boolean existsByOrganizationIdAndCategoryId(UUID organizationId, UUID categoryId);
    boolean existsByOrganizationIdAndBaseUnitId(UUID organizationId, UUID baseUnitId);

    @Query("""
            SELECT i FROM InventoryItem i
            WHERE i.organizationId = :orgId
              AND (:itemType IS NULL OR i.itemType = :itemType)
              AND (:categoryId IS NULL OR i.categoryId = :categoryId)
              AND (:activeOnly IS NULL OR i.isActive = :activeOnly)
              AND (:search IS NULL OR LOWER(i.name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(COALESCE(i.sku, '')) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY i.name ASC
            """)
    Page<InventoryItem> searchItems(
            @Param("orgId") UUID organizationId,
            @Param("itemType") InventoryItemType itemType,
            @Param("categoryId") UUID categoryId,
            @Param("activeOnly") Boolean activeOnly,
            @Param("search") String search,
            Pageable pageable);
}
