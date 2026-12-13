package com.virtualca.dto.gst;

import jakarta.validation.constraints.Size;
import java.util.UUID;

public class GstEInvoiceGenerateRequest {

    private UUID complianceConfigId;

    @Size(max = 120, message = "Idempotency key must not exceed 120 characters")
    private String idempotencyKey;

    public UUID getComplianceConfigId() { return complianceConfigId; }
    public void setComplianceConfigId(UUID complianceConfigId) { this.complianceConfigId = complianceConfigId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
}
