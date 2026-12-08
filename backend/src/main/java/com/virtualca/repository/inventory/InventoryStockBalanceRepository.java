package com.virtualca.repository.inventory;

import com.virtualca.model.inventory.InventoryStockBalance;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InventoryStockBalanceRepository extends JpaRepository<InventoryStockBalance, UUID> {
    Optional<InventoryStockBalance> findByOrganizationIdAndItemIdAndWarehouseId(
            UUID organizationId, UUID itemId, UUID warehouseId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM InventoryStockBalance b WHERE b.organizationId = :orgId AND b.itemId = :itemId AND b.warehouseId = :whId")
    Optional<InventoryStockBalance> findForUpdate(
            @Param("orgId") UUID organizationId,
            @Param("itemId") UUID itemId,
            @Param("whId") UUID warehouseId);

    @Modifying
    @Query(value = """
            INSERT INTO inventory_stock_balance (id, organization_id, item_id, warehouse_id, quantity_on_hand, total_value, average_unit_cost, version)
            VALUES (:id, :orgId, :itemId, :whId, 0.0000, 0.0000, 0.0000, 0)
            ON CONFLICT (organization_id, item_id, warehouse_id) DO NOTHING
            """, nativeQuery = true)
    void insertBalanceIfAbsent(
            @Param("id") UUID id,
            @Param("orgId") UUID organizationId,
            @Param("itemId") UUID itemId,
            @Param("whId") UUID warehouseId);

    @Query("""
            SELECT b FROM InventoryStockBalance b
            WHERE b.organizationId = :orgId
              AND (:warehouseId IS NULL OR b.warehouseId = :warehouseId)
              AND (:itemId IS NULL OR b.itemId = :itemId)
            ORDER BY b.updatedAt DESC
            """)
    Page<InventoryStockBalance> searchBalances(
            @Param("orgId") UUID organizationId,
            @Param("warehouseId") UUID warehouseId,
            @Param("itemId") UUID itemId,
            Pageable pageable);

    @Query("SELECT COUNT(b) > 0 FROM InventoryStockBalance b WHERE b.organizationId = :orgId AND b.warehouseId = :whId AND b.quantityOnHand <> :zero")
    boolean existsNonZeroBalanceForWarehouse(
            @Param("orgId") UUID organizationId,
            @Param("whId") UUID warehouseId,
            @Param("zero") BigDecimal zero);

    List<InventoryStockBalance> findAllByOrganizationId(UUID organizationId);

    @Query("""
            SELECT COALESCE(SUM(b.quantityOnHand), 0), COALESCE(SUM(b.totalValue), 0)
            FROM InventoryStockBalance b
            WHERE b.organizationId = :orgId
              AND (:warehouseId IS NULL OR b.warehouseId = :warehouseId)
            """)
    List<Object[]> sumQuantityAndValue(
            @Param("orgId") UUID organizationId,
            @Param("warehouseId") UUID warehouseId);

    @Query("""
            SELECT COALESCE(SUM(b.quantityOnHand), 0), COALESCE(SUM(b.totalValue), 0)
            FROM InventoryStockBalance b
            WHERE b.organizationId = :orgId
              AND (:warehouseId IS NULL OR b.warehouseId = :warehouseId)
              AND (:itemId IS NULL OR b.itemId = :itemId)
            """)
    List<Object[]> sumQuantityAndValueFiltered(
            @Param("orgId") UUID organizationId,
            @Param("warehouseId") UUID warehouseId,
            @Param("itemId") UUID itemId);

    @Query("""
            SELECT b.warehouseId, COUNT(DISTINCT b.itemId), COALESCE(SUM(b.quantityOnHand), 0), COALESCE(SUM(b.totalValue), 0)
            FROM InventoryStockBalance b
            WHERE b.organizationId = :orgId
              AND (:warehouseId IS NULL OR b.warehouseId = :warehouseId)
            GROUP BY b.warehouseId
            """)
    List<Object[]> sumByWarehouse(
            @Param("orgId") UUID organizationId,
            @Param("warehouseId") UUID warehouseId);

    @Query("""
            SELECT b FROM InventoryStockBalance b
            WHERE b.organizationId = :orgId
              AND (:warehouseId IS NULL OR b.warehouseId = :warehouseId)
              AND b.quantityOnHand < 0
            ORDER BY b.quantityOnHand ASC
            """)
    List<InventoryStockBalance> findNegativeBalances(
            @Param("orgId") UUID organizationId,
            @Param("warehouseId") UUID warehouseId);
}
