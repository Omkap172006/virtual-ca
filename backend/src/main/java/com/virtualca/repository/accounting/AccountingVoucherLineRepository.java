package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.AccountingVoucherLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AccountingVoucherLineRepository extends JpaRepository<AccountingVoucherLine, UUID> {
    List<AccountingVoucherLine> findByVoucherIdOrderByLineNumberAsc(UUID voucherId);
}

