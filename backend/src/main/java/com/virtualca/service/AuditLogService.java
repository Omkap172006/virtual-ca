package com.virtualca.service;

import com.virtualca.model.AuditLog;
import com.virtualca.repository.AuditLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class AuditLogService {

    private static final Logger log = LoggerFactory.getLogger(AuditLogService.class);

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void logEvent(UUID organizationId, UUID actorUserId, String actorEmail, String eventType, String description) {
        if (organizationId == null) {
            log.warn("Cannot create audit log without organizationId: eventType={}", eventType);
            return;
        }
        try {
            AuditLog auditLog = AuditLog.builder()
                    .organizationId(organizationId)
                    .actorUserId(actorUserId)
                    .actorEmail(actorEmail != null ? actorEmail : "system")
                    .eventType(eventType)
                    .description(description)
                    .build();
            auditLogRepository.save(auditLog);
            log.info("Audit log recorded: org={}, event={}, actor={}", organizationId, eventType, actorEmail);
        } catch (Exception e) {
            log.error("Failed to record audit log for org {}: {}", organizationId, e.getMessage(), e);
        }
    }
}

