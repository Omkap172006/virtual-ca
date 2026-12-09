package com.virtualca.dto.accounting.fixedassets;

import com.virtualca.model.accounting.CapitalizationSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class FixedAssetCapitalizeRequest {

    private CapitalizationSource sourceType;
    private UUID voucherId;
    private UUID journalEntryId;
    private UUID fundingAccountId;
    private LocalDate capitalizationDate;
    private BigDecimal capitalizationAmount;
    private String referenceNumber;
    private String description;
    private String idempotencyKey;

    public CapitalizationSource getSourceType() { return sourceType; }
    public void setSourceType(CapitalizationSource sourceType) { this.sourceType = sourceType; }
    public UUID getVoucherId() { return voucherId; }
    public void setVoucherId(UUID voucherId) { this.voucherId = voucherId; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public UUID getFundingAccountId() { return fundingAccountId; }
    public void setFundingAccountId(UUID fundingAccountId) { this.fundingAccountId = fundingAccountId; }
    public LocalDate getCapitalizationDate() { return capitalizationDate; }
    public void setCapitalizationDate(LocalDate capitalizationDate) { this.capitalizationDate = capitalizationDate; }
    public BigDecimal getCapitalizationAmount() { return capitalizationAmount; }
    public void setCapitalizationAmount(BigDecimal capitalizationAmount) { this.capitalizationAmount = capitalizationAmount; }
    public String getReferenceNumber() { return referenceNumber; }
    public void setReferenceNumber(String referenceNumber) { this.referenceNumber = referenceNumber; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
}
