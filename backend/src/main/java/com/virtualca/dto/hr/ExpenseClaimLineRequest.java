package com.virtualca.dto.hr;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class ExpenseClaimLineRequest {

    @NotNull(message = "Expense category is required")
    private UUID expenseCategoryId;

    @NotNull(message = "Expense date is required")
    private LocalDate expenseDate;

    @Size(max = 150)
    private String merchantName;

    @Size(max = 500)
    private String description;

    @NotNull(message = "Line amount is required")
    @DecimalMin(value = "0.01", message = "Line amount must be positive")
    private BigDecimal amount;

    @Size(max = 15)
    private String vendorGstin;

    @DecimalMin(value = "0.0", message = "GST amount cannot be negative")
    private BigDecimal gstAmount;

    @Size(max = 100)
    private String invoiceReference;

    public UUID getExpenseCategoryId() { return expenseCategoryId; }
    public void setExpenseCategoryId(UUID expenseCategoryId) { this.expenseCategoryId = expenseCategoryId; }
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
}
