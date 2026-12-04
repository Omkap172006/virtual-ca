package com.virtualca.dto.accounting;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class CashFlowResponse {

    private LocalDate startDate;
    private LocalDate endDate;
    private UUID financialYearId;
    private String financialYearName;
    private UUID accountingPeriodId;
    private String periodName;

    private BigDecimal operatingActivitiesTotal = BigDecimal.ZERO;
    private BigDecimal investingActivitiesTotal = BigDecimal.ZERO;
    private BigDecimal financingActivitiesTotal = BigDecimal.ZERO;
    private BigDecimal unclassifiedActivitiesTotal = BigDecimal.ZERO;
    private BigDecimal netCashFlow = BigDecimal.ZERO;

    private BigDecimal openingCashBalance = BigDecimal.ZERO;
    private BigDecimal closingCashBalance = BigDecimal.ZERO;
    private BigDecimal ledgerClosingCashBalance = BigDecimal.ZERO;

    private boolean isReconciledWithLedger = true;
    private BigDecimal reconciliationDiscrepancy = BigDecimal.ZERO;

    private List<ProfitLossResponse.ReportLineItem> operatingItems = new ArrayList<>();
    private List<ProfitLossResponse.ReportLineItem> investingItems = new ArrayList<>();
    private List<ProfitLossResponse.ReportLineItem> financingItems = new ArrayList<>();
    private List<ProfitLossResponse.ReportLineItem> unclassifiedItems = new ArrayList<>();

    public CashFlowResponse() {}

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }

    public UUID getFinancialYearId() { return financialYearId; }
    public void setFinancialYearId(UUID financialYearId) { this.financialYearId = financialYearId; }

    public String getFinancialYearName() { return financialYearName; }
    public void setFinancialYearName(String financialYearName) { this.financialYearName = financialYearName; }

    public UUID getAccountingPeriodId() { return accountingPeriodId; }
    public void setAccountingPeriodId(UUID accountingPeriodId) { this.accountingPeriodId = accountingPeriodId; }

    public String getPeriodName() { return periodName; }
    public void setPeriodName(String periodName) { this.periodName = periodName; }

    public BigDecimal getOperatingActivitiesTotal() { return operatingActivitiesTotal; }
    public void setOperatingActivitiesTotal(BigDecimal operatingActivitiesTotal) { this.operatingActivitiesTotal = operatingActivitiesTotal; }

    public BigDecimal getInvestingActivitiesTotal() { return investingActivitiesTotal; }
    public void setInvestingActivitiesTotal(BigDecimal investingActivitiesTotal) { this.investingActivitiesTotal = investingActivitiesTotal; }

    public BigDecimal getFinancingActivitiesTotal() { return financingActivitiesTotal; }
    public void setFinancingActivitiesTotal(BigDecimal financingActivitiesTotal) { this.financingActivitiesTotal = financingActivitiesTotal; }

    public BigDecimal getUnclassifiedActivitiesTotal() { return unclassifiedActivitiesTotal; }
    public void setUnclassifiedActivitiesTotal(BigDecimal unclassifiedActivitiesTotal) { this.unclassifiedActivitiesTotal = unclassifiedActivitiesTotal; }

    public BigDecimal getNetCashFlow() { return netCashFlow; }
    public void setNetCashFlow(BigDecimal netCashFlow) { this.netCashFlow = netCashFlow; }

    public BigDecimal getOpeningCashBalance() { return openingCashBalance; }
    public void setOpeningCashBalance(BigDecimal openingCashBalance) { this.openingCashBalance = openingCashBalance; }

    @JsonProperty("beginningCashBalance")
    public BigDecimal getBeginningCashBalance() { return openingCashBalance; }

    public BigDecimal getClosingCashBalance() { return closingCashBalance; }
    public void setClosingCashBalance(BigDecimal closingCashBalance) { this.closingCashBalance = closingCashBalance; }

    @JsonProperty("endingCashBalance")
    public BigDecimal getEndingCashBalance() { return closingCashBalance; }

    public BigDecimal getLedgerClosingCashBalance() { return ledgerClosingCashBalance; }
    public void setLedgerClosingCashBalance(BigDecimal ledgerClosingCashBalance) { this.ledgerClosingCashBalance = ledgerClosingCashBalance; }

    @JsonProperty("isReconciledWithLedger")
    public boolean isReconciledWithLedger() { return isReconciledWithLedger; }
    public void setReconciledWithLedger(boolean reconciledWithLedger) { isReconciledWithLedger = reconciledWithLedger; }

    @JsonProperty("reconciledWithLedger")
    public boolean getReconciledWithLedger() { return isReconciledWithLedger; }

    public BigDecimal getReconciliationDiscrepancy() { return reconciliationDiscrepancy; }
    public void setReconciliationDiscrepancy(BigDecimal reconciliationDiscrepancy) { this.reconciliationDiscrepancy = reconciliationDiscrepancy; }

    public List<ProfitLossResponse.ReportLineItem> getOperatingItems() { return operatingItems; }
    public void setOperatingItems(List<ProfitLossResponse.ReportLineItem> operatingItems) { this.operatingItems = operatingItems; }

    public List<ProfitLossResponse.ReportLineItem> getInvestingItems() { return investingItems; }
    public void setInvestingItems(List<ProfitLossResponse.ReportLineItem> investingItems) { this.investingItems = investingItems; }

    public List<ProfitLossResponse.ReportLineItem> getFinancingItems() { return financingItems; }
    public void setFinancingItems(List<ProfitLossResponse.ReportLineItem> financingItems) { this.financingItems = financingItems; }

    public List<ProfitLossResponse.ReportLineItem> getUnclassifiedItems() { return unclassifiedItems; }
    public void setUnclassifiedItems(List<ProfitLossResponse.ReportLineItem> unclassifiedItems) { this.unclassifiedItems = unclassifiedItems; }
}
