package com.virtualca.model.accounting;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "ar_ap_allocation")
public class ArApAllocation {

    @Id
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "party_type", nullable = false, length = 20)
    private ArApPartyType partyType;

    @Column(name = "customer_id")
    private UUID customerId;

    @Column(name = "supplier_id")
    private UUID supplierId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 20)
    private ArApAllocationSourceType sourceType;

    @Column(name = "source_voucher_id")
    private UUID sourceVoucherId;

    @Column(name = "source_gst_document_id")
    private UUID sourceGstDocumentId;

    @Column(name = "target_gst_document_id", nullable = false)
    private UUID targetGstDocumentId;

    @Column(name = "allocated_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal allocatedAmount;

    @Column(name = "allocation_date", nullable = false)
    private LocalDate allocationDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ArApAllocationStatus status = ArApAllocationStatus.ACTIVE;

    @Column(name = "reversal_reason", length = 500)
    private String reversalReason;

    @Column(name = "reversed_at")
    private OffsetDateTime reversedAt;

    @Column(name = "reversed_by")
    private UUID reversedBy;

    @Column(name = "created_by")
    private UUID createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Version
    @Column(nullable = false)
    private long version = 0L;

    public ArApAllocation() {}

    @PrePersist
    public void ensureId() {
        if (this.id == null) {
            this.id = UUID.randomUUID();
        }
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public ArApPartyType getPartyType() { return partyType; }
    public void setPartyType(ArApPartyType partyType) { this.partyType = partyType; }
    public UUID getCustomerId() { return customerId; }
    public void setCustomerId(UUID customerId) { this.customerId = customerId; }
    public UUID getSupplierId() { return supplierId; }
    public void setSupplierId(UUID supplierId) { this.supplierId = supplierId; }
    public ArApAllocationSourceType getSourceType() { return sourceType; }
    public void setSourceType(ArApAllocationSourceType sourceType) { this.sourceType = sourceType; }
    public UUID getSourceVoucherId() { return sourceVoucherId; }
    public void setSourceVoucherId(UUID sourceVoucherId) { this.sourceVoucherId = sourceVoucherId; }
    public UUID getSourceGstDocumentId() { return sourceGstDocumentId; }
    public void setSourceGstDocumentId(UUID sourceGstDocumentId) { this.sourceGstDocumentId = sourceGstDocumentId; }
    public UUID getTargetGstDocumentId() { return targetGstDocumentId; }
    public void setTargetGstDocumentId(UUID targetGstDocumentId) { this.targetGstDocumentId = targetGstDocumentId; }
    public BigDecimal getAllocatedAmount() { return allocatedAmount; }
    public void setAllocatedAmount(BigDecimal allocatedAmount) { this.allocatedAmount = allocatedAmount; }
    public LocalDate getAllocationDate() { return allocationDate; }
    public void setAllocationDate(LocalDate allocationDate) { this.allocationDate = allocationDate; }
    public ArApAllocationStatus getStatus() { return status; }
    public void setStatus(ArApAllocationStatus status) { this.status = status; }
    public String getReversalReason() { return reversalReason; }
    public void setReversalReason(String reversalReason) { this.reversalReason = reversalReason; }
    public OffsetDateTime getReversedAt() { return reversedAt; }
    public void setReversedAt(OffsetDateTime reversedAt) { this.reversedAt = reversedAt; }
    public UUID getReversedBy() { return reversedBy; }
    public void setReversedBy(UUID reversedBy) { this.reversedBy = reversedBy; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public long getVersion() { return version; }
    public void setVersion(long version) { this.version = version; }
}
