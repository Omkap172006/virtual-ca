package com.virtualca.repository.hr;

import com.virtualca.model.hr.PayrollAttendanceSnapshot;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PayrollAttendanceSnapshotRepository extends JpaRepository<PayrollAttendanceSnapshot, UUID> {

    List<PayrollAttendanceSnapshot> findByOrganizationIdAndPayrollRunIdOrderByCreatedAtAsc(
            UUID organizationId, UUID payrollRunId);

    Optional<PayrollAttendanceSnapshot> findByOrganizationIdAndPayrollRunIdAndEmployeeId(
            UUID organizationId, UUID payrollRunId, UUID employeeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM PayrollAttendanceSnapshot s WHERE s.organizationId = :orgId AND s.payrollRunId = :runId AND s.employeeId = :empId")
    Optional<PayrollAttendanceSnapshot> findByOrgRunEmployeeForUpdate(
            @Param("orgId") UUID orgId,
            @Param("runId") UUID runId,
            @Param("empId") UUID empId);
}
