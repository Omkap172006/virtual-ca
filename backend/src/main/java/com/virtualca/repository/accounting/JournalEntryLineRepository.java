package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.JournalEntryLine;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface JournalEntryLineRepository
        extends JpaRepository<JournalEntryLine, UUID>, JpaSpecificationExecutor<JournalEntryLine> {
    List<JournalEntryLine> findByJournalEntryIdOrderByLineNumberAsc(UUID journalEntryId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT l FROM JournalEntryLine l JOIN l.journalEntry j WHERE l.id = :id AND j.organizationId = :orgId")
    Optional<JournalEntryLine> findByIdAndOrganizationIdForUpdate(
            @Param("id") UUID id,
            @Param("orgId") UUID orgId);

    @Query("SELECT j.id FROM JournalEntryLine l JOIN l.journalEntry j WHERE l.id = :id AND j.organizationId = :orgId")
    Optional<UUID> findJournalEntryIdByLineIdAndOrganizationId(
            @Param("id") UUID id,
            @Param("orgId") UUID orgId);

    @Query("SELECT l FROM JournalEntryLine l JOIN FETCH l.journalEntry j " +
           "WHERE j.organizationId = :orgId AND l.accountId = :accountId " +
           "AND j.status = 'POSTED' AND j.reversalOfEntryId IS NULL AND j.reversedByEntryId IS NULL " +
           "ORDER BY j.entryDate DESC, j.createdAt DESC, l.lineNumber ASC")
    List<JournalEntryLine> findEligiblePostedBankLines(
            @Param("orgId") UUID orgId,
            @Param("accountId") UUID accountId);

    @Query("SELECT l FROM JournalEntryLine l JOIN FETCH l.journalEntry j " +
           "WHERE j.organizationId = :orgId AND l.accountId = :accountId " +
           "AND j.status = 'POSTED' AND j.reversalOfEntryId IS NULL AND j.reversedByEntryId IS NULL " +
           "AND j.entryDate <= :asOfDate " +
           "ORDER BY j.entryDate ASC, j.createdAt ASC, l.lineNumber ASC")
    List<JournalEntryLine> findEligiblePostedBankLinesUpTo(
            @Param("orgId") UUID orgId,
            @Param("accountId") UUID accountId,
            @Param("asOfDate") LocalDate asOfDate);

    @Query("SELECT COALESCE(SUM(l.debitAmount - l.creditAmount), 0) " +
           "FROM JournalEntryLine l JOIN l.journalEntry j " +
           "WHERE j.organizationId = :orgId AND l.accountId = :accountId " +
           "AND j.status IN ('POSTED', 'REVERSED') AND j.entryDate <= :asOfDate")
    java.math.BigDecimal sumPostedNetBalanceForAccountUpTo(
            @Param("orgId") UUID orgId,
            @Param("accountId") UUID accountId,
            @Param("asOfDate") LocalDate asOfDate);

    @Query("SELECT COALESCE(SUM(l.debitAmount), 0), COALESCE(SUM(l.creditAmount), 0) " +
           "FROM JournalEntryLine l JOIN l.journalEntry j " +
           "WHERE j.organizationId = :orgId AND l.accountId = :accountId " +
           "AND j.status IN ('POSTED', 'REVERSED') AND j.entryDate BETWEEN :fromDate AND :toDate")
    List<Object[]> summarizePostedDebitsAndCreditsBetween(
            @Param("orgId") UUID orgId,
            @Param("accountId") UUID accountId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate);

    @Query("SELECT l FROM JournalEntryLine l JOIN l.journalEntry j " +
           "WHERE j.organizationId = :orgId AND l.accountId = :accountId AND j.status IN ('POSTED', 'REVERSED') " +
           "AND j.entryDate BETWEEN :startDate AND :endDate " +
           "ORDER BY j.entryDate ASC, j.createdAt ASC, l.lineNumber ASC")
    List<JournalEntryLine> findPostedLinesForAccountBetween(
            @Param("orgId") UUID orgId,
            @Param("accountId") UUID accountId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Query("SELECT l FROM JournalEntryLine l JOIN l.journalEntry j " +
           "WHERE j.organizationId = :orgId AND l.accountId = :accountId AND j.status IN ('POSTED', 'REVERSED') " +
           "AND j.entryDate <= :endDate " +
           "ORDER BY j.entryDate ASC, j.createdAt ASC, l.lineNumber ASC")
    List<JournalEntryLine> findPostedLinesForAccountUpTo(
            @Param("orgId") UUID orgId,
            @Param("accountId") UUID accountId,
            @Param("endDate") LocalDate endDate);

    @Query("SELECT l FROM JournalEntryLine l JOIN l.journalEntry j " +
           "WHERE j.organizationId = :orgId AND l.accountId = :accountId AND j.status IN ('POSTED', 'REVERSED') " +
           "ORDER BY j.entryDate ASC, j.createdAt ASC, l.lineNumber ASC")
    List<JournalEntryLine> findAllPostedLinesForAccount(
            @Param("orgId") UUID orgId,
            @Param("accountId") UUID accountId);

    default List<JournalEntryLine> findPostedLinesForAccountAndDateRange(
            UUID orgId, UUID accountId, LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null) {
            return findPostedLinesForAccountBetween(orgId, accountId, startDate, endDate);
        } else if (endDate != null) {
            return findPostedLinesForAccountUpTo(orgId, accountId, endDate);
        } else {
            return findAllPostedLinesForAccount(orgId, accountId);
        }
    }

    @Query("SELECT l.accountId, COALESCE(SUM(l.debitAmount), 0), COALESCE(SUM(l.creditAmount), 0) " +
           "FROM JournalEntryLine l JOIN l.journalEntry j " +
           "WHERE j.organizationId = :orgId AND j.status IN ('POSTED', 'REVERSED') " +
           "AND (CAST(:startDate AS date) IS NULL OR j.entryDate >= :startDate) " +
           "AND (CAST(:endDate AS date) IS NULL OR j.entryDate <= :endDate) " +
           "AND (:excludeClosing = false OR NOT EXISTS (" +
           "    SELECT 1 FROM FinancialYear fy " +
           "    WHERE fy.organizationId = :orgId AND fy.closingJournalEntryId = j.id)) " +
           "GROUP BY l.accountId")
    List<Object[]> aggregatePostedByAccount(
            @Param("orgId") UUID orgId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("excludeClosing") boolean excludeClosing);

    @Query("SELECT l.accountId, COALESCE(SUM(l.debitAmount), 0), COALESCE(SUM(l.creditAmount), 0) " +
           "FROM JournalEntryLine l JOIN l.journalEntry j " +
           "WHERE j.organizationId = :orgId AND j.status IN ('POSTED', 'REVERSED') " +
           "AND l.accountId IN :accountIds " +
           "AND (CAST(:endDate AS date) IS NULL OR j.entryDate <= :endDate) " +
           "GROUP BY l.accountId")
    List<Object[]> aggregatePostedByAccountIdsUpTo(
            @Param("orgId") UUID orgId,
            @Param("accountIds") Collection<UUID> accountIds,
            @Param("endDate") LocalDate endDate);

    @Query("SELECT l.costCentreId, l.accountId, COALESCE(SUM(l.debitAmount), 0), COALESCE(SUM(l.creditAmount), 0) " +
           "FROM JournalEntryLine l JOIN l.journalEntry j " +
           "WHERE j.organizationId = :orgId AND j.status IN ('POSTED', 'REVERSED') " +
           "AND (CAST(:startDate AS date) IS NULL OR j.entryDate >= :startDate) " +
           "AND (CAST(:endDate AS date) IS NULL OR j.entryDate <= :endDate) " +
           "AND (:unallocatedOnly = false OR l.costCentreId IS NULL) " +
           "AND (:costCentreId IS NULL OR l.costCentreId = :costCentreId) " +
           "AND (:excludeClosing = false OR NOT EXISTS (" +
           "    SELECT 1 FROM FinancialYear fy " +
           "    WHERE fy.organizationId = :orgId AND fy.closingJournalEntryId = j.id)) " +
           "GROUP BY l.costCentreId, l.accountId")
    List<Object[]> aggregatePostedByCostCentreAndAccount(
            @Param("orgId") UUID orgId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("costCentreId") UUID costCentreId,
            @Param("unallocatedOnly") boolean unallocatedOnly,
            @Param("excludeClosing") boolean excludeClosing);

    @Query("SELECT l.accountId, COALESCE(SUM(l.debitAmount), 0), COALESCE(SUM(l.creditAmount), 0) " +
           "FROM JournalEntryLine l JOIN l.journalEntry j " +
           "WHERE j.organizationId = :orgId AND j.status IN ('POSTED', 'REVERSED') " +
           "AND j.entryDate BETWEEN :startDate AND :endDate " +
           "AND (:excludedEntryId IS NULL OR j.id <> :excludedEntryId) " +
           "GROUP BY l.accountId")
    List<Object[]> summarizePostedDebitsAndCreditsByAccountBetweenExcluding(
            @Param("orgId") UUID orgId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("excludedEntryId") UUID excludedEntryId);

    @Query("SELECT l.accountId, COALESCE(SUM(l.debitAmount), 0), COALESCE(SUM(l.creditAmount), 0) " +
           "FROM JournalEntryLine l JOIN l.journalEntry j " +
           "WHERE j.organizationId = :orgId AND j.status IN ('POSTED', 'REVERSED') " +
           "AND j.entryDate BETWEEN :startDate AND :endDate " +
           "GROUP BY l.accountId")
    List<Object[]> summarizePostedDebitsAndCreditsByAccountBetween(
            @Param("orgId") UUID orgId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Query("SELECT l.accountId, COALESCE(SUM(l.creditAmount - l.debitAmount), 0) " +
           "FROM JournalEntryLine l JOIN l.journalEntry j " +
           "WHERE j.organizationId = :orgId AND j.status IN ('POSTED', 'REVERSED') " +
           "AND (CAST(:startDate AS date) IS NULL OR j.entryDate >= :startDate) " +
           "AND (CAST(:endDate AS date) IS NULL OR j.entryDate <= :endDate) " +
           "AND l.accountId NOT IN :cashAccountIds " +
           "AND EXISTS (" +
           "    SELECT 1 FROM JournalEntryLine cl " +
           "    WHERE cl.journalEntry.id = j.id AND cl.accountId IN :cashAccountIds) " +
           "GROUP BY l.accountId")
    List<Object[]> aggregateCashFlowContraByAccount(
            @Param("orgId") UUID orgId,
            @Param("cashAccountIds") Collection<UUID> cashAccountIds,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);

    @Query("SELECT l.accountId, COALESCE(SUM(l.debitAmount - l.creditAmount), 0) " +
           "FROM JournalEntryLine l JOIN l.journalEntry j " +
           "WHERE j.organizationId = :orgId AND l.accountId IN :accountIds AND j.status IN ('POSTED', 'REVERSED') " +
           "GROUP BY l.accountId")
    List<Object[]> sumPostedNetBalancesByAccountIds(
            @Param("orgId") UUID orgId,
            @Param("accountIds") Collection<UUID> accountIds);
}
