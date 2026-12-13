package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstComplianceEnvironment;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class GstComplianceTestAuthRequest {

    @NotBlank(message = "GSTIN is required")
    @Size(min = 15, max = 15, message = "GSTIN must be 15 characters")
    private String gstin;

    @NotNull(message = "Environment is required")
    private GstComplianceEnvironment environment;

    public String getGstin() { return gstin; }
    public void setGstin(String gstin) { this.gstin = gstin; }
    public GstComplianceEnvironment getEnvironment() { return environment; }
    public void setEnvironment(GstComplianceEnvironment environment) { this.environment = environment; }
}
