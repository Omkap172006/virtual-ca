package com.virtualca.service.enterprise;

import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.enterprise.ApprovalWorkflowAction;
import com.virtualca.model.enterprise.ApprovalWorkflowDefinition;
import com.virtualca.model.enterprise.ApprovalWorkflowInstance;
import com.virtualca.model.enterprise.ApprovalWorkflowStep;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.enterprise.ApprovalWorkflowActionRepository;
import com.virtualca.repository.enterprise.ApprovalWorkflowDefinitionRepository;
import com.virtualca.repository.enterprise.ApprovalWorkflowInstanceRepository;
import com.virtualca.repository.enterprise.ApprovalWorkflowStepRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class ApprovalWorkflowService {

    public record StepInput(int stepOrder, String stepName, String approverRole, UUID approverUserId) {}

    private final ApprovalWorkflowDefinitionRepository defRepo;
    private final ApprovalWorkflowStepRepository stepRepo;
    private final ApprovalWorkflowInstanceRepository instRepo;
    private final ApprovalWorkflowActionRepository actionRepo;
    private final OrganizationMemberRepository memberRepo;
    private final AuditLogService auditLogService;

    public ApprovalWorkflowService(ApprovalWorkflowDefinitionRepository defRepo,
                                   ApprovalWorkflowStepRepository stepRepo,
                                   ApprovalWorkflowInstanceRepository instRepo,
                                   ApprovalWorkflowActionRepository actionRepo,
                                   OrganizationMemberRepository memberRepo,
                                   AuditLogService auditLogService) {
        this.defRepo = defRepo;
        this.stepRepo = stepRepo;
        this.instRepo = instRepo;
        this.actionRepo = actionRepo;
        this.memberRepo = memberRepo;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public ApprovalWorkflowDefinition createDefinition(UUID orgId, String moduleCode, String name, String description,
                                                       BigDecimal minAmount, BigDecimal maxAmount,
                                                       boolean preventSelfApproval, List<StepInput> steps,
                                                       UUID actorId, String actorEmail) {
        if (moduleCode == null || moduleCode.isBlank()) throw new IllegalArgumentException("moduleCode is required");
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Workflow name is required");
        if (steps == null || steps.isEmpty()) throw new IllegalArgumentException("At least one approval step is required");

        ApprovalWorkflowDefinition def = new ApprovalWorkflowDefinition();
        def.setOrganizationId(orgId);
        def.setModuleCode(moduleCode.trim().toUpperCase());
        def.setName(name.trim());
        def.setDescription(description);
        def.setMinAmount(minAmount);
        def.setMaxAmount(maxAmount);
        def.setPreventSelfApproval(preventSelfApproval);
        def.setVersionNumber(1);
        def.setActive(true);
        def.setCreatedByUserId(actorId);
        def = defRepo.save(def);

        for (StepInput si : steps) {
            if (si.approverRole() == null && si.approverUserId() == null) {
                throw new IllegalArgumentException("Each step must specify an approverRole or approverUserId");
            }
            ApprovalWorkflowStep step = new ApprovalWorkflowStep();
            step.setOrganizationId(orgId);
            step.setWorkflowDefinitionId(def.getId());
            step.setStepOrder(si.stepOrder());
            step.setStepName(si.stepName());
            step.setApproverRole(si.approverRole() != null ? si.approverRole().trim().toUpperCase() : null);
            step.setApproverUserId(si.approverUserId());
            stepRepo.save(step);
        }

        auditLogService.logEvent(orgId, actorId, actorEmail, "APPROVAL_WORKFLOW_CREATED",
                "Created workflow " + def.getName() + " for " + def.getModuleCode());
        return def;
    }

    @Transactional
    public ApprovalWorkflowInstance startInstance(UUID orgId, UUID definitionId, UUID entityId,
                                                  String entityRef, BigDecimal amount,
                                                  UUID requesterId, String requesterEmail) {
        ApprovalWorkflowDefinition def = defRepo.findByIdAndOrganizationId(definitionId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Workflow definition not found in this organization"));
        if (!def.isActive()) {
            throw new IllegalStateException("Workflow definition is inactive");
        }
        List<ApprovalWorkflowStep> steps = stepRepo.findByWorkflowDefinitionIdOrderByStepOrderAsc(def.getId());
        if (steps.isEmpty()) {
            throw new IllegalStateException("Workflow definition has no steps");
        }

        ApprovalWorkflowInstance inst = new ApprovalWorkflowInstance();
        inst.setOrganizationId(orgId);
        inst.setWorkflowDefinitionId(def.getId());
        inst.setWorkflowVersion(def.getVersionNumber());
        inst.setModuleCode(def.getModuleCode());
        inst.setEntityId(entityId);
        inst.setEntityRef(entityRef);
        inst.setAmount(amount);
        inst.setRequestedByUserId(requesterId);
        inst.setCurrentStepOrder(steps.get(0).getStepOrder());
        inst.setStatus("PENDING");
        inst = instRepo.save(inst);

        recordAction(orgId, inst.getId(), inst.getCurrentStepOrder(), "SUBMITTED", requesterId, "Workflow submitted");
        auditLogService.logEvent(orgId, requesterId, requesterEmail, "APPROVAL_WORKFLOW_STARTED",
                "Started workflow " + def.getName() + " for " + entityRef);
        return inst;
    }

    @Transactional
    public ApprovalWorkflowInstance decide(UUID orgId, UUID instanceId, String decision, String reason,
                                           UUID actorId, String actorEmail) {
        ApprovalWorkflowInstance inst = instRepo.findByIdAndOrganizationIdForUpdate(instanceId, orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Workflow instance not found in this organization"));
        if (!"PENDING".equals(inst.getStatus())) {
            throw new IllegalStateException("Workflow instance is already " + inst.getStatus());
        }

        String act = decision != null ? decision.trim().toUpperCase() : "";
        if (!List.of("APPROVED", "REJECTED", "RETURNED", "CANCELLED").contains(act)) {
            throw new IllegalArgumentException("Invalid workflow action: " + decision);
        }

        if ("CANCELLED".equals(act)) {
            if (!inst.getRequestedByUserId().equals(actorId)) {
                throw new SecurityException("Only the requester can cancel a pending workflow");
            }
            inst.setStatus("CANCELLED");
            inst.setCompletedAt(OffsetDateTime.now());
            inst.setUpdatedAt(OffsetDateTime.now());
            inst = instRepo.save(inst);
            recordAction(orgId, inst.getId(), inst.getCurrentStepOrder(), "CANCELLED", actorId, reason);
            return inst;
        }

        ApprovalWorkflowDefinition def = defRepo.findByIdAndOrganizationId(inst.getWorkflowDefinitionId(), orgId)
                .orElseThrow(() -> new ResourceNotFoundException("Workflow definition not found"));
        if (def.isPreventSelfApproval() && inst.getRequestedByUserId().equals(actorId) && "APPROVED".equals(act)) {
            throw new SecurityException("Self-approval is prohibited by this workflow");
        }

        int currentStepOrder = inst.getCurrentStepOrder();
        List<ApprovalWorkflowStep> steps = stepRepo.findByWorkflowDefinitionIdOrderByStepOrderAsc(def.getId());
        ApprovalWorkflowStep currentStep = steps.stream()
                .filter(s -> s.getStepOrder() == currentStepOrder)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Current workflow step not found"));

        OrganizationMember actorMember = memberRepo.findByUserIdAndOrganizationId(actorId, orgId)
                .orElseThrow(() -> new SecurityException("Actor is not a member of this organization"));
        boolean authorizedUser = currentStep.getApproverUserId() != null && currentStep.getApproverUserId().equals(actorId);
        boolean authorizedRole = currentStep.getApproverRole() != null
                && (currentStep.getApproverRole().equalsIgnoreCase(actorMember.getRole())
                || "OWNER".equalsIgnoreCase(actorMember.getRole()));
        if (!authorizedUser && !authorizedRole) {
            throw new SecurityException("Actor is not authorized to act on step " + currentStep.getStepOrder());
        }

        if (("REJECTED".equals(act) || "RETURNED".equals(act)) && (reason == null || reason.isBlank())) {
            throw new IllegalArgumentException("Reason is mandatory when rejecting or returning a workflow");
        }

        recordAction(orgId, inst.getId(), currentStep.getStepOrder(), act, actorId, reason);

        if ("REJECTED".equals(act) || "RETURNED".equals(act)) {
            inst.setStatus(act);
            inst.setCompletedAt(OffsetDateTime.now());
        } else {
            // APPROVED: advance to next step or complete
            OptionalStep nextStep = findNextStep(steps, currentStep.getStepOrder());
            if (nextStep.step() != null) {
                inst.setCurrentStepOrder(nextStep.step().getStepOrder());
            } else {
                inst.setStatus("APPROVED");
                inst.setCompletedAt(OffsetDateTime.now());
            }
        }
        inst.setUpdatedAt(OffsetDateTime.now());
        inst = instRepo.save(inst);
        auditLogService.logEvent(orgId, actorId, actorEmail, "APPROVAL_WORKFLOW_" + act,
                "Instance " + inst.getId() + " step " + currentStep.getStepOrder() + " -> " + inst.getStatus());
        return inst;
    }

    private record OptionalStep(ApprovalWorkflowStep step) {}

    private OptionalStep findNextStep(List<ApprovalWorkflowStep> steps, int currentOrder) {
        return new OptionalStep(steps.stream()
                .filter(s -> s.getStepOrder() > currentOrder)
                .findFirst()
                .orElse(null));
    }

    @Transactional(readOnly = true)
    public List<ApprovalWorkflowDefinition> listDefinitions(UUID orgId) {
        return defRepo.findByOrganizationIdOrderByCreatedAtDesc(orgId);
    }

    @Transactional(readOnly = true)
    public List<ApprovalWorkflowInstance> listInstances(UUID orgId, String status) {
        if (status != null && !status.isBlank()) {
            return instRepo.findByOrganizationIdAndStatusOrderByCreatedAtDesc(orgId, status.trim().toUpperCase());
        }
        return instRepo.findByOrganizationIdOrderByCreatedAtDesc(orgId);
    }

    @Transactional(readOnly = true)
    public List<ApprovalWorkflowAction> listActions(UUID instanceId) {
        return actionRepo.findByWorkflowInstanceIdOrderByCreatedAtAsc(instanceId);
    }

    private void recordAction(UUID orgId, UUID instanceId, int stepOrder, String action, UUID actorId, String reason) {
        ApprovalWorkflowAction a = new ApprovalWorkflowAction();
        a.setOrganizationId(orgId);
        a.setWorkflowInstanceId(instanceId);
        a.setStepOrder(stepOrder);
        a.setAction(action);
        a.setActorUserId(actorId);
        a.setReason(reason);
        actionRepo.save(a);
    }
}
