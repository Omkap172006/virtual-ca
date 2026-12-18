package com.virtualca.repository.hr;

import com.virtualca.model.hr.LeaveType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeaveTypeRepository extends JpaRepository<LeaveType, UUID> {

    List<LeaveType> findByOrganizationIdOrderByCodeAsc(UUID organizationId);

    List<LeaveType> findByOrganizationIdAndActiveTrueOrderByCodeAsc(UUID organizationId);

    Optional<LeaveType> findByIdAndOrganizationId(UUID id, UUID organizationId);

    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);

    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);
}
