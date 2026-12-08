package com.virtualca.model.accounting;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "accounting_voucher", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"organization_id", "voucher_number"})
})
public class AccountingVoucher {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(name = "organization_id", nullable = false)
    private UUID organizationId;

    @Column(name = "voucher_number", nullable = false, length = 100)
    private String voucherNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "voucher_type", nullable = false, length = 50)
    private VoucherType voucherType;

    @Column(name = "voucher_date", nullable = false)
    private LocalDate voucherDate;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount = BigDecimal.ZERO;

    @Column(name = "allocated_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal allocatedAmount = BigDecimal.ZERO;

    @Column(name = "primary_account_id")
    private UUID primaryAccountId;

    @Column(name = "contra_account_id")
    private UUID contraAccountId;

    @Column(name = "customer_id")
    private UUID customerId;

    @Column(name = "supplier_id")
    private UUID supplierId;

    @Column(name = "financial_year_id")
    private UUID financialYearId;

    @Column(name = "accounting_period_id")
    private UUID accountingPeriodId;

    @Column(name = "reference_number", length = 100)
    private String referenceNumber;

    @Column(columnDefinition = "TEXT")
    private String narration;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, length = 20)
    private String status = "DRAFT";

    @Column(name = "journal_entry_id")
    private UUID journalEntryId;

    @Column(name = "reversal_of_voucher_id")
    private UUID reversalOfVoucherId;

    @Column(name = "reversed_by_voucher_id")
    private UUID reversedByVoucherId;

    @Column(name = "created_by_user_id")
    private UUID createdByUserId;

    @Column(name = "posted_by_user_id")
    private UUID postedByUserId;

    @Column(name = "posting_date")
    private OffsetDateTime postingDate;

    @OneToMany(mappedBy = "voucher", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("lineNumber ASC")
    private List<AccountingVoucherLine> lines = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    public AccountingVoucher() {}

    public void addLine(AccountingVoucherLine line) {
        if (line != null) {
            lines.add(line);
            line.setVoucher(this);
            line.setLineNumber(lines.size());
        }
    }

    public void clearLines() {
        lines.clear();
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
    public BigDecimal getAllocatedAmount() { return allocatedAmount != null ? allocatedAmount : BigDecimal.ZERO; }
    public void setAllocatedAmount(BigDecimal allocatedAmount) { this.allocatedAmount = allocatedAmount != null ? allocatedAmount : BigDecimal.ZERO; }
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
    public void setNarration(String narration) { this.narration = narration; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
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
    public List<AccountingVoucherLine> getLines() { return lines; }
    public void setLines(List<AccountingVoucherLine> lines) { this.lines = lines; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
}
