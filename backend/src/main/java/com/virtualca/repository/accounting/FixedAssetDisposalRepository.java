package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.DisposalStatus;
import com.virtualca.model.accounting.FixedAssetDisposal;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface FixedAssetDisposalRepository
        extends JpaRepository<FixedAssetDisposal, UUID>, JpaSpecificationExecutor<FixedAssetDisposal> {

    Optional<FixedAssetDisposal> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT d FROM FixedAssetDisposal d WHERE d.id = :id AND d.organizationId = :orgId")
    Optional<FixedAssetDisposal> findByIdAndOrganizationIdForUpdate(
            @Param("id") UUID id, @Param("orgId") UUID orgId);

    List<FixedAssetDisposal> findByOrganizationIdAndAssetIdOrderByCreatedAtDesc(
            UUID organizationId, UUID assetId);

    boolean existsByOrganizationIdAndAssetIdAndStatus(
            UUID organizationId, UUID assetId, DisposalStatus status);

    boolean existsByOrganizationIdAndJournalEntryIdAndStatus(
            UUID organizationId, UUID journalEntryId, DisposalStatus status);

    Optional<FixedAssetDisposal> findByOrganizationIdAndIdempotencyKey(
            UUID organizationId, String idempotencyKey);
}
