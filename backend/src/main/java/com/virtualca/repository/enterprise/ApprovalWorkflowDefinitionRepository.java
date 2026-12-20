package com.virtualca.repository.enterprise;

import com.virtualca.model.enterprise.ApprovalWorkflowDefinition;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ApprovalWorkflowDefinitionRepository extends JpaRepository<ApprovalWorkflowDefinition, UUID> {
    List<ApprovalWorkflowDefinition> findByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);
    Optional<ApprovalWorkflowDefinition> findByIdAndOrganizationId(UUID id, UUID organizationId);
    List<ApprovalWorkflowDefinition> findByOrganizationIdAndModuleCodeAndActiveTrue(UUID organizationId, String moduleCode);
}
