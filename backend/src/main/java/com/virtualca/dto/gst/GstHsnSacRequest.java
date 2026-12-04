package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstCodeType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public class GstHsnSacRequest {

    @NotBlank(message = "HSN/SAC code is required")
    @Size(max = 16, message = "HSN/SAC code cannot exceed 16 characters")
    private String code;

    @NotNull(message = "Code type (HSN or SAC) is required")
    private GstCodeType codeType;

    @NotBlank(message = "Description is required")
    @Size(max = 500)
    private String description;

    private UUID defaultTaxRateId;

    private Boolean isActive;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public GstCodeType getCodeType() { return codeType; }
    public void setCodeType(GstCodeType codeType) { this.codeType = codeType; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public UUID getDefaultTaxRateId() { return defaultTaxRateId; }
    public void setDefaultTaxRateId(UUID defaultTaxRateId) { this.defaultTaxRateId = defaultTaxRateId; }
    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }
}
