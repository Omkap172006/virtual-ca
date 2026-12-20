package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.*;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.accounting.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

class FinancialReportServiceTest {

    private ChartOfAccountRepository accountRepository;
    private JournalEntryRepository entryRepository;
    private JournalEntryLineRepository lineRepository;
    private OrganizationRepository organizationRepository;
    private DoubleEntryAccountingEngine doubleEntryEngine;
    private AccountingVoucherRepository voucherRepository;
    private FinancialYearRepository financialYearRepository;
    private AccountingPeriodRepository periodRepository;

    private FinancialReportService reportService;

    private final UUID orgId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        accountRepository = Mockito.mock(ChartOfAccountRepository.class);
        entryRepository = Mockito.mock(JournalEntryRepository.class);
        lineRepository = Mockito.mock(JournalEntryLineRepository.class);
        organizationRepository = Mockito.mock(OrganizationRepository.class);
        doubleEntryEngine = Mockito.mock(DoubleEntryAccountingEngine.class);
        voucherRepository = Mockito.mock(AccountingVoucherRepository.class);
        financialYearRepository = Mockito.mock(FinancialYearRepository.class);
        periodRepository = Mockito.mock(AccountingPeriodRepository.class);

        reportService = new FinancialReportService(
                accountRepository,
                entryRepository,
                lineRepository,
                organizationRepository,
                doubleEntryEngine,
                voucherRepository,
                financialYearRepository,
                periodRepository
        );
    }

    private ChartOfAccount createAccount(UUID id, String code, String name, AccountType type,
                                         String subtype, NormalBalance normal, BigDecimal opening) {
        return ChartOfAccount.builder()
                .id(id)
                .organizationId(orgId)
                .accountCode(code)
                .accountName(name)
                .accountType(type)
                .accountSubtype(subtype)
                .normalBalance(normal)
                .openingBalance(opening)
                .currentBalance(opening)
                .isActive(true)
                .build();
    }

    private JournalEntry createPostedEntry(LocalDate date, List<JournalEntryLine> lines) {
        JournalEntry je = new JournalEntry();
        je.setId(UUID.randomUUID());
        je.setOrganizationId(orgId);
        je.setEntryDate(date);
        je.setStatus(JournalEntryStatus.POSTED);
        je.setEntryNumber("JE-TEST-" + UUID.randomUUID().toString().substring(0, 6));
        for (JournalEntryLine l : lines) {
            je.addLine(l);
        }
        return je;
    }

    private JournalEntryLine createLine(UUID accountId, BigDecimal debit, BigDecimal credit) {
        JournalEntryLine l = new JournalEntryLine();
        l.setId(UUID.randomUUID());
        l.setAccountId(accountId);
        l.setDebitAmount(debit);
        l.setCreditAmount(credit);
        return l;
    }

    @Test
    void trialBalance_openingPeriodClosingEquality() {
        UUID cashId = UUID.randomUUID();
        UUID capitalId = UUID.randomUUID();
        UUID revenueId = UUID.randomUUID();
        UUID expenseId = UUID.randomUUID();

        ChartOfAccount cash = createAccount(cashId, "1001", "Cash", AccountType.ASSET, "Cash", NormalBalance.DEBIT, new BigDecimal("10000.0000"));
        ChartOfAccount capital = createAccount(capitalId, "3001", "Capital", AccountType.EQUITY, "Equity", NormalBalance.CREDIT, new BigDecimal("10000.0000"));
        ChartOfAccount revenue = createAccount(revenueId, "4001", "Sales", AccountType.REVENUE, "Operating Revenue", NormalBalance.CREDIT, BigDecimal.ZERO);
        ChartOfAccount expense = createAccount(expenseId, "5001", "Office Supplies", AccountType.EXPENSE, "Operating Expense", NormalBalance.DEBIT, BigDecimal.ZERO);

        when(accountRepository.findByOrganizationIdOrderByAccountCodeAsc(orgId))
                .thenReturn(List.of(cash, capital, revenue, expense));

        LocalDate startDate = LocalDate.of(2026, 4, 1);
        LocalDate endDate = LocalDate.of(2026, 4, 30);

        // Period transaction: Customer pays 5000 cash for sales
        JournalEntry sale = createPostedEntry(LocalDate.of(2026, 4, 10), List.of(
                createLine(cashId, new BigDecimal("5000.0000"), BigDecimal.ZERO),
                createLine(revenueId, BigDecimal.ZERO, new BigDecimal("5000.0000"))
        ));

        // Period transaction: Paid 1200 cash for expense
        JournalEntry exp = createPostedEntry(LocalDate.of(2026, 4, 15), List.of(
                createLine(expenseId, new BigDecimal("1200.0000"), BigDecimal.ZERO),
                createLine(cashId, BigDecimal.ZERO, new BigDecimal("1200.0000"))
        ));

        when(entryRepository.findPostedEntriesForPeriod(orgId, null, startDate.minusDays(1)))
                .thenReturn(Collections.emptyList());
        when(entryRepository.findPostedEntriesForPeriod(orgId, startDate, endDate))
                .thenReturn(List.of(sale, exp));
        when(lineRepository.aggregatePostedByAccount(eq(orgId), isNull(), eq(startDate.minusDays(1)), anyBoolean()))
                .thenReturn(Collections.emptyList());
        when(lineRepository.aggregatePostedByAccount(eq(orgId), eq(startDate), eq(endDate), anyBoolean()))
                .thenReturn(aggRows(sale, exp));

        TrialBalanceResponse tb = reportService.getTrialBalance(orgId, startDate, endDate, null, null, true);

        assertNotNull(tb);
        assertTrue(tb.isBalanced());
        assertEquals(0, tb.getDifference().compareTo(BigDecimal.ZERO));

        // Opening totals: 10,000 debit == 10,000 credit
        assertEquals(new BigDecimal("10000.0000"), tb.getTotalOpeningDebit());
        assertEquals(new BigDecimal("10000.0000"), tb.getTotalOpeningCredit());

        // Period movements: 6,200 debit == 6,200 credit
        assertEquals(new BigDecimal("6200.0000"), tb.getTotalPeriodDebit());
        assertEquals(new BigDecimal("6200.0000"), tb.getTotalPeriodCredit());

        // Closing totals: 15,000 debit == 15,000 credit
        assertEquals(new BigDecimal("15000.0000"), tb.getTotalClosingDebit());
        assertEquals(new BigDecimal("15000.0000"), tb.getTotalClosingCredit());
    }

    @Test
    void profitAndLoss_calculatesGrossAndNetProfitAccurately() {
        UUID salesId = UUID.randomUUID();
        UUID interestIncId = UUID.randomUUID();
        UUID cogsId = UUID.randomUUID();
        UUID rentId = UUID.randomUUID();
        UUID taxExpId = UUID.randomUUID();

        ChartOfAccount sales = createAccount(salesId, "4001", "Sales Revenue", AccountType.REVENUE, "Operating Revenue", NormalBalance.CREDIT, BigDecimal.ZERO);
        ChartOfAccount interest = createAccount(interestIncId, "4901", "Interest Income", AccountType.REVENUE, "OTHER_REVENUE", NormalBalance.CREDIT, BigDecimal.ZERO);
        ChartOfAccount cogs = createAccount(cogsId, "5001", "Cost of Goods Sold", AccountType.EXPENSE, "COST_OF_GOODS_SOLD", NormalBalance.DEBIT, BigDecimal.ZERO);
        ChartOfAccount rent = createAccount(rentId, "6001", "Office Rent", AccountType.EXPENSE, "Operating Expense", NormalBalance.DEBIT, BigDecimal.ZERO);
        ChartOfAccount tax = createAccount(taxExpId, "6901", "Income Tax", AccountType.EXPENSE, "OTHER_EXPENSE", NormalBalance.DEBIT, BigDecimal.ZERO);

        when(accountRepository.findByOrganizationIdOrderByAccountCodeAsc(orgId))
                .thenReturn(List.of(sales, interest, cogs, rent, tax));

        LocalDate start = LocalDate.of(2026, 4, 1);
        LocalDate end = LocalDate.of(2026, 4, 30);

        // Sales: 50,000, Interest: 1,000, COGS: 20,000, Rent: 8,000, Tax: 2,000
        JournalEntry je = createPostedEntry(LocalDate.of(2026, 4, 15), List.of(
                createLine(salesId, BigDecimal.ZERO, new BigDecimal("50000.0000")),
                createLine(interestIncId, BigDecimal.ZERO, new BigDecimal("1000.0000")),
                createLine(cogsId, new BigDecimal("20000.0000"), BigDecimal.ZERO),
                createLine(rentId, new BigDecimal("8000.0000"), BigDecimal.ZERO),
                createLine(taxExpId, new BigDecimal("2000.0000"), BigDecimal.ZERO)
        ));

        when(entryRepository.findPostedEntriesForPeriod(orgId, start, end)).thenReturn(List.of(je));
        when(lineRepository.aggregatePostedByAccount(eq(orgId), eq(start), eq(end), anyBoolean()))
                .thenReturn(aggRows(je));

        ProfitLossResponse pnl = reportService.getProfitAndLoss(orgId, start, end);

        assertNotNull(pnl);
        assertEquals(new BigDecimal("50000.0000"), pnl.getTotalRevenue());
        assertEquals(new BigDecimal("1000.0000"), pnl.getOtherIncome());
        assertEquals(new BigDecimal("51000.0000"), pnl.getTotalIncome());

        assertEquals(new BigDecimal("20000.0000"), pnl.getCostOfGoodsSold());
        // Gross Profit = 50,000 - 20,000 = 30,000
        assertEquals(new BigDecimal("30000.0000"), pnl.getGrossProfit());

        assertEquals(new BigDecimal("8000.0000"), pnl.getOperatingExpenses());
        // Operating Profit = 30,000 - 8,000 = 22,000
        assertEquals(new BigDecimal("22000.0000"), pnl.getOperatingProfit());

        assertEquals(new BigDecimal("2000.0000"), pnl.getOtherExpenses());
        assertEquals(new BigDecimal("30000.0000"), pnl.getTotalExpenses());

        // Net Profit = 51,000 - 30,000 = 21,000
        assertEquals(new BigDecimal("21000.0000"), pnl.getNetProfit());
    }

    @Test
    void balanceSheet_verifiesAccountingEquationAndSeparatesRetainedEarnings() {
        UUID bankId = UUID.randomUUID();
        UUID machineryId = UUID.randomUUID();
        UUID apId = UUID.randomUUID();
        UUID loanId = UUID.randomUUID();
        UUID equityId = UUID.randomUUID();
        UUID salesId = UUID.randomUUID();
        UUID expenseId = UUID.randomUUID();

        ChartOfAccount bank = createAccount(bankId, "1002", "HDFC Bank", AccountType.ASSET, "Bank", NormalBalance.DEBIT, new BigDecimal("50000.0000"));
        ChartOfAccount machinery = createAccount(machineryId, "1501", "Plant & Machinery", AccountType.ASSET, "FIXED_ASSET", NormalBalance.DEBIT, new BigDecimal("40000.0000"));
        ChartOfAccount ap = createAccount(apId, "2001", "Accounts Payable", AccountType.LIABILITY, "Current Liability", NormalBalance.CREDIT, new BigDecimal("10000.0000"));
        ChartOfAccount loan = createAccount(loanId, "2501", "Bank Term Loan", AccountType.LIABILITY, "LONG_TERM_LIABILITY", NormalBalance.CREDIT, new BigDecimal("30000.0000"));
        ChartOfAccount equity = createAccount(equityId, "3001", "Capital Equity", AccountType.EQUITY, "Equity", NormalBalance.CREDIT, new BigDecimal("50000.0000"));

        ChartOfAccount sales = createAccount(salesId, "4001", "Sales Revenue", AccountType.REVENUE, "Operating Revenue", NormalBalance.CREDIT, BigDecimal.ZERO);
        ChartOfAccount exp = createAccount(expenseId, "6001", "Operating Expense", AccountType.EXPENSE, "Operating Expense", NormalBalance.DEBIT, BigDecimal.ZERO);

        when(accountRepository.findByOrganizationIdOrderByAccountCodeAsc(orgId))
                .thenReturn(List.of(bank, machinery, ap, loan, equity, sales, exp));

        LocalDate asOfDate = LocalDate.of(2026, 6, 30);
        FinancialYear fy = FinancialYear.builder()
                .id(UUID.randomUUID())
                .organizationId(orgId)
                .name("FY 2026-27")
                .startDate(LocalDate.of(2026, 4, 1))
                .endDate(LocalDate.of(2027, 3, 31))
                .build();
        when(financialYearRepository.findByOrganizationIdAndStartDateLessThanEqualAndEndDateGreaterThanEqual(orgId, asOfDate, asOfDate))
                .thenReturn(Optional.of(fy));

        // Prior year transaction (before 2026-04-01): 8000 profit (Debit Bank 8000, Credit Sales 8000)
        JournalEntry priorJe = createPostedEntry(LocalDate.of(2026, 3, 15), List.of(
                createLine(bankId, new BigDecimal("8000.0000"), BigDecimal.ZERO),
                createLine(salesId, BigDecimal.ZERO, new BigDecimal("8000.0000"))
        ));

        // Current period transaction (2026-05-10): 4000 profit (Debit Bank 6000, Credit Sales 6000, Debit Exp 2000, Credit Bank 2000)
        JournalEntry curJe = createPostedEntry(LocalDate.of(2026, 5, 10), List.of(
                createLine(bankId, new BigDecimal("4000.0000"), BigDecimal.ZERO),
                createLine(salesId, BigDecimal.ZERO, new BigDecimal("6000.0000")),
                createLine(expenseId, new BigDecimal("2000.0000"), BigDecimal.ZERO)
        ));

        when(entryRepository.findPostedEntriesForPeriod(orgId, null, asOfDate))
                .thenReturn(List.of(priorJe, curJe));
        when(entryRepository.findPostedEntriesForPeriod(orgId, null, LocalDate.of(2026, 3, 31)))
                .thenReturn(List.of(priorJe));
        when(entryRepository.findPostedEntriesForPeriod(orgId, LocalDate.of(2026, 4, 1), asOfDate))
                .thenReturn(List.of(curJe));
        when(lineRepository.aggregatePostedByAccount(eq(orgId), isNull(), eq(asOfDate), anyBoolean()))
                .thenReturn(aggRows(priorJe, curJe));
        when(lineRepository.aggregatePostedByAccount(eq(orgId), isNull(), eq(LocalDate.of(2026, 3, 31)), anyBoolean()))
                .thenReturn(aggRows(priorJe));
        when(lineRepository.aggregatePostedByAccount(eq(orgId), eq(LocalDate.of(2026, 4, 1)), eq(asOfDate), anyBoolean()))
                .thenReturn(aggRows(curJe));

        BalanceSheetResponse bs = reportService.getBalanceSheet(orgId, asOfDate);

        assertNotNull(bs);
        assertTrue(bs.isBalanced());
        assertEquals(0, bs.getImbalanceAmount().compareTo(BigDecimal.ZERO));

        // Assets: Bank (50k + 8k + 4k = 62k) + Machinery (40k) = 102k
        assertEquals(new BigDecimal("102000.0000"), bs.getTotalAssets());
        assertEquals(new BigDecimal("62000.0000"), bs.getCurrentAssetsTotal());
        assertEquals(new BigDecimal("40000.0000"), bs.getFixedAssetsTotal());

        // Liabilities: AP (10k) + Long Term Loan (30k) = 40k
        assertEquals(new BigDecimal("40000.0000"), bs.getTotalLiabilities());

        // Equity: Capital (50k) + Prior Retained Earnings (8k) + Current Profit (4k) = 62k
        assertEquals(new BigDecimal("50000.0000"), bs.getCapitalEquity());
        assertEquals(new BigDecimal("8000.0000"), bs.getPriorRetainedEarnings());
        assertEquals(new BigDecimal("4000.0000"), bs.getCurrentPeriodProfit());
        assertEquals(new BigDecimal("12000.0000"), bs.getRetainedEarnings());
        assertEquals(new BigDecimal("62000.0000"), bs.getTotalEquity());

        // 102,000 Assets == 40,000 Liabilities + 62,000 Equity
        assertEquals(new BigDecimal("102000.0000"), bs.getTotalLiabilitiesAndEquity());
    }

    @Test
    void cashFlowStatement_classifiesActivitiesAndReconcilesWithLedger() {
        UUID cashId = UUID.randomUUID();
        UUID salesId = UUID.randomUUID();
        UUID machineryId = UUID.randomUUID();
        UUID loanId = UUID.randomUUID();

        ChartOfAccount cash = createAccount(cashId, "1001", "Petty Cash", AccountType.ASSET, "CASH", NormalBalance.DEBIT, new BigDecimal("10000.0000"));
        ChartOfAccount sales = createAccount(salesId, "4001", "Cash Sales", AccountType.REVENUE, "Operating Revenue", NormalBalance.CREDIT, BigDecimal.ZERO);
        ChartOfAccount machinery = createAccount(machineryId, "1501", "Equipment", AccountType.ASSET, "FIXED_ASSET", NormalBalance.DEBIT, BigDecimal.ZERO);
        ChartOfAccount loan = createAccount(loanId, "2501", "Bank Loan", AccountType.LIABILITY, "LONG_TERM_LIABILITY", NormalBalance.CREDIT, BigDecimal.ZERO);

        when(accountRepository.findByOrganizationIdOrderByAccountCodeAsc(orgId))
                .thenReturn(List.of(cash, sales, machinery, loan));

        LocalDate start = LocalDate.of(2026, 4, 1);
        LocalDate end = LocalDate.of(2026, 4, 30);

        // Operating Inflow: 7,000 cash from sales
        JournalEntry opEntry = createPostedEntry(LocalDate.of(2026, 4, 5), List.of(
                createLine(cashId, new BigDecimal("7000.0000"), BigDecimal.ZERO),
                createLine(salesId, BigDecimal.ZERO, new BigDecimal("7000.0000"))
        ));

        // Investing Outflow: 4,000 cash paid for machinery
        JournalEntry invEntry = createPostedEntry(LocalDate.of(2026, 4, 12), List.of(
                createLine(machineryId, new BigDecimal("4000.0000"), BigDecimal.ZERO),
                createLine(cashId, BigDecimal.ZERO, new BigDecimal("4000.0000"))
        ));

        // Financing Inflow: 5,000 cash borrowed from loan
        JournalEntry finEntry = createPostedEntry(LocalDate.of(2026, 4, 20), List.of(
                createLine(cashId, new BigDecimal("5000.0000"), BigDecimal.ZERO),
                createLine(loanId, BigDecimal.ZERO, new BigDecimal("5000.0000"))
        ));

        when(lineRepository.aggregateCashFlowContraByAccount(eq(orgId), any(), eq(start), eq(end)))
                .thenReturn(List.of(
                        new Object[]{salesId, new BigDecimal("7000.0000")},
                        new Object[]{machineryId, new BigDecimal("-4000.0000")},
                        new Object[]{loanId, new BigDecimal("5000.0000")}
                ));
        when(lineRepository.aggregatePostedByAccountIdsUpTo(eq(orgId), any(), eq(start.minusDays(1))))
                .thenReturn(Collections.emptyList());
        when(lineRepository.aggregatePostedByAccountIdsUpTo(eq(orgId), any(), eq(end)))
                .thenReturn(aggRows(opEntry, invEntry, finEntry));

        // GL mock for cash account
        JournalEntryLine glLine1 = createLine(cashId, new BigDecimal("7000.0000"), BigDecimal.ZERO);
        glLine1.setJournalEntry(opEntry);
        JournalEntryLine glLine2 = createLine(cashId, BigDecimal.ZERO, new BigDecimal("4000.0000"));
        glLine2.setJournalEntry(invEntry);
        JournalEntryLine glLine3 = createLine(cashId, new BigDecimal("5000.0000"), BigDecimal.ZERO);
        glLine3.setJournalEntry(finEntry);

        when(lineRepository.findPostedLinesForAccountAndDateRange(orgId, cashId, null, end))
                .thenReturn(List.of(glLine1, glLine2, glLine3));
        when(accountRepository.findById(cashId)).thenReturn(Optional.of(cash));

        CashFlowResponse cf = reportService.getCashFlowStatement(orgId, start, end);

        assertNotNull(cf);
        assertEquals(new BigDecimal("10000.0000"), cf.getOpeningCashBalance());
        assertEquals(new BigDecimal("7000.0000"), cf.getOperatingActivitiesTotal());
        assertEquals(new BigDecimal("-4000.0000"), cf.getInvestingActivitiesTotal());
        assertEquals(new BigDecimal("5000.0000"), cf.getFinancingActivitiesTotal());

        // Net Cash Flow = 7,000 - 4,000 + 5,000 = 8,000
        assertEquals(new BigDecimal("8000.0000"), cf.getNetCashFlow());
        // Closing Cash = 10,000 + 8,000 = 18,000
        assertEquals(new BigDecimal("18000.0000"), cf.getClosingCashBalance());

        assertTrue(cf.isReconciledWithLedger());
        assertEquals(0, cf.getReconciliationDiscrepancy().compareTo(BigDecimal.ZERO));
    }

    @Test
    void dashboardSummary_separatesCashAndBankAndHandlesEmptyDatabase() {
        // Empty database scenario
        when(accountRepository.findByOrganizationIdOrderByAccountCodeAsc(orgId)).thenReturn(Collections.emptyList());
        when(entryRepository.findPostedEntriesForPeriod(eq(orgId), any(), any())).thenReturn(Collections.emptyList());
        when(doubleEntryEngine.getJournalEntries(eq(orgId), any(), any(), any())).thenReturn(Collections.emptyList());
        when(voucherRepository.findByOrganizationIdOrderByVoucherDateDescCreatedAtDesc(orgId)).thenReturn(Collections.emptyList());

        AccountingDashboardSummary emptySummary = reportService.getDashboardSummary(orgId);
        assertNotNull(emptySummary);
        assertEquals(0, emptySummary.getTotalIncome().compareTo(BigDecimal.ZERO));
        assertEquals(0, emptySummary.getTotalExpenses().compareTo(BigDecimal.ZERO));
        assertEquals(0, emptySummary.getCashBalance().compareTo(BigDecimal.ZERO));
        assertEquals(0, emptySummary.getBankBalance().compareTo(BigDecimal.ZERO));
        assertTrue(emptySummary.isTrialBalanceBalanced());

        // Non-empty Cash vs Bank scenario
        UUID cashId = UUID.randomUUID();
        UUID bankId = UUID.randomUUID();
        UUID arId = UUID.randomUUID();
        UUID apId = UUID.randomUUID();

        ChartOfAccount cash = createAccount(cashId, "1010", "Cash on Hand", AccountType.ASSET, "CASH", NormalBalance.DEBIT, new BigDecimal("5000.00"));
        ChartOfAccount bank = createAccount(bankId, "1020", "HDFC Bank", AccountType.ASSET, "BANK", NormalBalance.DEBIT, new BigDecimal("25000.00"));
        ChartOfAccount ar = createAccount(arId, "1050", "Accounts Receivable", AccountType.ASSET, "ACCOUNTS_RECEIVABLE", NormalBalance.DEBIT, new BigDecimal("12000.00"));
        ChartOfAccount ap = createAccount(apId, "2010", "Accounts Payable", AccountType.LIABILITY, "ACCOUNTS_PAYABLE", NormalBalance.CREDIT, new BigDecimal("8000.00"));

        when(accountRepository.findByOrganizationIdOrderByAccountCodeAsc(orgId)).thenReturn(List.of(cash, bank, ar, ap));

        AccountingDashboardSummary summary = reportService.getDashboardSummary(orgId);
        assertEquals(new BigDecimal("5000.00"), summary.getCashBalance());
        assertEquals(new BigDecimal("25000.00"), summary.getBankBalance());
        assertEquals(new BigDecimal("30000.00"), summary.getCashAndBankBalance());
        assertEquals(new BigDecimal("12000.00"), summary.getAccountsReceivable());
        assertEquals(new BigDecimal("8000.00"), summary.getAccountsPayable());
    }

    private List<Object[]> aggRows(JournalEntry... entries) {
        Map<UUID, BigDecimal[]> m = new LinkedHashMap<>();
        for (JournalEntry je : entries) {
            for (JournalEntryLine l : je.getLines()) {
                BigDecimal[] d = m.computeIfAbsent(l.getAccountId(), k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
                d[0] = d[0].add(l.getDebitAmount() != null ? l.getDebitAmount() : BigDecimal.ZERO);
                d[1] = d[1].add(l.getCreditAmount() != null ? l.getCreditAmount() : BigDecimal.ZERO);
            }
        }
        return m.entrySet().stream()
                .map(en -> new Object[]{en.getKey(), en.getValue()[0], en.getValue()[1]})
                .toList();
    }
}
