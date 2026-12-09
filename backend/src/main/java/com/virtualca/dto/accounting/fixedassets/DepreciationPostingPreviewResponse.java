package com.virtualca.dto.accounting.fixedassets;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public class DepreciationPostingPreviewResponse {

    private LocalDate postingDate;
    private UUID accountingPeriodId;
    private String accountingPeriodName;
    private BigDecimal totalDepreciation;
    private List<PreviewLine> lines;

    public static class PreviewLine {
        private UUID scheduleLineId;
        private UUID assetId;
        private String assetCode;
        private String assetName;
        private int periodNumber;
        private LocalDate periodStartDate;
        private LocalDate periodEndDate;
        private BigDecimal depreciationAmount;
        private UUID debitAccountId;
        private String debitAccountName;
        private UUID creditAccountId;
        private String creditAccountName;

        public UUID getScheduleLineId() { return scheduleLineId; }
        public void setScheduleLineId(UUID scheduleLineId) { this.scheduleLineId = scheduleLineId; }
        public UUID getAssetId() { return assetId; }
        public void setAssetId(UUID assetId) { this.assetId = assetId; }
        public String getAssetCode() { return assetCode; }
        public void setAssetCode(String assetCode) { this.assetCode = assetCode; }
        public String getAssetName() { return assetName; }
        public void setAssetName(String assetName) { this.assetName = assetName; }
        public int getPeriodNumber() { return periodNumber; }
        public void setPeriodNumber(int periodNumber) { this.periodNumber = periodNumber; }
        public LocalDate getPeriodStartDate() { return periodStartDate; }
        public void setPeriodStartDate(LocalDate periodStartDate) { this.periodStartDate = periodStartDate; }
        public LocalDate getPeriodEndDate() { return periodEndDate; }
        public void setPeriodEndDate(LocalDate periodEndDate) { this.periodEndDate = periodEndDate; }
        public BigDecimal getDepreciationAmount() { return depreciationAmount; }
        public void setDepreciationAmount(BigDecimal depreciationAmount) { this.depreciationAmount = depreciationAmount; }
        public UUID getDebitAccountId() { return debitAccountId; }
        public void setDebitAccountId(UUID debitAccountId) { this.debitAccountId = debitAccountId; }
        public String getDebitAccountName() { return debitAccountName; }
        public void setDebitAccountName(String debitAccountName) { this.debitAccountName = debitAccountName; }
        public UUID getCreditAccountId() { return creditAccountId; }
        public void setCreditAccountId(UUID creditAccountId) { this.creditAccountId = creditAccountId; }
        public String getCreditAccountName() { return creditAccountName; }
        public void setCreditAccountName(String creditAccountName) { this.creditAccountName = creditAccountName; }
    }

    public LocalDate getPostingDate() { return postingDate; }
    public void setPostingDate(LocalDate postingDate) { this.postingDate = postingDate; }
    public UUID getAccountingPeriodId() { return accountingPeriodId; }
    public void setAccountingPeriodId(UUID accountingPeriodId) { this.accountingPeriodId = accountingPeriodId; }
    public String getAccountingPeriodName() { return accountingPeriodName; }
    public void setAccountingPeriodName(String accountingPeriodName) { this.accountingPeriodName = accountingPeriodName; }
    public BigDecimal getTotalDepreciation() { return totalDepreciation; }
    public void setTotalDepreciation(BigDecimal totalDepreciation) { this.totalDepreciation = totalDepreciation; }
    public List<PreviewLine> getLines() { return lines; }
    public void setLines(List<PreviewLine> lines) { this.lines = lines; }
}
