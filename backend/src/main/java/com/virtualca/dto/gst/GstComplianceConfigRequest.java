package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstComplianceEnvironment;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class GstComplianceConfigRequest {

    @NotBlank(message = "GSTIN is required")
    @Size(min = 15, max = 15, message = "GSTIN must be 15 characters")
    private String gstin;

    @NotNull(message = "Environment is required")
    private GstComplianceEnvironment environment;

    @NotBlank(message = "Provider code is required")
    @Size(max = 50)
    private String providerCode;

    @Size(max = 255)
    private String clientId;

    @Size(max = 500)
    private String clientSecret;

    @Size(max = 255)
    private String apiUsername;

    @Size(max = 500)
    private String apiPassword;

    private Boolean clearCredentials;
    private Boolean einvoiceEnabled;
    private Boolean ewayBillEnabled;
    private Boolean isActive;

    public String getGstin() { return gstin; }
    public void setGstin(String gstin) { this.gstin = gstin; }
    public GstComplianceEnvironment getEnvironment() { return environment; }
    public void setEnvironment(GstComplianceEnvironment environment) { this.environment = environment; }
    public String getProviderCode() { return providerCode; }
    public void setProviderCode(String providerCode) { this.providerCode = providerCode; }
    public String getClientId() { return clientId; }
    public void setClientId(String clientId) { this.clientId = clientId; }
    public String getClientSecret() { return clientSecret; }
    public void setClientSecret(String clientSecret) { this.clientSecret = clientSecret; }
    public String getApiUsername() { return apiUsername; }
    public void setApiUsername(String apiUsername) { this.apiUsername = apiUsername; }
    public String getApiPassword() { return apiPassword; }
    public void setApiPassword(String apiPassword) { this.apiPassword = apiPassword; }
    public Boolean getClearCredentials() { return clearCredentials; }
    public void setClearCredentials(Boolean clearCredentials) { this.clearCredentials = clearCredentials; }
    public Boolean getEinvoiceEnabled() { return einvoiceEnabled; }
    public void setEinvoiceEnabled(Boolean einvoiceEnabled) { this.einvoiceEnabled = einvoiceEnabled; }
    public Boolean getEwayBillEnabled() { return ewayBillEnabled; }
    public void setEwayBillEnabled(Boolean ewayBillEnabled) { this.ewayBillEnabled = ewayBillEnabled; }
    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }
}
