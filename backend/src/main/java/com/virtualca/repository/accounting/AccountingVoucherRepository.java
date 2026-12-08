package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.AccountingVoucher;
import com.virtualca.model.accounting.VoucherType;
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
public interface AccountingVoucherRepository extends JpaRepository<AccountingVoucher, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM AccountingVoucher v WHERE v.id = :id AND v.organizationId = :orgId")
    Optional<AccountingVoucher> findByIdAndOrganizationIdForUpdate(@Param("id") UUID id, @Param("orgId") UUID orgId);

    @Query("""
            SELECT v FROM AccountingVoucher v
            WHERE v.organizationId = :orgId
              AND v.voucherType = com.virtualca.model.accounting.VoucherType.RECEIPT
              AND v.status = 'POSTED'
              AND v.reversalOfVoucherId IS NULL
              AND v.customerId = :customerId
              AND v.supplierId IS NULL
              AND v.amount > v.allocatedAmount
            ORDER BY v.voucherDate ASC, v.createdAt ASC, v.id ASC
            """)
    List<AccountingVoucher> findUnallocatedCustomerReceipts(@Param("orgId") UUID orgId, @Param("customerId") UUID customerId);

    @Query("""
            SELECT v FROM AccountingVoucher v
            WHERE v.organizationId = :orgId
              AND v.voucherType = com.virtualca.model.accounting.VoucherType.PAYMENT
              AND v.status = 'POSTED'
              AND v.reversalOfVoucherId IS NULL
              AND v.supplierId = :supplierId
              AND v.customerId IS NULL
              AND v.amount > v.allocatedAmount
            ORDER BY v.voucherDate ASC, v.createdAt ASC, v.id ASC
            """)
    List<AccountingVoucher> findUnallocatedSupplierPayments(@Param("orgId") UUID orgId, @Param("supplierId") UUID supplierId);
    List<AccountingVoucher> findByOrganizationIdOrderByVoucherDateDescCreatedAtDesc(UUID organizationId);
    List<AccountingVoucher> findByOrganizationIdAndVoucherTypeOrderByVoucherDateDescCreatedAtDesc(UUID organizationId, VoucherType voucherType);
    List<AccountingVoucher> findByOrganizationIdAndStatusOrderByVoucherDateDescCreatedAtDesc(UUID organizationId, String status);
    List<AccountingVoucher> findByOrganizationIdAndVoucherDateBetweenOrderByVoucherDateDesc(
            UUID organizationId, LocalDate startDate, LocalDate endDate);
    List<AccountingVoucher> findByOrganizationIdAndCustomerIdOrderByVoucherDateDescCreatedAtDesc(UUID organizationId, UUID customerId);
    List<AccountingVoucher> findByOrganizationIdAndSupplierIdOrderByVoucherDateDescCreatedAtDesc(UUID organizationId, UUID supplierId);
    Optional<AccountingVoucher> findByOrganizationIdAndVoucherNumber(UUID organizationId, String voucherNumber);
    Optional<AccountingVoucher> findByJournalEntryId(UUID journalEntryId);
    List<AccountingVoucher> findByOrganizationIdAndJournalEntryIdIn(UUID organizationId, java.util.Collection<UUID> journalEntryIds);
    boolean existsByOrganizationIdAndVoucherNumber(UUID organizationId, String voucherNumber);
}

