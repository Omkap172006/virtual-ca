package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.AccountingVoucher;
import com.virtualca.model.accounting.VoucherType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AccountingVoucherRepository extends JpaRepository<AccountingVoucher, UUID> {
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

