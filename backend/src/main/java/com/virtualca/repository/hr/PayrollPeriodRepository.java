package com.virtualca.repository.hr;

import com.virtualca.model.hr.PayrollPeriod;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PayrollPeriodRepository extends JpaRepository<PayrollPeriod, UUID> {

    List<PayrollPeriod> findByOrganizationIdOrderByPeriodStartDesc(UUID organizationId);

    Optional<PayrollPeriod> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PayrollPeriod p WHERE p.id = :id AND p.organizationId = :orgId")
    Optional<PayrollPeriod> findByIdAndOrganizationIdForUpdate(@Param("id") UUID id, @Param("orgId") UUID orgId);

    boolean existsByOrganizationIdAndPayrollYearAndPayrollMonth(UUID organizationId, int payrollYear, int payrollMonth);
}
