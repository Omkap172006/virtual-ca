package com.virtualca.repository.hr;

import com.virtualca.model.hr.ExpenseClaim;
import com.virtualca.model.hr.ExpenseClaimStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExpenseClaimRepository extends JpaRepository<ExpenseClaim, UUID> {

    Optional<ExpenseClaim> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM ExpenseClaim c WHERE c.id = :id AND c.organizationId = :orgId")
    Optional<ExpenseClaim> findByIdAndOrganizationIdForUpdate(@Param("id") UUID id, @Param("orgId") UUID organizationId);

    List<ExpenseClaim> findByOrganizationIdAndEmployeeIdOrderByClaimDateDescCreatedAtDesc(
            UUID organizationId, UUID employeeId);

    @Query("""
            SELECT c FROM ExpenseClaim c
            WHERE c.organizationId = :orgId
              AND (:employeeId IS NULL OR c.employeeId = :employeeId)
              AND (:status IS NULL OR c.status = :status)
              AND (:fromDate IS NULL OR c.claimDate >= :fromDate)
              AND (:toDate IS NULL OR c.claimDate <= :toDate)
            ORDER BY c.claimDate DESC, c.createdAt DESC
            """)
    Page<ExpenseClaim> searchClaims(
            @Param("orgId") UUID orgId,
            @Param("employeeId") UUID employeeId,
            @Param("status") ExpenseClaimStatus status,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            Pageable pageable);

    long countByOrganizationId(UUID organizationId);
}
