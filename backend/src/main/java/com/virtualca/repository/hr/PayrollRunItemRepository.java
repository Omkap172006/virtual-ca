package com.virtualca.repository.hr;

import com.virtualca.model.hr.PayrollRunItem;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PayrollRunItemRepository extends JpaRepository<PayrollRunItem, UUID> {

    List<PayrollRunItem> findByOrganizationIdAndPayrollRunIdOrderByEmployeeCodeSnapshotAsc(
            UUID organizationId, UUID payrollRunId);

    Page<PayrollRunItem> findByOrganizationIdAndPayrollRunIdOrderByEmployeeCodeSnapshotAsc(
            UUID organizationId, UUID payrollRunId, Pageable pageable);

    List<PayrollRunItem> findByOrganizationIdAndEmployeeIdOrderByCreatedAtDesc(
            UUID organizationId, UUID employeeId);

    Optional<PayrollRunItem> findByOrganizationIdAndPayrollRunIdAndEmployeeId(
            UUID organizationId, UUID payrollRunId, UUID employeeId);

    Optional<PayrollRunItem> findByIdAndOrganizationIdAndPayrollRunId(
            UUID id, UUID organizationId, UUID payrollRunId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM PayrollRunItem i WHERE i.id = :id AND i.organizationId = :orgId AND i.payrollRunId = :runId")
    Optional<PayrollRunItem> findByIdAndOrganizationIdAndPayrollRunIdForUpdate(
            @Param("id") UUID id, @Param("orgId") UUID organizationId, @Param("runId") UUID payrollRunId);

    void deleteByOrganizationIdAndPayrollRunId(UUID organizationId, UUID payrollRunId);
}
