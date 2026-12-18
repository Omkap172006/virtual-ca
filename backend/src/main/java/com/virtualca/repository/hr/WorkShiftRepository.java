package com.virtualca.repository.hr;

import com.virtualca.model.hr.WorkShift;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WorkShiftRepository extends JpaRepository<WorkShift, UUID> {

    List<WorkShift> findByOrganizationIdOrderByCodeAsc(UUID organizationId);

    List<WorkShift> findByOrganizationIdAndActiveTrueOrderByCodeAsc(UUID organizationId);

    Optional<WorkShift> findByIdAndOrganizationId(UUID id, UUID organizationId);

    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);

    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);
}
