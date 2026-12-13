package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstComplianceEnvironment;
import com.virtualca.model.gst.GstEInvoiceAttemptOutcome;
import com.virtualca.model.gst.GstEwayBillOperationType;

import java.time.OffsetDateTime;
import java.util.UUID;

public class GstEwayBillAttemptResponse {

    private UUID id;
    private GstEwayBillOperationType operationType;
    private String idempotencyKey;
    private String providerCode;
    private GstComplianceEnvironment environment;
    private GstEInvoiceAttemptOutcome outcome;
    private boolean simulated;
    private Integer httpStatus;
    private String ewbNo;
    private String previousVehicleNo;
    private String newVehicleNo;
    private String previousTransporterId;
    private String newTransporterId;
    private OffsetDateTime previousValidUntil;
    private OffsetDateTime newValidUntil;
    private String errorCode;
    private String errorMessage;
    private String redactedRequest;
    private String redactedResponse;
    private String actorEmail;
    private OffsetDateTime createdAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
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
    public String getActorEmail() { return actorEmail; }
    public void setActorEmail(String actorEmail) { this.actorEmail = actorEmail; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
}
