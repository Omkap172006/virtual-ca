package com.virtualca.repository.inventory;

import com.virtualca.model.inventory.InventoryCostLayer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface InventoryCostLayerRepository extends JpaRepository<InventoryCostLayer, UUID> {
    Optional<InventoryCostLayer> findByOrganizationIdAndSourceMovementId(UUID organizationId, UUID sourceMovementId);
}
