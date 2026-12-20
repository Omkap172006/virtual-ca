package com.virtualca.repository.enterprise;

import com.virtualca.model.enterprise.ApprovalWorkflowStep;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ApprovalWorkflowStepRepository extends JpaRepository<ApprovalWorkflowStep, UUID> {
    List<ApprovalWorkflowStep> findByWorkflowDefinitionIdOrderByStepOrderAsc(UUID workflowDefinitionId);
}
