package com.virtualca.repository.hr;

import com.virtualca.model.hr.LeaveBalanceTransaction;
import com.virtualca.model.hr.LeaveTransactionType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface LeaveBalanceTransactionRepository extends JpaRepository<LeaveBalanceTransaction, UUID> {

    List<LeaveBalanceTransaction> findByOrganizationIdAndLeaveBalanceIdOrderByCreatedAtDesc(
            UUID organizationId, UUID leaveBalanceId);

    boolean existsByOrganizationIdAndLeaveBalanceIdAndTransactionType(
            UUID organizationId, UUID leaveBalanceId, LeaveTransactionType transactionType);

    boolean existsByOrganizationIdAndLeaveBalanceIdAndTransactionTypeAndReferenceId(
            UUID organizationId, UUID leaveBalanceId, LeaveTransactionType transactionType, String referenceId);
}
