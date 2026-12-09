package com.virtualca.dto.accounting.fixedassets;

import com.virtualca.model.accounting.CapitalizationSource;
import com.virtualca.model.accounting.FixedAssetStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public class FixedAssetCapitalizationResponse {

    private UUID assetId;
    private String assetCode;
    private String assetName;
    private FixedAssetStatus status;
    private CapitalizationSource sourceType;
    private LocalDate capitalizationDate;
    private BigDecimal capitalizationAmount;
    private UUID assetAccountId;
    private String assetAccountName;
    private UUID fundingAccountId;
    private String fundingAccountName;
    private UUID voucherId;
    private String voucherNumber;
    private UUID journalEntryId;
    private String journalEntryNumber;
    private String idempotencyKey;
    private OffsetDateTime capitalizedAt;
    private boolean idempotentReplay;

    public UUID getAssetId() { return assetId; }
    public void setAssetId(UUID assetId) { this.assetId = assetId; }
    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String assetCode) { this.assetCode = assetCode; }
    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }
    public FixedAssetStatus getStatus() { return status; }
    public void setStatus(FixedAssetStatus status) { this.status = status; }
    public CapitalizationSource getSourceType() { return sourceType; }
    public void setSourceType(CapitalizationSource sourceType) { this.sourceType = sourceType; }
    public LocalDate getCapitalizationDate() { return capitalizationDate; }
    public void setCapitalizationDate(LocalDate capitalizationDate) { this.capitalizationDate = capitalizationDate; }
    public BigDecimal getCapitalizationAmount() { return capitalizationAmount; }
    public void setCapitalizationAmount(BigDecimal capitalizationAmount) { this.capitalizationAmount = capitalizationAmount; }
    public UUID getAssetAccountId() { return assetAccountId; }
    public void setAssetAccountId(UUID assetAccountId) { this.assetAccountId = assetAccountId; }
    public String getAssetAccountName() { return assetAccountName; }
    public void setAssetAccountName(String assetAccountName) { this.assetAccountName = assetAccountName; }
    public UUID getFundingAccountId() { return fundingAccountId; }
    public void setFundingAccountId(UUID fundingAccountId) { this.fundingAccountId = fundingAccountId; }
    public String getFundingAccountName() { return fundingAccountName; }
    public void setFundingAccountName(String fundingAccountName) { this.fundingAccountName = fundingAccountName; }
    public UUID getVoucherId() { return voucherId; }
    public void setVoucherId(UUID voucherId) { this.voucherId = voucherId; }
    public String getVoucherNumber() { return voucherNumber; }
    public void setVoucherNumber(String voucherNumber) { this.voucherNumber = voucherNumber; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public String getJournalEntryNumber() { return journalEntryNumber; }
    public void setJournalEntryNumber(String journalEntryNumber) { this.journalEntryNumber = journalEntryNumber; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public OffsetDateTime getCapitalizedAt() { return capitalizedAt; }
    public void setCapitalizedAt(OffsetDateTime capitalizedAt) { this.capitalizedAt = capitalizedAt; }
    public boolean isIdempotentReplay() { return idempotentReplay; }
    public void setIdempotentReplay(boolean idempotentReplay) { this.idempotentReplay = idempotentReplay; }
}
