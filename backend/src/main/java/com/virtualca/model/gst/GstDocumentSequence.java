package com.virtualca.model.gst;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "gst_document_sequence")
@IdClass(GstDocumentSequenceId.class)
public class GstDocumentSequence {

    @Id
    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Id
    @Column(name = "document_type", nullable = false, length = 30)
    private String documentType;

    @Id
    @Column(name = "fiscal_year", nullable = false)
    private int fiscalYear;

    @Column(name = "last_sequence_number", nullable = false)
    private long lastSequenceNumber;

    public GstDocumentSequence() {}

    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public String getDocumentType() { return documentType; }
    public void setDocumentType(String documentType) { this.documentType = documentType; }
    public int getFiscalYear() { return fiscalYear; }
    public void setFiscalYear(int fiscalYear) { this.fiscalYear = fiscalYear; }
    public long getLastSequenceNumber() { return lastSequenceNumber; }
    public void setLastSequenceNumber(long lastSequenceNumber) { this.lastSequenceNumber = lastSequenceNumber; }
}
