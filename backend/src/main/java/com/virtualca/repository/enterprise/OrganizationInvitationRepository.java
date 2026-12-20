package com.virtualca.repository.enterprise;

import com.virtualca.model.enterprise.OrganizationInvitation;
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
public interface OrganizationInvitationRepository extends JpaRepository<OrganizationInvitation, UUID> {
    List<OrganizationInvitation> findByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);
    Optional<OrganizationInvitation> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM OrganizationInvitation i WHERE i.tokenHash = :tokenHash")
    Optional<OrganizationInvitation> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);

    @Query("SELECT CASE WHEN COUNT(i) > 0 THEN true ELSE false END FROM OrganizationInvitation i " +
           "WHERE i.organizationId = :orgId AND LOWER(i.email) = LOWER(:email) AND i.status = 'PENDING'")
    boolean existsPendingByOrgAndEmail(@Param("orgId") UUID orgId, @Param("email") String email);
}
