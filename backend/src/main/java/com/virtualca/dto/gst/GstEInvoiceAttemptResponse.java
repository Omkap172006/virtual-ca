package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstComplianceEnvironment;
import com.virtualca.model.gst.GstComplianceOperationType;
import com.virtualca.model.gst.GstEInvoiceAttemptOutcome;

import java.time.OffsetDateTime;
import java.util.UUID;

public class GstEInvoiceAttemptResponse {

    private UUID id;
    private GstComplianceOperationType operationType;
    private String idempotencyKey;
    private String providerCode;
    private GstComplianceEnvironment environment;
    private GstEInvoiceAttemptOutcome outcome;
    private boolean simulated;
    private Integer httpStatus;
    private String irn;
    private String ackNo;
    private OffsetDateTime ackDate;
    private String errorCode;
    private String errorMessage;
    private String redactedRequest;
    private String redactedResponse;
    private String actorEmail;
    private OffsetDateTime createdAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public GstComplianceOperationType getOperationType() { return operationType; }
    public void setOperationType(GstComplianceOperationType operationType) { this.operationType = operationType; }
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
    public String getIrn() { return irn; }
    public void setIrn(String irn) { this.irn = irn; }
    public String getAckNo() { return ackNo; }
    public void setAckNo(String ackNo) { this.ackNo = ackNo; }
    public OffsetDateTime getAckDate() { return ackDate; }
    public void setAckDate(OffsetDateTime ackDate) { this.ackDate = ackDate; }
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
