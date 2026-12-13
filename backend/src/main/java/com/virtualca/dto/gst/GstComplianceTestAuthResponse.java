package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstComplianceEnvironment;
import com.virtualca.model.gst.GstComplianceOutcome;

import java.time.OffsetDateTime;

public class GstComplianceTestAuthResponse {

    private String gstin;
    private GstComplianceEnvironment environment;
    private String providerCode;
    private GstComplianceOutcome outcome;
    private boolean simulated;
    private Integer httpStatus;
    private String errorCode;
    private String message;
    private String referenceId;
    private OffsetDateTime attemptedAt;

    public String getGstin() { return gstin; }
    public void setGstin(String gstin) { this.gstin = gstin; }
    public GstComplianceEnvironment getEnvironment() { return environment; }
    public void setEnvironment(GstComplianceEnvironment environment) { this.environment = environment; }
    public String getProviderCode() { return providerCode; }
    public void setProviderCode(String providerCode) { this.providerCode = providerCode; }
    public GstComplianceOutcome getOutcome() { return outcome; }
    public void setOutcome(GstComplianceOutcome outcome) { this.outcome = outcome; }
    public boolean isSimulated() { return simulated; }
    public void setSimulated(boolean simulated) { this.simulated = simulated; }
    public Integer getHttpStatus() { return httpStatus; }
    public void setHttpStatus(Integer httpStatus) { this.httpStatus = httpStatus; }
    public String getErrorCode() { return errorCode; }
    public void setErrorCode(String errorCode) { this.errorCode = errorCode; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getReferenceId() { return referenceId; }
    public void setReferenceId(String referenceId) { this.referenceId = referenceId; }
    public OffsetDateTime getAttemptedAt() { return attemptedAt; }
    public void setAttemptedAt(OffsetDateTime attemptedAt) { this.attemptedAt = attemptedAt; }
}
