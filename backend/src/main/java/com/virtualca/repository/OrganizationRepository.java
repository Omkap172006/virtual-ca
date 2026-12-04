package com.virtualca.repository;

import com.virtualca.model.Organization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface OrganizationRepository extends JpaRepository<Organization, UUID> {
    Optional<Organization> findByIdAndIsActiveTrue(UUID id);
    List<Organization> findAllByIdInAndIsActiveTrue(Collection<UUID> ids);
}
