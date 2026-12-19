package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.CostCentre;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface CostCentreRepository extends JpaRepository<CostCentre, UUID> {

    Optional<CostCentre> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM CostCentre c WHERE c.id = :id AND c.organizationId = :orgId")
    Optional<CostCentre> findByIdAndOrganizationIdForUpdate(@Param("id") UUID id, @Param("orgId") UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("SELECT c FROM CostCentre c WHERE c.organizationId = :orgId AND c.id IN :ids ORDER BY c.id ASC")
    List<CostCentre> findByOrganizationIdAndIdInForShare(@Param("orgId") UUID organizationId,
                                                         @Param("ids") Collection<UUID> ids);

    List<CostCentre> findByOrganizationIdAndIdIn(UUID organizationId, Collection<UUID> ids);

    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);

    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);

    List<CostCentre> findByOrganizationIdOrderByCodeAsc(UUID organizationId);

    boolean existsByOrganizationIdAndParentIdAndIsActiveTrue(UUID organizationId, UUID parentId);

    @Query("SELECT c FROM CostCentre c WHERE c.organizationId = :orgId " +
           "AND (:active IS NULL OR c.isActive = :active) " +
           "AND (:search IS NULL OR LOWER(c.code) LIKE LOWER(CONCAT('%', :search, '%')) " +
           "     OR LOWER(c.name) LIKE LOWER(CONCAT('%', :search, '%'))) " +
           "ORDER BY c.code ASC")
    Page<CostCentre> search(@Param("orgId") UUID organizationId,
                            @Param("search") String search,
                            @Param("active") Boolean active,
                            Pageable pageable);
}
