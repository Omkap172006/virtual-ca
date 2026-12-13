package com.virtualca.dto.gst;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class GstEInvoiceCancelRequest {

    @NotBlank(message = "Cancel reason code is required")
    @Size(max = 20)
    private String cancelReasonCode;

    @NotBlank(message = "Cancel remark is required")
    @Size(max = 255)
    private String cancelRemark;

    @Size(max = 120, message = "Idempotency key must not exceed 120 characters")
    private String idempotencyKey;

    public String getCancelReasonCode() { return cancelReasonCode; }
    public void setCancelReasonCode(String cancelReasonCode) { this.cancelReasonCode = cancelReasonCode; }
    public String getCancelRemark() { return cancelRemark; }
    public void setCancelRemark(String cancelRemark) { this.cancelRemark = cancelRemark; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
}
