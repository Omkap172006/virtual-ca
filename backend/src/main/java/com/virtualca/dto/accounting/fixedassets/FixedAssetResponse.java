package com.virtualca.dto.accounting.fixedassets;

import com.virtualca.model.accounting.CapitalizationSource;
import com.virtualca.model.accounting.DepreciationMethod;
import com.virtualca.model.accounting.FixedAssetStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public class FixedAssetResponse {
    private UUID id;
    private UUID organizationId;
    private UUID categoryId;
    private String categoryCode;
    private String categoryName;
    private String assetCode;
    private String name;
    private String description;
    private String serialNumber;
    private UUID supplierId;
    private String supplierName;
    private LocalDate acquisitionDate;
    private LocalDate capitalizationDate;
    private BigDecimal cost;
    private BigDecimal residualValue;
    private int usefulLifeMonths;
    private DepreciationMethod depreciationMethod;
    private BigDecimal wdvAnnualRate;
    private BigDecimal accumulatedDepreciation;
    private BigDecimal netBookValue;
    private FixedAssetStatus status;
    private UUID capitalizationJournalEntryId;
    private CapitalizationSource capitalizationSource;
    private UUID capitalizationVoucherId;
    private Long version;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public UUID getCategoryId() { return categoryId; }
    public void setCategoryId(UUID categoryId) { this.categoryId = categoryId; }
    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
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
    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }
    public LocalDate getAcquisitionDate() { return acquisitionDate; }
    public void setAcquisitionDate(LocalDate acquisitionDate) { this.acquisitionDate = acquisitionDate; }
    public LocalDate getCapitalizationDate() { return capitalizationDate; }
    public void setCapitalizationDate(LocalDate capitalizationDate) { this.capitalizationDate = capitalizationDate; }
    public BigDecimal getCost() { return cost; }
    public void setCost(BigDecimal cost) { this.cost = cost; }
    public BigDecimal getResidualValue() { return residualValue; }
    public void setResidualValue(BigDecimal residualValue) { this.residualValue = residualValue; }
    public int getUsefulLifeMonths() { return usefulLifeMonths; }
    public void setUsefulLifeMonths(int usefulLifeMonths) { this.usefulLifeMonths = usefulLifeMonths; }
    public DepreciationMethod getDepreciationMethod() { return depreciationMethod; }
    public void setDepreciationMethod(DepreciationMethod depreciationMethod) { this.depreciationMethod = depreciationMethod; }
    public BigDecimal getWdvAnnualRate() { return wdvAnnualRate; }
    public void setWdvAnnualRate(BigDecimal wdvAnnualRate) { this.wdvAnnualRate = wdvAnnualRate; }
    public BigDecimal getAccumulatedDepreciation() { return accumulatedDepreciation; }
    public void setAccumulatedDepreciation(BigDecimal accumulatedDepreciation) { this.accumulatedDepreciation = accumulatedDepreciation; }
    public BigDecimal getNetBookValue() { return netBookValue; }
    public void setNetBookValue(BigDecimal netBookValue) { this.netBookValue = netBookValue; }
    public FixedAssetStatus getStatus() { return status; }
    public void setStatus(FixedAssetStatus status) { this.status = status; }
    public UUID getCapitalizationJournalEntryId() { return capitalizationJournalEntryId; }
    public void setCapitalizationJournalEntryId(UUID capitalizationJournalEntryId) { this.capitalizationJournalEntryId = capitalizationJournalEntryId; }
    public CapitalizationSource getCapitalizationSource() { return capitalizationSource; }
    public void setCapitalizationSource(CapitalizationSource capitalizationSource) { this.capitalizationSource = capitalizationSource; }
    public UUID getCapitalizationVoucherId() { return capitalizationVoucherId; }
    public void setCapitalizationVoucherId(UUID capitalizationVoucherId) { this.capitalizationVoucherId = capitalizationVoucherId; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
