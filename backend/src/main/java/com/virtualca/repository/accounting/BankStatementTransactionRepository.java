package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.BankStatementTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
public interface BankStatementTransactionRepository
        extends JpaRepository<BankStatementTransaction, UUID>, JpaSpecificationExecutor<BankStatementTransaction> {

    Optional<BankStatementTransaction> findByIdAndOrganizationId(UUID id, UUID organizationId);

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
