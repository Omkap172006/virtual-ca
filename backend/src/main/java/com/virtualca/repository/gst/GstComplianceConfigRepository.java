package com.virtualca.repository.gst;

import com.virtualca.model.gst.GstComplianceConfig;
import com.virtualca.model.gst.GstComplianceEnvironment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface GstComplianceConfigRepository extends JpaRepository<GstComplianceConfig, UUID> {

    List<GstComplianceConfig> findByOrganizationIdOrderByGstinAscEnvironmentAsc(UUID organizationId);

    Optional<GstComplianceConfig> findByOrganizationIdAndGstinAndEnvironment(
            UUID organizationId, String gstin, GstComplianceEnvironment environment);

    Optional<GstComplianceConfig> findByIdAndOrganizationId(UUID id, UUID organizationId);
}
