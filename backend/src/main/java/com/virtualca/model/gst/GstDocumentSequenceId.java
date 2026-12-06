package com.virtualca.model.gst;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public class GstDocumentSequenceId implements Serializable {

    private UUID organizationId;
    private String documentType;
    private int fiscalYear;

    public GstDocumentSequenceId() {}

    public GstDocumentSequenceId(UUID organizationId, String documentType, int fiscalYear) {
        this.organizationId = organizationId;
        this.documentType = documentType;
        this.fiscalYear = fiscalYear;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof GstDocumentSequenceId that)) return false;
        return fiscalYear == that.fiscalYear
                && Objects.equals(organizationId, that.organizationId)
                && Objects.equals(documentType, that.documentType);
    }

    @Override
    public int hashCode() {
        return Objects.hash(organizationId, documentType, fiscalYear);
    }
}
