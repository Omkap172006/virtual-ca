package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.FixedAsset;
import com.virtualca.model.accounting.FixedAssetStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface FixedAssetRepository
        extends JpaRepository<FixedAsset, UUID>, JpaSpecificationExecutor<FixedAsset> {

    Optional<FixedAsset> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM FixedAsset a WHERE a.id = :id AND a.organizationId = :orgId")
    Optional<FixedAsset> findByIdAndOrganizationIdForUpdate(
            @Param("id") UUID id,
            @Param("orgId") UUID orgId);

    boolean existsByOrganizationIdAndAssetCodeIgnoreCase(UUID organizationId, String assetCode);

    boolean existsByOrganizationIdAndAssetCodeIgnoreCaseAndIdNot(UUID organizationId, String assetCode, UUID id);

    boolean existsByOrganizationIdAndCategoryId(UUID organizationId, UUID categoryId);

    boolean existsByOrganizationIdAndCapitalizationJournalEntryId(UUID organizationId, UUID journalEntryId);

    boolean existsByOrganizationIdAndCapitalizationVoucherId(UUID organizationId, UUID voucherId);

    boolean existsByOrganizationIdAndCapitalizationJournalEntryIdAndStatusNot(
            UUID organizationId, UUID journalEntryId, FixedAssetStatus status);

    boolean existsByOrganizationIdAndCapitalizationVoucherIdAndStatusNot(
            UUID organizationId, UUID voucherId, FixedAssetStatus status);

    Optional<FixedAsset> findByOrganizationIdAndCapitalizationIdempotencyKey(
            UUID organizationId, String idempotencyKey);
}
