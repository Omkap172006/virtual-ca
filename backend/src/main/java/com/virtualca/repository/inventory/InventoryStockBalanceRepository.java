package com.virtualca.repository.inventory;

import com.virtualca.model.inventory.InventoryStockBalance;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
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

    @Query("SELECT COUNT(b) > 0 FROM InventoryStockBalance b WHERE b.organizationId = :orgId AND b.warehouseId = :whId AND b.quantityOnHand <> :zero")
    boolean existsNonZeroBalanceForWarehouse(
            @Param("orgId") UUID organizationId,
            @Param("whId") UUID warehouseId,
            @Param("zero") BigDecimal zero);
}
