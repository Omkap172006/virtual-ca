package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.ChartOfAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ChartOfAccountRepository extends JpaRepository<ChartOfAccount, UUID> {
    List<ChartOfAccount> findByOrganizationIdOrderByAccountCodeAsc(UUID organizationId);
    List<ChartOfAccount> findByOrganizationIdAndIsActiveTrueOrderByAccountCodeAsc(UUID organizationId);
    List<ChartOfAccount> findByOrganizationIdAndAccountTypeOrderByAccountCodeAsc(UUID organizationId, AccountType accountType);
    Optional<ChartOfAccount> findByOrganizationIdAndAccountCode(UUID organizationId, String accountCode);
    boolean existsByOrganizationIdAndAccountCode(UUID organizationId, String accountCode);
    boolean existsByOrganizationId(UUID organizationId);
    boolean existsByParentAccountId(UUID parentAccountId);
    List<ChartOfAccount> findByOrganizationIdAndParentAccountId(UUID organizationId, UUID parentAccountId);

    @Query("SELECT COUNT(j) FROM JournalEntryLine j WHERE j.accountId = :accountId")
    long countJournalLinesUsingAccount(@Param("accountId") UUID accountId);
}

