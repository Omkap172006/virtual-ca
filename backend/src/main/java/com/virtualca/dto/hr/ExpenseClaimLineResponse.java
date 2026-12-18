package com.virtualca.dto.hr;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class ExpenseClaimLineResponse {

    private UUID id;
    private UUID expenseCategoryId;
    private String categoryCode;
    private String categoryName;
    private UUID glAccountId;
    private LocalDate expenseDate;
    private String merchantName;
    private String description;
    private BigDecimal amount;
    private String vendorGstin;
    private BigDecimal gstAmount;
    private String invoiceReference;
    private int displayOrder;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getExpenseCategoryId() { return expenseCategoryId; }
    public void setExpenseCategoryId(UUID expenseCategoryId) { this.expenseCategoryId = expenseCategoryId; }
    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    public UUID getGlAccountId() { return glAccountId; }
    public void setGlAccountId(UUID glAccountId) { this.glAccountId = glAccountId; }
    public LocalDate getExpenseDate() { return expenseDate; }
    public void setExpenseDate(LocalDate expenseDate) { this.expenseDate = expenseDate; }
    public String getMerchantName() { return merchantName; }
    public void setMerchantName(String merchantName) { this.merchantName = merchantName; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getVendorGstin() { return vendorGstin; }
    public void setVendorGstin(String vendorGstin) { this.vendorGstin = vendorGstin; }
    public BigDecimal getGstAmount() { return gstAmount; }
    public void setGstAmount(BigDecimal gstAmount) { this.gstAmount = gstAmount; }
    public String getInvoiceReference() { return invoiceReference; }
    public void setInvoiceReference(String invoiceReference) { this.invoiceReference = invoiceReference; }
    public int getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(int displayOrder) { this.displayOrder = displayOrder; }
}
