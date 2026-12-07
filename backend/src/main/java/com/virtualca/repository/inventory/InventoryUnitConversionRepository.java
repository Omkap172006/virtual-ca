package com.virtualca.repository.inventory;

import com.virtualca.model.inventory.InventoryUnitConversion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface InventoryUnitConversionRepository extends JpaRepository<InventoryUnitConversion, UUID> {
    List<InventoryUnitConversion> findByOrganizationIdOrderByCreatedAtAsc(UUID organizationId);
    Optional<InventoryUnitConversion> findByIdAndOrganizationId(UUID id, UUID organizationId);
    boolean existsByOrganizationIdAndFromUnitIdAndToUnitId(UUID organizationId, UUID fromUnitId, UUID toUnitId);
    boolean existsByOrganizationIdAndFromUnitIdAndToUnitIdAndIdNot(UUID organizationId, UUID fromUnitId, UUID toUnitId, UUID id);
    boolean existsByOrganizationIdAndFromUnitIdOrOrganizationIdAndToUnitId(
            UUID orgId1, UUID fromUnitId, UUID orgId2, UUID toUnitId);
}
