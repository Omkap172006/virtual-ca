package com.virtualca.model.gst;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "gst_e_way_bill")
public class GstEwayBill {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "compliance_config_id", nullable = false)
    private UUID complianceConfigId;

    @Column(name = "document_id", nullable = false)
    private UUID documentId;

    @Column(name = "e_invoice_id")
    private UUID eInvoiceId;

    @Column(name = "ewb_no", length = 50)
    private String ewbNo;

    @Column(name = "document_number", nullable = false, length = 50)
    private String documentNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", nullable = false, length = 30)
    private GstDocumentType documentType;

    @Column(name = "document_date", nullable = false)
    private LocalDate documentDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "supply_type", nullable = false, length = 20)
    private GstSupplyType supplyType;

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false, length = 30)
    private GstEwayBillTransactionType transactionType = GstEwayBillTransactionType.REGULAR;

    @Column(name = "from_gstin", length = 15)
    private String fromGstin;

    @Column(name = "to_gstin", length = 15)
    private String toGstin;

    @Column(name = "dispatch_from_address", length = 500)
    private String dispatchFromAddress;

    @Column(name = "dispatch_from_city", length = 100)
    private String dispatchFromCity;

    @Column(name = "from_pincode", nullable = false, length = 6)
    private String fromPincode;

    @Column(name = "dispatch_from_state_code", nullable = false, length = 2)
    private String dispatchFromStateCode;

    @Column(name = "ship_to_address", length = 500)
    private String shipToAddress;

    @Column(name = "ship_to_city", length = 100)
    private String shipToCity;

    @Column(name = "to_pincode", nullable = false, length = 6)
    private String toPincode;

    @Column(name = "ship_to_state_code", nullable = false, length = 2)
    private String shipToStateCode;

    @Column(name = "distance_km", nullable = false)
    private int distanceKm;

    @Enumerated(EnumType.STRING)
    @Column(name = "trans_mode", length = 20)
    private GstEwayBillTransportMode transMode;

    @Column(name = "transporter_id", length = 15)
    private String transporterId;

    @Column(name = "transporter_name", length = 255)
    private String transporterName;

    @Column(name = "trans_doc_no", length = 50)
    private String transDocNo;

    @Column(name = "trans_doc_date")
    private LocalDate transDocDate;

    @Column(name = "vehicle_no", length = 20)
    private String vehicleNo;

    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_type", length = 20)
    private GstEwayBillVehicleType vehicleType;

    @Column(name = "generated_at")
    private OffsetDateTime generatedAt;

    @Column(name = "valid_from")
    private OffsetDateTime validFrom;

    @Column(name = "valid_until")
    private OffsetDateTime validUntil;

    @Column(name = "estimated_valid_until")
    private OffsetDateTime estimatedValidUntil;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private GstEwayBillStatus status = GstEwayBillStatus.NOT_GENERATED;

    @Column(name = "cancel_reason_code", length = 20)
    private String cancelReasonCode;

    @Column(name = "cancel_remark", length = 255)
    private String cancelRemark;

    @Column(name = "cancelled_at")
    private OffsetDateTime cancelledAt;

    @Column(name = "extension_count", nullable = false)
    private int extensionCount = 0;

    @Column(name = "last_extension_reason_code", length = 20)
    private String lastExtensionReasonCode;

    @Column(name = "last_extension_remark", length = 255)
    private String lastExtensionRemark;

    @Column(name = "last_extended_at")
    private OffsetDateTime lastExtendedAt;

    @Column(name = "provider_code", nullable = false, length = 50)
    private String providerCode;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private GstComplianceEnvironment environment;

    @Column(name = "last_idempotency_key", length = 120)
    private String lastIdempotencyKey;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount = 0;

    @Column(name = "last_error_code", length = 100)
    private String lastErrorCode;

    @Column(name = "last_error_message", length = 1000)
    private String lastErrorMessage;

    @Version
    @Column(nullable = false)
    private long version;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public GstEwayBill() {}

    @PrePersist
    protected void onCreate() {
        if (this.id == null) this.id = UUID.randomUUID();
        OffsetDateTime now = OffsetDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = OffsetDateTime.now();
    }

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
    public String getLastIdempotencyKey() { return lastIdempotencyKey; }
    public void setLastIdempotencyKey(String lastIdempotencyKey) { this.lastIdempotencyKey = lastIdempotencyKey; }
    public int getAttemptCount() { return attemptCount; }
    public void setAttemptCount(int attemptCount) { this.attemptCount = attemptCount; }
    public String getLastErrorCode() { return lastErrorCode; }
    public void setLastErrorCode(String lastErrorCode) { this.lastErrorCode = lastErrorCode; }
    public String getLastErrorMessage() { return lastErrorMessage; }
    public void setLastErrorMessage(String lastErrorMessage) { this.lastErrorMessage = lastErrorMessage; }
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public UUID getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(UUID updatedBy) { this.updatedBy = updatedBy; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
