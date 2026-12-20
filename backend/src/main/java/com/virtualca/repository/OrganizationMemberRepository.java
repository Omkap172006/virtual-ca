package com.virtualca.repository;

import com.virtualca.model.OrganizationMember;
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
public interface OrganizationMemberRepository extends JpaRepository<OrganizationMember, UUID> {
    boolean existsByUserIdAndOrganizationId(UUID userId, UUID organizationId);
    List<OrganizationMember> findByUserId(UUID userId);
    List<OrganizationMember> findByOrganizationId(UUID organizationId);
    Optional<OrganizationMember> findByUserIdAndOrganizationId(UUID userId, UUID organizationId);
    long countByOrganizationIdAndRole(UUID organizationId, String role);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM OrganizationMember m WHERE m.organizationId = :orgId AND m.userId = :userId")
    Optional<OrganizationMember> findByOrganizationIdAndUserIdForUpdate(
            @Param("orgId") UUID orgId, @Param("userId") UUID userId);
}
