package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstEwayBillTransactionType;
import com.virtualca.model.gst.GstEwayBillTransportMode;
import com.virtualca.model.gst.GstEwayBillVehicleType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public class GstEwayBillGenerateRequest {

    private UUID complianceConfigId;
    private GstEwayBillTransactionType transactionType = GstEwayBillTransactionType.REGULAR;

    @NotNull(message = "Distance in km is required")
    @Min(value = 0, message = "Distance in km must be non-negative")
    private Integer distanceKm;

    private GstEwayBillTransportMode transMode;

    @Size(max = 15)
    private String transporterId;

    @Size(max = 255)
    private String transporterName;

    @Size(max = 50)
    private String transDocNo;

    private LocalDate transDocDate;

    @Size(max = 20)
    private String vehicleNo;

    private GstEwayBillVehicleType vehicleType = GstEwayBillVehicleType.REGULAR;

    @Size(max = 500)
    private String dispatchFromAddress;
    @Size(max = 100)
    private String dispatchFromCity;
    @Size(max = 6)
    private String fromPincode;
    @Size(max = 2)
    private String dispatchFromStateCode;

    @Size(max = 500)
    private String shipToAddress;
    @Size(max = 100)
    private String shipToCity;
    @Size(max = 6)
    private String toPincode;
    @Size(max = 2)
    private String shipToStateCode;

    @Size(max = 120)
    private String idempotencyKey;

    public UUID getComplianceConfigId() { return complianceConfigId; }
    public void setComplianceConfigId(UUID complianceConfigId) { this.complianceConfigId = complianceConfigId; }
    public GstEwayBillTransactionType getTransactionType() { return transactionType; }
    public void setTransactionType(GstEwayBillTransactionType transactionType) { this.transactionType = transactionType; }
    public Integer getDistanceKm() { return distanceKm; }
    public void setDistanceKm(Integer distanceKm) { this.distanceKm = distanceKm; }
    public GstEwayBillTransportMode getTransMode() { return transMode; }
    public void setTransMode(GstEwayBillTransportMode transMode) { this.transMode = transMode; }
    public String getTransporterId() { return transporterId; }
    public void setTransporterId(String transporterId) { this.transporterId = transporterId; }
    public String getTransporterName() { return transporterName; }
    public void setTransporterName(String transporterName) { this.transporterName = transporterName; }
    public String getTransDocNo() { return transDocNo; }
    public void setTransDocNo(String transDocNo) { this.transDocNo = transDocNo; }
    public LocalDate getTransDocDate() { return transDocDate; }
    public void setTransDocDate(LocalDate transDocDate) { this.transDocDate = transDocDate; }
    public String getVehicleNo() { return vehicleNo; }
    public void setVehicleNo(String vehicleNo) { this.vehicleNo = vehicleNo; }
    public GstEwayBillVehicleType getVehicleType() { return vehicleType; }
    public void setVehicleType(GstEwayBillVehicleType vehicleType) { this.vehicleType = vehicleType; }
    public String getDispatchFromAddress() { return dispatchFromAddress; }
    public void setDispatchFromAddress(String dispatchFromAddress) { this.dispatchFromAddress = dispatchFromAddress; }
    public String getDispatchFromCity() { return dispatchFromCity; }
    public void setDispatchFromCity(String dispatchFromCity) { this.dispatchFromCity = dispatchFromCity; }
    public String getFromPincode() { return fromPincode; }
    public void setFromPincode(String fromPincode) { this.fromPincode = fromPincode; }
    public String getDispatchFromStateCode() { return dispatchFromStateCode; }
    public void setDispatchFromStateCode(String dispatchFromStateCode) { this.dispatchFromStateCode = dispatchFromStateCode; }
    public String getShipToAddress() { return shipToAddress; }
    public void setShipToAddress(String shipToAddress) { this.shipToAddress = shipToAddress; }
    public String getShipToCity() { return shipToCity; }
    public void setShipToCity(String shipToCity) { this.shipToCity = shipToCity; }
    public String getToPincode() { return toPincode; }
    public void setToPincode(String toPincode) { this.toPincode = toPincode; }
    public String getShipToStateCode() { return shipToStateCode; }
    public void setShipToStateCode(String shipToStateCode) { this.shipToStateCode = shipToStateCode; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
}
