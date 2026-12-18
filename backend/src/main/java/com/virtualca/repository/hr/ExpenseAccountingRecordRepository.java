package com.virtualca.repository.hr;

import com.virtualca.model.hr.ExpenseAccountingRecord;
import com.virtualca.model.hr.ExpenseAccountingStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExpenseAccountingRecordRepository extends JpaRepository<ExpenseAccountingRecord, UUID> {

    Optional<ExpenseAccountingRecord> findByOrganizationIdAndExpenseClaimId(UUID organizationId, UUID expenseClaimId);

    List<ExpenseAccountingRecord> findByOrganizationIdAndExpenseClaimIdIn(UUID organizationId, Collection<UUID> expenseClaimIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM ExpenseAccountingRecord r WHERE r.organizationId = :orgId AND r.expenseClaimId = :claimId")
    Optional<ExpenseAccountingRecord> findByOrganizationIdAndExpenseClaimIdForUpdate(
            @Param("orgId") UUID organizationId, @Param("claimId") UUID expenseClaimId);

    boolean existsByOrganizationIdAndExpenseClaimId(UUID organizationId, UUID expenseClaimId);

    boolean existsByOrganizationIdAndJournalEntryIdAndAccountingStatus(
            UUID organizationId, UUID journalEntryId, ExpenseAccountingStatus accountingStatus);

    List<ExpenseAccountingRecord> findByOrganizationIdOrderByPostingDateDescCreatedAtDesc(UUID organizationId);
}
