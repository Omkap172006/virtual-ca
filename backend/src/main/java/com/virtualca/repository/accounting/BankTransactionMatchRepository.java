package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.BankMatchStatus;
import com.virtualca.model.accounting.BankTransactionMatch;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface BankTransactionMatchRepository extends JpaRepository<BankTransactionMatch, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM BankTransactionMatch m WHERE m.id = :id AND m.organizationId = :orgId")
    Optional<BankTransactionMatch> findByIdAndOrganizationIdForUpdate(
            @Param("id") UUID id,
            @Param("orgId") UUID orgId);

    Optional<BankTransactionMatch> findByIdAndOrganizationId(UUID id, UUID organizationId);

    List<BankTransactionMatch> findByOrganizationIdAndBankStatementTransactionIdOrderByCreatedAtDesc(
            UUID organizationId, UUID bankStatementTransactionId);

    Page<BankTransactionMatch> findByOrganizationIdAndBankAccountIdOrderByCreatedAtDesc(
            UUID organizationId, UUID bankAccountId, Pageable pageable);

    Page<BankTransactionMatch> findByOrganizationIdAndBankAccountIdAndStatusOrderByCreatedAtDesc(
            UUID organizationId, UUID bankAccountId, BankMatchStatus status, Pageable pageable);

    @Query("SELECT COALESCE(SUM(m.matchedAmount), 0) FROM BankTransactionMatch m " +
           "WHERE m.organizationId = :orgId AND m.bankStatementTransactionId = :txId AND m.status = 'ACTIVE'")
    BigDecimal sumActiveMatchedForTransaction(@Param("orgId") UUID orgId, @Param("txId") UUID txId);

    @Query("SELECT COALESCE(SUM(m.matchedAmount), 0) FROM BankTransactionMatch m " +
           "WHERE m.organizationId = :orgId AND m.journalEntryLineId = :lineId AND m.status = 'ACTIVE'")
    BigDecimal sumActiveMatchedForJournalLine(@Param("orgId") UUID orgId, @Param("lineId") UUID lineId);

    @Query("SELECT m.journalEntryLineId, COALESCE(SUM(m.matchedAmount), 0) FROM BankTransactionMatch m " +
           "WHERE m.organizationId = :orgId AND m.journalEntryLineId IN :lineIds AND m.status = 'ACTIVE' " +
           "GROUP BY m.journalEntryLineId")
    List<Object[]> sumActiveMatchedByJournalLineIds(
            @Param("orgId") UUID orgId,
            @Param("lineIds") Collection<UUID> lineIds);

    @Query("SELECT COALESCE(SUM(m.matchedAmount), 0) FROM BankTransactionMatch m " +
           "WHERE m.organizationId = :orgId AND m.bankAccountId = :accountId AND m.status = 'ACTIVE'")
    BigDecimal sumActiveMatchedForAccount(@Param("orgId") UUID orgId, @Param("accountId") UUID accountId);

    boolean existsByOrganizationIdAndJournalEntryIdAndStatus(
            UUID organizationId, UUID journalEntryId, BankMatchStatus status);

    List<BankTransactionMatch> findByOrganizationIdAndBankAccountIdAndStatus(
            UUID organizationId, UUID bankAccountId, BankMatchStatus status);
}
