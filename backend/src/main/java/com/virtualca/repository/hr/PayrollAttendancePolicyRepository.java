package com.virtualca.repository.hr;

import com.virtualca.model.hr.PayrollAttendancePolicy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PayrollAttendancePolicyRepository extends JpaRepository<PayrollAttendancePolicy, UUID> {
    Optional<PayrollAttendancePolicy> findByOrganizationId(UUID organizationId);
}
