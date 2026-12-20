package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.CostCentreAccountSummaryItem;
import com.virtualca.dto.accounting.CostCentreComparisonResponse;
import com.virtualca.dto.accounting.CostCentreProfitLossResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.accounting.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class CostCentreReportService {

    private static final int SCALE = 4;
    private static final UUID UNALLOCATED_KEY = new UUID(0L, 0L);

    private final JournalEntryLineRepository lineRepository;
    private final ChartOfAccountRepository accountRepository;
    private final CostCentreRepository costCentreRepository;
    private final FinancialYearRepository fyRepository;

    public CostCentreReportService(JournalEntryLineRepository lineRepository,
                                   ChartOfAccountRepository accountRepository,
                                   CostCentreRepository costCentreRepository,
                                   FinancialYearRepository fyRepository) {
        this.lineRepository = lineRepository;
        this.accountRepository = accountRepository;
        this.costCentreRepository = costCentreRepository;
        this.fyRepository = fyRepository;
    }

    @Transactional(readOnly = true)
    public CostCentreProfitLossResponse getProfitAndLoss(UUID orgId,
                                                         LocalDate startDate,
                                                         LocalDate endDate,
                                                         UUID financialYearId,
                                                         UUID costCentreId,
                                                         boolean unallocatedOnly) {
        DateRange range = resolveAndValidateRange(orgId, startDate, endDate, financialYearId);
        if (costCentreId != null && !unallocatedOnly) {
            costCentreRepository.findByIdAndOrganizationId(costCentreId, orgId)
                    .orElseThrow(() -> new ResourceNotFoundException("Cost centre not found in this organization"));
        }

        Map<UUID, ChartOfAccount> accountsById = accountRepository.findByOrganizationIdOrderByAccountCodeAsc(orgId)
                .stream().collect(Collectors.toMap(ChartOfAccount::getId, a -> a));
        Map<UUID, CostCentre> costCentresById = costCentreRepository.findByOrganizationIdOrderByCodeAsc(orgId)
                .stream().collect(Collectors.toMap(CostCentre::getId, c -> c));

        // Single SQL GROUP BY query excluding year-end closing journals from operating P&L
        List<Object[]> rows = lineRepository.aggregatePostedByCostCentreAndAccount(
                orgId, range.start(), range.end(), unallocatedOnly ? null : costCentreId, unallocatedOnly, true);

        Map<UUID, CostCentreProfitLossResponse.CostCentreBucket> bucketsByKey = new LinkedHashMap<>();
        BigDecimal totalIncome = BigDecimal.ZERO;
        BigDecimal totalExpenses = BigDecimal.ZERO;

        for (Object[] row : rows) {
            UUID ccId = (UUID) row[0];
            UUID accId = (UUID) row[1];
            ChartOfAccount acc = accountsById.get(accId);
            if (acc == null || acc.getAccountType() == null ||
                    (!acc.getAccountType().isIncome() && acc.getAccountType() != AccountType.EXPENSE)) {
                continue;
            }

            BigDecimal dr = row[2] != null ? (BigDecimal) row[2] : BigDecimal.ZERO;
            BigDecimal cr = row[3] != null ? (BigDecimal) row[3] : BigDecimal.ZERO;
            BigDecimal netAmount = acc.getAccountType().isIncome()
                    ? cr.subtract(dr).setScale(SCALE, RoundingMode.HALF_UP)
                    : dr.subtract(cr).setScale(SCALE, RoundingMode.HALF_UP);
            if (netAmount.compareTo(BigDecimal.ZERO) == 0) {
                continue;
            }

            UUID bucketKey = ccId != null ? ccId : UNALLOCATED_KEY;
            CostCentreProfitLossResponse.CostCentreBucket bucket = bucketsByKey.computeIfAbsent(bucketKey, k -> {
                CostCentreProfitLossResponse.CostCentreBucket b = new CostCentreProfitLossResponse.CostCentreBucket();
                if (UNALLOCATED_KEY.equals(k)) {
                    b.setCostCentreId(null);
                    b.setCostCentreCode("UNALLOCATED");
                    b.setCostCentreName("Unallocated");
                    b.setUnallocated(true);
                    b.setActive(true);
                } else {
                    CostCentre cc = costCentresById.get(k);
                    b.setCostCentreId(k);
                    b.setCostCentreCode(cc != null ? cc.getCode() : "UNKNOWN");
                    b.setCostCentreName(cc != null ? cc.getName() : "Unknown");
                    b.setUnallocated(false);
                    b.setActive(cc == null || cc.isActive());
                }
                return b;
            });

            bucket.getAccounts().add(new CostCentreProfitLossResponse.AccountLine(
                    acc.getId(), acc.getAccountCode(), acc.getAccountName(), acc.getAccountType().name(), netAmount));

            if (acc.getAccountType().isIncome()) {
                bucket.setIncome(bucket.getIncome().add(netAmount));
                totalIncome = totalIncome.add(netAmount);
            } else {
                bucket.setExpenses(bucket.getExpenses().add(netAmount));
                totalExpenses = totalExpenses.add(netAmount);
            }
        }

        List<CostCentreProfitLossResponse.CostCentreBucket> sortedBuckets = new ArrayList<>(bucketsByKey.values());
        sortedBuckets.sort(Comparator
                .comparing(CostCentreProfitLossResponse.CostCentreBucket::isUnallocated)
                .thenComparing(CostCentreProfitLossResponse.CostCentreBucket::getCostCentreCode, String.CASE_INSENSITIVE_ORDER));

        for (CostCentreProfitLossResponse.CostCentreBucket b : sortedBuckets) {
            b.setIncome(b.getIncome().setScale(SCALE, RoundingMode.HALF_UP));
            b.setExpenses(b.getExpenses().setScale(SCALE, RoundingMode.HALF_UP));
            b.setNetProfit(b.getIncome().subtract(b.getExpenses()).setScale(SCALE, RoundingMode.HALF_UP));
            b.getAccounts().sort(Comparator.comparing(CostCentreProfitLossResponse.AccountLine::getAccountCode));
        }

        CostCentreProfitLossResponse resp = new CostCentreProfitLossResponse();
        resp.setStartDate(range.start());
        resp.setEndDate(range.end());
        resp.setFinancialYearId(range.fyId());
        resp.setFinancialYearName(range.fyName());
        resp.setTotalIncome(totalIncome.setScale(SCALE, RoundingMode.HALF_UP));
        resp.setTotalExpenses(totalExpenses.setScale(SCALE, RoundingMode.HALF_UP));
        resp.setNetProfit(totalIncome.subtract(totalExpenses).setScale(SCALE, RoundingMode.HALF_UP));
        resp.setBuckets(sortedBuckets);
        return resp;
    }

    @Transactional(readOnly = true)
    public Page<CostCentreAccountSummaryItem> getAccountSummary(UUID orgId,
                                                                LocalDate startDate,
                                                                LocalDate endDate,
                                                                UUID financialYearId,
                                                                UUID costCentreId,
                                                                boolean unallocatedOnly,
                                                                int page,
                                                                int size) {
        DateRange range = resolveAndValidateRange(orgId, startDate, endDate, financialYearId);
        if (costCentreId != null && !unallocatedOnly) {
            costCentreRepository.findByIdAndOrganizationId(costCentreId, orgId)
                    .orElseThrow(() -> new ResourceNotFoundException("Cost centre not found in this organization"));
        }

        Map<UUID, ChartOfAccount> accountsById = accountRepository.findByOrganizationIdOrderByAccountCodeAsc(orgId)
                .stream().collect(Collectors.toMap(ChartOfAccount::getId, a -> a));
        Map<UUID, CostCentre> costCentresById = costCentreRepository.findByOrganizationIdOrderByCodeAsc(orgId)
                .stream().collect(Collectors.toMap(CostCentre::getId, c -> c));

        List<Object[]> rows = lineRepository.aggregatePostedByCostCentreAndAccount(
                orgId, range.start(), range.end(), unallocatedOnly ? null : costCentreId, unallocatedOnly, false);

        List<CostCentreAccountSummaryItem> items = new ArrayList<>();
        for (Object[] row : rows) {
            UUID ccId = (UUID) row[0];
            UUID accId = (UUID) row[1];
            ChartOfAccount acc = accountsById.get(accId);
            if (acc == null) continue;

            BigDecimal dr = (row[2] != null ? (BigDecimal) row[2] : BigDecimal.ZERO).setScale(SCALE, RoundingMode.HALF_UP);
            BigDecimal cr = (row[3] != null ? (BigDecimal) row[3] : BigDecimal.ZERO).setScale(SCALE, RoundingMode.HALF_UP);
            BigDecimal net = (acc.getNormalBalance() == NormalBalance.DEBIT ? dr.subtract(cr) : cr.subtract(dr))
                    .setScale(SCALE, RoundingMode.HALF_UP);

            CostCentreAccountSummaryItem item = new CostCentreAccountSummaryItem();
            if (ccId == null) {
                item.setCostCentreId(null);
                item.setCostCentreCode("UNALLOCATED");
                item.setCostCentreName("Unallocated");
                item.setUnallocated(true);
                item.setCostCentreActive(true);
            } else {
                CostCentre cc = costCentresById.get(ccId);
                item.setCostCentreId(ccId);
                item.setCostCentreCode(cc != null ? cc.getCode() : "UNKNOWN");
                item.setCostCentreName(cc != null ? cc.getName() : "Unknown");
                item.setUnallocated(false);
                item.setCostCentreActive(cc == null || cc.isActive());
            }
            item.setAccountId(accId);
            item.setAccountCode(acc.getAccountCode());
            item.setAccountName(acc.getAccountName());
            item.setAccountType(acc.getAccountType() != null ? acc.getAccountType().name() : "");
            item.setDebitTotal(dr);
            item.setCreditTotal(cr);
            item.setNetBalance(net);
            items.add(item);
        }

        items.sort(Comparator
                .comparing(CostCentreAccountSummaryItem::isUnallocated)
                .thenComparing(CostCentreAccountSummaryItem::getCostCentreCode, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(CostCentreAccountSummaryItem::getAccountCode, String.CASE_INSENSITIVE_ORDER));

        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        int from = Math.min(safePage * safeSize, items.size());
        int to = Math.min(from + safeSize, items.size());
        return new PageImpl<>(items.subList(from, to), PageRequest.of(safePage, safeSize), items.size());
    }

    @Transactional(readOnly = true)
    public CostCentreComparisonResponse getComparison(UUID orgId,
                                                      LocalDate startDate,
                                                      LocalDate endDate,
                                                      UUID financialYearId) {
        CostCentreProfitLossResponse pnl = getProfitAndLoss(orgId, startDate, endDate, financialYearId, null, false);
        CostCentreComparisonResponse resp = new CostCentreComparisonResponse();
        resp.setStartDate(pnl.getStartDate());
        resp.setEndDate(pnl.getEndDate());
        resp.setFinancialYearId(pnl.getFinancialYearId());
        resp.setFinancialYearName(pnl.getFinancialYearName());
        resp.setTotalIncome(pnl.getTotalIncome());
        resp.setTotalExpenses(pnl.getTotalExpenses());
        resp.setNetProfit(pnl.getNetProfit());

        for (CostCentreProfitLossResponse.CostCentreBucket b : pnl.getBuckets()) {
            CostCentreComparisonResponse.ComparisonRow r = new CostCentreComparisonResponse.ComparisonRow();
            r.setCostCentreId(b.getCostCentreId());
            r.setCostCentreCode(b.getCostCentreCode());
            r.setCostCentreName(b.getCostCentreName());
            r.setUnallocated(b.isUnallocated());
            r.setActive(b.isActive());
            r.setIncome(b.getIncome());
            r.setExpenses(b.getExpenses());
            r.setNetProfit(b.getNetProfit());
            resp.getRows().add(r);
        }
        return resp;
    }

    private record DateRange(LocalDate start, LocalDate end, UUID fyId, String fyName) {}

    private DateRange resolveAndValidateRange(UUID orgId, LocalDate startDate, LocalDate endDate, UUID fyId) {
        if (fyId != null) {
            FinancialYear fy = fyRepository.findById(fyId)
                    .filter(f -> f.getOrganizationId().equals(orgId))
                    .orElseThrow(() -> new ResourceNotFoundException("Financial year not found in this organization"));
            LocalDate s = startDate != null ? startDate : fy.getStartDate();
            LocalDate e = endDate != null ? endDate : fy.getEndDate();
            if (s.isAfter(e)) {
                throw new IllegalArgumentException("Start date cannot be after end date");
            }
            return new DateRange(s, e, fy.getId(), fy.getName());
        }
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("Start date cannot be after end date");
        }
        return new DateRange(startDate, endDate, null, null);
    }
}
