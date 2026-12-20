package com.virtualca.repository.enterprise;

import com.virtualca.model.enterprise.ApprovalWorkflowInstance;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ApprovalWorkflowInstanceRepository extends JpaRepository<ApprovalWorkflowInstance, UUID> {
    List<ApprovalWorkflowInstance> findByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);
    List<ApprovalWorkflowInstance> findByOrganizationIdAndStatusOrderByCreatedAtDesc(UUID organizationId, String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM ApprovalWorkflowInstance i WHERE i.id = :id AND i.organizationId = :orgId")
    Optional<ApprovalWorkflowInstance> findByIdAndOrganizationIdForUpdate(
            @Param("id") UUID id, @Param("orgId") UUID orgId);
}
