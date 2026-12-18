package com.virtualca.repository.hr;

import com.virtualca.model.hr.ExpenseReimbursementAllocation;
import com.virtualca.model.hr.ExpenseReimbursementStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExpenseReimbursementAllocationRepository extends JpaRepository<ExpenseReimbursementAllocation, UUID> {

    List<ExpenseReimbursementAllocation> findByOrganizationIdAndExpenseClaimIdOrderByPaymentDateDescCreatedAtDesc(
            UUID organizationId, UUID expenseClaimId);

    List<ExpenseReimbursementAllocation> findByOrganizationIdOrderByPaymentDateDescCreatedAtDesc(UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM ExpenseReimbursementAllocation a WHERE a.id = :id AND a.organizationId = :orgId")
    Optional<ExpenseReimbursementAllocation> findByIdAndOrganizationIdForUpdate(
            @Param("id") UUID id, @Param("orgId") UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT a FROM ExpenseReimbursementAllocation a
            WHERE a.organizationId = :orgId
              AND a.paymentVoucherId = :voucherId
              AND a.status = :status
            """)
    Optional<ExpenseReimbursementAllocation> findByOrganizationIdAndPaymentVoucherIdAndStatusForUpdate(
            @Param("orgId") UUID organizationId,
            @Param("voucherId") UUID paymentVoucherId,
            @Param("status") ExpenseReimbursementStatus status);

    boolean existsByOrganizationIdAndExpenseClaimIdAndStatus(
            UUID organizationId, UUID expenseClaimId, ExpenseReimbursementStatus status);

    @Query("""
            SELECT COALESCE(SUM(a.paymentAmount), 0)
            FROM ExpenseReimbursementAllocation a
            WHERE a.organizationId = :orgId
              AND a.expenseClaimId = :claimId
              AND a.status = com.virtualca.model.hr.ExpenseReimbursementStatus.POSTED
            """)
    BigDecimal sumEffectivePaidByClaim(@Param("orgId") UUID organizationId, @Param("claimId") UUID claimId);

    @Query("""
            SELECT a.expenseClaimId, COALESCE(SUM(a.paymentAmount), 0)
            FROM ExpenseReimbursementAllocation a
            WHERE a.organizationId = :orgId
              AND a.expenseClaimId IN :claimIds
              AND a.status = com.virtualca.model.hr.ExpenseReimbursementStatus.POSTED
            GROUP BY a.expenseClaimId
            """)
    List<Object[]> sumEffectivePaidByClaimIds(@Param("orgId") UUID organizationId, @Param("claimIds") Collection<UUID> claimIds);
}
