package com.virtualca.repository.gst;

import com.virtualca.model.gst.GstCodeType;
import com.virtualca.model.gst.GstHsnSacCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GstHsnSacCodeRepository extends JpaRepository<GstHsnSacCode, UUID> {
    List<GstHsnSacCode> findByOrganizationIdOrderByCodeAsc(UUID organizationId);
    List<GstHsnSacCode> findByOrganizationIdAndCodeTypeOrderByCodeAsc(UUID organizationId, GstCodeType codeType);
    Optional<GstHsnSacCode> findByIdAndOrganizationId(UUID id, UUID organizationId);
    Optional<GstHsnSacCode> findByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);
    boolean existsByOrganizationId(UUID organizationId);
    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);
    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);
}
