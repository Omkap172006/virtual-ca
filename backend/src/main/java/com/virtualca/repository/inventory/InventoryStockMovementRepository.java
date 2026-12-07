package com.virtualca.repository.inventory;

import com.virtualca.model.inventory.InventoryMovementStatus;
import com.virtualca.model.inventory.InventoryMovementType;
import com.virtualca.model.inventory.InventoryStockMovement;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InventoryStockMovementRepository extends JpaRepository<InventoryStockMovement, UUID> {
    Optional<InventoryStockMovement> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM InventoryStockMovement m WHERE m.id = :id AND m.organizationId = :orgId")
    Optional<InventoryStockMovement> findByIdAndOrganizationIdForUpdate(@Param("id") UUID id, @Param("orgId") UUID organizationId);

    boolean existsByOrganizationIdAndStatus(UUID organizationId, InventoryMovementStatus status);

    boolean existsByOrganizationIdAndSourceTypeAndSourceIdAndStatusAndMovementTypeNot(
            UUID organizationId,
            String sourceType,
            UUID sourceId,
            InventoryMovementStatus status,
            InventoryMovementType excludedType);

    Optional<InventoryStockMovement> findByOrganizationIdAndSourceTypeAndSourceIdAndMovementTypeNot(
            UUID organizationId,
            String sourceType,
            UUID sourceId,
            InventoryMovementType excludedType);

    @Query("""
            SELECT COUNT(m) > 0 FROM InventoryStockMovement m
            JOIN InventoryStockMovementLine l ON l.movementId = m.id AND l.organizationId = m.organizationId
            WHERE m.organizationId = :orgId
              AND m.status = com.virtualca.model.inventory.InventoryMovementStatus.POSTED
              AND l.itemId = :itemId
              AND l.warehouseId = :whId
              AND m.movementDate > :movementDate
            """)
    boolean existsLaterPostedMovement(
            @Param("orgId") UUID organizationId,
            @Param("itemId") UUID itemId,
            @Param("whId") UUID warehouseId,
            @Param("movementDate") LocalDate movementDate);

    @Query("""
            SELECT DISTINCT m FROM InventoryStockMovement m
            LEFT JOIN InventoryStockMovementLine l ON l.movementId = m.id AND l.organizationId = m.organizationId
            WHERE m.organizationId = :orgId
              AND (:movementType IS NULL OR m.movementType = :movementType)
              AND (:status IS NULL OR m.status = :status)
              AND (:warehouseId IS NULL OR l.warehouseId = :warehouseId)
              AND (:itemId IS NULL OR l.itemId = :itemId)
              AND (CAST(:fromDate AS date) IS NULL OR m.movementDate >= :fromDate)
              AND (CAST(:toDate AS date) IS NULL OR m.movementDate <= :toDate)
            ORDER BY m.movementDate DESC, m.createdAt DESC
            """)
    Page<InventoryStockMovement> searchMovements(
            @Param("orgId") UUID organizationId,
            @Param("movementType") InventoryMovementType movementType,
            @Param("status") InventoryMovementStatus status,
            @Param("warehouseId") UUID warehouseId,
            @Param("itemId") UUID itemId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            Pageable pageable);
}
