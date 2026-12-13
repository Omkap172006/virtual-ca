package com.virtualca.repository.gst;

import com.virtualca.model.gst.GstEwayBill;
import com.virtualca.model.gst.GstEwayBillStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface GstEwayBillRepository extends JpaRepository<GstEwayBill, UUID> {

    Optional<GstEwayBill> findByOrganizationIdAndDocumentId(UUID organizationId, UUID documentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM GstEwayBill e WHERE e.organizationId = :orgId AND e.documentId = :docId")
    Optional<GstEwayBill> findByOrganizationIdAndDocumentIdForUpdate(
            @Param("orgId") UUID organizationId,
            @Param("docId") UUID documentId);

    boolean existsByOrganizationIdAndDocumentIdAndStatusIn(
            UUID organizationId, UUID documentId, Collection<GstEwayBillStatus> statuses);
}
