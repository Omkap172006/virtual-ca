package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.BankReconciliation;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface BankReconciliationRepository extends JpaRepository<BankReconciliation, UUID> {

    Optional<BankReconciliation> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM BankReconciliation r WHERE r.id = :id AND r.organizationId = :orgId")
    Optional<BankReconciliation> findByIdAndOrganizationIdForUpdate(
            @Param("id") UUID id,
            @Param("orgId") UUID orgId);

    Page<BankReconciliation> findByOrganizationIdAndBankAccountIdOrderByAsOfDateDescCreatedAtDesc(
            UUID organizationId, UUID bankAccountId, Pageable pageable);

    Page<BankReconciliation> findByOrganizationIdOrderByAsOfDateDescCreatedAtDesc(
            UUID organizationId, Pageable pageable);
}
