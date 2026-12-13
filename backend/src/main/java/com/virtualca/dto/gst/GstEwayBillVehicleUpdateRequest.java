package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstEwayBillTransportMode;
import com.virtualca.model.gst.GstEwayBillVehicleType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public class GstEwayBillVehicleUpdateRequest {

    @NotNull(message = "Transport mode is required")
    private GstEwayBillTransportMode transMode;

    @Size(max = 20)
    private String vehicleNo;

    private GstEwayBillVehicleType vehicleType;

    @Size(max = 50)
    private String transDocNo;

    private LocalDate transDocDate;

    @NotBlank(message = "Reason code is required")
    @Size(max = 20)
    private String reasonCode;

    @NotBlank(message = "Reason remark is required")
    @Size(max = 255)
    private String reasonRemark;

    @Size(max = 120)
    private String idempotencyKey;

    public GstEwayBillTransportMode getTransMode() { return transMode; }
    public void setTransMode(GstEwayBillTransportMode transMode) { this.transMode = transMode; }
    public String getVehicleNo() { return vehicleNo; }
    public void setVehicleNo(String vehicleNo) { this.vehicleNo = vehicleNo; }
    public GstEwayBillVehicleType getVehicleType() { return vehicleType; }
    public void setVehicleType(GstEwayBillVehicleType vehicleType) { this.vehicleType = vehicleType; }
    public String getTransDocNo() { return transDocNo; }
    public void setTransDocNo(String transDocNo) { this.transDocNo = transDocNo; }
    public LocalDate getTransDocDate() { return transDocDate; }
    public void setTransDocDate(LocalDate transDocDate) { this.transDocDate = transDocDate; }
    public String getReasonCode() { return reasonCode; }
    public void setReasonCode(String reasonCode) { this.reasonCode = reasonCode; }
    public String getReasonRemark() { return reasonRemark; }
    public void setReasonRemark(String reasonRemark) { this.reasonRemark = reasonRemark; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
}
