package com.virtualca.repository.hr;

import com.virtualca.model.hr.Designation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DesignationRepository extends JpaRepository<Designation, UUID> {

    List<Designation> findByOrganizationIdOrderByNameAsc(UUID organizationId);

    List<Designation> findByOrganizationIdAndActiveTrueOrderByNameAsc(UUID organizationId);

    Optional<Designation> findByIdAndOrganizationId(UUID id, UUID organizationId);

    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);

    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);
}
