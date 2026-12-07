package com.virtualca.repository.inventory;

import com.virtualca.model.inventory.InventoryStockMovementLine;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InventoryStockMovementLineRepository extends JpaRepository<InventoryStockMovementLine, UUID> {
    List<InventoryStockMovementLine> findByOrganizationIdAndMovementIdOrderByLineNumberAsc(UUID organizationId, UUID movementId);
    Optional<InventoryStockMovementLine> findByOrganizationIdAndMovementIdAndSourceLineId(
            UUID organizationId, UUID movementId, UUID sourceLineId);
    List<InventoryStockMovementLine> findAllByOrganizationIdAndSourceLineIdIn(UUID organizationId, List<UUID> sourceLineIds);
    boolean existsByOrganizationIdAndWarehouseId(UUID organizationId, UUID warehouseId);

    @Query("""
            SELECT l.direction, COALESCE(SUM(l.quantity), 0), COALESCE(SUM(l.totalValue), 0)
            FROM InventoryStockMovementLine l
            JOIN InventoryStockMovement m ON l.movementId = m.id AND l.organizationId = m.organizationId
            WHERE l.organizationId = :orgId
              AND l.itemId = :itemId
              AND (:warehouseId IS NULL OR l.warehouseId = :warehouseId)
              AND m.status IN (com.virtualca.model.inventory.InventoryMovementStatus.POSTED,
                               com.virtualca.model.inventory.InventoryMovementStatus.REVERSED)
              AND (CAST(:beforeDate AS date) IS NOT NULL AND m.movementDate < :beforeDate)
            GROUP BY l.direction
            """)
    List<Object[]> sumOpeningLedgerForItem(
            @Param("orgId") UUID organizationId,
            @Param("itemId") UUID itemId,
            @Param("warehouseId") UUID warehouseId,
            @Param("beforeDate") LocalDate beforeDate);

    @Query("""
            SELECT l, m FROM InventoryStockMovementLine l
            JOIN InventoryStockMovement m ON l.movementId = m.id AND l.organizationId = m.organizationId
            WHERE l.organizationId = :orgId
              AND l.itemId = :itemId
              AND (:warehouseId IS NULL OR l.warehouseId = :warehouseId)
              AND m.status IN (com.virtualca.model.inventory.InventoryMovementStatus.POSTED,
                               com.virtualca.model.inventory.InventoryMovementStatus.REVERSED)
              AND (CAST(:fromDate AS date) IS NULL OR m.movementDate >= :fromDate)
              AND (CAST(:toDate AS date) IS NULL OR m.movementDate <= :toDate)
            ORDER BY m.movementDate ASC, m.createdAt ASC, l.lineNumber ASC, l.id ASC
            """)
    Page<Object[]> findPostedLedgerLines(
            @Param("orgId") UUID organizationId,
            @Param("itemId") UUID itemId,
            @Param("warehouseId") UUID warehouseId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            Pageable pageable);

    @Query("""
            SELECT l.itemId, m.movementType, l.direction, COALESCE(SUM(l.quantity), 0), COALESCE(SUM(l.totalValue), 0)
            FROM InventoryStockMovementLine l
            JOIN InventoryStockMovement m ON l.movementId = m.id AND l.organizationId = m.organizationId
            WHERE l.organizationId = :orgId
              AND (:itemId IS NULL OR l.itemId = :itemId)
              AND (:warehouseId IS NULL OR l.warehouseId = :warehouseId)
              AND m.status IN (com.virtualca.model.inventory.InventoryMovementStatus.POSTED,
                               com.virtualca.model.inventory.InventoryMovementStatus.REVERSED)
              AND (CAST(:fromDate AS date) IS NULL OR m.movementDate >= :fromDate)
              AND (CAST(:toDate AS date) IS NULL OR m.movementDate <= :toDate)
            GROUP BY l.itemId, m.movementType, l.direction
            """)
    List<Object[]> aggregatePurchaseSalesSummary(
            @Param("orgId") UUID organizationId,
            @Param("itemId") UUID itemId,
            @Param("warehouseId") UUID warehouseId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate);
}
