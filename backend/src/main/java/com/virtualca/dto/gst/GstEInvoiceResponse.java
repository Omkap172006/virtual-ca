package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstComplianceEnvironment;
import com.virtualca.model.gst.GstDocumentType;
import com.virtualca.model.gst.GstEInvoiceStatus;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public class GstEInvoiceResponse {

    private UUID id;
    private UUID organizationId;
    private UUID complianceConfigId;
    private UUID documentId;
    private GstDocumentType documentType;
    private String documentNumber;
    private LocalDate documentDate;
    private String sellerGstin;
    private String buyerGstin;
    private String providerCode;
    private GstComplianceEnvironment environment;
    private GstEInvoiceStatus status;
    private String irn;
    private String ackNo;
    private OffsetDateTime ackDate;
    private String signedInvoice;
    private String signedQrCode;
    private int attemptCount;
    private String lastErrorCode;
    private String lastErrorMessage;
    private String cancelReasonCode;
    private String cancelRemark;
    private OffsetDateTime cancelledAt;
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
    public GstDocumentType getDocumentType() { return documentType; }
    public void setDocumentType(GstDocumentType documentType) { this.documentType = documentType; }
    public String getDocumentNumber() { return documentNumber; }
    public void setDocumentNumber(String documentNumber) { this.documentNumber = documentNumber; }
    public LocalDate getDocumentDate() { return documentDate; }
    public void setDocumentDate(LocalDate documentDate) { this.documentDate = documentDate; }
    public String getSellerGstin() { return sellerGstin; }
    public void setSellerGstin(String sellerGstin) { this.sellerGstin = sellerGstin; }
    public String getBuyerGstin() { return buyerGstin; }
    public void setBuyerGstin(String buyerGstin) { this.buyerGstin = buyerGstin; }
    public String getProviderCode() { return providerCode; }
    public void setProviderCode(String providerCode) { this.providerCode = providerCode; }
    public GstComplianceEnvironment getEnvironment() { return environment; }
    public void setEnvironment(GstComplianceEnvironment environment) { this.environment = environment; }
    public GstEInvoiceStatus getStatus() { return status; }
    public void setStatus(GstEInvoiceStatus status) { this.status = status; }
    public String getIrn() { return irn; }
    public void setIrn(String irn) { this.irn = irn; }
    public String getAckNo() { return ackNo; }
    public void setAckNo(String ackNo) { this.ackNo = ackNo; }
    public OffsetDateTime getAckDate() { return ackDate; }
    public void setAckDate(OffsetDateTime ackDate) { this.ackDate = ackDate; }
    public String getSignedInvoice() { return signedInvoice; }
    public void setSignedInvoice(String signedInvoice) { this.signedInvoice = signedInvoice; }
    public String getSignedQrCode() { return signedQrCode; }
    public void setSignedQrCode(String signedQrCode) { this.signedQrCode = signedQrCode; }
    public int getAttemptCount() { return attemptCount; }
    public void setAttemptCount(int attemptCount) { this.attemptCount = attemptCount; }
    public String getLastErrorCode() { return lastErrorCode; }
    public void setLastErrorCode(String lastErrorCode) { this.lastErrorCode = lastErrorCode; }
    public String getLastErrorMessage() { return lastErrorMessage; }
    public void setLastErrorMessage(String lastErrorMessage) { this.lastErrorMessage = lastErrorMessage; }
    public String getCancelReasonCode() { return cancelReasonCode; }
    public void setCancelReasonCode(String cancelReasonCode) { this.cancelReasonCode = cancelReasonCode; }
    public String getCancelRemark() { return cancelRemark; }
    public void setCancelRemark(String cancelRemark) { this.cancelRemark = cancelRemark; }
    public OffsetDateTime getCancelledAt() { return cancelledAt; }
    public void setCancelledAt(OffsetDateTime cancelledAt) { this.cancelledAt = cancelledAt; }
    public boolean isSimulated() { return simulated; }
    public void setSimulated(boolean simulated) { this.simulated = simulated; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
