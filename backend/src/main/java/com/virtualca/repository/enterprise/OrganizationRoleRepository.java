package com.virtualca.repository.enterprise;

import com.virtualca.model.enterprise.OrganizationRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface OrganizationRoleRepository extends JpaRepository<OrganizationRole, UUID> {
    List<OrganizationRole> findByOrganizationIdOrderByRoleNameAsc(UUID organizationId);
    Optional<OrganizationRole> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Query("SELECT CASE WHEN COUNT(r) > 0 THEN true ELSE false END FROM OrganizationRole r " +
           "WHERE r.organizationId = :orgId AND LOWER(r.roleCode) = LOWER(:code)")
    boolean existsByOrganizationIdAndCodeIgnoreCase(@Param("orgId") UUID orgId, @Param("code") String code);
}
