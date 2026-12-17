package com.virtualca.dto.hr;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public class SalaryStructureRequest {

    @NotBlank(message = "Structure code is required")
    @Size(max = 50)
    private String code;

    @NotBlank(message = "Structure name is required")
    @Size(max = 150)
    private String name;

    @Size(max = 500)
    private String description;

    private Boolean active;

    @NotEmpty(message = "At least one salary structure line is required")
    @Valid
    private List<SalaryStructureLineRequest> lines;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
    public List<SalaryStructureLineRequest> getLines() { return lines; }
    public void setLines(List<SalaryStructureLineRequest> lines) { this.lines = lines; }
}
