package com.virtualca.repository.inventory;

import com.virtualca.model.inventory.InventoryCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InventoryCategoryRepository extends JpaRepository<InventoryCategory, UUID> {
    List<InventoryCategory> findByOrganizationIdOrderByNameAsc(UUID organizationId);
    List<InventoryCategory> findByOrganizationIdAndIsActiveTrueOrderByNameAsc(UUID organizationId);
    Optional<InventoryCategory> findByIdAndOrganizationId(UUID id, UUID organizationId);
    boolean existsByOrganizationIdAndNameIgnoreCase(UUID organizationId, String name);
    boolean existsByOrganizationIdAndNameIgnoreCaseAndIdNot(UUID organizationId, String name, UUID id);
    boolean existsByOrganizationIdAndParentCategoryId(UUID organizationId, UUID parentCategoryId);
}
