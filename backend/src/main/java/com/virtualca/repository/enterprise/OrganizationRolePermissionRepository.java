package com.virtualca.repository.enterprise;

import com.virtualca.model.enterprise.OrganizationRolePermission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface OrganizationRolePermissionRepository extends JpaRepository<OrganizationRolePermission, UUID> {
    List<OrganizationRolePermission> findByRoleIdAndOrganizationId(UUID roleId, UUID organizationId);
    void deleteByRoleIdAndOrganizationId(UUID roleId, UUID organizationId);
}
