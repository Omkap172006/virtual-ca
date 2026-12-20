package com.virtualca.repository.enterprise;

import com.virtualca.model.enterprise.ApprovalWorkflowAction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ApprovalWorkflowActionRepository extends JpaRepository<ApprovalWorkflowAction, UUID> {
    List<ApprovalWorkflowAction> findByWorkflowInstanceIdOrderByCreatedAtAsc(UUID workflowInstanceId);
}
