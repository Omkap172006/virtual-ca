package com.virtualca.dto.gst;

import com.virtualca.model.gst.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public class GstEwayBillResponse {

    private UUID id;
    private UUID organizationId;
    private UUID complianceConfigId;
    private UUID documentId;
    private UUID eInvoiceId;
    private String ewbNo;
    private String documentNumber;
    private GstDocumentType documentType;
    private LocalDate documentDate;
    private GstSupplyType supplyType;
    private GstEwayBillTransactionType transactionType;
    private String fromGstin;
    private String toGstin;
    private String dispatchFromAddress;
    private String dispatchFromCity;
    private String fromPincode;
    private String dispatchFromStateCode;
    private String shipToAddress;
    private String shipToCity;
    private String toPincode;
    private String shipToStateCode;
    private int distanceKm;
    private GstEwayBillTransportMode transMode;
    private String transporterId;
    private String transporterName;
    private String transDocNo;
    private LocalDate transDocDate;
    private String vehicleNo;
    private GstEwayBillVehicleType vehicleType;
    private OffsetDateTime generatedAt;
    private OffsetDateTime validFrom;
    private OffsetDateTime validUntil;
    private OffsetDateTime estimatedValidUntil;
    private GstEwayBillStatus status;
    private String cancelReasonCode;
    private String cancelRemark;
    private OffsetDateTime cancelledAt;
    private int extensionCount;
    private String lastExtensionReasonCode;
    private String lastExtensionRemark;
    private OffsetDateTime lastExtendedAt;
    private String providerCode;
    private GstComplianceEnvironment environment;
    private int attemptCount;
    private String lastErrorCode;
    private String lastErrorMessage;
    private boolean simulated;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getComplianceConfigId() { return complianceConfigId; }
    public void setComplianceConfigId(UUID complianceConfigId) { this.complianceConfigId = complianceConfigId; }
    public UUID getDocumentId() { return documentId; }
    public void setDocumentId(UUID documentId) { this.documentId = documentId; }
    public UUID getEInvoiceId() { return eInvoiceId; }
    public void setEInvoiceId(UUID eInvoiceId) { this.eInvoiceId = eInvoiceId; }
    public String getEwbNo() { return ewbNo; }
    public void setEwbNo(String ewbNo) { this.ewbNo = ewbNo; }
    public String getDocumentNumber() { return documentNumber; }
    public void setDocumentNumber(String documentNumber) { this.documentNumber = documentNumber; }
    public GstDocumentType getDocumentType() { return documentType; }
    public void setDocumentType(GstDocumentType documentType) { this.documentType = documentType; }
    public LocalDate getDocumentDate() { return documentDate; }
    public void setDocumentDate(LocalDate documentDate) { this.documentDate = documentDate; }
    public GstSupplyType getSupplyType() { return supplyType; }
    public void setSupplyType(GstSupplyType supplyType) { this.supplyType = supplyType; }
    public GstEwayBillTransactionType getTransactionType() { return transactionType; }
    public void setTransactionType(GstEwayBillTransactionType transactionType) { this.transactionType = transactionType; }
    public String getFromGstin() { return fromGstin; }
    public void setFromGstin(String fromGstin) { this.fromGstin = fromGstin; }
    public String getToGstin() { return toGstin; }
    public void setToGstin(String toGstin) { this.toGstin = toGstin; }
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
    public int getDistanceKm() { return distanceKm; }
    public void setDistanceKm(int distanceKm) { this.distanceKm = distanceKm; }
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
    public OffsetDateTime getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(OffsetDateTime generatedAt) { this.generatedAt = generatedAt; }
    public OffsetDateTime getValidFrom() { return validFrom; }
    public void setValidFrom(OffsetDateTime validFrom) { this.validFrom = validFrom; }
    public OffsetDateTime getValidUntil() { return validUntil; }
    public void setValidUntil(OffsetDateTime validUntil) { this.validUntil = validUntil; }
    public OffsetDateTime getEstimatedValidUntil() { return estimatedValidUntil; }
    public void setEstimatedValidUntil(OffsetDateTime estimatedValidUntil) { this.estimatedValidUntil = estimatedValidUntil; }
    public GstEwayBillStatus getStatus() { return status; }
    public void setStatus(GstEwayBillStatus status) { this.status = status; }
    public String getCancelReasonCode() { return cancelReasonCode; }
    public void setCancelReasonCode(String cancelReasonCode) { this.cancelReasonCode = cancelReasonCode; }
    public String getCancelRemark() { return cancelRemark; }
    public void setCancelRemark(String cancelRemark) { this.cancelRemark = cancelRemark; }
    public OffsetDateTime getCancelledAt() { return cancelledAt; }
    public void setCancelledAt(OffsetDateTime cancelledAt) { this.cancelledAt = cancelledAt; }
    public int getExtensionCount() { return extensionCount; }
    public void setExtensionCount(int extensionCount) { this.extensionCount = extensionCount; }
    public String getLastExtensionReasonCode() { return lastExtensionReasonCode; }
    public void setLastExtensionReasonCode(String lastExtensionReasonCode) { this.lastExtensionReasonCode = lastExtensionReasonCode; }
    public String getLastExtensionRemark() { return lastExtensionRemark; }
    public void setLastExtensionRemark(String lastExtensionRemark) { this.lastExtensionRemark = lastExtensionRemark; }
    public OffsetDateTime getLastExtendedAt() { return lastExtendedAt; }
    public void setLastExtendedAt(OffsetDateTime lastExtendedAt) { this.lastExtendedAt = lastExtendedAt; }
    public String getProviderCode() { return providerCode; }
    public void setProviderCode(String providerCode) { this.providerCode = providerCode; }
    public GstComplianceEnvironment getEnvironment() { return environment; }
    public void setEnvironment(GstComplianceEnvironment environment) { this.environment = environment; }
    public int getAttemptCount() { return attemptCount; }
    public void setAttemptCount(int attemptCount) { this.attemptCount = attemptCount; }
    public String getLastErrorCode() { return lastErrorCode; }
    public void setLastErrorCode(String lastErrorCode) { this.lastErrorCode = lastErrorCode; }
    public String getLastErrorMessage() { return lastErrorMessage; }
    public void setLastErrorMessage(String lastErrorMessage) { this.lastErrorMessage = lastErrorMessage; }
    public boolean isSimulated() { return simulated; }
    public void setSimulated(boolean simulated) { this.simulated = simulated; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
