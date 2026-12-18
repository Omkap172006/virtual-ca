package com.virtualca.repository.hr;

import com.virtualca.model.hr.ExpenseCategory;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExpenseCategoryRepository extends JpaRepository<ExpenseCategory, UUID> {

    List<ExpenseCategory> findByOrganizationIdOrderByCodeAsc(UUID organizationId);

    List<ExpenseCategory> findByOrganizationIdAndActiveTrueOrderByCodeAsc(UUID organizationId);

    Optional<ExpenseCategory> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM ExpenseCategory c WHERE c.id = :id AND c.organizationId = :orgId")
    Optional<ExpenseCategory> findByIdAndOrganizationIdForUpdate(@Param("id") UUID id, @Param("orgId") UUID organizationId);

    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);

    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);
}
