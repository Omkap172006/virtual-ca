package com.virtualca.repository.gst;

import com.virtualca.model.gst.GstComplianceOperationType;
import com.virtualca.model.gst.GstEInvoiceAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface GstEInvoiceAttemptRepository extends JpaRepository<GstEInvoiceAttempt, UUID> {

    List<GstEInvoiceAttempt> findByOrganizationIdAndDocumentIdOrderByCreatedAtDesc(UUID organizationId, UUID documentId);

    Optional<GstEInvoiceAttempt> findByOrganizationIdAndDocumentIdAndOperationTypeAndIdempotencyKey(
            UUID organizationId, UUID documentId, GstComplianceOperationType operationType, String idempotencyKey);
}
