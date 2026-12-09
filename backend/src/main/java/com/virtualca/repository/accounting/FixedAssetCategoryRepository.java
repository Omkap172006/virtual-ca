package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.FixedAssetCategory;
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
public interface FixedAssetCategoryRepository extends JpaRepository<FixedAssetCategory, UUID> {

    List<FixedAssetCategory> findByOrganizationIdOrderByNameAsc(UUID organizationId);

    List<FixedAssetCategory> findByOrganizationIdAndIsActiveTrueOrderByNameAsc(UUID organizationId);

    Optional<FixedAssetCategory> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM FixedAssetCategory c WHERE c.id = :id AND c.organizationId = :orgId")
    Optional<FixedAssetCategory> findByIdAndOrganizationIdForUpdate(
            @Param("id") UUID id,
            @Param("orgId") UUID orgId);

    boolean existsByOrganizationIdAndCodeIgnoreCase(UUID organizationId, String code);

    boolean existsByOrganizationIdAndCodeIgnoreCaseAndIdNot(UUID organizationId, String code, UUID id);
}
