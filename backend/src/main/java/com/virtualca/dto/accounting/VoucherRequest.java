package com.virtualca.dto.accounting;

import com.virtualca.model.accounting.VoucherType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class VoucherRequest {

    @NotNull(message = "Voucher type is required")
    private VoucherType voucherType;

    @NotNull(message = "Voucher date is required")
    private LocalDate voucherDate;

    private BigDecimal amount;

    private UUID primaryAccountId;

    private UUID contraAccountId;

    private UUID customerId;

    private UUID supplierId;

    private UUID financialYearId;

    private UUID accountingPeriodId;

    @Size(max = 100)
    private String referenceNumber;

    private String narration;

    private String description;

    private boolean autoPost = true;

    @Valid
    private List<VoucherLineRequest> lines = new ArrayList<>();

    public VoucherRequest() {}

    public VoucherRequest(VoucherType voucherType, LocalDate voucherDate, BigDecimal amount,
                          UUID primaryAccountId, UUID contraAccountId, String referenceNumber, String narration) {
        this.voucherType = voucherType;
        this.voucherDate = voucherDate;
        this.amount = amount;
        this.primaryAccountId = primaryAccountId;
        this.contraAccountId = contraAccountId;
        this.referenceNumber = referenceNumber;
        this.narration = narration;
        this.description = narration;
    }

    public VoucherType getVoucherType() { return voucherType; }
    public void setVoucherType(VoucherType voucherType) { this.voucherType = voucherType; }
    public LocalDate getVoucherDate() { return voucherDate; }
    public void setVoucherDate(LocalDate voucherDate) { this.voucherDate = voucherDate; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public UUID getPrimaryAccountId() { return primaryAccountId; }
    public void setPrimaryAccountId(UUID primaryAccountId) { this.primaryAccountId = primaryAccountId; }
    public UUID getContraAccountId() { return contraAccountId; }
    public void setContraAccountId(UUID contraAccountId) { this.contraAccountId = contraAccountId; }
    public UUID getCustomerId() { return customerId; }
    public void setCustomerId(UUID customerId) { this.customerId = customerId; }
    public UUID getSupplierId() { return supplierId; }
    public void setSupplierId(UUID supplierId) { this.supplierId = supplierId; }
    public UUID getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(UUID financialYearId) { this.financialYearId = financialYearId; }
    public UUID getAccountingPeriodId() { return accountingPeriodId; }
    public void setAccountingPeriodId(UUID accountingPeriodId) { this.accountingPeriodId = accountingPeriodId; }
    public String getReferenceNumber() { return referenceNumber; }
    public void setReferenceNumber(String referenceNumber) { this.referenceNumber = referenceNumber; }
    public String getNarration() { return narration; }
    public void setNarration(String narration) {
        this.narration = narration;
        if (this.description == null) this.description = narration;
    }
    public String getDescription() { return description != null ? description : narration; }
    public void setDescription(String description) {
        this.description = description;
        if (this.narration == null) this.narration = description;
    }
    public boolean isAutoPost() { return autoPost; }
    public void setAutoPost(boolean autoPost) { this.autoPost = autoPost; }
    public List<VoucherLineRequest> getLines() { return lines; }
    public void setLines(List<VoucherLineRequest> lines) { this.lines = lines != null ? lines : new ArrayList<>(); }
}
