package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.BankStatementTransaction;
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
import java.util.Set;
import java.util.UUID;

@Repository
public interface BankStatementTransactionRepository
        extends JpaRepository<BankStatementTransaction, UUID>, JpaSpecificationExecutor<BankStatementTransaction> {

    Optional<BankStatementTransaction> findByIdAndOrganizationId(UUID id, UUID organizationId);

    List<BankStatementTransaction> findByOrganizationIdAndBankAccountIdAndTransactionDateLessThanEqualOrderByTransactionDateAscRowNumberAsc(
            UUID organizationId, UUID bankAccountId, LocalDate asOfDate);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM BankStatementTransaction t WHERE t.id = :id AND t.organizationId = :orgId")
    Optional<BankStatementTransaction> findByIdAndOrganizationIdForUpdate(
            @Param("id") UUID id,
            @Param("orgId") UUID orgId);

    @Query("""
            SELECT t.status, COUNT(t), COALESCE(SUM(t.amount), 0), COALESCE(SUM(t.matchedAmount), 0)
            FROM BankStatementTransaction t
            WHERE t.organizationId = :orgId AND t.bankAccountId = :bankAccountId
            GROUP BY t.status
            """)
    List<Object[]> summarizeByStatusForAccount(
            @Param("orgId") UUID orgId,
            @Param("bankAccountId") UUID bankAccountId);

    @Query("""
            SELECT COUNT(t),
                   COALESCE(SUM(CASE WHEN t.direction = 'CREDIT' THEN t.amount ELSE 0 END), 0),
                   COALESCE(SUM(CASE WHEN t.direction = 'DEBIT' THEN t.amount ELSE 0 END), 0),
                   COALESCE(SUM(t.matchedAmount), 0)
            FROM BankStatementTransaction t
            WHERE t.organizationId = :orgId
              AND t.bankAccountId = :bankAccountId
              AND t.status <> 'IGNORED'
              AND t.transactionDate BETWEEN :fromDate AND :toDate
            """)
    List<Object[]> summarizeActivityBetween(
            @Param("orgId") UUID orgId,
            @Param("bankAccountId") UUID bankAccountId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate);

    @Query("""
            SELECT t.dedupHash FROM BankStatementTransaction t
            WHERE t.organizationId = :orgId
              AND t.bankAccountId = :bankAccountId
              AND t.dedupHash IN :hashes
            """)
    Set<String> findExistingHashes(
            @Param("orgId") UUID organizationId,
            @Param("bankAccountId") UUID bankAccountId,
            @Param("hashes") Collection<String> hashes);
}
