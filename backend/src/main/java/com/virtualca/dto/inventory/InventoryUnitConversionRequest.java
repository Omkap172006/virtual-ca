package com.virtualca.dto.inventory;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.UUID;

public class InventoryUnitConversionRequest {

    @NotNull(message = "From unit is required")
    private UUID fromUnitId;

    @NotNull(message = "To unit is required")
    private UUID toUnitId;

    @NotNull(message = "Conversion factor is required")
    @DecimalMin(value = "0.000001", message = "Conversion factor must be positive")
    private BigDecimal conversionFactor;

    public UUID getFromUnitId() { return fromUnitId; }
    public void setFromUnitId(UUID fromUnitId) { this.fromUnitId = fromUnitId; }
    public UUID getToUnitId() { return toUnitId; }
    public void setToUnitId(UUID toUnitId) { this.toUnitId = toUnitId; }
    public BigDecimal getConversionFactor() { return conversionFactor; }
    public void setConversionFactor(BigDecimal conversionFactor) { this.conversionFactor = conversionFactor; }
}
