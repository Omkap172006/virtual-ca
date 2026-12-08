package com.virtualca.dto.accounting;

import com.virtualca.model.accounting.VoucherType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class VoucherResponse {

    private UUID id;
    private UUID organizationId;
    private String voucherNumber;
    private VoucherType voucherType;
    private LocalDate voucherDate;
    private BigDecimal amount;
    private BigDecimal allocatedAmount = BigDecimal.ZERO;
    private UUID primaryAccountId;
    private String primaryAccountName;
    private UUID contraAccountId;
    private String contraAccountName;
    private UUID customerId;
    private String customerName;
    private UUID supplierId;
    private String supplierName;
    private UUID financialYearId;
    private UUID accountingPeriodId;
    private String referenceNumber;
    private String narration;
    private String description;
    private String status;
    private UUID journalEntryId;
    private String journalEntryNumber;
    private UUID reversalOfVoucherId;
    private UUID reversedByVoucherId;
    private UUID createdByUserId;
    private UUID postedByUserId;
    private OffsetDateTime postingDate;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
    private BigDecimal totalDebit = BigDecimal.ZERO;
    private BigDecimal totalCredit = BigDecimal.ZERO;
    private List<VoucherLineResponse> lines = new ArrayList<>();

    public VoucherResponse() {}

    public VoucherResponse(UUID id, UUID organizationId, String voucherNumber, VoucherType voucherType,
                           LocalDate voucherDate, BigDecimal amount, UUID primaryAccountId, String primaryAccountName,
                           UUID contraAccountId, String contraAccountName, String referenceNumber,
                           String narration, String status, UUID journalEntryId, OffsetDateTime createdAt) {
        this.id = id;
        this.organizationId = organizationId;
        this.voucherNumber = voucherNumber;
        this.voucherType = voucherType;
        this.voucherDate = voucherDate;
        this.amount = amount;
        this.primaryAccountId = primaryAccountId;
        this.primaryAccountName = primaryAccountName;
        this.contraAccountId = contraAccountId;
        this.contraAccountName = contraAccountName;
        this.referenceNumber = referenceNumber;
        this.narration = narration;
        this.description = narration;
        this.status = status;
        this.journalEntryId = journalEntryId;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getOrganizationId() { return organizationId; }
    public void setOrganizationId(UUID organizationId) { this.organizationId = organizationId; }
    public String getVoucherNumber() { return voucherNumber; }
    public void setVoucherNumber(String voucherNumber) { this.voucherNumber = voucherNumber; }
    public VoucherType getVoucherType() { return voucherType; }
    public void setVoucherType(VoucherType voucherType) { this.voucherType = voucherType; }
    public LocalDate getVoucherDate() { return voucherDate; }
    public void setVoucherDate(LocalDate voucherDate) { this.voucherDate = voucherDate; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public UUID getPrimaryAccountId() { return primaryAccountId; }
    public void setPrimaryAccountId(UUID primaryAccountId) { this.primaryAccountId = primaryAccountId; }
    public String getPrimaryAccountName() { return primaryAccountName; }
    public void setPrimaryAccountName(String primaryAccountName) { this.primaryAccountName = primaryAccountName; }
    public UUID getContraAccountId() { return contraAccountId; }
    public void setContraAccountId(UUID contraAccountId) { this.contraAccountId = contraAccountId; }
    public String getContraAccountName() { return contraAccountName; }
    public void setContraAccountName(String contraAccountName) { this.contraAccountName = contraAccountName; }
    public UUID getCustomerId() { return customerId; }
    public void setCustomerId(UUID customerId) { this.customerId = customerId; }
    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }
    public UUID getSupplierId() { return supplierId; }
    public void setSupplierId(UUID supplierId) { this.supplierId = supplierId; }
    public String getSupplierName() { return supplierName; }
    public void setSupplierName(String supplierName) { this.supplierName = supplierName; }
    public UUID getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(UUID financialYearId) { this.financialYearId = financialYearId; }
    public UUID getAccountingPeriodId() { return accountingPeriodId; }
    public void setAccountingPeriodId(UUID accountingPeriodId) { this.accountingPeriodId = accountingPeriodId; }
    public String getReferenceNumber() { return referenceNumber; }
    public void setReferenceNumber(String referenceNumber) { this.referenceNumber = referenceNumber; }
    public String getNarration() { return narration; }
    public void setNarration(String narration) { this.narration = narration; }
    public String getDescription() { return description != null ? description : narration; }
    public void setDescription(String description) { this.description = description; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public String getJournalEntryNumber() { return journalEntryNumber; }
    public void setJournalEntryNumber(String journalEntryNumber) { this.journalEntryNumber = journalEntryNumber; }
    public UUID getReversalOfVoucherId() { return reversalOfVoucherId; }
    public void setReversalOfVoucherId(UUID reversalOfVoucherId) { this.reversalOfVoucherId = reversalOfVoucherId; }
    public UUID getReversedByVoucherId() { return reversedByVoucherId; }
    public void setReversedByVoucherId(UUID reversedByVoucherId) { this.reversedByVoucherId = reversedByVoucherId; }
    public UUID getCreatedByUserId() { return createdByUserId; }
    public void setCreatedByUserId(UUID createdByUserId) { this.createdByUserId = createdByUserId; }
    public UUID getPostedByUserId() { return postedByUserId; }
    public void setPostedByUserId(UUID postedByUserId) { this.postedByUserId = postedByUserId; }
    public OffsetDateTime getPostingDate() { return postingDate; }
    public void setPostingDate(OffsetDateTime postingDate) { this.postingDate = postingDate; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
    public BigDecimal getTotalDebit() { return totalDebit; }
    public void setTotalDebit(BigDecimal totalDebit) { this.totalDebit = totalDebit; }
    public BigDecimal getTotalCredit() { return totalCredit; }
    public void setTotalCredit(BigDecimal totalCredit) { this.totalCredit = totalCredit; }
    public List<VoucherLineResponse> getLines() { return lines; }
    public void setLines(List<VoucherLineResponse> lines) { this.lines = lines != null ? lines : new ArrayList<>(); }
    public BigDecimal getAllocatedAmount() { return allocatedAmount != null ? allocatedAmount : BigDecimal.ZERO; }
    public void setAllocatedAmount(BigDecimal allocatedAmount) { this.allocatedAmount = allocatedAmount != null ? allocatedAmount : BigDecimal.ZERO; }
}
