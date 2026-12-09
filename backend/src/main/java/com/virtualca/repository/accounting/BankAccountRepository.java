package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.BankAccount;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface BankAccountRepository extends JpaRepository<BankAccount, UUID> {

    List<BankAccount> findByOrganizationIdOrderByIsDefaultDescBankNameAsc(UUID organizationId);

    Optional<BankAccount> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM BankAccount b WHERE b.id = :id AND b.organizationId = :orgId")
    Optional<BankAccount> findByIdAndOrganizationIdForUpdate(@Param("id") UUID id, @Param("orgId") UUID orgId);

    boolean existsByOrganizationIdAndLedgerAccountId(UUID organizationId, UUID ledgerAccountId);

    boolean existsByOrganizationIdAndLedgerAccountIdAndIdNot(UUID organizationId, UUID ledgerAccountId, UUID id);

    @Modifying
    @Query("UPDATE BankAccount b SET b.isDefault = false WHERE b.organizationId = :orgId AND b.isDefault = true")
    int clearDefaultForOrganization(@Param("orgId") UUID organizationId);
}
