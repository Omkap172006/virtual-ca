package com.virtualca.repository.hr;

import com.virtualca.model.hr.SalaryStructureLine;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface SalaryStructureLineRepository extends JpaRepository<SalaryStructureLine, UUID> {

    List<SalaryStructureLine> findByOrganizationIdAndSalaryStructureIdOrderByDisplayOrderAsc(
            UUID organizationId, UUID salaryStructureId);

    void deleteByOrganizationIdAndSalaryStructureId(UUID organizationId, UUID salaryStructureId);
}
