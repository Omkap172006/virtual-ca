package com.virtualca.repository.gst;

import com.virtualca.model.gst.GstItcEntry;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GstItcEntryRepository extends JpaRepository<GstItcEntry, UUID> {

    Page<GstItcEntry> findByOrganizationIdAndReturnPeriodIdOrderByCreatedAtDesc(
            UUID organizationId, UUID returnPeriodId, Pageable pageable);

    List<GstItcEntry> findByOrganizationIdAndReturnPeriodIdOrderByCreatedAtDesc(
            UUID organizationId, UUID returnPeriodId);

    Optional<GstItcEntry> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM GstItcEntry e WHERE e.id = :id AND e.organizationId = :orgId")
    Optional<GstItcEntry> findByIdAndOrganizationIdForUpdate(@Param("id") UUID id, @Param("orgId") UUID orgId);

    Optional<GstItcEntry> findByOrganizationIdAndSourceDocumentIdAndSourceDocumentLineId(
            UUID organizationId, UUID sourceDocumentId, UUID sourceDocumentLineId);
}
