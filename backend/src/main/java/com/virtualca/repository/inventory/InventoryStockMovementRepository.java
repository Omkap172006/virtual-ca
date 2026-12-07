package com.virtualca.repository.inventory;

import com.virtualca.model.inventory.InventoryMovementStatus;
import com.virtualca.model.inventory.InventoryStockMovement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface InventoryStockMovementRepository extends JpaRepository<InventoryStockMovement, UUID> {
    Optional<InventoryStockMovement> findByIdAndOrganizationId(UUID id, UUID organizationId);
    boolean existsByOrganizationIdAndStatus(UUID organizationId, InventoryMovementStatus status);
}
