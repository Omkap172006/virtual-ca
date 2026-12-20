package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.Organization;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.accounting.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class FinancialReportService {

    private final ChartOfAccountRepository accountRepository;
    private final JournalEntryRepository entryRepository;
    private final JournalEntryLineRepository lineRepository;
    private final OrganizationRepository organizationRepository;
    private final DoubleEntryAccountingEngine doubleEntryEngine;
    private final AccountingVoucherRepository voucherRepository;
    private final FinancialYearRepository financialYearRepository;
    private final AccountingPeriodRepository periodRepository;

    public FinancialReportService(ChartOfAccountRepository accountRepository,
                                  JournalEntryRepository entryRepository,
                                  JournalEntryLineRepository lineRepository,
                                  OrganizationRepository organizationRepository,
                                  DoubleEntryAccountingEngine doubleEntryEngine) {
        this(accountRepository, entryRepository, lineRepository, organizationRepository, doubleEntryEngine, null, null, null);
    }

    public FinancialReportService(ChartOfAccountRepository accountRepository,
                                  JournalEntryRepository entryRepository,
                                  JournalEntryLineRepository lineRepository,
                                  OrganizationRepository organizationRepository,
                                  DoubleEntryAccountingEngine doubleEntryEngine,
                                  AccountingVoucherRepository voucherRepository) {
        this(accountRepository, entryRepository, lineRepository, organizationRepository, doubleEntryEngine, voucherRepository, null, null);
    }

    @Autowired
    public FinancialReportService(ChartOfAccountRepository accountRepository,
                                  JournalEntryRepository entryRepository,
                                  JournalEntryLineRepository lineRepository,
                                  OrganizationRepository organizationRepository,
                                  DoubleEntryAccountingEngine doubleEntryEngine,
                                  AccountingVoucherRepository voucherRepository,
                                  FinancialYearRepository financialYearRepository,
                                  AccountingPeriodRepository periodRepository) {
        this.accountRepository = accountRepository;
        this.entryRepository = entryRepository;
        this.lineRepository = lineRepository;
        this.organizationRepository = organizationRepository;
        this.doubleEntryEngine = doubleEntryEngine;
        this.voucherRepository = voucherRepository;
        this.financialYearRepository = financialYearRepository;
        this.periodRepository = periodRepository;
    }

    // -------------------------------------------------------------------------
    // General Ledger
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public GeneralLedgerResponse getGeneralLedger(UUID organizationId, UUID accountId,
                                                  LocalDate startDate, LocalDate endDate) {
        return getGeneralLedger(organizationId, accountId, startDate, endDate, null);
    }

    @Transactional(readOnly = true)
    public GeneralLedgerResponse getGeneralLedger(UUID organizationId, UUID accountId,
                                                  LocalDate startDate, LocalDate endDate,
                                                  String search) {
        ChartOfAccount account = accountRepository.findById(accountId)
                .filter(a -> a.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Account not found with id: " + accountId));

        GeneralLedgerResponse response = new GeneralLedgerResponse();
        response.setAccountId(account.getId());
        response.setAccountCode(account.getAccountCode());
        response.setAccountName(account.getAccountName());
        response.setAccountType(account.getAccountType());
        response.setNormalBalance(account.getNormalBalance());

        List<JournalEntryLine> allLines = lineRepository.findPostedLinesForAccountAndDateRange(
                organizationId, accountId, null, endDate);

        Map<UUID, AccountingVoucher> voucherByJeId = new HashMap<>();
        Map<UUID, AccountingVoucher> voucherById = new HashMap<>();
        if (voucherRepository != null && !allLines.isEmpty()) {
            Set<UUID> jeIds = allLines.stream()
                    .map(l -> l.getJournalEntry() != null ? l.getJournalEntry().getId() : null)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            if (!jeIds.isEmpty()) {
                voucherRepository.findByOrganizationIdAndJournalEntryIdIn(organizationId, jeIds)
                        .forEach(v -> {
                            if (v.getJournalEntryId() != null) {
                                voucherByJeId.put(v.getJournalEntryId(), v);
                            }
                            voucherById.put(v.getId(), v);
                        });
            }
        }

        BigDecimal openingBalance = account.getOpeningBalance() != null ? account.getOpeningBalance() : BigDecimal.ZERO;
        BigDecimal runningBalance = openingBalance;
        BigDecimal periodDebit = BigDecimal.ZERO;
        BigDecimal periodCredit = BigDecimal.ZERO;

        List<GeneralLedgerResponse.LedgerEntryItem> entries = new ArrayList<>();

        for (JournalEntryLine line : allLines) {
            LocalDate entryDate = line.getJournalEntry().getEntryDate();
            BigDecimal debit = line.getDebitAmount() != null ? line.getDebitAmount() : BigDecimal.ZERO;
            BigDecimal credit = line.getCreditAmount() != null ? line.getCreditAmount() : BigDecimal.ZERO;

            BigDecimal delta = (account.getNormalBalance() == NormalBalance.DEBIT)
                    ? debit.subtract(credit)
                    : credit.subtract(debit);

            if (startDate != null && entryDate.isBefore(startDate)) {
                openingBalance = openingBalance.add(delta);
                runningBalance = openingBalance;
            } else {
                runningBalance = runningBalance.add(delta);
                periodDebit = periodDebit.add(debit);
                periodCredit = periodCredit.add(credit);

                UUID jeId = line.getJournalEntry().getId();
                UUID sourceVoucherId = line.getJournalEntry().getSourceVoucherId();
                AccountingVoucher linkedV = sourceVoucherId != null ? voucherById.get(sourceVoucherId) : voucherByJeId.get(jeId);

                UUID vId = linkedV != null ? linkedV.getId() : null;
                String vNumber = linkedV != null ? linkedV.getVoucherNumber() : null;
                String vType = linkedV != null && linkedV.getVoucherType() != null ? linkedV.getVoucherType().name() : null;

                boolean include = true;
                if (search != null && !search.isBlank()) {
                    String q = search.toLowerCase().trim();
                    boolean matchJe = line.getJournalEntry().getEntryNumber().toLowerCase().contains(q);
                    boolean matchVoucher = vNumber != null && vNumber.toLowerCase().contains(q);
                    boolean matchDesc = line.getDescription() != null && line.getDescription().toLowerCase().contains(q);
                    boolean matchRef = line.getJournalEntry().getReferenceNumber() != null && line.getJournalEntry().getReferenceNumber().toLowerCase().contains(q);
                    include = matchJe || matchVoucher || matchDesc || matchRef;
                }

                if (include) {
                    entries.add(new GeneralLedgerResponse.LedgerEntryItem(
                            line.getJournalEntry().getId(),
                            line.getJournalEntry().getEntryNumber(),
                            vId,
                            vNumber,
                            vType,
                            entryDate,
                            line.getJournalEntry().getReferenceNumber(),
                            line.getDescription() != null ? line.getDescription() : line.getJournalEntry().getDescription(),
                            debit,
                            credit,
                            runningBalance
                    ));
                }
            }
        }

        response.setOpeningBalance(openingBalance.setScale(4, RoundingMode.HALF_UP));
        response.setTotalDebit(periodDebit.setScale(4, RoundingMode.HALF_UP));
        response.setTotalCredit(periodCredit.setScale(4, RoundingMode.HALF_UP));
        response.setClosingBalance(runningBalance.setScale(4, RoundingMode.HALF_UP));
        response.setEntries(entries);

        return response;
    }

    // -------------------------------------------------------------------------
    // Part 1: Trial Balance
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public TrialBalanceResponse getTrialBalance(UUID organizationId, LocalDate asOfDate) {
        return getTrialBalance(organizationId, null, asOfDate, null, null, true);
    }

    @Transactional(readOnly = true)
    public TrialBalanceResponse getTrialBalance(UUID organizationId,
                                                LocalDate startDate, LocalDate endDate,
                                                UUID financialYearId, UUID accountingPeriodId,
                                                boolean includeZeroBalances) {
        DateScope scope = resolveDateScope(organizationId, startDate, endDate, financialYearId, accountingPeriodId);
        LocalDate start = scope.startDate();
        LocalDate end = scope.endDate() != null ? scope.endDate() : LocalDate.now();

        List<ChartOfAccount> accounts = accountRepository.findByOrganizationIdOrderByAccountCodeAsc(organizationId);

        // SQL GROUP BY aggregation replaces full JournalEntry + LAZY lines graph loading
        Map<UUID, BigDecimal[]> priorAgg = (start != null)
                ? toDebitCreditMap(lineRepository.aggregatePostedByAccount(organizationId, null, start.minusDays(1), false))
                : Collections.emptyMap();
        Map<UUID, BigDecimal[]> periodAgg = toDebitCreditMap(
                lineRepository.aggregatePostedByAccount(organizationId, start, end, false));

        Map<UUID, BigDecimal> priorDebits = new HashMap<>();
        Map<UUID, BigDecimal> priorCredits = new HashMap<>();
        priorAgg.forEach((accId, drCr) -> {
            priorDebits.put(accId, drCr[0]);
            priorCredits.put(accId, drCr[1]);
        });

        Map<UUID, BigDecimal> periodDebits = new HashMap<>();
        Map<UUID, BigDecimal> periodCredits = new HashMap<>();
        periodAgg.forEach((accId, drCr) -> {
            periodDebits.put(accId, drCr[0]);
            periodCredits.put(accId, drCr[1]);
        });

        BigDecimal totalOpeningDebit = BigDecimal.ZERO;
        BigDecimal totalOpeningCredit = BigDecimal.ZERO;
        BigDecimal totalPeriodDebit = BigDecimal.ZERO;
        BigDecimal totalPeriodCredit = BigDecimal.ZERO;
        BigDecimal totalClosingDebit = BigDecimal.ZERO;
        BigDecimal totalClosingCredit = BigDecimal.ZERO;

        List<TrialBalanceResponse.TrialBalanceItem> items = new ArrayList<>();

        for (ChartOfAccount acc : accounts) {
            BigDecimal initBal = acc.getOpeningBalance() != null ? acc.getOpeningBalance() : BigDecimal.ZERO;
            BigDecimal initDr = (acc.getNormalBalance() == NormalBalance.DEBIT) ? initBal : BigDecimal.ZERO;
            BigDecimal initCr = (acc.getNormalBalance() == NormalBalance.CREDIT) ? initBal : BigDecimal.ZERO;

            BigDecimal pDr = priorDebits.getOrDefault(acc.getId(), BigDecimal.ZERO);
            BigDecimal pCr = priorCredits.getOrDefault(acc.getId(), BigDecimal.ZERO);

            BigDecimal netPrior = (acc.getNormalBalance() == NormalBalance.DEBIT)
                    ? initDr.subtract(initCr).add(pDr).subtract(pCr)
                    : initCr.subtract(initDr).add(pCr).subtract(pDr);

            BigDecimal openDr = BigDecimal.ZERO;
            BigDecimal openCr = BigDecimal.ZERO;
            if (acc.getNormalBalance() == NormalBalance.DEBIT) {
                if (netPrior.compareTo(BigDecimal.ZERO) >= 0) {
                    openDr = netPrior;
                } else {
                    openCr = netPrior.abs();
                }
            } else {
                if (netPrior.compareTo(BigDecimal.ZERO) >= 0) {
                    openCr = netPrior;
                } else {
                    openDr = netPrior.abs();
                }
            }

            BigDecimal curDr = periodDebits.getOrDefault(acc.getId(), BigDecimal.ZERO);
            BigDecimal curCr = periodCredits.getOrDefault(acc.getId(), BigDecimal.ZERO);

            // Closing net balance
            BigDecimal totalDr = initDr.add(pDr).add(curDr);
            BigDecimal totalCr = initCr.add(pCr).add(curCr);
            BigDecimal netClosing = (acc.getNormalBalance() == NormalBalance.DEBIT)
                    ? totalDr.subtract(totalCr)
                    : totalCr.subtract(totalDr);

            BigDecimal closeDr = BigDecimal.ZERO;
            BigDecimal closeCr = BigDecimal.ZERO;
            if (acc.getNormalBalance() == NormalBalance.DEBIT) {
                if (netClosing.compareTo(BigDecimal.ZERO) >= 0) {
                    closeDr = netClosing;
                } else {
                    closeCr = netClosing.abs();
                }
            } else {
                if (netClosing.compareTo(BigDecimal.ZERO) >= 0) {
                    closeCr = netClosing;
                } else {
                    closeDr = netClosing.abs();
                }
            }

            // Zero balance filter
            boolean isZero = openDr.compareTo(BigDecimal.ZERO) == 0 &&
                             openCr.compareTo(BigDecimal.ZERO) == 0 &&
                             curDr.compareTo(BigDecimal.ZERO) == 0 &&
                             curCr.compareTo(BigDecimal.ZERO) == 0 &&
                             closeDr.compareTo(BigDecimal.ZERO) == 0 &&
                             closeCr.compareTo(BigDecimal.ZERO) == 0;

            if (!includeZeroBalances && isZero) {
                continue;
            }

            totalOpeningDebit = totalOpeningDebit.add(openDr);
            totalOpeningCredit = totalOpeningCredit.add(openCr);
            totalPeriodDebit = totalPeriodDebit.add(curDr);
            totalPeriodCredit = totalPeriodCredit.add(curCr);
            totalClosingDebit = totalClosingDebit.add(closeDr);
            totalClosingCredit = totalClosingCredit.add(closeCr);

            TrialBalanceResponse.TrialBalanceItem item = new TrialBalanceResponse.TrialBalanceItem();
            item.setAccountId(acc.getId());
            item.setAccountCode(acc.getAccountCode());
            item.setAccountName(acc.getAccountName());
            item.setAccountType(acc.getAccountType());
            item.setNormalBalance(acc.getNormalBalance());
            item.setParentAccountId(acc.getParentAccountId());
            item.setOpeningDebit(openDr.setScale(4, RoundingMode.HALF_UP));
            item.setOpeningCredit(openCr.setScale(4, RoundingMode.HALF_UP));
            item.setPeriodDebit(curDr.setScale(4, RoundingMode.HALF_UP));
            item.setPeriodCredit(curCr.setScale(4, RoundingMode.HALF_UP));
            item.setClosingDebit(closeDr.setScale(4, RoundingMode.HALF_UP));
            item.setClosingCredit(closeCr.setScale(4, RoundingMode.HALF_UP));
            items.add(item);
        }

        BigDecimal diff = totalClosingDebit.subtract(totalClosingCredit).abs();
        boolean isBalanced = diff.compareTo(new BigDecimal("0.0001")) <= 0;

        TrialBalanceResponse response = new TrialBalanceResponse();
        response.setStartDate(start);
        response.setEndDate(end);
        response.setAsOfDate(end);
        response.setFinancialYearId(scope.financialYearId());
        response.setFinancialYearName(scope.financialYearName());
        response.setAccountingPeriodId(scope.accountingPeriodId());
        response.setPeriodName(scope.periodName());
        response.setBalanced(isBalanced);
        response.setDifference(diff.setScale(4, RoundingMode.HALF_UP));

        response.setTotalOpeningDebit(totalOpeningDebit.setScale(4, RoundingMode.HALF_UP));
        response.setTotalOpeningCredit(totalOpeningCredit.setScale(4, RoundingMode.HALF_UP));
        response.setTotalPeriodDebit(totalPeriodDebit.setScale(4, RoundingMode.HALF_UP));
        response.setTotalPeriodCredit(totalPeriodCredit.setScale(4, RoundingMode.HALF_UP));
        response.setTotalClosingDebit(totalClosingDebit.setScale(4, RoundingMode.HALF_UP));
        response.setTotalClosingCredit(totalClosingCredit.setScale(4, RoundingMode.HALF_UP));
        response.setAccounts(items);

        return response;
    }

    // -------------------------------------------------------------------------
    // Part 2: Profit & Loss Statement
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public ProfitLossResponse getProfitAndLoss(UUID organizationId, LocalDate startDate, LocalDate endDate) {
        return getProfitAndLoss(organizationId, startDate, endDate, null, null, null, null);
    }

    @Transactional(readOnly = true)
    public ProfitLossResponse getProfitAndLoss(UUID organizationId,
                                               LocalDate startDate, LocalDate endDate,
                                               UUID financialYearId, UUID accountingPeriodId,
                                               LocalDate compStartDate, LocalDate compEndDate) {
        DateScope scope = resolveDateScope(organizationId, startDate, endDate, financialYearId, accountingPeriodId);
        LocalDate start = scope.startDate();
        LocalDate end = scope.endDate();

        Map<UUID, ChartOfAccount> accounts = accountRepository.findByOrganizationIdOrderByAccountCodeAsc(organizationId).stream()
                .collect(Collectors.toMap(ChartOfAccount::getId, a -> a));

        // SQL GROUP BY aggregation excluding year-end closing journals from operating P&L
        Map<UUID, BigDecimal[]> currentAgg = toDebitCreditMap(
                lineRepository.aggregatePostedByAccount(organizationId, start, end, true));
        Map<UUID, BigDecimal> netActivity = new HashMap<>();
        currentAgg.forEach((accId, drCr) -> {
            ChartOfAccount acc = accounts.get(accId);
            if (acc != null && isIncomeOrExpense(acc.getAccountType())) {
                netActivity.put(accId, drCr[0].subtract(drCr[1]));
            }
        });

        // Comparison period net activity if requested
        Map<UUID, BigDecimal> compActivity = new HashMap<>();
        boolean hasComp = compStartDate != null && compEndDate != null;
        if (hasComp) {
            Map<UUID, BigDecimal[]> compAgg = toDebitCreditMap(
                    lineRepository.aggregatePostedByAccount(organizationId, compStartDate, compEndDate, true));
            compAgg.forEach((accId, drCr) -> {
                ChartOfAccount acc = accounts.get(accId);
                if (acc != null && isIncomeOrExpense(acc.getAccountType())) {
                    compActivity.put(accId, drCr[0].subtract(drCr[1]));
                }
            });
        }

        ProfitLossResponse response = new ProfitLossResponse();
        response.setStartDate(start);
        response.setEndDate(end);
        response.setFinancialYearId(scope.financialYearId());
        response.setFinancialYearName(scope.financialYearName());
        response.setAccountingPeriodId(scope.accountingPeriodId());
        response.setPeriodName(scope.periodName());
        response.setHasComparison(hasComp);
        response.setComparisonStartDate(compStartDate);
        response.setComparisonEndDate(compEndDate);

        BigDecimal revenueTotal = BigDecimal.ZERO;
        BigDecimal otherIncomeTotal = BigDecimal.ZERO;
        BigDecimal cogsTotal = BigDecimal.ZERO;
        BigDecimal operatingExpenseTotal = BigDecimal.ZERO;
        BigDecimal otherExpenseTotal = BigDecimal.ZERO;

        BigDecimal compRevTotal = BigDecimal.ZERO;
        BigDecimal compOtherIncTotal = BigDecimal.ZERO;
        BigDecimal compCogsTotal = BigDecimal.ZERO;
        BigDecimal compOpExpTotal = BigDecimal.ZERO;
        BigDecimal compOtherExpTotal = BigDecimal.ZERO;

        for (ChartOfAccount acc : accounts.values()) {
            if (!isIncomeOrExpense(acc.getAccountType())) continue;

            BigDecimal delta = netActivity.getOrDefault(acc.getId(), BigDecimal.ZERO);
            BigDecimal compDelta = compActivity.getOrDefault(acc.getId(), BigDecimal.ZERO);

            if (delta.compareTo(BigDecimal.ZERO) == 0 && compDelta.compareTo(BigDecimal.ZERO) == 0) {
                continue;
            }

            if (acc.getAccountType() == AccountType.REVENUE || acc.getAccountType() == AccountType.INCOME) {
                BigDecimal revenueAmount = delta.negate();
                BigDecimal compRevAmount = compDelta.negate();

                ProfitLossResponse.ReportLineItem item = new ProfitLossResponse.ReportLineItem(
                        acc.getId(), acc.getAccountCode(), acc.getAccountName(), acc.getAccountSubtype(),
                        acc.getParentAccountId(), revenueAmount, compRevAmount);

                if (isOtherIncomeAccount(acc)) {
                    otherIncomeTotal = otherIncomeTotal.add(revenueAmount);
                    compOtherIncTotal = compOtherIncTotal.add(compRevAmount);
                    response.getOtherIncomeItems().add(item);
                } else {
                    revenueTotal = revenueTotal.add(revenueAmount);
                    compRevTotal = compRevTotal.add(compRevAmount);
                    response.getRevenueItems().add(item);
                }
            } else if (acc.getAccountType() == AccountType.EXPENSE) {
                BigDecimal expenseAmount = delta;
                BigDecimal compExpAmount = compDelta;

                ProfitLossResponse.ReportLineItem item = new ProfitLossResponse.ReportLineItem(
                        acc.getId(), acc.getAccountCode(), acc.getAccountName(), acc.getAccountSubtype(),
                        acc.getParentAccountId(), expenseAmount, compExpAmount);

                if (isCogsAccount(acc)) {
                    cogsTotal = cogsTotal.add(expenseAmount);
                    compCogsTotal = compCogsTotal.add(compExpAmount);
                    response.getCogsItems().add(item);
                } else if (isOtherExpenseAccount(acc)) {
                    otherExpenseTotal = otherExpenseTotal.add(expenseAmount);
                    compOtherExpTotal = compOtherExpTotal.add(compExpAmount);
                    response.getOtherExpenseItems().add(item);
                } else {
                    operatingExpenseTotal = operatingExpenseTotal.add(expenseAmount);
                    compOpExpTotal = compOpExpTotal.add(compExpAmount);
                    response.getOperatingExpenseItems().add(item);
                }
            }
        }

        BigDecimal grossProfit = revenueTotal.subtract(cogsTotal);
        BigDecimal operatingProfit = grossProfit.subtract(operatingExpenseTotal);
        BigDecimal totalIncome = revenueTotal.add(otherIncomeTotal);
        BigDecimal totalExpenses = cogsTotal.add(operatingExpenseTotal).add(otherExpenseTotal);
        BigDecimal netProfit = totalIncome.subtract(totalExpenses);

        response.setTotalRevenue(revenueTotal.setScale(4, RoundingMode.HALF_UP));
        response.setOtherIncome(otherIncomeTotal.setScale(4, RoundingMode.HALF_UP));
        response.setTotalIncome(totalIncome.setScale(4, RoundingMode.HALF_UP));
        response.setCostOfGoodsSold(cogsTotal.setScale(4, RoundingMode.HALF_UP));
        response.setGrossProfit(grossProfit.setScale(4, RoundingMode.HALF_UP));
        response.setOperatingExpenses(operatingExpenseTotal.setScale(4, RoundingMode.HALF_UP));
        response.setOperatingProfit(operatingProfit.setScale(4, RoundingMode.HALF_UP));
        response.setOtherExpenses(otherExpenseTotal.setScale(4, RoundingMode.HALF_UP));
        response.setTotalExpenses(totalExpenses.setScale(4, RoundingMode.HALF_UP));
        response.setNetProfit(netProfit.setScale(4, RoundingMode.HALF_UP));

        if (hasComp) {
            BigDecimal compGrossProfit = compRevTotal.subtract(compCogsTotal);
            BigDecimal compOpProfit = compGrossProfit.subtract(compOpExpTotal);
            BigDecimal compTotalInc = compRevTotal.add(compOtherIncTotal);
            BigDecimal compTotalExp = compCogsTotal.add(compOpExpTotal).add(compOtherExpTotal);
            BigDecimal compNetProfit = compTotalInc.subtract(compTotalExp);

            response.setComparisonTotalRevenue(compRevTotal.setScale(4, RoundingMode.HALF_UP));
            response.setComparisonOtherIncome(compOtherIncTotal.setScale(4, RoundingMode.HALF_UP));
            response.setComparisonCostOfGoodsSold(compCogsTotal.setScale(4, RoundingMode.HALF_UP));
            response.setComparisonGrossProfit(compGrossProfit.setScale(4, RoundingMode.HALF_UP));
            response.setComparisonOperatingExpenses(compOpExpTotal.setScale(4, RoundingMode.HALF_UP));
            response.setComparisonOtherExpenses(compOtherExpTotal.setScale(4, RoundingMode.HALF_UP));
            response.setComparisonNetProfit(compNetProfit.setScale(4, RoundingMode.HALF_UP));

            BigDecimal variance = netProfit.subtract(compNetProfit);
            response.setNetProfitVariance(variance.setScale(4, RoundingMode.HALF_UP));
            if (compNetProfit.compareTo(BigDecimal.ZERO) != 0) {
                BigDecimal pct = variance.divide(compNetProfit.abs(), 4, RoundingMode.HALF_UP).multiply(new BigDecimal("100"));
                response.setNetProfitVariancePercentage(pct.setScale(2, RoundingMode.HALF_UP));
            }
        }

        return response;
    }

    // -------------------------------------------------------------------------
    // Part 3: Balance Sheet
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public BalanceSheetResponse getBalanceSheet(UUID organizationId, LocalDate asOfDate) {
        return getBalanceSheet(organizationId, asOfDate, null, null);
    }

    @Transactional(readOnly = true)
    public BalanceSheetResponse getBalanceSheet(UUID organizationId,
                                                LocalDate asOfDate,
                                                UUID financialYearId,
                                                UUID accountingPeriodId) {
        DateScope scope = resolveDateScope(organizationId, null, asOfDate, financialYearId, accountingPeriodId);
        LocalDate effectiveDate = scope.endDate() != null ? scope.endDate() : (asOfDate != null ? asOfDate : LocalDate.now());

        // Find fiscal year boundary to separate prior retained earnings from current period profit
        LocalDate fyStartDate = resolveFiscalYearStartDate(organizationId, scope.financialYearId(), effectiveDate);

        List<ChartOfAccount> accounts = accountRepository.findByOrganizationIdOrderByAccountCodeAsc(organizationId);
        // SQL GROUP BY including closing journals so closed-FY transfers remain in Equity and unclosed P&L nets to zero
        Map<UUID, BigDecimal[]> aggMap = toDebitCreditMap(
                lineRepository.aggregatePostedByAccount(organizationId, null, effectiveDate, false));

        Map<UUID, BigDecimal> totalDebits = new HashMap<>();
        Map<UUID, BigDecimal> totalCredits = new HashMap<>();
        aggMap.forEach((accId, drCr) -> {
            totalDebits.put(accId, drCr[0]);
            totalCredits.put(accId, drCr[1]);
        });

        BalanceSheetResponse response = new BalanceSheetResponse();
        response.setAsOfDate(effectiveDate);
        response.setFinancialYearId(scope.financialYearId());
        response.setFinancialYearName(scope.financialYearName());
        response.setAccountingPeriodId(scope.accountingPeriodId());
        response.setPeriodName(scope.periodName());

        BigDecimal currentAssetsTotal = BigDecimal.ZERO;
        BigDecimal fixedAssetsTotal = BigDecimal.ZERO;
        BigDecimal currentLiabilitiesTotal = BigDecimal.ZERO;
        BigDecimal longTermLiabilitiesTotal = BigDecimal.ZERO;
        BigDecimal capitalEquityTotal = BigDecimal.ZERO;

        for (ChartOfAccount acc : accounts) {
            BigDecimal debits = totalDebits.getOrDefault(acc.getId(), BigDecimal.ZERO);
            BigDecimal credits = totalCredits.getOrDefault(acc.getId(), BigDecimal.ZERO);

            if (acc.getOpeningBalance() != null && acc.getOpeningBalance().compareTo(BigDecimal.ZERO) > 0) {
                if (acc.getNormalBalance() == NormalBalance.DEBIT) {
                    debits = debits.add(acc.getOpeningBalance());
                } else {
                    credits = credits.add(acc.getOpeningBalance());
                }
            }

            if (acc.getAccountType() == AccountType.ASSET) {
                BigDecimal assetBalance = debits.subtract(credits);
                if (assetBalance.compareTo(BigDecimal.ZERO) == 0) continue;

                ProfitLossResponse.ReportLineItem item = new ProfitLossResponse.ReportLineItem(
                        acc.getId(), acc.getAccountCode(), acc.getAccountName(), acc.getAccountSubtype(),
                        acc.getParentAccountId(), assetBalance.setScale(4, RoundingMode.HALF_UP), BigDecimal.ZERO);

                if (isFixedAsset(acc)) {
                    fixedAssetsTotal = fixedAssetsTotal.add(assetBalance);
                    response.getFixedAssetItems().add(item);
                } else {
                    currentAssetsTotal = currentAssetsTotal.add(assetBalance);
                    response.getCurrentAssetItems().add(item);
                }
            } else if (acc.getAccountType() == AccountType.LIABILITY) {
                BigDecimal liabilityBalance = credits.subtract(debits);
                if (liabilityBalance.compareTo(BigDecimal.ZERO) == 0) continue;

                ProfitLossResponse.ReportLineItem item = new ProfitLossResponse.ReportLineItem(
                        acc.getId(), acc.getAccountCode(), acc.getAccountName(), acc.getAccountSubtype(),
                        acc.getParentAccountId(), liabilityBalance.setScale(4, RoundingMode.HALF_UP), BigDecimal.ZERO);

                if (isLongTermLiability(acc)) {
                    longTermLiabilitiesTotal = longTermLiabilitiesTotal.add(liabilityBalance);
                    response.getLongTermLiabilityItems().add(item);
                } else {
                    currentLiabilitiesTotal = currentLiabilitiesTotal.add(liabilityBalance);
                    response.getCurrentLiabilityItems().add(item);
                }
            } else if (acc.getAccountType() == AccountType.EQUITY) {
                BigDecimal equityBalance = credits.subtract(debits);
                if (equityBalance.compareTo(BigDecimal.ZERO) == 0) continue;

                capitalEquityTotal = capitalEquityTotal.add(equityBalance);
                response.getEquityItems().add(new ProfitLossResponse.ReportLineItem(
                        acc.getId(), acc.getAccountCode(), acc.getAccountName(), acc.getAccountSubtype(),
                        acc.getParentAccountId(), equityBalance.setScale(4, RoundingMode.HALF_UP), BigDecimal.ZERO));
            }
        }

        // Unclosed cumulative net income from inception up to effectiveDate (includes closing journals so
        // closed financial years transferred to Retained Earnings equity are NOT double-counted)
        BigDecimal allTimeNetProfit = computeNetProfitFromAgg(accounts, aggMap);

        BigDecimal priorRetainedEarnings = allTimeNetProfit;
        BigDecimal currentPeriodProfit = BigDecimal.ZERO;

        if (fyStartDate != null && !effectiveDate.isBefore(fyStartDate)) {
            Map<UUID, BigDecimal[]> curAgg = toDebitCreditMap(
                    lineRepository.aggregatePostedByAccount(organizationId, fyStartDate, effectiveDate, false));
            currentPeriodProfit = computeNetProfitFromAgg(accounts, curAgg);
            priorRetainedEarnings = allTimeNetProfit.subtract(currentPeriodProfit);
        }

        BigDecimal totalEquity = capitalEquityTotal.add(allTimeNetProfit);

        BigDecimal totalAssets = currentAssetsTotal.add(fixedAssetsTotal);
        BigDecimal totalLiabilities = currentLiabilitiesTotal.add(longTermLiabilitiesTotal);
        BigDecimal totalLiabilitiesAndEquity = totalLiabilities.add(totalEquity);

        BigDecimal imbalance = totalAssets.subtract(totalLiabilitiesAndEquity);
        boolean isBalanced = imbalance.abs().compareTo(new BigDecimal("0.0001")) <= 0;

        response.setCurrentAssetsTotal(currentAssetsTotal.setScale(4, RoundingMode.HALF_UP));
        response.setFixedAssetsTotal(fixedAssetsTotal.setScale(4, RoundingMode.HALF_UP));
        response.setTotalAssets(totalAssets.setScale(4, RoundingMode.HALF_UP));

        response.setCurrentLiabilitiesTotal(currentLiabilitiesTotal.setScale(4, RoundingMode.HALF_UP));
        response.setLongTermLiabilitiesTotal(longTermLiabilitiesTotal.setScale(4, RoundingMode.HALF_UP));
        response.setTotalLiabilities(totalLiabilities.setScale(4, RoundingMode.HALF_UP));

        response.setCapitalEquity(capitalEquityTotal.setScale(4, RoundingMode.HALF_UP));
        response.setPriorRetainedEarnings(priorRetainedEarnings.setScale(4, RoundingMode.HALF_UP));
        response.setRetainedEarnings(allTimeNetProfit.setScale(4, RoundingMode.HALF_UP));
        response.setCurrentPeriodProfit(currentPeriodProfit.setScale(4, RoundingMode.HALF_UP));
        response.setTotalEquity(totalEquity.setScale(4, RoundingMode.HALF_UP));

        response.setTotalLiabilitiesAndEquity(totalLiabilitiesAndEquity.setScale(4, RoundingMode.HALF_UP));
        response.setImbalanceAmount(imbalance.setScale(4, RoundingMode.HALF_UP));
        response.setBalanced(isBalanced);

        return response;
    }

    // -------------------------------------------------------------------------
    // Part 4: Cash Flow Statement
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public CashFlowResponse getCashFlowStatement(UUID organizationId, LocalDate startDate, LocalDate endDate) {
        return getCashFlowStatement(organizationId, startDate, endDate, null, null);
    }

    @Transactional(readOnly = true)
    public CashFlowResponse getCashFlowStatement(UUID organizationId,
                                                LocalDate startDate, LocalDate endDate,
                                                UUID financialYearId, UUID accountingPeriodId) {
        DateScope scope = resolveDateScope(organizationId, startDate, endDate, financialYearId, accountingPeriodId);
        LocalDate start = scope.startDate();
        LocalDate end = scope.endDate() != null ? scope.endDate() : LocalDate.now();

        List<ChartOfAccount> allAccountsList = accountRepository.findByOrganizationIdOrderByAccountCodeAsc(organizationId);
        Map<UUID, ChartOfAccount> allAccounts = allAccountsList.stream()
                .collect(Collectors.toMap(ChartOfAccount::getId, a -> a));

        List<ChartOfAccount> cashAccounts = allAccountsList.stream()
                .filter(this::isCashOrBank)
                .toList();
        Set<UUID> cashAccountIds = cashAccounts.stream().map(ChartOfAccount::getId).collect(Collectors.toSet());

        // Opening & closing cash in 2 batch SQL GROUP BY queries instead of looping getGeneralLedger per cash account
        BigDecimal openingCash = BigDecimal.ZERO;
        BigDecimal ledgerClosingCash = BigDecimal.ZERO;
        if (!cashAccountIds.isEmpty()) {
            Map<UUID, BigDecimal[]> openAgg = (start != null)
                    ? toDebitCreditMap(lineRepository.aggregatePostedByAccountIdsUpTo(organizationId, cashAccountIds, start.minusDays(1)))
                    : Collections.emptyMap();
            Map<UUID, BigDecimal[]> closeAgg = toDebitCreditMap(
                    lineRepository.aggregatePostedByAccountIdsUpTo(organizationId, cashAccountIds, end));
            for (ChartOfAccount ca : cashAccounts) {
                BigDecimal initBal = ca.getOpeningBalance() != null ? ca.getOpeningBalance() : BigDecimal.ZERO;
                BigDecimal[] oDrCr = openAgg.getOrDefault(ca.getId(), new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
                BigDecimal[] cDrCr = closeAgg.getOrDefault(ca.getId(), new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
                BigDecimal oDelta = (ca.getNormalBalance() == NormalBalance.DEBIT)
                        ? oDrCr[0].subtract(oDrCr[1]) : oDrCr[1].subtract(oDrCr[0]);
                BigDecimal cDelta = (ca.getNormalBalance() == NormalBalance.DEBIT)
                        ? cDrCr[0].subtract(cDrCr[1]) : cDrCr[1].subtract(cDrCr[0]);
                openingCash = openingCash.add(initBal.add(oDelta));
                ledgerClosingCash = ledgerClosingCash.add(initBal.add(cDelta));
            }
        }

        List<JournalEntry> postedEntries = entryRepository.findPostedEntriesForPeriod(organizationId, start, end);

        BigDecimal operatingCash = BigDecimal.ZERO;
        BigDecimal investingCash = BigDecimal.ZERO;
        BigDecimal financingCash = BigDecimal.ZERO;
        BigDecimal unclassifiedCash = BigDecimal.ZERO;

        CashFlowResponse response = new CashFlowResponse();
        response.setStartDate(start);
        response.setEndDate(end);
        response.setFinancialYearId(scope.financialYearId());
        response.setFinancialYearName(scope.financialYearName());
        response.setAccountingPeriodId(scope.accountingPeriodId());
        response.setPeriodName(scope.periodName());

        Map<UUID, BigDecimal> operatingMap = new HashMap<>();
        Map<UUID, BigDecimal> investingMap = new HashMap<>();
        Map<UUID, BigDecimal> financingMap = new HashMap<>();
        Map<UUID, BigDecimal> unclassifiedMap = new HashMap<>();

        for (JournalEntry entry : postedEntries) {
            boolean touchesCash = entry.getLines().stream().anyMatch(l -> cashAccountIds.contains(l.getAccountId()));
            if (!touchesCash) continue;

            // Inflow / Outflow classified by contra lines
            for (JournalEntryLine line : entry.getLines()) {
                if (cashAccountIds.contains(line.getAccountId())) continue;

                ChartOfAccount other = allAccounts.get(line.getAccountId());
                if (other == null) continue;

                // Cash effect: credit to other account means cash was debited (+ inflow); debit to other means cash was credited (- outflow)
                BigDecimal cr = line.getCreditAmount() != null ? line.getCreditAmount() : BigDecimal.ZERO;
                BigDecimal dr = line.getDebitAmount() != null ? line.getDebitAmount() : BigDecimal.ZERO;
                BigDecimal effect = cr.subtract(dr);

                if (isOperatingAccount(other)) {
                    operatingCash = operatingCash.add(effect);
                    operatingMap.merge(other.getId(), effect, BigDecimal::add);
                } else if (isInvestingAccount(other)) {
                    investingCash = investingCash.add(effect);
                    investingMap.merge(other.getId(), effect, BigDecimal::add);
                } else if (isFinancingAccount(other)) {
                    financingCash = financingCash.add(effect);
                    financingMap.merge(other.getId(), effect, BigDecimal::add);
                } else {
                    unclassifiedCash = unclassifiedCash.add(effect);
                    unclassifiedMap.merge(other.getId(), effect, BigDecimal::add);
                }
            }
        }

        // Build item lists
        for (Map.Entry<UUID, BigDecimal> entry : operatingMap.entrySet()) {
            ChartOfAccount acc = allAccounts.get(entry.getKey());
            response.getOperatingItems().add(new ProfitLossResponse.ReportLineItem(
                    acc.getId(), acc.getAccountCode(), acc.getAccountName(), acc.getAccountSubtype(),
                    acc.getParentAccountId(), entry.getValue().setScale(4, RoundingMode.HALF_UP), BigDecimal.ZERO));
        }

        for (Map.Entry<UUID, BigDecimal> entry : investingMap.entrySet()) {
            ChartOfAccount acc = allAccounts.get(entry.getKey());
            response.getInvestingItems().add(new ProfitLossResponse.ReportLineItem(
                    acc.getId(), acc.getAccountCode(), acc.getAccountName(), acc.getAccountSubtype(),
                    acc.getParentAccountId(), entry.getValue().setScale(4, RoundingMode.HALF_UP), BigDecimal.ZERO));
        }

        for (Map.Entry<UUID, BigDecimal> entry : financingMap.entrySet()) {
            ChartOfAccount acc = allAccounts.get(entry.getKey());
            response.getFinancingItems().add(new ProfitLossResponse.ReportLineItem(
                    acc.getId(), acc.getAccountCode(), acc.getAccountName(), acc.getAccountSubtype(),
                    acc.getParentAccountId(), entry.getValue().setScale(4, RoundingMode.HALF_UP), BigDecimal.ZERO));
        }

        for (Map.Entry<UUID, BigDecimal> entry : unclassifiedMap.entrySet()) {
            ChartOfAccount acc = allAccounts.get(entry.getKey());
            response.getUnclassifiedItems().add(new ProfitLossResponse.ReportLineItem(
                    acc.getId(), acc.getAccountCode(), acc.getAccountName(), acc.getAccountSubtype(),
                    acc.getParentAccountId(), entry.getValue().setScale(4, RoundingMode.HALF_UP), BigDecimal.ZERO));
        }

        BigDecimal netCashFlow = operatingCash.add(investingCash).add(financingCash).add(unclassifiedCash);
        BigDecimal closingCash = openingCash.add(netCashFlow);
        BigDecimal discrepancy = closingCash.subtract(ledgerClosingCash);
        boolean isReconciled = discrepancy.abs().compareTo(new BigDecimal("0.0001")) <= 0;

        response.setOpeningCashBalance(openingCash.setScale(4, RoundingMode.HALF_UP));
        response.setOperatingActivitiesTotal(operatingCash.setScale(4, RoundingMode.HALF_UP));
        response.setInvestingActivitiesTotal(investingCash.setScale(4, RoundingMode.HALF_UP));
        response.setFinancingActivitiesTotal(financingCash.setScale(4, RoundingMode.HALF_UP));
        response.setUnclassifiedActivitiesTotal(unclassifiedCash.setScale(4, RoundingMode.HALF_UP));
        response.setNetCashFlow(netCashFlow.setScale(4, RoundingMode.HALF_UP));
        response.setClosingCashBalance(closingCash.setScale(4, RoundingMode.HALF_UP));
        response.setLedgerClosingCashBalance(ledgerClosingCash.setScale(4, RoundingMode.HALF_UP));
        response.setReconciledWithLedger(isReconciled);
        response.setReconciliationDiscrepancy(discrepancy.setScale(4, RoundingMode.HALF_UP));

        return response;
    }

    // -------------------------------------------------------------------------
    // Dashboard Summary
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public AccountingDashboardSummary getDashboardSummary(UUID organizationId) {
        return getDashboardSummary(organizationId, null, null, null, null);
    }

    @Transactional(readOnly = true)
    public AccountingDashboardSummary getDashboardSummary(UUID organizationId,
                                                          LocalDate startDate, LocalDate endDate,
                                                          UUID financialYearId, UUID accountingPeriodId) {
        DateScope scope = resolveDateScope(organizationId, startDate, endDate, financialYearId, accountingPeriodId);
        LocalDate start = scope.startDate();
        LocalDate end = scope.endDate() != null ? scope.endDate() : LocalDate.now();

        Organization org = organizationRepository.findById(organizationId).orElse(null);
        String currency = org != null && org.getCurrency() != null ? org.getCurrency() : "INR";

        ProfitLossResponse pnl = getProfitAndLoss(organizationId, start, end, scope.financialYearId(), scope.accountingPeriodId(), null, null);
        BalanceSheetResponse bs = getBalanceSheet(organizationId, end, scope.financialYearId(), scope.accountingPeriodId());
        TrialBalanceResponse tb = getTrialBalance(organizationId, start, end, scope.financialYearId(), scope.accountingPeriodId(), false);

        List<ChartOfAccount> accounts = accountRepository.findByOrganizationIdOrderByAccountCodeAsc(organizationId);
        Map<UUID, BigDecimal> closingByAccountId = new HashMap<>();
        if (tb != null && tb.getAccounts() != null) {
            for (TrialBalanceResponse.TrialBalanceItem item : tb.getAccounts()) {
                BigDecimal closeDr = item.getClosingDebit() != null ? item.getClosingDebit() : BigDecimal.ZERO;
                BigDecimal closeCr = item.getClosingCredit() != null ? item.getClosingCredit() : BigDecimal.ZERO;
                BigDecimal netBal = (item.getNormalBalance() == NormalBalance.CREDIT)
                        ? closeCr.subtract(closeDr)
                        : closeDr.subtract(closeCr);
                closingByAccountId.put(item.getAccountId(), netBal);
            }
        }

        BigDecimal cashBalance = BigDecimal.ZERO;
        BigDecimal bankBalance = BigDecimal.ZERO;
        BigDecimal accountsReceivable = BigDecimal.ZERO;
        BigDecimal accountsPayable = BigDecimal.ZERO;
        List<AccountBalanceSummary> balanceSummaries = new ArrayList<>();

        for (ChartOfAccount a : accounts) {
            BigDecimal bal = closingByAccountId.containsKey(a.getId())
                    ? closingByAccountId.get(a.getId())
                    : (a.getOpeningBalance() != null && (tb == null || tb.getAccounts() == null || tb.getAccounts().isEmpty())
                        ? (a.getCurrentBalance() != null ? a.getCurrentBalance() : BigDecimal.ZERO)
                        : BigDecimal.ZERO);

            if (isBankAccount(a)) {
                bankBalance = bankBalance.add(bal);
            } else if (isCashAccount(a)) {
                cashBalance = cashBalance.add(bal);
            } else if (isReceivableAccount(a)) {
                accountsReceivable = accountsReceivable.add(bal);
            } else if (isPayableAccount(a)) {
                accountsPayable = accountsPayable.add(bal);
            }

            if (bal.abs().compareTo(BigDecimal.ZERO) > 0 || a.isSystemAccount()) {
                balanceSummaries.add(new AccountBalanceSummary(
                        a.getId(), a.getAccountCode(), a.getAccountName(), a.getAccountType().name(), bal.setScale(2, RoundingMode.HALF_UP)));
            }
        }
        BigDecimal cashAndBank = cashBalance.add(bankBalance);

        List<JournalEntryResponse> allEntries = doubleEntryEngine.getJournalEntries(organizationId, null, start, end);
        List<JournalEntryResponse> recentEntries = allEntries.stream().limit(8).collect(Collectors.toList());

        List<VoucherResponse> recentVouchers = new ArrayList<>();
        long postedVouchersCount = 0;
        long draftVouchersCount = 0;

        if (voucherRepository != null) {
            List<AccountingVoucher> vouchers = voucherRepository.findByOrganizationIdOrderByVoucherDateDescCreatedAtDesc(organizationId)
                    .stream()
                    .filter(v -> (start == null || !v.getVoucherDate().isBefore(start))
                              && (endDate == null && scope.endDate() == null ? true : !v.getVoucherDate().isAfter(end)))
                    .collect(Collectors.toList());
            postedVouchersCount = vouchers.stream().filter(v -> "POSTED".equalsIgnoreCase(v.getStatus())).count();
            draftVouchersCount = vouchers.stream().filter(v -> "DRAFT".equalsIgnoreCase(v.getStatus())).count();
            recentVouchers = vouchers.stream().limit(8).map(this::mapVoucherSummary).collect(Collectors.toList());
        }

        long postedCount = allEntries.stream().filter(e -> e.getStatus() == JournalEntryStatus.POSTED).count();
        long draftCount = allEntries.stream().filter(e -> e.getStatus() == JournalEntryStatus.DRAFT).count();

        AccountingDashboardSummary summary = new AccountingDashboardSummary();
        summary.setTotalIncome(pnl != null ? pnl.getTotalIncome() : BigDecimal.ZERO);
        summary.setTotalExpenses(pnl != null ? pnl.getTotalExpenses() : BigDecimal.ZERO);
        summary.setNetProfitOrLoss(pnl != null ? pnl.getNetProfit() : BigDecimal.ZERO);
        summary.setTotalAssets(bs != null ? bs.getTotalAssets() : BigDecimal.ZERO);
        summary.setTotalLiabilities(bs != null ? bs.getTotalLiabilities() : BigDecimal.ZERO);
        summary.setTotalEquity(bs != null ? bs.getTotalEquity() : BigDecimal.ZERO);
        summary.setCashBalance(cashBalance.setScale(2, RoundingMode.HALF_UP));
        summary.setBankBalance(bankBalance.setScale(2, RoundingMode.HALF_UP));
        summary.setCashAndBankBalance(cashAndBank.setScale(2, RoundingMode.HALF_UP));
        summary.setAccountsReceivable(accountsReceivable.setScale(2, RoundingMode.HALF_UP));
        summary.setAccountsPayable(accountsPayable.setScale(2, RoundingMode.HALF_UP));
        summary.setTrialBalanceBalanced(tb != null ? tb.isBalanced() : true);
        summary.setTrialBalanceDifference(tb != null && tb.getDifference() != null ? tb.getDifference() : BigDecimal.ZERO);
        summary.setTotalAccountsCount(accounts.size());
        summary.setPostedEntriesCount(postedCount);
        summary.setDraftEntriesCount(draftCount);
        summary.setPostedVouchersCount(postedVouchersCount);
        summary.setDraftVouchersCount(draftVouchersCount);
        summary.setCurrency(currency);
        summary.setFinancialYearId(scope.financialYearId());
        summary.setFinancialYearName(scope.financialYearName());
        summary.setAccountingPeriodId(scope.accountingPeriodId());
        summary.setPeriodName(scope.periodName());
        summary.setStartDate(start);
        summary.setEndDate(end);
        summary.setRecentTransactions(recentEntries);
        summary.setRecentVouchers(recentVouchers);
        summary.setAccountBalances(balanceSummaries);

        return summary;
    }

    private VoucherResponse mapVoucherSummary(AccountingVoucher v) {
        VoucherResponse resp = new VoucherResponse();
        resp.setId(v.getId());
        resp.setOrganizationId(v.getOrganizationId());
        resp.setVoucherNumber(v.getVoucherNumber());
        resp.setVoucherType(v.getVoucherType());
        resp.setVoucherDate(v.getVoucherDate());
        resp.setAmount(v.getAmount());
        resp.setStatus(v.getStatus());
        resp.setReferenceNumber(v.getReferenceNumber());
        resp.setDescription(v.getDescription() != null ? v.getDescription() : v.getNarration());
        resp.setCreatedAt(v.getCreatedAt());
        return resp;
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    public record DateScope(LocalDate startDate, LocalDate endDate, UUID financialYearId, String financialYearName,
                            UUID accountingPeriodId, String periodName) {}

    public DateScope resolveDateScope(UUID organizationId, LocalDate startDate, LocalDate endDate,
                                      UUID financialYearId, UUID accountingPeriodId) {
        LocalDate start = startDate;
        LocalDate end = endDate;
        UUID fyId = financialYearId;
        String fyName = null;
        UUID pId = accountingPeriodId;
        String pName = null;

        if (pId != null && periodRepository != null) {
            Optional<AccountingPeriod> pOpt = periodRepository.findById(pId)
                    .filter(p -> p.getOrganizationId().equals(organizationId));
            if (pOpt.isPresent()) {
                AccountingPeriod period = pOpt.get();
                start = period.getStartDate();
                end = period.getEndDate();
                pName = period.getPeriodName();
                fyId = period.getFinancialYearId();
            }
        }

        if (fyId != null && financialYearRepository != null) {
            Optional<FinancialYear> fyOpt = financialYearRepository.findById(fyId)
                    .filter(fy -> fy.getOrganizationId().equals(organizationId));
            if (fyOpt.isPresent()) {
                FinancialYear fy = fyOpt.get();
                fyName = fy.getName();
                if (start == null) start = fy.getStartDate();
                if (end == null) end = fy.getEndDate();
            }
        }

        return new DateScope(start, end, fyId, fyName, pId, pName);
    }

    private LocalDate resolveFiscalYearStartDate(UUID organizationId, UUID financialYearId, LocalDate effectiveDate) {
        if (financialYearId != null && financialYearRepository != null) {
            return financialYearRepository.findById(financialYearId)
                    .filter(fy -> fy.getOrganizationId().equals(organizationId))
                    .map(FinancialYear::getStartDate)
                    .orElse(null);
        }
        if (effectiveDate != null && financialYearRepository != null) {
            return financialYearRepository.findByOrganizationIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(
                    organizationId, effectiveDate, effectiveDate)
                    .map(FinancialYear::getStartDate)
                    .orElseGet(() -> effectiveDate.withDayOfYear(1));
        }
        return effectiveDate != null ? effectiveDate.withDayOfYear(1) : null;
    }

    private boolean isIncomeOrExpense(AccountType type) {
        return type == AccountType.REVENUE || type == AccountType.INCOME || type == AccountType.EXPENSE;
    }

    private boolean isOtherIncomeAccount(ChartOfAccount acc) {
        String subtype = acc.getAccountSubtype() != null ? acc.getAccountSubtype().toUpperCase() : "";
        String code = acc.getAccountCode() != null ? acc.getAccountCode() : "";
        return subtype.contains("OTHER_REVENUE") || subtype.contains("OTHER_INCOME") ||
               subtype.contains("NON_OPERATING") || code.startsWith("49");
    }

    private boolean isCogsAccount(ChartOfAccount acc) {
        String subtype = acc.getAccountSubtype() != null ? acc.getAccountSubtype().toUpperCase() : "";
        String code = acc.getAccountCode() != null ? acc.getAccountCode() : "";
        return subtype.contains("COST_OF_GOODS_SOLD") || subtype.contains("COGS") || code.startsWith("5");
    }

    private boolean isOtherExpenseAccount(ChartOfAccount acc) {
        String subtype = acc.getAccountSubtype() != null ? acc.getAccountSubtype().toUpperCase() : "";
        String code = acc.getAccountCode() != null ? acc.getAccountCode() : "";
        return subtype.contains("OTHER_EXPENSE") || subtype.contains("TAX") || subtype.contains("INTEREST") ||
               code.startsWith("69") || code.startsWith("7") || code.startsWith("8");
    }

    private boolean isFixedAsset(ChartOfAccount acc) {
        String subtype = acc.getAccountSubtype() != null ? acc.getAccountSubtype().toUpperCase() : "";
        String code = acc.getAccountCode() != null ? acc.getAccountCode() : "";
        return subtype.contains("FIXED") || subtype.contains("NON_CURRENT") || subtype.contains("INTANGIBLE") ||
               code.startsWith("15") || code.startsWith("16");
    }

    private boolean isLongTermLiability(ChartOfAccount acc) {
        String subtype = acc.getAccountSubtype() != null ? acc.getAccountSubtype().toUpperCase() : "";
        String code = acc.getAccountCode() != null ? acc.getAccountCode() : "";
        return subtype.contains("LONG_TERM") || subtype.contains("NON_CURRENT") || code.startsWith("25");
    }

    private boolean isBankAccount(ChartOfAccount acc) {
        if (acc == null || acc.getAccountType() != AccountType.ASSET) return false;
        String subtype = acc.getAccountSubtype() != null ? acc.getAccountSubtype().toUpperCase() : "";
        String name = acc.getAccountName() != null ? acc.getAccountName().toLowerCase() : "";
        String code = acc.getAccountCode() != null ? acc.getAccountCode() : "";
        return subtype.contains("BANK") || name.contains("bank") || code.startsWith("102") || code.startsWith("103");
    }

    private boolean isCashAccount(ChartOfAccount acc) {
        if (acc == null || acc.getAccountType() != AccountType.ASSET || isBankAccount(acc)) return false;
        String subtype = acc.getAccountSubtype() != null ? acc.getAccountSubtype().toUpperCase() : "";
        String name = acc.getAccountName() != null ? acc.getAccountName().toLowerCase() : "";
        String code = acc.getAccountCode() != null ? acc.getAccountCode() : "";
        return subtype.contains("CASH") || name.contains("cash") || code.startsWith("100") || code.startsWith("101");
    }

    private boolean isCashOrBank(ChartOfAccount acc) {
        return isCashAccount(acc) || isBankAccount(acc);
    }

    private boolean isReceivableAccount(ChartOfAccount acc) {
        if (acc == null || acc.getAccountType() != AccountType.ASSET) return false;
        String subtype = acc.getAccountSubtype() != null ? acc.getAccountSubtype().toUpperCase() : "";
        String name = acc.getAccountName() != null ? acc.getAccountName().toLowerCase() : "";
        String code = acc.getAccountCode() != null ? acc.getAccountCode() : "";
        return subtype.contains("RECEIVABLE") || "1050".equals(code) || name.contains("receivable");
    }

    private boolean isPayableAccount(ChartOfAccount acc) {
        if (acc == null || acc.getAccountType() != AccountType.LIABILITY) return false;
        String subtype = acc.getAccountSubtype() != null ? acc.getAccountSubtype().toUpperCase() : "";
        String name = acc.getAccountName() != null ? acc.getAccountName().toLowerCase() : "";
        String code = acc.getAccountCode() != null ? acc.getAccountCode() : "";
        return subtype.contains("PAYABLE") || "2010".equals(code) || name.contains("payable");
    }

    private boolean isOperatingAccount(ChartOfAccount acc) {
        if (isIncomeOrExpense(acc.getAccountType())) return true;
        String subtype = acc.getAccountSubtype() != null ? acc.getAccountSubtype().toUpperCase() : "";
        String code = acc.getAccountCode() != null ? acc.getAccountCode() : "";
        return subtype.contains("RECEIVABLE") || subtype.contains("PAYABLE") || subtype.contains("INVENTORY") ||
               subtype.contains("CURRENT_ASSET") || subtype.contains("CURRENT_LIABILITY") ||
               code.startsWith("105") || code.startsWith("106") || code.startsWith("109") ||
               code.startsWith("11") || code.startsWith("12") || code.startsWith("20") || code.startsWith("21");
    }

    private boolean isInvestingAccount(ChartOfAccount acc) {
        if (acc.getAccountType() != AccountType.ASSET) return false;
        String subtype = acc.getAccountSubtype() != null ? acc.getAccountSubtype().toUpperCase() : "";
        String code = acc.getAccountCode() != null ? acc.getAccountCode() : "";
        return subtype.contains("FIXED") || subtype.contains("INVESTMENT") || subtype.contains("PROPERTY") ||
               code.startsWith("15") || code.startsWith("16") || code.startsWith("17");
    }

    private boolean isFinancingAccount(ChartOfAccount acc) {
        if (acc.getAccountType() == AccountType.EQUITY) return true;
        String subtype = acc.getAccountSubtype() != null ? acc.getAccountSubtype().toUpperCase() : "";
        String code = acc.getAccountCode() != null ? acc.getAccountCode() : "";
        return subtype.contains("LONG_TERM") || subtype.contains("LOAN") || subtype.contains("CAPITAL") ||
               subtype.contains("DIVIDEND") || code.startsWith("25") || code.startsWith("3");
    }

    private Map<UUID, BigDecimal[]> toDebitCreditMap(List<Object[]> rows) {
        Map<UUID, BigDecimal[]> map = new HashMap<>();
        if (rows == null) return map;
        for (Object[] row : rows) {
            UUID accId = (UUID) row[0];
            BigDecimal dr = row[1] != null ? (BigDecimal) row[1] : BigDecimal.ZERO;
            BigDecimal cr = row[2] != null ? (BigDecimal) row[2] : BigDecimal.ZERO;
            map.put(accId, new BigDecimal[]{dr, cr});
        }
        return map;
    }

    private BigDecimal computeNetProfitFromAgg(List<ChartOfAccount> accounts, Map<UUID, BigDecimal[]> aggMap) {
        BigDecimal income = BigDecimal.ZERO;
        BigDecimal expenses = BigDecimal.ZERO;
        for (ChartOfAccount acc : accounts) {
            BigDecimal[] drCr = aggMap.get(acc.getId());
            if (drCr == null) continue;
            if (acc.getAccountType() == AccountType.REVENUE || acc.getAccountType() == AccountType.INCOME) {
                income = income.add(drCr[1].subtract(drCr[0]));
            } else if (acc.getAccountType() == AccountType.EXPENSE) {
                expenses = expenses.add(drCr[0].subtract(drCr[1]));
            }
        }
        return income.subtract(expenses).setScale(4, RoundingMode.HALF_UP);
    }
}
