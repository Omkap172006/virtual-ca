package com.virtualca.repository.hr;

import com.virtualca.model.hr.PayrollAccountingRecord;
import com.virtualca.model.hr.PayrollAccountingStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PayrollAccountingRecordRepository extends JpaRepository<PayrollAccountingRecord, UUID> {

    Optional<PayrollAccountingRecord> findByOrganizationIdAndPayrollRunId(UUID organizationId, UUID payrollRunId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM PayrollAccountingRecord r WHERE r.organizationId = :orgId AND r.payrollRunId = :runId")
    Optional<PayrollAccountingRecord> findByOrganizationIdAndPayrollRunIdForUpdate(
            @Param("orgId") UUID organizationId, @Param("runId") UUID payrollRunId);

    List<PayrollAccountingRecord> findByOrganizationIdOrderByPostedAtDesc(UUID organizationId);

    boolean existsByOrganizationIdAndJournalEntryIdAndPostingStatus(
            UUID organizationId, UUID journalEntryId, PayrollAccountingStatus postingStatus);
}
