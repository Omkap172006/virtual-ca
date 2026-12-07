package com.virtualca.repository.inventory;

import com.virtualca.model.inventory.InventoryUnit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InventoryUnitRepository extends JpaRepository<InventoryUnit, UUID> {
    List<InventoryUnit> findByOrganizationIdOrderByCodeAsc(UUID organizationId);
    List<InventoryUnit> findByOrganizationIdAndIsActiveTrueOrderByCodeAsc(UUID organizationId);
    Optional<InventoryUnit> findByIdAndOrganizationId(UUID id, UUID organizationId);
    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);
    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);
}
