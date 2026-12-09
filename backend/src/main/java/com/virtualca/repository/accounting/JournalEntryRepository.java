package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.JournalEntry;
import com.virtualca.model.accounting.JournalEntryStatus;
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
public interface JournalEntryRepository extends JpaRepository<JournalEntry, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT j FROM JournalEntry j WHERE j.id = :id AND j.organizationId = :orgId")
    Optional<JournalEntry> findByIdAndOrganizationIdForUpdate(
            @Param("id") UUID id,
            @Param("orgId") UUID orgId);
    List<JournalEntry> findByOrganizationIdOrderByEntryDateDescCreatedAtDesc(UUID organizationId);
    List<JournalEntry> findByOrganizationIdAndStatusOrderByEntryDateDescCreatedAtDesc(UUID organizationId, JournalEntryStatus status);
    List<JournalEntry> findByOrganizationIdAndEntryDateBetweenOrderByEntryDateAscCreatedAtAsc(
            UUID organizationId, LocalDate startDate, LocalDate endDate);
    Optional<JournalEntry> findByOrganizationIdAndEntryNumber(UUID organizationId, String entryNumber);
    boolean existsByOrganizationIdAndEntryNumber(UUID organizationId, String entryNumber);

    List<JournalEntry> findByOrganizationIdAndStatusInAndEntryDateBetweenOrderByEntryDateAscCreatedAtAsc(
            UUID organizationId, List<JournalEntryStatus> statuses, LocalDate startDate, LocalDate endDate);

    List<JournalEntry> findByOrganizationIdAndStatusInAndEntryDateLessThanEqualOrderByEntryDateAscCreatedAtAsc(
            UUID organizationId, List<JournalEntryStatus> statuses, LocalDate endDate);

    List<JournalEntry> findByOrganizationIdAndStatusInAndEntryDateGreaterThanEqualOrderByEntryDateAscCreatedAtAsc(
            UUID organizationId, List<JournalEntryStatus> statuses, LocalDate startDate);

    List<JournalEntry> findByOrganizationIdAndStatusInOrderByEntryDateAscCreatedAtAsc(
            UUID organizationId, List<JournalEntryStatus> statuses);

    List<JournalEntry> findByOrganizationIdAndStatusAndEntryDateBetweenOrderByEntryDateAscCreatedAtAsc(
            UUID organizationId, JournalEntryStatus status, LocalDate startDate, LocalDate endDate);

    List<JournalEntry> findByOrganizationIdAndStatusAndEntryDateLessThanEqualOrderByEntryDateAscCreatedAtAsc(
            UUID organizationId, JournalEntryStatus status, LocalDate endDate);

    List<JournalEntry> findByOrganizationIdAndStatusAndEntryDateGreaterThanEqualOrderByEntryDateAscCreatedAtAsc(
            UUID organizationId, JournalEntryStatus status, LocalDate startDate);

    List<JournalEntry> findByOrganizationIdAndStatusOrderByEntryDateAscCreatedAtAsc(
            UUID organizationId, JournalEntryStatus status);

    default List<JournalEntry> findPostedEntriesForPeriod(UUID orgId, LocalDate startDate, LocalDate endDate) {
        List<JournalEntryStatus> activeStatuses = List.of(JournalEntryStatus.POSTED, JournalEntryStatus.REVERSED);
        if (startDate != null && endDate != null) {
            return findByOrganizationIdAndStatusInAndEntryDateBetweenOrderByEntryDateAscCreatedAtAsc(
                    orgId, activeStatuses, startDate, endDate);
        } else if (endDate != null) {
            return findByOrganizationIdAndStatusInAndEntryDateLessThanEqualOrderByEntryDateAscCreatedAtAsc(
                    orgId, activeStatuses, endDate);
        } else if (startDate != null) {
            return findByOrganizationIdAndStatusInAndEntryDateGreaterThanEqualOrderByEntryDateAscCreatedAtAsc(
                    orgId, activeStatuses, startDate);
        } else {
            return findByOrganizationIdAndStatusInOrderByEntryDateAscCreatedAtAsc(
                    orgId, activeStatuses);
        }
    }
}
