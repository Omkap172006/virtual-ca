package com.virtualca.repository.hr;

import com.virtualca.model.hr.PayrollRun;
import com.virtualca.model.hr.PayrollRunStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PayrollRunRepository extends JpaRepository<PayrollRun, UUID> {

    List<PayrollRun> findByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);

    Optional<PayrollRun> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM PayrollRun r WHERE r.id = :id AND r.organizationId = :orgId")
    Optional<PayrollRun> findByIdAndOrganizationIdForUpdate(@Param("id") UUID id, @Param("orgId") UUID orgId);

    boolean existsByOrganizationIdAndPayrollPeriodIdAndStatusNot(
            UUID organizationId, UUID payrollPeriodId, PayrollRunStatus excludedStatus);

    @Query("SELECT COALESCE(MAX(r.runNumber), 0) FROM PayrollRun r WHERE r.organizationId = :orgId AND r.payrollPeriodId = :periodId")
    int findMaxRunNumber(@Param("orgId") UUID orgId, @Param("periodId") UUID periodId);
}
