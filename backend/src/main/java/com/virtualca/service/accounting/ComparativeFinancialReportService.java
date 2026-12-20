package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.FinancialYear;
import com.virtualca.repository.accounting.FinancialYearRepository;
import com.virtualca.service.accounting.VarianceCalculator.Preference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class ComparativeFinancialReportService {

    private final FinancialReportService reportService;
    private final CostCentreReportService costCentreReportService;
    private final FinancialYearRepository fyRepository;

    public ComparativeFinancialReportService(FinancialReportService reportService,
                                             CostCentreReportService costCentreReportService,
                                             FinancialYearRepository fyRepository) {
        this.reportService = reportService;
        this.costCentreReportService = costCentreReportService;
        this.fyRepository = fyRepository;
    }

    private record ResolvedPeriods(ComparisonPreset preset,
                                   LocalDate curStart, LocalDate curEnd,
                                   LocalDate cmpStart, LocalDate cmpEnd,
                                   long curDays, long cmpDays,
                                   boolean unequalLengths, boolean overlap) {}

    private ResolvedPeriods resolvePeriods(UUID orgId,
                                           ComparisonPreset preset,
                                           LocalDate startDate, LocalDate endDate,
                                           UUID fyId,
                                           LocalDate cmpStartDate, LocalDate cmpEndDate,
                                           UUID cmpFyId) {
        ComparisonPreset effectivePreset = preset != null ? preset : ComparisonPreset.PREVIOUS_PERIOD;

        LocalDate curStart = startDate;
        LocalDate curEnd = endDate;
        FinancialYear curFy = null;
        if (fyId != null) {
            curFy = fyRepository.findById(fyId)
                    .filter(f -> f.getOrganizationId().equals(orgId))
                    .orElseThrow(() -> new ResourceNotFoundException("Financial year not found in this organization"));
            if (curStart == null) curStart = curFy.getStartDate();
            if (curEnd == null) curEnd = curFy.getEndDate();
        }
        if (curStart == null || curEnd == null) {
            throw new IllegalArgumentException("Current period startDate and endDate (or financialYearId) are required");
        }
        if (curStart.isAfter(curEnd)) {
            throw new IllegalArgumentException("Current period startDate cannot be after endDate");
        }

        LocalDate cmpStart = cmpStartDate;
        LocalDate cmpEnd = cmpEndDate;
        if (cmpFyId != null) {
            FinancialYear cmpFy = fyRepository.findById(cmpFyId)
                    .filter(f -> f.getOrganizationId().equals(orgId))
                    .orElseThrow(() -> new ResourceNotFoundException("Comparison financial year not found in this organization"));
            if (cmpStart == null) cmpStart = cmpFy.getStartDate();
            if (cmpEnd == null) cmpEnd = cmpFy.getEndDate();
        } else if (cmpStart == null || cmpEnd == null) {
            switch (effectivePreset) {
                case SAME_PERIOD_LAST_YEAR -> {
                    cmpStart = curStart.minusYears(1);
                    cmpEnd = curEnd.minusYears(1);
                }
                case PREVIOUS_FINANCIAL_YEAR -> {
                    if (curFy != null) {
                        LocalDate prevEnd = curFy.getStartDate().minusDays(1);
                        Optional<FinancialYear> prevFy = fyRepository
                                .findByOrganizationIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(orgId, prevEnd, prevEnd);
                        if (prevFy.isPresent()) {
                            cmpStart = prevFy.get().getStartDate();
                            cmpEnd = prevFy.get().getEndDate();
                        } else {
                            cmpStart = curFy.getStartDate().minusYears(1);
                            cmpEnd = curFy.getEndDate().minusYears(1);
                        }
                    } else {
                        cmpStart = curStart.minusYears(1);
                        cmpEnd = curEnd.minusYears(1);
                    }
                }
                case PREVIOUS_PERIOD, CUSTOM -> {
                    long len = ChronoUnit.DAYS.between(curStart, curEnd) + 1;
                    cmpEnd = curStart.minusDays(1);
                    cmpStart = cmpEnd.minusDays(len - 1);
                }
            }
        }

        if (cmpStart.isAfter(cmpEnd)) {
            throw new IllegalArgumentException("Comparison period startDate cannot be after endDate");
        }

        long curDays = ChronoUnit.DAYS.between(curStart, curEnd) + 1;
        long cmpDays = ChronoUnit.DAYS.between(cmpStart, cmpEnd) + 1;
        boolean overlap = !curEnd.isBefore(cmpStart) && !cmpEnd.isBefore(curStart);
        return new ResolvedPeriods(effectivePreset, curStart, curEnd, cmpStart, cmpEnd, curDays, cmpDays, curDays != cmpDays, overlap);
    }

    @Transactional(readOnly = true)
    public ComparativeProfitLossResponse getComparativeProfitLoss(UUID orgId,
                                                                  ComparisonPreset preset,
                                                                  LocalDate startDate, LocalDate endDate,
                                                                  UUID fyId,
                                                                  LocalDate cmpStartDate, LocalDate cmpEndDate,
                                                                  UUID cmpFyId,
                                                                  UUID costCentreId,
                                                                  boolean unallocatedOnly) {
        ResolvedPeriods rp = resolvePeriods(orgId, preset, startDate, endDate, fyId, cmpStartDate, cmpEndDate, cmpFyId);
        ComparativeProfitLossResponse resp = new ComparativeProfitLossResponse();
        resp.setPreset(rp.preset());
        resp.setCurrentStartDate(rp.curStart());
        resp.setCurrentEndDate(rp.curEnd());
        resp.setComparisonStartDate(rp.cmpStart());
        resp.setComparisonEndDate(rp.cmpEnd());
        resp.setCurrentPeriodDays(rp.curDays());
        resp.setComparisonPeriodDays(rp.cmpDays());
        resp.setUnequalPeriodLengths(rp.unequalLengths());
        resp.setRangesOverlap(rp.overlap());
        resp.setCostCentreId(costCentreId);
        resp.setUnallocatedOnly(unallocatedOnly);

        if (costCentreId != null || unallocatedOnly) {
            CostCentreProfitLossResponse cur = costCentreReportService.getProfitAndLoss(
                    orgId, rp.curStart(), rp.curEnd(), null, costCentreId, unallocatedOnly);
            CostCentreProfitLossResponse cmp = costCentreReportService.getProfitAndLoss(
                    orgId, rp.cmpStart(), rp.cmpEnd(), null, costCentreId, unallocatedOnly);

            resp.setTotalRevenue(VarianceCalculator.compute(cur.getTotalIncome(), cmp.getTotalIncome(), Preference.HIGHER_IS_BETTER));
            resp.setOtherIncome(VarianceCalculator.compute(BigDecimal.ZERO, BigDecimal.ZERO, Preference.HIGHER_IS_BETTER));
            resp.setTotalIncome(VarianceCalculator.compute(cur.getTotalIncome(), cmp.getTotalIncome(), Preference.HIGHER_IS_BETTER));
            resp.setCostOfGoodsSold(VarianceCalculator.compute(BigDecimal.ZERO, BigDecimal.ZERO, Preference.LOWER_IS_BETTER));
            resp.setGrossProfit(VarianceCalculator.compute(cur.getTotalIncome(), cmp.getTotalIncome(), Preference.HIGHER_IS_BETTER));
            resp.setOperatingExpenses(VarianceCalculator.compute(cur.getTotalExpenses(), cmp.getTotalExpenses(), Preference.LOWER_IS_BETTER));
            resp.setOtherExpenses(VarianceCalculator.compute(BigDecimal.ZERO, BigDecimal.ZERO, Preference.LOWER_IS_BETTER));
            resp.setTotalExpenses(VarianceCalculator.compute(cur.getTotalExpenses(), cmp.getTotalExpenses(), Preference.LOWER_IS_BETTER));
            resp.setNetProfit(VarianceCalculator.compute(cur.getNetProfit(), cmp.getNetProfit(), Preference.HIGHER_IS_BETTER));

            Map<UUID, BigDecimal> curAcc = new HashMap<>();
            Map<UUID, BigDecimal> cmpAcc = new HashMap<>();
            Map<UUID, CostCentreProfitLossResponse.AccountLine> meta = new LinkedHashMap<>();
            cur.getBuckets().forEach(b -> b.getAccounts().forEach(a -> {
                meta.put(a.getAccountId(), a);
                curAcc.merge(a.getAccountId(), a.getAmount(), BigDecimal::add);
            }));
            cmp.getBuckets().forEach(b -> b.getAccounts().forEach(a -> {
                meta.putIfAbsent(a.getAccountId(), a);
                cmpAcc.merge(a.getAccountId(), a.getAmount(), BigDecimal::add);
            }));
            List<ComparativeProfitLossResponse.ComparativeAccountRow> rows = new ArrayList<>();
            for (var entry : meta.entrySet()) {
                var a = entry.getValue();
                Preference pref = "EXPENSE".equalsIgnoreCase(a.getAccountType()) ? Preference.LOWER_IS_BETTER : Preference.HIGHER_IS_BETTER;
                rows.add(new ComparativeProfitLossResponse.ComparativeAccountRow(
                        a.getAccountId(), a.getAccountCode(), a.getAccountName(), a.getAccountType(),
                        VarianceCalculator.compute(curAcc.getOrDefault(a.getAccountId(), BigDecimal.ZERO),
                                cmpAcc.getOrDefault(a.getAccountId(), BigDecimal.ZERO), pref)));
            }
            rows.sort(Comparator.comparing(ComparativeProfitLossResponse.ComparativeAccountRow::getAccountCode));
            resp.setAccountRows(rows);
            return resp;
        }

        ProfitLossResponse cur = reportService.getProfitAndLoss(orgId, rp.curStart(), rp.curEnd());
        ProfitLossResponse cmp = reportService.getProfitAndLoss(orgId, rp.cmpStart(), rp.cmpEnd());

        resp.setTotalRevenue(VarianceCalculator.compute(cur.getTotalRevenue(), cmp.getTotalRevenue(), Preference.HIGHER_IS_BETTER));
        resp.setOtherIncome(VarianceCalculator.compute(cur.getOtherIncome(), cmp.getOtherIncome(), Preference.HIGHER_IS_BETTER));
        resp.setTotalIncome(VarianceCalculator.compute(cur.getTotalIncome(), cmp.getTotalIncome(), Preference.HIGHER_IS_BETTER));
        resp.setCostOfGoodsSold(VarianceCalculator.compute(cur.getCostOfGoodsSold(), cmp.getCostOfGoodsSold(), Preference.LOWER_IS_BETTER));
        resp.setGrossProfit(VarianceCalculator.compute(cur.getGrossProfit(), cmp.getGrossProfit(), Preference.HIGHER_IS_BETTER));
        resp.setOperatingExpenses(VarianceCalculator.compute(cur.getOperatingExpenses(), cmp.getOperatingExpenses(), Preference.LOWER_IS_BETTER));
        resp.setOtherExpenses(VarianceCalculator.compute(cur.getOtherExpenses(), cmp.getOtherExpenses(), Preference.LOWER_IS_BETTER));
        resp.setTotalExpenses(VarianceCalculator.compute(cur.getTotalExpenses(), cmp.getTotalExpenses(), Preference.LOWER_IS_BETTER));
        resp.setNetProfit(VarianceCalculator.compute(cur.getNetProfit(), cmp.getNetProfit(), Preference.HIGHER_IS_BETTER));

        List<ComparativeProfitLossResponse.ComparativeAccountRow> rows = new ArrayList<>();
        mergePnlLines(rows, cur.getRevenueItems(), cmp.getRevenueItems(), "REVENUE", Preference.HIGHER_IS_BETTER);
        mergePnlLines(rows, cur.getOtherIncomeItems(), cmp.getOtherIncomeItems(), "INCOME", Preference.HIGHER_IS_BETTER);
        mergePnlLines(rows, cur.getCogsItems(), cmp.getCogsItems(), "EXPENSE", Preference.LOWER_IS_BETTER);
        mergePnlLines(rows, cur.getOperatingExpenseItems(), cmp.getOperatingExpenseItems(), "EXPENSE", Preference.LOWER_IS_BETTER);
        mergePnlLines(rows, cur.getOtherExpenseItems(), cmp.getOtherExpenseItems(), "EXPENSE", Preference.LOWER_IS_BETTER);
        rows.sort(Comparator.comparing(ComparativeProfitLossResponse.ComparativeAccountRow::getAccountCode));
        resp.setAccountRows(rows);
        return resp;
    }

    @Transactional(readOnly = true)
    public ComparativeBalanceSheetResponse getComparativeBalanceSheet(UUID orgId,
                                                                      LocalDate currentAsOfDate,
                                                                      LocalDate comparisonAsOfDate) {
        if (currentAsOfDate == null || comparisonAsOfDate == null) {
            throw new IllegalArgumentException("Both currentAsOfDate and comparisonAsOfDate are required");
        }
        BalanceSheetResponse cur = reportService.getBalanceSheet(orgId, currentAsOfDate);
        BalanceSheetResponse cmp = reportService.getBalanceSheet(orgId, comparisonAsOfDate);

        ComparativeBalanceSheetResponse resp = new ComparativeBalanceSheetResponse();
        resp.setCurrentAsOfDate(currentAsOfDate);
        resp.setComparisonAsOfDate(comparisonAsOfDate);
        resp.setCurrentBalanced(cur.isBalanced());
        resp.setComparisonBalanced(cmp.isBalanced());
        resp.setCurrentImbalance(cur.getImbalanceAmount());
        resp.setComparisonImbalance(cmp.getImbalanceAmount());

        resp.setCurrentAssetsTotal(VarianceCalculator.compute(cur.getCurrentAssetsTotal(), cmp.getCurrentAssetsTotal(), Preference.HIGHER_IS_BETTER));
        resp.setFixedAssetsTotal(VarianceCalculator.compute(cur.getFixedAssetsTotal(), cmp.getFixedAssetsTotal(), Preference.HIGHER_IS_BETTER));
        resp.setTotalAssets(VarianceCalculator.compute(cur.getTotalAssets(), cmp.getTotalAssets(), Preference.HIGHER_IS_BETTER));
        resp.setCurrentLiabilitiesTotal(VarianceCalculator.compute(cur.getCurrentLiabilitiesTotal(), cmp.getCurrentLiabilitiesTotal(), Preference.NEUTRAL));
        resp.setLongTermLiabilitiesTotal(VarianceCalculator.compute(cur.getLongTermLiabilitiesTotal(), cmp.getLongTermLiabilitiesTotal(), Preference.NEUTRAL));
        resp.setTotalLiabilities(VarianceCalculator.compute(cur.getTotalLiabilities(), cmp.getTotalLiabilities(), Preference.NEUTRAL));
        resp.setCapitalEquity(VarianceCalculator.compute(cur.getCapitalEquity(), cmp.getCapitalEquity(), Preference.NEUTRAL));
        resp.setRetainedEarnings(VarianceCalculator.compute(cur.getRetainedEarnings(), cmp.getRetainedEarnings(), Preference.NEUTRAL));
        resp.setTotalEquity(VarianceCalculator.compute(cur.getTotalEquity(), cmp.getTotalEquity(), Preference.NEUTRAL));
        resp.setTotalLiabilitiesAndEquity(VarianceCalculator.compute(cur.getTotalLiabilitiesAndEquity(), cmp.getTotalLiabilitiesAndEquity(), Preference.NEUTRAL));

        mergePnlLines(resp.getAssetRows(), cur.getCurrentAssetItems(), cmp.getCurrentAssetItems(), AccountType.ASSET.name(), Preference.HIGHER_IS_BETTER);
        mergePnlLines(resp.getAssetRows(), cur.getFixedAssetItems(), cmp.getFixedAssetItems(), AccountType.ASSET.name(), Preference.HIGHER_IS_BETTER);
        mergePnlLines(resp.getLiabilityRows(), cur.getCurrentLiabilityItems(), cmp.getCurrentLiabilityItems(), AccountType.LIABILITY.name(), Preference.NEUTRAL);
        mergePnlLines(resp.getLiabilityRows(), cur.getLongTermLiabilityItems(), cmp.getLongTermLiabilityItems(), AccountType.LIABILITY.name(), Preference.NEUTRAL);
        mergePnlLines(resp.getEquityRows(), cur.getEquityItems(), cmp.getEquityItems(), AccountType.EQUITY.name(), Preference.NEUTRAL);
        resp.getAssetRows().sort(Comparator.comparing(ComparativeProfitLossResponse.ComparativeAccountRow::getAccountCode));
        resp.getLiabilityRows().sort(Comparator.comparing(ComparativeProfitLossResponse.ComparativeAccountRow::getAccountCode));
        resp.getEquityRows().sort(Comparator.comparing(ComparativeProfitLossResponse.ComparativeAccountRow::getAccountCode));
        return resp;
    }

    @Transactional(readOnly = true)
    public ComparativeTrialBalanceResponse getComparativeTrialBalance(UUID orgId,
                                                                      ComparisonPreset preset,
                                                                      LocalDate startDate, LocalDate endDate,
                                                                      UUID fyId,
                                                                      LocalDate cmpStartDate, LocalDate cmpEndDate,
                                                                      UUID cmpFyId,
                                                                      boolean includeZeroBalances) {
        ResolvedPeriods rp = resolvePeriods(orgId, preset, startDate, endDate, fyId, cmpStartDate, cmpEndDate, cmpFyId);
        TrialBalanceResponse cur = reportService.getTrialBalance(orgId, rp.curStart(), rp.curEnd(), null, null, includeZeroBalances);
        TrialBalanceResponse cmp = reportService.getTrialBalance(orgId, rp.cmpStart(), rp.cmpEnd(), null, null, includeZeroBalances);

        ComparativeTrialBalanceResponse resp = new ComparativeTrialBalanceResponse();
        resp.setPreset(rp.preset());
        resp.setCurrentStartDate(rp.curStart());
        resp.setCurrentEndDate(rp.curEnd());
        resp.setComparisonStartDate(rp.cmpStart());
        resp.setComparisonEndDate(rp.cmpEnd());
        resp.setCurrentPeriodDays(rp.curDays());
        resp.setComparisonPeriodDays(rp.cmpDays());
        resp.setUnequalPeriodLengths(rp.unequalLengths());
        resp.setCurrentBalanced(cur.isBalanced());
        resp.setComparisonBalanced(cmp.isBalanced());
        resp.setTotalDebit(VarianceCalculator.compute(cur.getTotalClosingDebit(), cmp.getTotalClosingDebit(), Preference.NEUTRAL));
        resp.setTotalCredit(VarianceCalculator.compute(cur.getTotalClosingCredit(), cmp.getTotalClosingCredit(), Preference.NEUTRAL));

        Map<UUID, TrialBalanceResponse.TrialBalanceItem> curMap = new LinkedHashMap<>();
        Map<UUID, TrialBalanceResponse.TrialBalanceItem> cmpMap = new LinkedHashMap<>();
        if (cur.getAccounts() != null) cur.getAccounts().forEach(i -> curMap.put(i.getAccountId(), i));
        if (cmp.getAccounts() != null) cmp.getAccounts().forEach(i -> cmpMap.put(i.getAccountId(), i));

        Set<UUID> allIds = new LinkedHashSet<>();
        allIds.addAll(curMap.keySet());
        allIds.addAll(cmpMap.keySet());

        List<ComparativeTrialBalanceResponse.TrialBalanceRow> rows = new ArrayList<>();
        for (UUID accId : allIds) {
            var ci = curMap.get(accId);
            var pi = cmpMap.get(accId);
            var ref = ci != null ? ci : pi;

            BigDecimal curClosing = ci != null ? ci.getClosingDebit().subtract(ci.getClosingCredit()) : BigDecimal.ZERO;
            BigDecimal cmpClosing = pi != null ? pi.getClosingDebit().subtract(pi.getClosingCredit()) : BigDecimal.ZERO;

            ComparativeTrialBalanceResponse.TrialBalanceRow row = new ComparativeTrialBalanceResponse.TrialBalanceRow();
            row.setAccountId(accId);
            row.setAccountCode(ref.getAccountCode());
            row.setAccountName(ref.getAccountName());
            row.setAccountType(ref.getAccountType() != null ? ref.getAccountType().name() : "");
            row.setCurrentDebit(ci != null ? ci.getPeriodDebit() : BigDecimal.ZERO);
            row.setCurrentCredit(ci != null ? ci.getPeriodCredit() : BigDecimal.ZERO);
            row.setCurrentClosingBalance(curClosing);
            row.setComparisonDebit(pi != null ? pi.getPeriodDebit() : BigDecimal.ZERO);
            row.setComparisonCredit(pi != null ? pi.getPeriodCredit() : BigDecimal.ZERO);
            row.setComparisonClosingBalance(cmpClosing);
            row.setClosingVariance(VarianceCalculator.compute(curClosing, cmpClosing, Preference.NEUTRAL));
            rows.add(row);
        }
        rows.sort(Comparator.comparing(ComparativeTrialBalanceResponse.TrialBalanceRow::getAccountCode));
        resp.setRows(rows);
        return resp;
    }

    @Transactional(readOnly = true)
    public ComparativeCashFlowResponse getComparativeCashFlow(UUID orgId,
                                                              ComparisonPreset preset,
                                                              LocalDate startDate, LocalDate endDate,
                                                              UUID fyId,
                                                              LocalDate cmpStartDate, LocalDate cmpEndDate,
                                                              UUID cmpFyId) {
        ResolvedPeriods rp = resolvePeriods(orgId, preset, startDate, endDate, fyId, cmpStartDate, cmpEndDate, cmpFyId);
        CashFlowResponse cur = reportService.getCashFlowStatement(orgId, rp.curStart(), rp.curEnd());
        CashFlowResponse cmp = reportService.getCashFlowStatement(orgId, rp.cmpStart(), rp.cmpEnd());

        ComparativeCashFlowResponse resp = new ComparativeCashFlowResponse();
        resp.setPreset(rp.preset());
        resp.setCurrentStartDate(rp.curStart());
        resp.setCurrentEndDate(rp.curEnd());
        resp.setComparisonStartDate(rp.cmpStart());
        resp.setComparisonEndDate(rp.cmpEnd());
        resp.setCurrentPeriodDays(rp.curDays());
        resp.setComparisonPeriodDays(rp.cmpDays());
        resp.setUnequalPeriodLengths(rp.unequalLengths());
        resp.setCurrentReconciled(cur.isReconciledWithLedger());
        resp.setComparisonReconciled(cmp.isReconciledWithLedger());
        resp.setOperatingActivities(VarianceCalculator.compute(cur.getOperatingActivitiesTotal(), cmp.getOperatingActivitiesTotal(), Preference.HIGHER_IS_BETTER));
        resp.setInvestingActivities(VarianceCalculator.compute(cur.getInvestingActivitiesTotal(), cmp.getInvestingActivitiesTotal(), Preference.NEUTRAL));
        resp.setFinancingActivities(VarianceCalculator.compute(cur.getFinancingActivitiesTotal(), cmp.getFinancingActivitiesTotal(), Preference.NEUTRAL));
        resp.setUnclassifiedActivities(VarianceCalculator.compute(cur.getUnclassifiedActivitiesTotal(), cmp.getUnclassifiedActivitiesTotal(), Preference.NEUTRAL));
        resp.setNetCashFlow(VarianceCalculator.compute(cur.getNetCashFlow(), cmp.getNetCashFlow(), Preference.HIGHER_IS_BETTER));
        resp.setOpeningCashBalance(VarianceCalculator.compute(cur.getOpeningCashBalance(), cmp.getOpeningCashBalance(), Preference.HIGHER_IS_BETTER));
        resp.setClosingCashBalance(VarianceCalculator.compute(cur.getClosingCashBalance(), cmp.getClosingCashBalance(), Preference.HIGHER_IS_BETTER));
        return resp;
    }

    public byte[] exportComparativeProfitLossCsv(ComparativeProfitLossResponse r) {
        StringBuilder sb = new StringBuilder();
        sb.append("Account Code,Account Name,Type,Current,Comparison,Variance,Variance %,Favorability\n");
        appendMetricCsvRow(sb, "", "Total Income", "SUMMARY", r.getTotalIncome());
        appendMetricCsvRow(sb, "", "Total Expenses", "SUMMARY", r.getTotalExpenses());
        appendMetricCsvRow(sb, "", "Net Profit / (Loss)", "SUMMARY", r.getNetProfit());
        for (var row : r.getAccountRows()) {
            appendMetricCsvRow(sb, row.getAccountCode(), row.getAccountName(), row.getAccountType(), row.getMetric());
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public byte[] exportComparativeBalanceSheetCsv(ComparativeBalanceSheetResponse r) {
        StringBuilder sb = new StringBuilder();
        sb.append("Account Code,Account Name,Type,Current,Comparison,Variance,Variance %,Favorability\n");
        appendMetricCsvRow(sb, "", "Total Assets", "SUMMARY", r.getTotalAssets());
        appendMetricCsvRow(sb, "", "Total Liabilities", "SUMMARY", r.getTotalLiabilities());
        appendMetricCsvRow(sb, "", "Total Equity", "SUMMARY", r.getTotalEquity());
        for (var row : r.getAssetRows()) {
            appendMetricCsvRow(sb, row.getAccountCode(), row.getAccountName(), row.getAccountType(), row.getMetric());
        }
        for (var row : r.getLiabilityRows()) {
            appendMetricCsvRow(sb, row.getAccountCode(), row.getAccountName(), row.getAccountType(), row.getMetric());
        }
        for (var row : r.getEquityRows()) {
            appendMetricCsvRow(sb, row.getAccountCode(), row.getAccountName(), row.getAccountType(), row.getMetric());
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public byte[] exportComparativeTrialBalanceCsv(ComparativeTrialBalanceResponse r) {
        StringBuilder sb = new StringBuilder();
        sb.append("Account Code,Account Name,Type,Current,Comparison,Variance,Variance %,Favorability\n");
        appendMetricCsvRow(sb, "", "Total Debit", "SUMMARY", r.getTotalDebit());
        appendMetricCsvRow(sb, "", "Total Credit", "SUMMARY", r.getTotalCredit());
        for (var row : r.getRows()) {
            appendMetricCsvRow(sb, row.getAccountCode(), row.getAccountName(), row.getAccountType(), row.getClosingVariance());
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public byte[] exportComparativeCashFlowCsv(ComparativeCashFlowResponse r) {
        StringBuilder sb = new StringBuilder();
        sb.append("Metric,Type,Current,Comparison,Variance,Variance %,Favorability\n");
        appendCashFlowCsvRow(sb, "Opening Cash", "SUMMARY", r.getOpeningCashBalance());
        appendCashFlowCsvRow(sb, "Operating Activities", "OPERATING", r.getOperatingActivities());
        appendCashFlowCsvRow(sb, "Investing Activities", "INVESTING", r.getInvestingActivities());
        appendCashFlowCsvRow(sb, "Financing Activities", "FINANCING", r.getFinancingActivities());
        appendCashFlowCsvRow(sb, "Unclassified Activities", "UNCLASSIFIED", r.getUnclassifiedActivities());
        appendCashFlowCsvRow(sb, "Net Cash Flow", "SUMMARY", r.getNetCashFlow());
        appendCashFlowCsvRow(sb, "Closing Cash", "SUMMARY", r.getClosingCashBalance());
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private void appendMetricCsvRow(StringBuilder sb, String code, String name, String type, VarianceMetric m) {
        sb.append(csvCell(code)).append(',')
          .append(csvCell(name)).append(',')
          .append(csvCell(type)).append(',')
          .append(m.getCurrentValue()).append(',')
          .append(m.getComparisonValue()).append(',')
          .append(m.getAbsoluteVariance()).append(',')
          .append(m.isPercentageNotApplicable() ? "N/A" : m.getPercentageVariance()).append(',')
          .append(m.getFavorability()).append('\n');
    }

    private void appendCashFlowCsvRow(StringBuilder sb, String name, String type, VarianceMetric m) {
        sb.append(csvCell(name)).append(',')
          .append(csvCell(type)).append(',')
          .append(m.getCurrentValue()).append(',')
          .append(m.getComparisonValue()).append(',')
          .append(m.getAbsoluteVariance()).append(',')
          .append(m.isPercentageNotApplicable() ? "N/A" : m.getPercentageVariance()).append(',')
          .append(m.getFavorability()).append('\n');
    }

    private String csvCell(String raw) {
        if (raw == null) return "";
        String s = raw;
        if (!s.isEmpty() && (s.charAt(0) == '=' || s.charAt(0) == '+' || s.charAt(0) == '-' || s.charAt(0) == '@')) {
            s = "'" + s;
        }
        if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
            s = "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    private void mergePnlLines(List<ComparativeProfitLossResponse.ComparativeAccountRow> target,
                               List<ProfitLossResponse.ReportLineItem> curItems,
                               List<ProfitLossResponse.ReportLineItem> cmpItems,
                               String accountType,
                               Preference pref) {
        Map<UUID, ProfitLossResponse.ReportLineItem> curMap = new LinkedHashMap<>();
        Map<UUID, ProfitLossResponse.ReportLineItem> cmpMap = new LinkedHashMap<>();
        if (curItems != null) curItems.forEach(i -> curMap.put(i.getAccountId(), i));
        if (cmpItems != null) cmpItems.forEach(i -> cmpMap.put(i.getAccountId(), i));

        Set<UUID> allIds = new LinkedHashSet<>();
        allIds.addAll(curMap.keySet());
        allIds.addAll(cmpMap.keySet());
        for (UUID id : allIds) {
            var c = curMap.get(id);
            var p = cmpMap.get(id);
            var ref = c != null ? c : p;
            target.add(new ComparativeProfitLossResponse.ComparativeAccountRow(
                    id, ref.getAccountCode(), ref.getAccountName(), accountType,
                    VarianceCalculator.compute(
                            c != null ? c.getAmount() : BigDecimal.ZERO,
                            p != null ? p.getAmount() : BigDecimal.ZERO,
                            pref)));
        }
    }
}
