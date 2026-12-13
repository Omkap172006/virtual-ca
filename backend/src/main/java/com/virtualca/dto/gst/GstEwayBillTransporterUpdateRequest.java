package com.virtualca.dto.gst;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class GstEwayBillTransporterUpdateRequest {

    @NotBlank(message = "Transporter ID is required")
    @Size(max = 15)
    private String transporterId;

    @Size(max = 255)
    private String transporterName;

    @Size(max = 120)
    private String idempotencyKey;

    public String getTransporterId() { return transporterId; }
    public void setTransporterId(String transporterId) { this.transporterId = transporterId; }
    public String getTransporterName() { return transporterName; }
    public void setTransporterName(String transporterName) { this.transporterName = transporterName; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
}
