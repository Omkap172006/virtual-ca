package com.virtualca.repository.gst;

import com.virtualca.model.gst.GstSettings;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface GstSettingsRepository extends JpaRepository<GstSettings, UUID> {
    Optional<GstSettings> findByOrganizationId(UUID organizationId);
}
