package com.virtualca.repository.hr;

import com.virtualca.model.hr.PayrollPaymentAllocation;
import com.virtualca.model.hr.PayrollPaymentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PayrollPaymentAllocationRepository extends JpaRepository<PayrollPaymentAllocation, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM PayrollPaymentAllocation a WHERE a.id = :id AND a.organizationId = :orgId")
    Optional<PayrollPaymentAllocation> findByIdAndOrganizationIdForUpdate(
            @Param("id") UUID id, @Param("orgId") UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM PayrollPaymentAllocation a WHERE a.organizationId = :orgId AND a.paymentVoucherId = :voucherId AND a.status = :status")
    Optional<PayrollPaymentAllocation> findByOrganizationIdAndPaymentVoucherIdAndStatusForUpdate(
            @Param("orgId") UUID organizationId, @Param("voucherId") UUID voucherId, @Param("status") PayrollPaymentStatus status);

    @Query("SELECT COALESCE(SUM(a.paymentAmount), 0) FROM PayrollPaymentAllocation a " +
           "WHERE a.organizationId = :orgId AND a.payrollRunItemId = :itemId AND a.status = com.virtualca.model.hr.PayrollPaymentStatus.POSTED")
    BigDecimal sumEffectivePaidByItem(@Param("orgId") UUID organizationId, @Param("itemId") UUID payrollRunItemId);

    List<PayrollPaymentAllocation> findByOrganizationIdAndPayrollRunIdOrderByPaymentDateDescCreatedAtDesc(
            UUID organizationId, UUID payrollRunId);

    List<PayrollPaymentAllocation> findByOrganizationIdAndEmployeeIdOrderByPaymentDateDescCreatedAtDesc(
            UUID organizationId, UUID employeeId);

    boolean existsByOrganizationIdAndPayrollRunIdAndStatus(
            UUID organizationId, UUID payrollRunId, PayrollPaymentStatus status);
}
