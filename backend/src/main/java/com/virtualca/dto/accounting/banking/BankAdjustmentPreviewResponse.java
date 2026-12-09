package com.virtualca.dto.accounting.banking;

import com.virtualca.model.accounting.BankAdjustmentCategory;
import com.virtualca.model.accounting.BankTransactionDirection;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class BankAdjustmentPreviewResponse {
    private UUID bankAccountId;
    private UUID bankStatementTransactionId;
    private LocalDate transactionDate;
    private BankAdjustmentCategory category;
    private BankTransactionDirection direction;
    private BigDecimal amount;
    private BigDecimal remainingEligibleAmount;
    private String narration;
    private List<BankAdjustmentPreviewLineDto> lines = new ArrayList<>();

    public UUID getBankAccountId() { return bankAccountId; }
    public void setBankAccountId(UUID bankAccountId) { this.bankAccountId = bankAccountId; }
    public UUID getBankStatementTransactionId() { return bankStatementTransactionId; }
    public void setBankStatementTransactionId(UUID bankStatementTransactionId) { this.bankStatementTransactionId = bankStatementTransactionId; }
    public LocalDate getTransactionDate() { return transactionDate; }
    public void setTransactionDate(LocalDate transactionDate) { this.transactionDate = transactionDate; }
    public BankAdjustmentCategory getCategory() { return category; }
    public void setCategory(BankAdjustmentCategory category) { this.category = category; }
    public BankTransactionDirection getDirection() { return direction; }
    public void setDirection(BankTransactionDirection direction) { this.direction = direction; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public BigDecimal getRemainingEligibleAmount() { return remainingEligibleAmount; }
    public void setRemainingEligibleAmount(BigDecimal remainingEligibleAmount) { this.remainingEligibleAmount = remainingEligibleAmount; }
    public String getNarration() { return narration; }
    public void setNarration(String narration) { this.narration = narration; }
    public List<BankAdjustmentPreviewLineDto> getLines() { return lines; }
    public void setLines(List<BankAdjustmentPreviewLineDto> lines) { this.lines = lines != null ? lines : new ArrayList<>(); }
}
