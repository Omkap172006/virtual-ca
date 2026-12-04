package com.virtualca.dto.gst;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

public class GstTaxRateRequest {

    @NotBlank(message = "Tax rate name is required")
    @Size(max = 100)
    private String name;

    @Size(max = 500)
    private String description;

    @NotNull(message = "Rate percentage is required")
    @DecimalMin(value = "0.0000", message = "Rate percentage cannot be negative")
    @DecimalMax(value = "100.0000", message = "Rate percentage cannot exceed 100")
    private BigDecimal ratePercent;

    @DecimalMin(value = "0.0000", message = "Cess percentage cannot be negative")
    @DecimalMax(value = "100.0000", message = "Cess percentage cannot exceed 100")
    private BigDecimal cessPercent = BigDecimal.ZERO;

    @NotNull(message = "Effective from date is required")
    private LocalDate effectiveFrom;

    private LocalDate effectiveTo;

    private Boolean isActive;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getRatePercent() { return ratePercent; }
    public void setRatePercent(BigDecimal ratePercent) { this.ratePercent = ratePercent; }
    public BigDecimal getCessPercent() { return cessPercent; }
    public void setCessPercent(BigDecimal cessPercent) { this.cessPercent = cessPercent; }
    public LocalDate getEffectiveFrom() { return effectiveFrom; }
    public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
    public LocalDate getEffectiveTo() { return effectiveTo; }
    public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }
    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }
}
