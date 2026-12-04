package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.AccountingPeriod;
import org.springframework.data.jpa.repository.JpaRepository;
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
}

