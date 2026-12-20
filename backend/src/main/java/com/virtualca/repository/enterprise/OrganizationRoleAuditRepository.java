package com.virtualca.repository.enterprise;

import com.virtualca.model.enterprise.OrganizationRoleAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface OrganizationRoleAuditRepository extends JpaRepository<OrganizationRoleAudit, UUID> {
    List<OrganizationRoleAudit> findByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);
}
