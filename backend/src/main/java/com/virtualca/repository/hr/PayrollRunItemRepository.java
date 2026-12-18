package com.virtualca.repository.hr;

import com.virtualca.model.hr.PayrollRunItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PayrollRunItemRepository extends JpaRepository<PayrollRunItem, UUID> {

    List<PayrollRunItem> findByOrganizationIdAndPayrollRunIdOrderByEmployeeCodeSnapshotAsc(
            UUID organizationId, UUID payrollRunId);

    Optional<PayrollRunItem> findByIdAndOrganizationIdAndPayrollRunId(
            UUID id, UUID organizationId, UUID payrollRunId);

    void deleteByOrganizationIdAndPayrollRunId(UUID organizationId, UUID payrollRunId);
}
