package com.virtualca.repository.gst;

import com.virtualca.model.gst.GstDocumentSequence;
import com.virtualca.model.gst.GstDocumentSequenceId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface GstDocumentSequenceRepository extends JpaRepository<GstDocumentSequence, GstDocumentSequenceId> {

    @Query(value = """
            INSERT INTO gst_document_sequence (organization_id, document_type, fiscal_year, last_sequence_number)
            VALUES (:organizationId, :documentType, :fiscalYear, 1)
            ON CONFLICT (organization_id, document_type, fiscal_year)
            DO UPDATE SET last_sequence_number = gst_document_sequence.last_sequence_number + 1
            RETURNING last_sequence_number
            """, nativeQuery = true)
    Long getNextSequenceNumber(
            @Param("organizationId") UUID organizationId,
            @Param("documentType") String documentType,
            @Param("fiscalYear") int fiscalYear);
}
