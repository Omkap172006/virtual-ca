package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.AccountingPeriod;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AccountingPeriodRepository extends JpaRepository<AccountingPeriod, UUID> {
    List<AccountingPeriod> findByOrganizationIdAndFinancialYearIdOrderByPeriodNumberAsc(UUID organizationId, UUID financialYearId);
    List<AccountingPeriod> findByOrganizationIdOrderByStartDateAsc(UUID organizationId);
    Optional<AccountingPeriod> findByOrganizationIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            UUID organizationId, LocalDate date1, LocalDate date2);
    Optional<AccountingPeriod> findByOrganizationIdAndFinancialYearIdAndPeriodNumber(
            UUID organizationId, UUID financialYearId, int periodNumber);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT p FROM AccountingPeriod p WHERE p.organizationId = :organizationId AND p.startDate <= :date AND p.endDate >= :date")
    Optional<AccountingPeriod> findByOrganizationIdAndDateForShare(
            @Param("organizationId") UUID organizationId,
            @Param("date") LocalDate date);

    @Query("SELECT p.financialYearId FROM AccountingPeriod p WHERE p.id = :id AND p.organizationId = :organizationId")
    Optional<UUID> findFinancialYearIdByIdAndOrganizationId(@Param("id") UUID id, @Param("organizationId") UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM AccountingPeriod p WHERE p.id = :id AND p.organizationId = :organizationId")
    Optional<AccountingPeriod> findByIdAndOrganizationIdForUpdate(@Param("id") UUID id, @Param("organizationId") UUID organizationId);
}

