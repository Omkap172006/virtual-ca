package com.virtualca.repository.gst;

import com.virtualca.model.gst.GstEwayBillAttempt;
import com.virtualca.model.gst.GstEwayBillOperationType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface GstEwayBillAttemptRepository extends JpaRepository<GstEwayBillAttempt, UUID> {

    List<GstEwayBillAttempt> findByOrganizationIdAndDocumentIdOrderByCreatedAtDesc(UUID organizationId, UUID documentId);

    Optional<GstEwayBillAttempt> findByOrganizationIdAndDocumentIdAndOperationTypeAndIdempotencyKey(
            UUID organizationId, UUID documentId, GstEwayBillOperationType operationType, String idempotencyKey);
}
