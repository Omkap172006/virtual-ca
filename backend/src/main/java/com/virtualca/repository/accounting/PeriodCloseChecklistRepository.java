package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.PeriodCloseChecklist;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface PeriodCloseChecklistRepository extends JpaRepository<PeriodCloseChecklist, UUID> {

    Optional<PeriodCloseChecklist> findByIdAndOrganizationId(UUID id, UUID organizationId);

    Optional<PeriodCloseChecklist> findByOrganizationIdAndAccountingPeriodId(UUID organizationId, UUID accountingPeriodId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM PeriodCloseChecklist c WHERE c.organizationId = :orgId AND c.accountingPeriodId = :periodId")
    Optional<PeriodCloseChecklist> findByOrgAndPeriodForUpdate(@Param("orgId") UUID orgId, @Param("periodId") UUID periodId);
}
