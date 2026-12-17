package com.virtualca.repository.hr;

import com.virtualca.model.hr.SalaryStructure;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SalaryStructureRepository extends JpaRepository<SalaryStructure, UUID> {

    List<SalaryStructure> findByOrganizationIdOrderByCodeAsc(UUID organizationId);

    List<SalaryStructure> findByOrganizationIdAndActiveTrueOrderByCodeAsc(UUID organizationId);

    Optional<SalaryStructure> findByIdAndOrganizationId(UUID id, UUID organizationId);

    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);

    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);
}
