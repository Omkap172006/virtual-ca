package com.virtualca.repository.accounting;

import com.virtualca.model.accounting.DepreciationScheduleStatus;
import com.virtualca.model.accounting.FixedAssetDepreciationSchedule;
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
public interface FixedAssetDepreciationScheduleRepository
        extends JpaRepository<FixedAssetDepreciationSchedule, UUID>,
        JpaSpecificationExecutor<FixedAssetDepreciationSchedule> {

    Optional<FixedAssetDepreciationSchedule> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM FixedAssetDepreciationSchedule s WHERE s.id = :id AND s.organizationId = :orgId")
    Optional<FixedAssetDepreciationSchedule> findByIdAndOrganizationIdForUpdate(
            @Param("id") UUID id, @Param("orgId") UUID orgId);

    List<FixedAssetDepreciationSchedule> findByOrganizationIdAndAssetIdOrderByScheduleVersionAscPeriodNumberAsc(
            UUID organizationId, UUID assetId);

    List<FixedAssetDepreciationSchedule> findByOrganizationIdAndAssetIdAndStatusOrderByPeriodNumberAsc(
            UUID organizationId, UUID assetId, DepreciationScheduleStatus status);

    List<FixedAssetDepreciationSchedule> findByOrganizationIdAndStatusInOrderByPostedAtDescPeriodNumberDesc(
            UUID organizationId, List<DepreciationScheduleStatus> statuses);

    List<FixedAssetDepreciationSchedule> findByOrganizationIdAndAssetIdAndStatusInOrderByPostedAtDescPeriodNumberDesc(
            UUID organizationId, UUID assetId, List<DepreciationScheduleStatus> statuses);

    Optional<FixedAssetDepreciationSchedule> findByOrganizationIdAndPostingIdempotencyKey(
            UUID organizationId, String postingIdempotencyKey);

    boolean existsByOrganizationIdAndJournalEntryIdAndStatus(
            UUID organizationId, UUID journalEntryId, DepreciationScheduleStatus status);

    @Query("SELECT COALESCE(MAX(s.scheduleVersion), 0) FROM FixedAssetDepreciationSchedule s " +
           "WHERE s.organizationId = :orgId AND s.assetId = :assetId")
    int findMaxScheduleVersion(@Param("orgId") UUID orgId, @Param("assetId") UUID assetId);

    @Query("SELECT COALESCE(MAX(s.periodNumber), 0) FROM FixedAssetDepreciationSchedule s " +
           "WHERE s.organizationId = :orgId AND s.assetId = :assetId AND s.status = 'POSTED'")
    int findMaxPostedPeriodNumber(@Param("orgId") UUID orgId, @Param("assetId") UUID assetId);
}
