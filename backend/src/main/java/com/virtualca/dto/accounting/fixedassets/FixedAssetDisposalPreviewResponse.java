package com.virtualca.dto.accounting.fixedassets;

import com.virtualca.model.accounting.DisposalType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public class FixedAssetDisposalPreviewResponse {

    private UUID assetId;
    private String assetCode;
    private String assetName;
    private DisposalType disposalType;
    private LocalDate disposalDate;
    private UUID accountingPeriodId;
    private String accountingPeriodName;
    private BigDecimal assetCost;
    private BigDecimal accumulatedDepreciation;
    private BigDecimal netBookValue;
    private BigDecimal proceedsAmount;
    private BigDecimal gainLossAmount;
    private UUID proceedsAccountId;
    private String proceedsAccountName;
    private UUID gainLossAccountId;
    private String gainLossAccountName;
    private List<JournalLinePreview> journalLines;

    public static class JournalLinePreview {
        private UUID accountId;
        private String accountName;
        private BigDecimal debitAmount;
        private BigDecimal creditAmount;
        private String description;

        public UUID getAccountId() { return accountId; }
        public void setAccountId(UUID accountId) { this.accountId = accountId; }
        public String getAccountName() { return accountName; }
        public void setAccountName(String accountName) { this.accountName = accountName; }
        public BigDecimal getDebitAmount() { return debitAmount; }
        public void setDebitAmount(BigDecimal debitAmount) { this.debitAmount = debitAmount; }
        public BigDecimal getCreditAmount() { return creditAmount; }
        public void setCreditAmount(BigDecimal creditAmount) { this.creditAmount = creditAmount; }
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
    }

    public UUID getAssetId() { return assetId; }
    public void setAssetId(UUID assetId) { this.assetId = assetId; }
    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String assetCode) { this.assetCode = assetCode; }
    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }
    public DisposalType getDisposalType() { return disposalType; }
    public void setDisposalType(DisposalType disposalType) { this.disposalType = disposalType; }
    public LocalDate getDisposalDate() { return disposalDate; }
    public void setDisposalDate(LocalDate disposalDate) { this.disposalDate = disposalDate; }
    public UUID getAccountingPeriodId() { return accountingPeriodId; }
    public void setAccountingPeriodId(UUID accountingPeriodId) { this.accountingPeriodId = accountingPeriodId; }
    public String getAccountingPeriodName() { return accountingPeriodName; }
    public void setAccountingPeriodName(String accountingPeriodName) { this.accountingPeriodName = accountingPeriodName; }
    public BigDecimal getAssetCost() { return assetCost; }
    public void setAssetCost(BigDecimal assetCost) { this.assetCost = assetCost; }
    public BigDecimal getAccumulatedDepreciation() { return accumulatedDepreciation; }
    public void setAccumulatedDepreciation(BigDecimal accumulatedDepreciation) { this.accumulatedDepreciation = accumulatedDepreciation; }
    public BigDecimal getNetBookValue() { return netBookValue; }
    public void setNetBookValue(BigDecimal netBookValue) { this.netBookValue = netBookValue; }
    public BigDecimal getProceedsAmount() { return proceedsAmount; }
    public void setProceedsAmount(BigDecimal proceedsAmount) { this.proceedsAmount = proceedsAmount; }
    public BigDecimal getGainLossAmount() { return gainLossAmount; }
    public void setGainLossAmount(BigDecimal gainLossAmount) { this.gainLossAmount = gainLossAmount; }
    public UUID getProceedsAccountId() { return proceedsAccountId; }
    public void setProceedsAccountId(UUID proceedsAccountId) { this.proceedsAccountId = proceedsAccountId; }
    public String getProceedsAccountName() { return proceedsAccountName; }
    public void setProceedsAccountName(String proceedsAccountName) { this.proceedsAccountName = proceedsAccountName; }
    public UUID getGainLossAccountId() { return gainLossAccountId; }
    public void setGainLossAccountId(UUID gainLossAccountId) { this.gainLossAccountId = gainLossAccountId; }
    public String getGainLossAccountName() { return gainLossAccountName; }
    public void setGainLossAccountName(String gainLossAccountName) { this.gainLossAccountName = gainLossAccountName; }
    public List<JournalLinePreview> getJournalLines() { return journalLines; }
    public void setJournalLines(List<JournalLinePreview> journalLines) { this.journalLines = journalLines; }
}
