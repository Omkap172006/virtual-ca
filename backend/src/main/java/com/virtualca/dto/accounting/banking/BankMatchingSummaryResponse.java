package com.virtualca.dto.accounting.banking;

import java.math.BigDecimal;
import java.util.UUID;

public class BankMatchingSummaryResponse {
    private UUID bankAccountId;
    private long totalTransactions;
    private long unmatchedCount;
    private long partialCount;
    private long matchedCount;
    private long ignoredCount;
    private BigDecimal totalStatementAmount = BigDecimal.ZERO;
    private BigDecimal matchedStatementAmount = BigDecimal.ZERO;
    private BigDecimal unmatchedStatementAmount = BigDecimal.ZERO;
    private long eligibleBookEntriesCount;
    private BigDecimal totalBookAmount = BigDecimal.ZERO;
    private BigDecimal matchedBookAmount = BigDecimal.ZERO;
    private BigDecimal unmatchedBookAmount = BigDecimal.ZERO;

    public UUID getBankAccountId() { return bankAccountId; }
    public void setBankAccountId(UUID bankAccountId) { this.bankAccountId = bankAccountId; }
    public long getTotalTransactions() { return totalTransactions; }
    public void setTotalTransactions(long totalTransactions) { this.totalTransactions = totalTransactions; }
    public long getUnmatchedCount() { return unmatchedCount; }
    public void setUnmatchedCount(long unmatchedCount) { this.unmatchedCount = unmatchedCount; }
    public long getPartialCount() { return partialCount; }
    public void setPartialCount(long partialCount) { this.partialCount = partialCount; }
    public long getMatchedCount() { return matchedCount; }
    public void setMatchedCount(long matchedCount) { this.matchedCount = matchedCount; }
    public long getIgnoredCount() { return ignoredCount; }
    public void setIgnoredCount(long ignoredCount) { this.ignoredCount = ignoredCount; }
    public BigDecimal getTotalStatementAmount() { return totalStatementAmount; }
    public void setTotalStatementAmount(BigDecimal totalStatementAmount) { this.totalStatementAmount = totalStatementAmount; }
    public BigDecimal getMatchedStatementAmount() { return matchedStatementAmount; }
    public void setMatchedStatementAmount(BigDecimal matchedStatementAmount) { this.matchedStatementAmount = matchedStatementAmount; }
    public BigDecimal getUnmatchedStatementAmount() { return unmatchedStatementAmount; }
    public void setUnmatchedStatementAmount(BigDecimal unmatchedStatementAmount) { this.unmatchedStatementAmount = unmatchedStatementAmount; }
    public long getEligibleBookEntriesCount() { return eligibleBookEntriesCount; }
    public void setEligibleBookEntriesCount(long eligibleBookEntriesCount) { this.eligibleBookEntriesCount = eligibleBookEntriesCount; }
    public BigDecimal getTotalBookAmount() { return totalBookAmount; }
    public void setTotalBookAmount(BigDecimal totalBookAmount) { this.totalBookAmount = totalBookAmount; }
    public BigDecimal getMatchedBookAmount() { return matchedBookAmount; }
    public void setMatchedBookAmount(BigDecimal matchedBookAmount) { this.matchedBookAmount = matchedBookAmount; }
    public BigDecimal getUnmatchedBookAmount() { return unmatchedBookAmount; }
    public void setUnmatchedBookAmount(BigDecimal unmatchedBookAmount) { this.unmatchedBookAmount = unmatchedBookAmount; }
}
