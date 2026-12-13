package com.virtualca.model.gst;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "gst_e_way_bill_attempt")
public class GstEwayBillAttempt {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "e_way_bill_id", nullable = false)
    private UUID eWayBillId;

    @Column(name = "document_id", nullable = false)
    private UUID documentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation_type", nullable = false, length = 30)
    private GstEwayBillOperationType operationType;

    @Column(name = "idempotency_key", length = 120)
    private String idempotencyKey;

    @Column(name = "provider_code", nullable = false, length = 50)
    private String providerCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GstComplianceEnvironment environment;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GstEInvoiceAttemptOutcome outcome = GstEInvoiceAttemptOutcome.PENDING;

    @Column(nullable = false)
    private boolean simulated = true;

    @Column(name = "http_status")
    private Integer httpStatus;

    @Column(name = "ewb_no", length = 50)
    private String ewbNo;

    @Column(name = "previous_vehicle_no", length = 20)
    private String previousVehicleNo;

    @Column(name = "new_vehicle_no", length = 20)
    private String newVehicleNo;

    @Column(name = "previous_transporter_id", length = 15)
    private String previousTransporterId;

    @Column(name = "new_transporter_id", length = 15)
    private String newTransporterId;

    @Column(name = "previous_valid_until")
    private OffsetDateTime previousValidUntil;

    @Column(name = "new_valid_until")
    private OffsetDateTime newValidUntil;

    @Column(name = "error_code", length = 100)
    private String errorCode;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "redacted_request", columnDefinition = "TEXT")
    private String redactedRequest;

    @Column(name = "redacted_response", columnDefinition = "TEXT")
    private String redactedResponse;

    @Column(name = "actor_user_id")
    private UUID actorUserId;

    @Column(name = "actor_email", length = 255)
    private String actorEmail;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public GstEwayBillAttempt() {}

    @PrePersist
    protected void onCreate() {
        if (this.id == null) this.id = UUID.randomUUID();
        OffsetDateTime now = OffsetDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = OffsetDateTime.now();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getEWayBillId() { return eWayBillId; }
    public void setEWayBillId(UUID eWayBillId) { this.eWayBillId = eWayBillId; }
    public UUID getDocumentId() { return documentId; }
    public void setDocumentId(UUID documentId) { this.documentId = documentId; }
    public GstEwayBillOperationType getOperationType() { return operationType; }
    public void setOperationType(GstEwayBillOperationType operationType) { this.operationType = operationType; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public String getProviderCode() { return providerCode; }
    public void setProviderCode(String providerCode) { this.providerCode = providerCode; }
    public GstComplianceEnvironment getEnvironment() { return environment; }
    public void setEnvironment(GstComplianceEnvironment environment) { this.environment = environment; }
    public GstEInvoiceAttemptOutcome getOutcome() { return outcome; }
    public void setOutcome(GstEInvoiceAttemptOutcome outcome) { this.outcome = outcome; }
    public boolean isSimulated() { return simulated; }
    public void setSimulated(boolean simulated) { this.simulated = simulated; }
    public Integer getHttpStatus() { return httpStatus; }
    public void setHttpStatus(Integer httpStatus) { this.httpStatus = httpStatus; }
    public String getEwbNo() { return ewbNo; }
    public void setEwbNo(String ewbNo) { this.ewbNo = ewbNo; }
    public String getPreviousVehicleNo() { return previousVehicleNo; }
    public void setPreviousVehicleNo(String previousVehicleNo) { this.previousVehicleNo = previousVehicleNo; }
    public String getNewVehicleNo() { return newVehicleNo; }
    public void setNewVehicleNo(String newVehicleNo) { this.newVehicleNo = newVehicleNo; }
    public String getPreviousTransporterId() { return previousTransporterId; }
    public void setPreviousTransporterId(String previousTransporterId) { this.previousTransporterId = previousTransporterId; }
    public String getNewTransporterId() { return newTransporterId; }
    public void setNewTransporterId(String newTransporterId) { this.newTransporterId = newTransporterId; }
    public OffsetDateTime getPreviousValidUntil() { return previousValidUntil; }
    public void setPreviousValidUntil(OffsetDateTime previousValidUntil) { this.previousValidUntil = previousValidUntil; }
    public OffsetDateTime getNewValidUntil() { return newValidUntil; }
    public void setNewValidUntil(OffsetDateTime newValidUntil) { this.newValidUntil = newValidUntil; }
    public String getErrorCode() { return errorCode; }
    public void setErrorCode(String errorCode) { this.errorCode = errorCode; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getRedactedRequest() { return redactedRequest; }
    public void setRedactedRequest(String redactedRequest) { this.redactedRequest = redactedRequest; }
    public String getRedactedResponse() { return redactedResponse; }
    public void setRedactedResponse(String redactedResponse) { this.redactedResponse = redactedResponse; }
    public UUID getActorUserId() { return actorUserId; }
    public void setActorUserId(UUID actorUserId) { this.actorUserId = actorUserId; }
    public String getActorEmail() { return actorEmail; }
    public void setActorEmail(String actorEmail) { this.actorEmail = actorEmail; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
