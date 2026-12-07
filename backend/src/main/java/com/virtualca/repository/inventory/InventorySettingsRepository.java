package com.virtualca.repository.inventory;

import com.virtualca.model.inventory.InventorySettings;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface InventorySettingsRepository extends JpaRepository<InventorySettings, UUID> {
    Optional<InventorySettings> findByOrganizationId(UUID organizationId);
}
