package com.virtualca.dto.hr;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class ExpenseReimbursementRequest {

    @NotNull(message = "Expense claim ID is required")
    private UUID expenseClaimId;

    @NotNull(message = "Payment bank/cash account is required")
    private UUID paymentAccountId;

    @NotNull(message = "Payment amount is required")
    @DecimalMin(value = "0.01", message = "Payment amount must be positive")
    private BigDecimal paymentAmount;

    @NotNull(message = "Payment date is required")
    private LocalDate paymentDate;

    @Size(max = 120, message = "Payment reference must be at most 120 characters")
    private String paymentReference;

    @Size(max = 500, message = "Narration must be at most 500 characters")
    private String narration;

    public UUID getExpenseClaimId() { return expenseClaimId; }
    public void setExpenseClaimId(UUID expenseClaimId) { this.expenseClaimId = expenseClaimId; }
    public UUID getPaymentAccountId() { return paymentAccountId; }
    public void setPaymentAccountId(UUID paymentAccountId) { this.paymentAccountId = paymentAccountId; }
    public BigDecimal getPaymentAmount() { return paymentAmount; }
    public void setPaymentAmount(BigDecimal paymentAmount) { this.paymentAmount = paymentAmount; }
    public LocalDate getPaymentDate() { return paymentDate; }
    public void setPaymentDate(LocalDate paymentDate) { this.paymentDate = paymentDate; }
    public String getPaymentReference() { return paymentReference; }
    public void setPaymentReference(String paymentReference) { this.paymentReference = paymentReference; }
    public String getNarration() { return narration; }
    public void setNarration(String narration) { this.narration = narration; }
}
