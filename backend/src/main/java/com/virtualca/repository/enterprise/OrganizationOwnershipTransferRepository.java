package com.virtualca.repository.enterprise;

import com.virtualca.model.enterprise.OrganizationOwnershipTransfer;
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
public interface OrganizationOwnershipTransferRepository extends JpaRepository<OrganizationOwnershipTransfer, UUID> {
    List<OrganizationOwnershipTransfer> findByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);
    boolean existsByOrganizationIdAndStatus(UUID organizationId, String status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM OrganizationOwnershipTransfer t WHERE t.tokenHash = :tokenHash")
    Optional<OrganizationOwnershipTransfer> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);
}
