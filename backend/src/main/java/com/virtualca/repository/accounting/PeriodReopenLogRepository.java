package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.PeriodReopenLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PeriodReopenLogRepository extends JpaRepository<PeriodReopenLog, UUID> {
    List<PeriodReopenLog> findByOrganizationIdAndAccountingPeriodIdOrderByReopenedAtDesc(
            UUID organizationId, UUID accountingPeriodId);
}
