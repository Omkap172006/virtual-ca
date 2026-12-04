package com.virtualca.dto.accounting;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class PartyLedgerResponse {

    private UUID partyId;
    private String partyCode;
    private String partyName;
    private String partyType; // "CUSTOMER" or "SUPPLIER"
    private UUID linkedAccountId;
    private String linkedAccountCode;
    private String linkedAccountName;
    private BigDecimal openingBalance = BigDecimal.ZERO;
    private BigDecimal closingBalance = BigDecimal.ZERO;
    private BigDecimal totalDebit = BigDecimal.ZERO;
    private BigDecimal totalCredit = BigDecimal.ZERO;
    private BigDecimal outstandingBalance = BigDecimal.ZERO;
    private BigDecimal creditLimit = BigDecimal.ZERO;
    private List<PartyTransactionItem> transactions = new ArrayList<>();

    public PartyLedgerResponse() {}

    public UUID getPartyId() { return partyId; }
    public void setPartyId(UUID partyId) { this.partyId = partyId; }
    public String getPartyCode() { return partyCode; }
    public void setPartyCode(String partyCode) { this.partyCode = partyCode; }
    public String getPartyName() { return partyName; }
    public void setPartyName(String partyName) { this.partyName = partyName; }
    public String getPartyType() { return partyType; }
    public void setPartyType(String partyType) { this.partyType = partyType; }
    public UUID getLinkedAccountId() { return linkedAccountId; }
    public void setLinkedAccountId(UUID linkedAccountId) { this.linkedAccountId = linkedAccountId; }
    public String getLinkedAccountCode() { return linkedAccountCode; }
    public void setLinkedAccountCode(String linkedAccountCode) { this.linkedAccountCode = linkedAccountCode; }
    public String getLinkedAccountName() { return linkedAccountName; }
    public void setLinkedAccountName(String linkedAccountName) { this.linkedAccountName = linkedAccountName; }
    public BigDecimal getOpeningBalance() { return openingBalance; }
    public void setOpeningBalance(BigDecimal openingBalance) { this.openingBalance = openingBalance; }
    public BigDecimal getClosingBalance() { return closingBalance; }
    public void setClosingBalance(BigDecimal closingBalance) { this.closingBalance = closingBalance; }
    public BigDecimal getTotalDebit() { return totalDebit; }
    public void setTotalDebit(BigDecimal totalDebit) { this.totalDebit = totalDebit; }
    public BigDecimal getTotalCredit() { return totalCredit; }
    public void setTotalCredit(BigDecimal totalCredit) { this.totalCredit = totalCredit; }
    public BigDecimal getOutstandingBalance() { return outstandingBalance; }
    public void setOutstandingBalance(BigDecimal outstandingBalance) { this.outstandingBalance = outstandingBalance; }
    public BigDecimal getCreditLimit() { return creditLimit; }
    public void setCreditLimit(BigDecimal creditLimit) { this.creditLimit = creditLimit; }
    public List<PartyTransactionItem> getTransactions() { return transactions; }
    public void setTransactions(List<PartyTransactionItem> transactions) { this.transactions = transactions; }
}

