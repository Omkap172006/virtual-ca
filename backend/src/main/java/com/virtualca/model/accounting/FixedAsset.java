package com.virtualca.model.accounting;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "fixed_asset")
public class FixedAsset {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "category_id", nullable = false)
    private UUID categoryId;

    @Column(name = "asset_code", nullable = false, length = 60)
    private String assetCode;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "serial_number", length = 120)
    private String serialNumber;

    @Column(name = "supplier_id")
    private UUID supplierId;

    @Column(name = "acquisition_date", nullable = false)
    private LocalDate acquisitionDate;

    @Column(name = "capitalization_date")
    private LocalDate capitalizationDate;

    @Column(name = "cost", nullable = false, precision = 19, scale = 4)
    private BigDecimal cost;

    @Column(name = "residual_value", nullable = false, precision = 19, scale = 4)
    private BigDecimal residualValue = BigDecimal.ZERO;

    @Column(name = "useful_life_months", nullable = false)
    private int usefulLifeMonths;

    @Enumerated(EnumType.STRING)
    @Column(name = "depreciation_method", nullable = false, length = 20)
    private DepreciationMethod depreciationMethod = DepreciationMethod.SLM;

    @Column(name = "wdv_annual_rate", precision = 7, scale = 4)
    private BigDecimal wdvAnnualRate;

    @Column(name = "accumulated_depreciation", nullable = false, precision = 19, scale = 4)
    private BigDecimal accumulatedDepreciation = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private FixedAssetStatus status = FixedAssetStatus.DRAFT;

    @Column(name = "capitalization_journal_entry_id")
    private UUID capitalizationJournalEntryId;

    @Enumerated(EnumType.STRING)
    @Column(name = "capitalization_source", length = 30)
    private CapitalizationSource capitalizationSource;

    @Column(name = "capitalization_voucher_id")
    private UUID capitalizationVoucherId;

    @Column(name = "capitalization_funding_account_id")
    private UUID capitalizationFundingAccountId;

    @Column(name = "capitalization_amount", precision = 19, scale = 4)
    private BigDecimal capitalizationAmount;

    @Column(name = "capitalization_idempotency_key", length = 120)
    private String capitalizationIdempotencyKey;

    @Column(name = "capitalized_by")
    private UUID capitalizedBy;

    @Column(name = "capitalized_at")
    private OffsetDateTime capitalizedAt;

    @Column(name = "created_by")
    private UUID createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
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
    public int getUsefulLifeMonths() { return usefulLifeMonths; }
    public void setUsefulLifeMonths(int usefulLifeMonths) { this.usefulLifeMonths = usefulLifeMonths; }
    public DepreciationMethod getDepreciationMethod() { return depreciationMethod; }
    public void setDepreciationMethod(DepreciationMethod depreciationMethod) { this.depreciationMethod = depreciationMethod; }
    public BigDecimal getWdvAnnualRate() { return wdvAnnualRate; }
    public void setWdvAnnualRate(BigDecimal wdvAnnualRate) { this.wdvAnnualRate = wdvAnnualRate; }
    public BigDecimal getAccumulatedDepreciation() { return accumulatedDepreciation; }
    public void setAccumulatedDepreciation(BigDecimal accumulatedDepreciation) { this.accumulatedDepreciation = accumulatedDepreciation; }
    public FixedAssetStatus getStatus() { return status; }
    public void setStatus(FixedAssetStatus status) { this.status = status; }
    public UUID getCapitalizationJournalEntryId() { return capitalizationJournalEntryId; }
    public void setCapitalizationJournalEntryId(UUID capitalizationJournalEntryId) { this.capitalizationJournalEntryId = capitalizationJournalEntryId; }
    public CapitalizationSource getCapitalizationSource() { return capitalizationSource; }
    public void setCapitalizationSource(CapitalizationSource capitalizationSource) { this.capitalizationSource = capitalizationSource; }
    public UUID getCapitalizationVoucherId() { return capitalizationVoucherId; }
    public void setCapitalizationVoucherId(UUID capitalizationVoucherId) { this.capitalizationVoucherId = capitalizationVoucherId; }
    public UUID getCapitalizationFundingAccountId() { return capitalizationFundingAccountId; }
    public void setCapitalizationFundingAccountId(UUID capitalizationFundingAccountId) { this.capitalizationFundingAccountId = capitalizationFundingAccountId; }
    public BigDecimal getCapitalizationAmount() { return capitalizationAmount; }
    public void setCapitalizationAmount(BigDecimal capitalizationAmount) { this.capitalizationAmount = capitalizationAmount; }
    public String getCapitalizationIdempotencyKey() { return capitalizationIdempotencyKey; }
    public void setCapitalizationIdempotencyKey(String capitalizationIdempotencyKey) { this.capitalizationIdempotencyKey = capitalizationIdempotencyKey; }
    public UUID getCapitalizedBy() { return capitalizedBy; }
    public void setCapitalizedBy(UUID capitalizedBy) { this.capitalizedBy = capitalizedBy; }
    public OffsetDateTime getCapitalizedAt() { return capitalizedAt; }
    public void setCapitalizedAt(OffsetDateTime capitalizedAt) { this.capitalizedAt = capitalizedAt; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
}
