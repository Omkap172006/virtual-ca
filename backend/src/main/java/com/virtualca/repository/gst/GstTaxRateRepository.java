package com.virtualca.repository.gst;

import com.virtualca.model.gst.GstTaxRate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GstTaxRateRepository extends JpaRepository<GstTaxRate, UUID> {
    List<GstTaxRate> findByOrganizationIdOrderByNameAscEffectiveFromDesc(UUID organizationId);
    List<GstTaxRate> findByOrganizationIdAndIsActiveTrueOrderByRatePercentAsc(UUID organizationId);
    Optional<GstTaxRate> findByIdAndOrganizationId(UUID id, UUID organizationId);
    List<GstTaxRate> findByOrganizationIdAndNameIgnoreCase(UUID organizationId, String name);
}
