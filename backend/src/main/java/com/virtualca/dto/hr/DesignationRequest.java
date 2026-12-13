package com.virtualca.dto.hr;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class DesignationRequest {

    @NotBlank(message = "Designation code is required")
    @Size(max = 50, message = "Designation code must not exceed 50 characters")
    private String code;

    @NotBlank(message = "Designation name is required")
    @Size(max = 150, message = "Designation name must not exceed 150 characters")
    private String name;

    @Size(max = 500, message = "Description must not exceed 500 characters")
    private String description;

    private Boolean active;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
}
