package com.virtualca.dto.accounting.arap;

import com.virtualca.model.accounting.ArApAllocationSourceType;
import com.virtualca.model.accounting.ArApPartyType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class ArApAllocationCreateRequest {

    @NotNull(message = "Party type is required")
    private ArApPartyType partyType;

    @NotNull(message = "Party ID is required")
    private UUID partyId;

    @NotNull(message = "Source type is required")
    private ArApAllocationSourceType sourceType;

    @NotNull(message = "Source ID is required")
    private UUID sourceId;

    @NotNull(message = "Target document ID is required")
    private UUID targetDocumentId;

    @NotNull(message = "Allocated amount is required")
    @DecimalMin(value = "0.0001", message = "Allocated amount must be positive")
    private BigDecimal allocatedAmount;

    private LocalDate allocationDate;

    public ArApPartyType getPartyType() { return partyType; }
    public void setPartyType(ArApPartyType partyType) { this.partyType = partyType; }
    public UUID getPartyId() { return partyId; }
    public void setPartyId(UUID partyId) { this.partyId = partyId; }
    public ArApAllocationSourceType getSourceType() { return sourceType; }
    public void setSourceType(ArApAllocationSourceType sourceType) { this.sourceType = sourceType; }
    public UUID getSourceId() { return sourceId; }
    public void setSourceId(UUID sourceId) { this.sourceId = sourceId; }
    public UUID getTargetDocumentId() { return targetDocumentId; }
    public void setTargetDocumentId(UUID targetDocumentId) { this.targetDocumentId = targetDocumentId; }
    public BigDecimal getAllocatedAmount() { return allocatedAmount; }
    public void setAllocatedAmount(BigDecimal allocatedAmount) { this.allocatedAmount = allocatedAmount; }
    public LocalDate getAllocationDate() { return allocationDate; }
    public void setAllocationDate(LocalDate allocationDate) { this.allocationDate = allocationDate; }
}
