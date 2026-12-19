package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.FinancialYearClosing;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface FinancialYearClosingRepository extends JpaRepository<FinancialYearClosing, UUID> {
    Optional<FinancialYearClosing> findByOrganizationIdAndFinancialYearId(UUID organizationId, UUID financialYearId);
    boolean existsByOrganizationIdAndClosingJournalEntryId(UUID organizationId, UUID closingJournalEntryId);
}
