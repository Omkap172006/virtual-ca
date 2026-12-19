package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.FinancialYear;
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
public interface FinancialYearRepository extends JpaRepository<FinancialYear, UUID> {
    List<FinancialYear> findByOrganizationIdOrderByStartDateDesc(UUID organizationId);
    Optional<FinancialYear> findByOrganizationIdAndName(UUID organizationId, String name);
    Optional<FinancialYear> findByOrganizationIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
            UUID organizationId, LocalDate date1, LocalDate date2);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT f FROM FinancialYear f WHERE f.organizationId = :organizationId AND f.startDate <= :date AND f.endDate >= :date")
    Optional<FinancialYear> findByOrganizationIdAndDateForShare(
            @Param("organizationId") UUID organizationId,
            @Param("date") LocalDate date);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT f FROM FinancialYear f WHERE f.id = :id AND f.organizationId = :organizationId")
    Optional<FinancialYear> findByIdAndOrganizationIdForUpdate(@Param("id") UUID id, @Param("organizationId") UUID organizationId);
}

