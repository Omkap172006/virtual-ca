package com.virtualca.repository;

import com.virtualca.model.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {
    List<AuditLog> findByOrganizationIdOrderByCreatedAtDesc(UUID organizationId);
    List<AuditLog> findTop50ByOrganizationIdAndEventTypeStartingWithOrderByCreatedAtDesc(UUID organizationId, String prefix);
}

