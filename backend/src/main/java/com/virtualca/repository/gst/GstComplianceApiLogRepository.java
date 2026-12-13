package com.virtualca.repository.gst;

import com.virtualca.model.gst.GstComplianceApiLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface GstComplianceApiLogRepository extends JpaRepository<GstComplianceApiLog, UUID> {

    List<GstComplianceApiLog> findByOrganizationIdOrderByAttemptedAtDesc(UUID organizationId);
}
