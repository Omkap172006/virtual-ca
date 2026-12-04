package com.virtualca.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

public class AuditLogResponse {
    private UUID id;
    private UUID organizationId;
    private UUID actorUserId;
    private String actorEmail;
    private String eventType;
    private String description;
    private OffsetDateTime createdAt;

    public AuditLogResponse() {}

    public AuditLogResponse(UUID id, UUID organizationId, UUID actorUserId, String actorEmail,
                            String eventType, String description, OffsetDateTime createdAt) {
        this.id = id;
        this.organizationId = organizationId;
        this.actorUserId = actorUserId;
        this.actorEmail = actorEmail;
        this.eventType = eventType;
        this.description = description;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public void setOrganizationId(UUID organizationId) {
        this.organizationId = organizationId;
    }

    public UUID getActorUserId() {
        return actorUserId;
    }

    public void setActorUserId(UUID actorUserId) {
        this.actorUserId = actorUserId;
    }

    public String getActorEmail() {
        return actorEmail;
    }

    public void setActorEmail(String actorEmail) {
        this.actorEmail = actorEmail;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(OffsetDateTime createdAt) {
        this.createdAt = createdAt;
    }
}

