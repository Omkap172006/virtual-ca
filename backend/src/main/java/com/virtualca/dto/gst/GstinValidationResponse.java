package com.virtualca.dto.gst;

public class GstinValidationResponse {

    private boolean valid;
    private String normalizedGstin;
    private String stateCode;
    private String pan;
    private String message;

    public GstinValidationResponse() {}

    public GstinValidationResponse(boolean valid, String normalizedGstin, String stateCode, String pan, String message) {
        this.valid = valid;
        this.normalizedGstin = normalizedGstin;
        this.stateCode = stateCode;
        this.pan = pan;
        this.message = message;
    }

    public boolean isValid() { return valid; }
    public void setValid(boolean valid) { this.valid = valid; }
    public String getNormalizedGstin() { return normalizedGstin; }
    public void setNormalizedGstin(String normalizedGstin) { this.normalizedGstin = normalizedGstin; }
    public String getStateCode() { return stateCode; }
    public void setStateCode(String stateCode) { this.stateCode = stateCode; }
    public String getPan() { return pan; }
    public void setPan(String pan) { this.pan = pan; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
}
