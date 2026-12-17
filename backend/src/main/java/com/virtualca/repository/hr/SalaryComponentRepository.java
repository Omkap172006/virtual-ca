package com.virtualca.repository.hr;

import com.virtualca.model.hr.SalaryComponent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SalaryComponentRepository extends JpaRepository<SalaryComponent, UUID> {

    List<SalaryComponent> findByOrganizationIdOrderByCodeAsc(UUID organizationId);

    List<SalaryComponent> findByOrganizationIdAndActiveTrueOrderByCodeAsc(UUID organizationId);

    Optional<SalaryComponent> findByIdAndOrganizationId(UUID id, UUID organizationId);

    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);

    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);
}
