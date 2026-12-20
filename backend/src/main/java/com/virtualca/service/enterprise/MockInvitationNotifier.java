package com.virtualca.service.enterprise;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.UUID;

@Component
public class MockInvitationNotifier implements InvitationNotifier {
    private static final Logger log = LoggerFactory.getLogger(MockInvitationNotifier.class);

    @Override
    public void notifyInvitation(UUID organizationId, String email, String role, OffsetDateTime expiresAt) {
        log.info("Mock invitation notification queued: org={}, role={}, expiresAt={}", organizationId, role, expiresAt);
    }
}
