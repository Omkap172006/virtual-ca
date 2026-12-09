package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.BankReconciliationItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface BankReconciliationItemRepository extends JpaRepository<BankReconciliationItem, UUID> {
    List<BankReconciliationItem> findByOrganizationIdAndReconciliationIdOrderByItemDateAscIdAsc(
            UUID organizationId, UUID reconciliationId);
}
