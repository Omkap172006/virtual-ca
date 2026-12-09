package com.virtualca.dto.accounting.fixedassets;

import com.virtualca.model.accounting.DepreciationMethod;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class FixedAssetRequest {
    private UUID categoryId;
    private String assetCode;
    private String name;
    private String description;
    private String serialNumber;
    private UUID supplierId;
    private LocalDate acquisitionDate;
    private LocalDate capitalizationDate;
    private BigDecimal cost;
    private BigDecimal residualValue;
    private Integer usefulLifeMonths;
    private DepreciationMethod depreciationMethod;
    private BigDecimal wdvAnnualRate;
    private Long version;

    public UUID getCategoryId() { return categoryId; }
    public void setCategoryId(UUID categoryId) { this.categoryId = categoryId; }
    public String getAssetCode() { return assetCode; }
    public void setAssetCode(String assetCode) { this.assetCode = assetCode; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getSerialNumber() { return serialNumber; }
    public void setSerialNumber(String serialNumber) { this.serialNumber = serialNumber; }
    public UUID getSupplierId() { return supplierId; }
    public void setSupplierId(UUID supplierId) { this.supplierId = supplierId; }
    public LocalDate getAcquisitionDate() { return acquisitionDate; }
    public void setAcquisitionDate(LocalDate acquisitionDate) { this.acquisitionDate = acquisitionDate; }
    public LocalDate getCapitalizationDate() { return capitalizationDate; }
    public void setCapitalizationDate(LocalDate capitalizationDate) { this.capitalizationDate = capitalizationDate; }
    public BigDecimal getCost() { return cost; }
    public void setCost(BigDecimal cost) { this.cost = cost; }
    public BigDecimal getResidualValue() { return residualValue; }
    public void setResidualValue(BigDecimal residualValue) { this.residualValue = residualValue; }
    public Integer getUsefulLifeMonths() { return usefulLifeMonths; }
    public void setUsefulLifeMonths(Integer usefulLifeMonths) { this.usefulLifeMonths = usefulLifeMonths; }
    public DepreciationMethod getDepreciationMethod() { return depreciationMethod; }
    public void setDepreciationMethod(DepreciationMethod depreciationMethod) { this.depreciationMethod = depreciationMethod; }
    public BigDecimal getWdvAnnualRate() { return wdvAnnualRate; }
    public void setWdvAnnualRate(BigDecimal wdvAnnualRate) { this.wdvAnnualRate = wdvAnnualRate; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}
