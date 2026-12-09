package com.virtualca.dto.accounting.fixedassets;

import com.virtualca.model.accounting.DepreciationMethod;
import com.virtualca.model.accounting.DepreciationScheduleStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class DepreciationScheduleLineResponse {

    private UUID id;
    private UUID assetId;
    private int scheduleVersion;
    private int periodNumber;
    private int periodYear;
    private int periodMonth;
    private LocalDate periodStartDate;
    private LocalDate periodEndDate;
    private BigDecimal openingNbv;
    private BigDecimal depreciationAmount;
    private BigDecimal closingAccumulatedDepreciation;
    private BigDecimal closingNbv;
    private DepreciationMethod calculationMethod;
    private DepreciationScheduleStatus status;
    private UUID journalEntryId;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getAssetId() { return assetId; }
    public void setAssetId(UUID assetId) { this.assetId = assetId; }
    public int getScheduleVersion() { return scheduleVersion; }
    public void setScheduleVersion(int scheduleVersion) { this.scheduleVersion = scheduleVersion; }
    public int getPeriodNumber() { return periodNumber; }
    public void setPeriodNumber(int periodNumber) { this.periodNumber = periodNumber; }
    public int getPeriodYear() { return periodYear; }
    public void setPeriodYear(int periodYear) { this.periodYear = periodYear; }
    public int getPeriodMonth() { return periodMonth; }
    public void setPeriodMonth(int periodMonth) { this.periodMonth = periodMonth; }
    public LocalDate getPeriodStartDate() { return periodStartDate; }
    public void setPeriodStartDate(LocalDate periodStartDate) { this.periodStartDate = periodStartDate; }
    public LocalDate getPeriodEndDate() { return periodEndDate; }
    public void setPeriodEndDate(LocalDate periodEndDate) { this.periodEndDate = periodEndDate; }
    public BigDecimal getOpeningNbv() { return openingNbv; }
    public void setOpeningNbv(BigDecimal openingNbv) { this.openingNbv = openingNbv; }
    public BigDecimal getDepreciationAmount() { return depreciationAmount; }
    public void setDepreciationAmount(BigDecimal depreciationAmount) { this.depreciationAmount = depreciationAmount; }
    public BigDecimal getClosingAccumulatedDepreciation() { return closingAccumulatedDepreciation; }
    public void setClosingAccumulatedDepreciation(BigDecimal closingAccumulatedDepreciation) { this.closingAccumulatedDepreciation = closingAccumulatedDepreciation; }
    public BigDecimal getClosingNbv() { return closingNbv; }
    public void setClosingNbv(BigDecimal closingNbv) { this.closingNbv = closingNbv; }
    public DepreciationMethod getCalculationMethod() { return calculationMethod; }
    public void setCalculationMethod(DepreciationMethod calculationMethod) { this.calculationMethod = calculationMethod; }
    public DepreciationScheduleStatus getStatus() { return status; }
    public void setStatus(DepreciationScheduleStatus status) { this.status = status; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
}
