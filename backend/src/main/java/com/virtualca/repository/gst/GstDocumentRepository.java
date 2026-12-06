package com.virtualca.repository.gst;

import com.virtualca.model.gst.GstDocument;
import com.virtualca.model.gst.GstDocumentStatus;
import com.virtualca.model.gst.GstDocumentType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface GstDocumentRepository extends JpaRepository<GstDocument, UUID> {

    Optional<GstDocument> findByIdAndOrganizationId(UUID id, UUID organizationId);

    @Query("""
            SELECT d FROM GstDocument d
            WHERE d.organizationId = :orgId
              AND (:docType IS NULL OR d.documentType = :docType)
              AND (:status IS NULL OR d.status = :status)
              AND (:partyId IS NULL OR d.partyId = :partyId)
              AND (:startDate IS NULL OR d.documentDate >= :startDate)
              AND (:endDate IS NULL OR d.documentDate <= :endDate)
            ORDER BY d.documentDate DESC, d.createdAt DESC
            """)
    Page<GstDocument> findFiltered(
            @Param("orgId") UUID orgId,
            @Param("docType") GstDocumentType docType,
            @Param("status") GstDocumentStatus status,
            @Param("partyId") UUID partyId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            Pageable pageable);
}
