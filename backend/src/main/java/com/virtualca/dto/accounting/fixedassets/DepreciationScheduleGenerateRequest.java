package com.virtualca.dto.accounting.fixedassets;

import com.virtualca.model.accounting.DepreciationMethod;

import java.math.BigDecimal;
import java.time.LocalDate;

public class DepreciationScheduleGenerateRequest {

    private LocalDate endDate;
    private boolean previewOnly = false;
    private DepreciationMethod method;
    private Integer usefulLifeMonths;
    private BigDecimal residualValue;
    private BigDecimal wdvAnnualRate;

    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
    public boolean isPreviewOnly() { return previewOnly; }
    public void setPreviewOnly(boolean previewOnly) { this.previewOnly = previewOnly; }
    public DepreciationMethod getMethod() { return method; }
    public void setMethod(DepreciationMethod method) { this.method = method; }
    public Integer getUsefulLifeMonths() { return usefulLifeMonths; }
    public void setUsefulLifeMonths(Integer usefulLifeMonths) { this.usefulLifeMonths = usefulLifeMonths; }
    public BigDecimal getResidualValue() { return residualValue; }
    public void setResidualValue(BigDecimal residualValue) { this.residualValue = residualValue; }
    public BigDecimal getWdvAnnualRate() { return wdvAnnualRate; }
    public void setWdvAnnualRate(BigDecimal wdvAnnualRate) { this.wdvAnnualRate = wdvAnnualRate; }
}
