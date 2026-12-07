package com.virtualca.repository.inventory;

import com.virtualca.model.inventory.InventoryCostLayer;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InventoryCostLayerRepository extends JpaRepository<InventoryCostLayer, UUID> {
    Optional<InventoryCostLayer> findByOrganizationIdAndSourceMovementId(UUID organizationId, UUID sourceMovementId);

    Optional<InventoryCostLayer> findByOrganizationIdAndSourceMovementLineId(UUID organizationId, UUID sourceMovementLineId);

    List<InventoryCostLayer> findAllByOrganizationIdAndSourceMovementId(UUID organizationId, UUID sourceMovementId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT l FROM InventoryCostLayer l
            WHERE l.organizationId = :orgId
              AND l.itemId = :itemId
              AND l.warehouseId = :whId
              AND l.remainingQuantity > 0
            ORDER BY l.receivedDate ASC, l.createdAt ASC, l.id ASC
            """)
    List<InventoryCostLayer> findAvailableLayersForFifoUpdate(
            @Param("orgId") UUID organizationId,
            @Param("itemId") UUID itemId,
            @Param("whId") UUID warehouseId);

    @Query("""
            SELECT l FROM InventoryCostLayer l
            WHERE l.organizationId = :orgId
              AND l.remainingQuantity > 0
              AND (:warehouseId IS NULL OR l.warehouseId = :warehouseId)
              AND (:itemId IS NULL OR l.itemId = :itemId)
            ORDER BY l.receivedDate ASC, l.createdAt ASC, l.id ASC
            """)
    List<InventoryCostLayer> findRemainingLayersForValuation(
            @Param("orgId") UUID organizationId,
            @Param("warehouseId") UUID warehouseId,
            @Param("itemId") UUID itemId);
}
