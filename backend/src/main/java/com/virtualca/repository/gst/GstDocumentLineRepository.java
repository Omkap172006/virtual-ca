package com.virtualca.repository.gst;

import com.virtualca.model.gst.GstDocumentLine;
import com.virtualca.model.gst.GstDocumentStatus;
import com.virtualca.model.gst.GstDocumentType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GstDocumentLineRepository extends JpaRepository<GstDocumentLine, UUID> {
    List<GstDocumentLine> findByDocumentIdOrderByLineNumberAsc(UUID documentId);

    Optional<GstDocumentLine> findByIdAndDocumentId(UUID id, UUID documentId);

    @Query("""
            SELECT l FROM GstDocumentLine l
            JOIN l.document d
            WHERE d.organizationId = :orgId
              AND l.originalDocumentLineId = :origLineId
              AND d.documentType IN :creditNoteTypes
              AND d.status NOT IN :excludedStatuses
              AND d.reversalOfDocumentId IS NULL
              AND (:excludeDocId IS NULL OR d.id <> :excludeDocId)
            """)
    List<GstDocumentLine> findActiveCreditNoteLinesByOriginalLineId(
            @Param("orgId") UUID organizationId,
            @Param("origLineId") UUID originalDocumentLineId,
            @Param("creditNoteTypes") List<GstDocumentType> creditNoteTypes,
            @Param("excludedStatuses") List<GstDocumentStatus> excludedStatuses,
            @Param("excludeDocId") UUID excludeDocumentId);

    @Query("""
            SELECT l FROM GstDocumentLine l
            JOIN l.document d
            WHERE d.organizationId = :orgId
              AND l.originalDocumentLineId IN :origLineIds
              AND d.documentType IN :creditNoteTypes
              AND d.status NOT IN :excludedStatuses
              AND d.reversalOfDocumentId IS NULL
              AND (:excludeDocId IS NULL OR d.id <> :excludeDocId)
            """)
    List<GstDocumentLine> findActiveCreditNoteLinesByOriginalLineIds(
            @Param("orgId") UUID organizationId,
            @Param("origLineIds") List<UUID> originalDocumentLineIds,
            @Param("creditNoteTypes") List<GstDocumentType> creditNoteTypes,
            @Param("excludedStatuses") List<GstDocumentStatus> excludedStatuses,
            @Param("excludeDocId") UUID excludeDocumentId);
}
