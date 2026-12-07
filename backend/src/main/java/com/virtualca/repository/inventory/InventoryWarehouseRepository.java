package com.virtualca.repository.inventory;

import com.virtualca.model.inventory.InventoryWarehouse;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InventoryWarehouseRepository extends JpaRepository<InventoryWarehouse, UUID> {
    List<InventoryWarehouse> findByOrganizationIdOrderByNameAsc(UUID organizationId);
    List<InventoryWarehouse> findByOrganizationIdAndIsActiveTrueOrderByNameAsc(UUID organizationId);
    Optional<InventoryWarehouse> findByIdAndOrganizationId(UUID id, UUID organizationId);
    Optional<InventoryWarehouse> findByOrganizationIdAndIsDefaultTrue(UUID organizationId);
    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);
    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);
}
