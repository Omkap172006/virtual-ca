package com.virtualca.repository.inventory;

import com.virtualca.model.inventory.InventoryOpeningStock;
import com.virtualca.model.inventory.InventoryOpeningStockStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InventoryOpeningStockRepository extends JpaRepository<InventoryOpeningStock, UUID> {
    Optional<InventoryOpeningStock> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT o FROM InventoryOpeningStock o WHERE o.id = :id AND o.organizationId = :orgId")
    Optional<InventoryOpeningStock> findByIdAndOrganizationIdForUpdate(@Param("id") UUID id, @Param("orgId") UUID organizationId);

    boolean existsByOrganizationIdAndReferenceNumberIgnoreCase(UUID organizationId, String referenceNumber);

    boolean existsByOrganizationIdAndItemIdAndWarehouseIdAndStatusIn(
            UUID organizationId, UUID itemId, UUID warehouseId, Collection<InventoryOpeningStockStatus> statuses);

    boolean existsByOrganizationIdAndItemIdAndWarehouseIdAndStatusInAndIdNot(
            UUID organizationId, UUID itemId, UUID warehouseId, Collection<InventoryOpeningStockStatus> statuses, UUID id);

    @Query("""
            SELECT o FROM InventoryOpeningStock o
            WHERE o.organizationId = :orgId
              AND (:warehouseId IS NULL OR o.warehouseId = :warehouseId)
              AND (:status IS NULL OR o.status = :status)
            ORDER BY o.openingDate DESC, o.createdAt DESC
            """)
    Page<InventoryOpeningStock> searchOpeningStock(
            @Param("orgId") UUID organizationId,
            @Param("warehouseId") UUID warehouseId,
            @Param("status") InventoryOpeningStockStatus status,
            Pageable pageable);
}
