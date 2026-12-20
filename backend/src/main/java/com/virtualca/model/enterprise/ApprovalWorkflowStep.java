package com.virtualca.model.enterprise;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "approval_workflow_step")
public class ApprovalWorkflowStep {
    @Id @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;
    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;
    @Column(name = "workflow_definition_id", nullable = false)
    private UUID workflowDefinitionId;
    @Column(name = "step_order", nullable = false)
    private int stepOrder;
    @Column(name = "step_name", nullable = false, length = 120)
    private String stepName;
    @Column(name = "approver_role", length = 50)
    private String approverRole;
    @Column(name = "approver_user_id")
    private UUID approverUserId;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getWorkflowDefinitionId() { return workflowDefinitionId; }
    public void setWorkflowDefinitionId(UUID workflowDefinitionId) { this.workflowDefinitionId = workflowDefinitionId; }
    public int getStepOrder() { return stepOrder; }
    public void setStepOrder(int stepOrder) { this.stepOrder = stepOrder; }
    public String getStepName() { return stepName; }
    public void setStepName(String stepName) { this.stepName = stepName; }
    public String getApproverRole() { return approverRole; }
    public void setApproverRole(String approverRole) { this.approverRole = approverRole; }
    public UUID getApproverUserId() { return approverUserId; }
    public void setApproverUserId(UUID approverUserId) { this.approverUserId = approverUserId; }
}
