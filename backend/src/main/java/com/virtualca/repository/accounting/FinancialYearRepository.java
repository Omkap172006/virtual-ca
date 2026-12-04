package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.FinancialYear;
import org.springframework.data.jpa.repository.JpaRepository;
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
}

