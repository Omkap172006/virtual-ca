package com.virtualca.service.enterprise;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Pluggable invitation notification contract. Default development/test
 * implementation logs metadata only (never secrets or external emails).
 */
public interface InvitationNotifier {
    void notifyInvitation(UUID organizationId, String email, String role, OffsetDateTime expiresAt);
}
