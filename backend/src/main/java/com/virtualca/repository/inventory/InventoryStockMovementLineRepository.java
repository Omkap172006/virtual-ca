package com.virtualca.repository.inventory;

import com.virtualca.model.inventory.InventoryStockMovementLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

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
}
