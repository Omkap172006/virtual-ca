package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.BankAdjustment;
import com.virtualca.model.accounting.BankAdjustmentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface BankAdjustmentRepository
        extends JpaRepository<BankAdjustment, UUID>, JpaSpecificationExecutor<BankAdjustment> {

    Optional<BankAdjustment> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM BankAdjustment a WHERE a.id = :id AND a.organizationId = :orgId")
    Optional<BankAdjustment> findByIdAndOrganizationIdForUpdate(
            @Param("id") UUID id,
            @Param("orgId") UUID orgId);

    Optional<BankAdjustment> findByOrganizationIdAndIdempotencyKey(UUID organizationId, String idempotencyKey);

    Optional<BankAdjustment> findByOrganizationIdAndVoucherIdAndStatus(
            UUID organizationId, UUID voucherId, BankAdjustmentStatus status);

    Page<BankAdjustment> findByOrganizationIdAndBankAccountIdOrderByTransactionDateDescCreatedAtDesc(
            UUID organizationId, UUID bankAccountId, Pageable pageable);

    @Query("SELECT COALESCE(SUM(a.amount), 0) FROM BankAdjustment a " +
           "WHERE a.organizationId = :orgId AND a.bankStatementTransactionId = :txId AND a.status = 'POSTED'")
    BigDecimal sumPostedAdjustmentAmountForTransaction(
            @Param("orgId") UUID orgId,
            @Param("txId") UUID txId);
}
