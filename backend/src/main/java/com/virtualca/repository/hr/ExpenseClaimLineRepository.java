package com.virtualca.repository.hr;

import com.virtualca.model.hr.ExpenseClaimLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ExpenseClaimLineRepository extends JpaRepository<ExpenseClaimLine, UUID> {

    List<ExpenseClaimLine> findByOrganizationIdAndExpenseClaimIdOrderByDisplayOrderAsc(
            UUID organizationId, UUID expenseClaimId);

    List<ExpenseClaimLine> findByOrganizationIdAndExpenseClaimIdInOrderByExpenseClaimIdAscDisplayOrderAsc(
            UUID organizationId, Collection<UUID> expenseClaimIds);

    void deleteByOrganizationIdAndExpenseClaimId(UUID organizationId, UUID expenseClaimId);

    boolean existsByOrganizationIdAndExpenseCategoryId(UUID organizationId, UUID expenseCategoryId);

    @Query("""
            SELECT COALESCE(SUM(l.amount), 0)
            FROM ExpenseClaimLine l
            JOIN ExpenseClaim c ON c.id = l.expenseClaimId AND c.organizationId = l.organizationId
            WHERE l.organizationId = :orgId
              AND c.employeeId = :empId
              AND l.expenseCategoryId = :catId
              AND l.expenseDate >= :monthStart
              AND l.expenseDate <= :monthEnd
              AND c.id <> :excludeClaimId
              AND c.status NOT IN (com.virtualca.model.hr.ExpenseClaimStatus.REJECTED, com.virtualca.model.hr.ExpenseClaimStatus.CANCELLED)
            """)
    BigDecimal sumEmployeeCategorySpendInPeriodExcludingClaim(
            @Param("orgId") UUID orgId,
            @Param("empId") UUID employeeId,
            @Param("catId") UUID categoryId,
            @Param("monthStart") LocalDate monthStart,
            @Param("monthEnd") LocalDate monthEnd,
            @Param("excludeClaimId") UUID excludeClaimId);
}
