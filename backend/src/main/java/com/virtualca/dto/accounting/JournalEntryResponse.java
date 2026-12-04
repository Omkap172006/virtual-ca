package com.virtualca.dto.accounting;

import com.virtualca.model.accounting.JournalEntryStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class JournalEntryResponse {

    private UUID id;
    private UUID organizationId;
    private String entryNumber;
    private LocalDate entryDate;
    private OffsetDateTime postingDate;
    private UUID financialYearId;
    private UUID financialPeriodId;
    private String referenceNumber;
    private String description;
    private JournalEntryStatus status;
    private BigDecimal totalDebit;
    private BigDecimal totalCredit;
    private UUID sourceVoucherId;
    private UUID reversalOfEntryId;
    private UUID reversedByEntryId;
    private UUID createdByUserId;
    private UUID postedByUserId;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
    private List<JournalEntryLineResponse> lines = new ArrayList<>();

    public JournalEntryResponse() {}

    public JournalEntryResponse(UUID id, UUID organizationId, String entryNumber, LocalDate entryDate,
                                OffsetDateTime postingDate, UUID financialYearId, UUID financialPeriodId,
                                String referenceNumber, String description,
                                JournalEntryStatus status, BigDecimal totalDebit, BigDecimal totalCredit,
                                UUID sourceVoucherId, UUID reversalOfEntryId, UUID reversedByEntryId,
                                UUID createdByUserId, UUID postedByUserId,
                                OffsetDateTime createdAt, OffsetDateTime updatedAt,
                                List<JournalEntryLineResponse> lines) {
        this.id = id;
        this.organizationId = organizationId;
        this.entryNumber = entryNumber;
        this.entryDate = entryDate;
        this.postingDate = postingDate;
        this.financialYearId = financialYearId;
        this.financialPeriodId = financialPeriodId;
        this.referenceNumber = referenceNumber;
        this.description = description;
        this.status = status;
        this.totalDebit = totalDebit;
        this.totalCredit = totalCredit;
        this.sourceVoucherId = sourceVoucherId;
        this.reversalOfEntryId = reversalOfEntryId;
        this.reversedByEntryId = reversedByEntryId;
        this.createdByUserId = createdByUserId;
        this.postedByUserId = postedByUserId;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.lines = lines != null ? lines : new ArrayList<>();
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public String getEntryNumber() { return entryNumber; }
    public void setEntryNumber(String entryNumber) { this.entryNumber = entryNumber; }
    public LocalDate getEntryDate() { return entryDate; }
    public void setEntryDate(LocalDate entryDate) { this.entryDate = entryDate; }
    public OffsetDateTime getPostingDate() { return postingDate; }
    public void setPostingDate(OffsetDateTime postingDate) { this.postingDate = postingDate; }
    public UUID getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(UUID financialYearId) { this.financialYearId = financialYearId; }
    public UUID getFinancialPeriodId() { return financialPeriodId; }
    public void setFinancialPeriodId(UUID financialPeriodId) { this.financialPeriodId = financialPeriodId; }
    public String getReferenceNumber() { return referenceNumber; }
    public void setReferenceNumber(String referenceNumber) { this.referenceNumber = referenceNumber; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public JournalEntryStatus getStatus() { return status; }
    public void setStatus(JournalEntryStatus status) { this.status = status; }
    public BigDecimal getTotalDebit() { return totalDebit; }
    public void setTotalDebit(BigDecimal totalDebit) { this.totalDebit = totalDebit; }
    public BigDecimal getTotalCredit() { return totalCredit; }
    public void setTotalCredit(BigDecimal totalCredit) { this.totalCredit = totalCredit; }
    public UUID getSourceVoucherId() { return sourceVoucherId; }
    public void setSourceVoucherId(UUID sourceVoucherId) { this.sourceVoucherId = sourceVoucherId; }
    public UUID getReversalOfEntryId() { return reversalOfEntryId; }
    public void setReversalOfEntryId(UUID reversalOfEntryId) { this.reversalOfEntryId = reversalOfEntryId; }
    public UUID getReversedByEntryId() { return reversedByEntryId; }
    public void setReversedByEntryId(UUID reversedByEntryId) { this.reversedByEntryId = reversedByEntryId; }
    public UUID getCreatedByUserId() { return createdByUserId; }
    public void setCreatedByUserId(UUID createdByUserId) { this.createdByUserId = createdByUserId; }
    public UUID getPostedByUserId() { return postedByUserId; }
    public void setPostedByUserId(UUID postedByUserId) { this.postedByUserId = postedByUserId; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
    public List<JournalEntryLineResponse> getLines() { return lines; }
    public void setLines(List<JournalEntryLineResponse> lines) { this.lines = lines; }
}
