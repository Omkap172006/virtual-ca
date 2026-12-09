package com.virtualca.dto.accounting.fixedassets;

import com.virtualca.model.accounting.DepreciationMethod;
import com.virtualca.model.accounting.FixedAssetStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class DepreciationScheduleSummaryResponse {

    private UUID assetId;
    private String assetCode;
    private String assetName;
    private FixedAssetStatus assetStatus;
    private DepreciationMethod method;
    private int usefulLifeMonths;
    private BigDecimal wdvAnnualRate;
    private BigDecimal cost;
    private BigDecimal residualValue;
    private LocalDate capitalizationDate;
    private int activeScheduleVersion;
    private int plannedPeriodCount;
    private int postedPeriodCount;
    private BigDecimal totalPlannedDepreciation;
    private BigDecimal totalPostedDepreciation;
    private BigDecimal remainingNbv;

    public UUID getAssetId() { return assetId; }
    public void setAssetId(UUID assetId) { this.assetId = assetId; }
    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String assetCode) { this.assetCode = assetCode; }
    public String getAssetName() { return assetName; }
    public void setAssetName(String assetName) { this.assetName = assetName; }
    public FixedAssetStatus getAssetStatus() { return assetStatus; }
    public void setAssetStatus(FixedAssetStatus assetStatus) { this.assetStatus = assetStatus; }
    public DepreciationMethod getMethod() { return method; }
    public void setMethod(DepreciationMethod method) { this.method = method; }
    public int getUsefulLifeMonths() { return usefulLifeMonths; }
    public void setUsefulLifeMonths(int usefulLifeMonths) { this.usefulLifeMonths = usefulLifeMonths; }
    public BigDecimal getWdvAnnualRate() { return wdvAnnualRate; }
    public void setWdvAnnualRate(BigDecimal wdvAnnualRate) { this.wdvAnnualRate = wdvAnnualRate; }
    public BigDecimal getCost() { return cost; }
    public void setCost(BigDecimal cost) { this.cost = cost; }
    public BigDecimal getResidualValue() { return residualValue; }
    public void setResidualValue(BigDecimal residualValue) { this.residualValue = residualValue; }
    public LocalDate getCapitalizationDate() { return capitalizationDate; }
    public void setCapitalizationDate(LocalDate capitalizationDate) { this.capitalizationDate = capitalizationDate; }
    public int getActiveScheduleVersion() { return activeScheduleVersion; }
    public void setActiveScheduleVersion(int activeScheduleVersion) { this.activeScheduleVersion = activeScheduleVersion; }
    public int getPlannedPeriodCount() { return plannedPeriodCount; }
    public void setPlannedPeriodCount(int plannedPeriodCount) { this.plannedPeriodCount = plannedPeriodCount; }
    public int getPostedPeriodCount() { return postedPeriodCount; }
    public void setPostedPeriodCount(int postedPeriodCount) { this.postedPeriodCount = postedPeriodCount; }
    public BigDecimal getTotalPlannedDepreciation() { return totalPlannedDepreciation; }
    public void setTotalPlannedDepreciation(BigDecimal totalPlannedDepreciation) { this.totalPlannedDepreciation = totalPlannedDepreciation; }
    public BigDecimal getTotalPostedDepreciation() { return totalPostedDepreciation; }
    public void setTotalPostedDepreciation(BigDecimal totalPostedDepreciation) { this.totalPostedDepreciation = totalPostedDepreciation; }
    public BigDecimal getRemainingNbv() { return remainingNbv; }
    public void setRemainingNbv(BigDecimal remainingNbv) { this.remainingNbv = remainingNbv; }
}
