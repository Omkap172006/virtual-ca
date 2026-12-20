package com.virtualca.accounting;

import com.virtualca.dto.accounting.*;
import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.repository.accounting.*;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.service.accounting.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-test")
@EnabledIfEnvironmentVariable(named = "TEST_POSTGRES_JDBC_URL", matches = ".+")
public class Stage17FFinalAnalyticsAuditPostgresIntegrationTest {

    @DynamicPropertySource
    static void postgresProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("TEST_POSTGRES_JDBC_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("TEST_POSTGRES_USERNAME"));
        registry.add("spring.datasource.password", () -> System.getenv("TEST_POSTGRES_PASSWORD"));
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider tokenProvider;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserRepository userRepository;
    @Autowired private OrganizationRepository organizationRepository;
    @Autowired private OrganizationMemberRepository memberRepository;
    @Autowired private ChartOfAccountRepository accountRepository;
    @Autowired private FinancialYearRepository fyRepository;
    @Autowired private AccountingPeriodRepository periodRepository;
    @Autowired private CostCentreService costCentreService;
    @Autowired private DoubleEntryAccountingEngine doubleEntryEngine;
    @Autowired private FinancialReportService reportService;
    @Autowired private CostCentreReportService costCentreReportService;

    private record Fixture(UUID orgId, UUID otherOrgId, UUID ownerId, String ownerEmail,
                           UUID cashId, UUID salesId, UUID rentId, UUID equipId, UUID loanId,
                           UUID ccEngId, String ownerToken, String memberToken) {}

    private Fixture createFixture() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        User owner = saveUser("s17f-own-" + s + "@example.com", "S17F Owner");
        User member = saveUser("s17f-mem-" + s + "@example.com", "S17F Member");

        Organization org = organizationRepository.save(Organization.builder()
                .businessName("S17F Org " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());
        Organization otherOrg = organizationRepository.save(Organization.builder()
                .businessName("S17F Other " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());

        addMember(org.getId(), owner.getId(), "OWNER");
        addMember(org.getId(), member.getId(), "MEMBER");

        ChartOfAccount cash = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("1010").accountName("Cash Account")
                .accountType(AccountType.ASSET).accountSubtype("CASH").normalBalance(NormalBalance.DEBIT).isActive(true).build());
        ChartOfAccount equip = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("1510").accountName("Equipment")
                .accountType(AccountType.ASSET).accountSubtype("FIXED_ASSET").normalBalance(NormalBalance.DEBIT).isActive(true).build());
        ChartOfAccount loan = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("2510").accountName("Term Loan")
                .accountType(AccountType.LIABILITY).accountSubtype("LONG_TERM_LIABILITY").normalBalance(NormalBalance.CREDIT).isActive(true).build());
        ChartOfAccount sales = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("4010").accountName("+Sales Income")
                .accountType(AccountType.REVENUE).normalBalance(NormalBalance.CREDIT).isActive(true).build());
        ChartOfAccount rent = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("5010").accountName("Rent Expense")
                .accountType(AccountType.EXPENSE).normalBalance(NormalBalance.DEBIT).isActive(true).build());

        FinancialYear fy1 = fyRepository.save(FinancialYear.builder()
                .organizationId(org.getId()).name("FY 2025-26-" + s)
                .startDate(LocalDate.of(2025, 4, 1)).endDate(LocalDate.of(2026, 3, 31))
                .isClosed(false).build());
        periodRepository.save(AccountingPeriod.builder()
                .organizationId(org.getId()).financialYearId(fy1.getId())
                .periodNumber(1).periodName("Apr 2025")
                .startDate(LocalDate.of(2025, 4, 1)).endDate(LocalDate.of(2025, 4, 30))
                .isClosed(false).build());

        CostCentreRequest ccReq = new CostCentreRequest();
        ccReq.setCode("ENG");
        ccReq.setName("Engineering");
        CostCentreResponse ccEng = costCentreService.create(org.getId(), ccReq, owner.getId(), owner.getEmail());

        return new Fixture(org.getId(), otherOrg.getId(), owner.getId(), owner.getEmail(),
                cash.getId(), sales.getId(), rent.getId(), equip.getId(), loan.getId(),
                ccEng.getId(),
                tokenProvider.generateToken(owner.getId(), owner.getEmail()),
                tokenProvider.generateToken(member.getId(), member.getEmail()));
    }

    private User saveUser(String email, String fullName) {
        User u = new User();
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode("StrongPass#123"));
        u.setFullName(fullName);
        return userRepository.save(u);
    }

    private void addMember(UUID orgId, UUID userId, String role) {
        OrganizationMember m = new OrganizationMember();
        m.setOrganizationId(orgId);
        m.setUserId(userId);
        m.setRole(role);
        memberRepository.save(m);
    }

    private JournalEntryResponse postJe(Fixture f, LocalDate date, String desc,
                                        UUID drAcc, UUID crAcc, BigDecimal amt, UUID ccId) {
        JournalEntryLineRequest dr = new JournalEntryLineRequest(drAcc, amt, BigDecimal.ZERO, "Dr");
        dr.setCostCentreId(ccId);
        JournalEntryLineRequest cr = new JournalEntryLineRequest(crAcc, BigDecimal.ZERO, amt, "Cr");
        cr.setCostCentreId(ccId);
        JournalEntryRequest req = new JournalEntryRequest();
        req.setEntryDate(date);
        req.setDescription(desc);
        req.setAutoPost(true);
        req.setLines(List.of(dr, cr));
        return doubleEntryEngine.createJournalEntry(f.orgId(), req, f.ownerId(), f.ownerEmail());
    }

    @Test
    void cashFlowSqlAggregationAndOrgWideReconciliationMatchExactly() {
        Fixture f = createFixture();
        // Financing inflow: loan 10000
        postJe(f, LocalDate.of(2025, 4, 5), "Loan proceeds", f.cashId(), f.loanId(), new BigDecimal("10000.00"), null);
        // Operating inflow: sales 5000 (ENG)
        postJe(f, LocalDate.of(2025, 4, 10), "Sales", f.cashId(), f.salesId(), new BigDecimal("5000.00"), f.ccEngId());
        // Operating outflow: rent 1500 (unallocated)
        postJe(f, LocalDate.of(2025, 4, 12), "Rent", f.rentId(), f.cashId(), new BigDecimal("1500.00"), null);
        // Investing outflow: equipment 3000
        postJe(f, LocalDate.of(2025, 4, 15), "Equipment", f.equipId(), f.cashId(), new BigDecimal("3000.00"), null);
        // Reversed operating entry: sales 800 then reversed
        JournalEntryResponse toReverse = postJe(f, LocalDate.of(2025, 4, 18), "Erroneous sales",
                f.cashId(), f.salesId(), new BigDecimal("800.00"), f.ccEngId());
        doubleEntryEngine.reverseJournalEntry(f.orgId(), toReverse.getId(), "Duplicate", f.ownerId(), f.ownerEmail());

        LocalDate start = LocalDate.of(2025, 4, 1);
        LocalDate end = LocalDate.of(2025, 4, 30);

        TrialBalanceResponse tb = reportService.getTrialBalance(f.orgId(), start, end, null, null, false);
        assertTrue(tb.isBalanced());
        assertEquals(0, tb.getTotalClosingDebit().compareTo(tb.getTotalClosingCredit()));

        BalanceSheetResponse bs = reportService.getBalanceSheet(f.orgId(), end, null, null);
        assertTrue(bs.isBalanced());

        CashFlowResponse cf = reportService.getCashFlowStatement(f.orgId(), start, end);
        assertTrue(cf.isReconciledWithLedger());
        // Original erroneous sale (800) is in Apr 2025; reverseJournalEntry posts reversal on LocalDate.now()
        assertEquals(0, new BigDecimal("4300.0000").compareTo(cf.getOperatingActivitiesTotal()));
        assertEquals(0, new BigDecimal("-3000.0000").compareTo(cf.getInvestingActivitiesTotal()));
        assertEquals(0, new BigDecimal("10000.0000").compareTo(cf.getFinancingActivitiesTotal()));
        assertEquals(0, new BigDecimal("11300.0000").compareTo(cf.getNetCashFlow()));
        assertEquals(0, new BigDecimal("11300.0000").compareTo(cf.getClosingCashBalance()));
        assertEquals(0, BigDecimal.ZERO.compareTo(cf.getReconciliationDiscrepancy()));

        // Across a range covering the reversal entry date (today), the reversed sale nets out to 3500
        LocalDate throughReversal = LocalDate.now().isAfter(end) ? LocalDate.now() : end;
        CashFlowResponse cfNet = reportService.getCashFlowStatement(f.orgId(), start, throughReversal);
        assertTrue(cfNet.isReconciledWithLedger());
        assertEquals(0, new BigDecimal("3500.0000").compareTo(cfNet.getOperatingActivitiesTotal()));
        assertEquals(0, new BigDecimal("10500.0000").compareTo(cfNet.getNetCashFlow()));

        // Reconcile Cost Centre P&L buckets + Unallocated with Org-Wide P&L
        ProfitLossResponse pnl = reportService.getProfitAndLoss(f.orgId(), start, end);
        CostCentreProfitLossResponse ccPnl = costCentreReportService.getProfitAndLoss(
                f.orgId(), start, end, null, null, false);
        assertEquals(0, pnl.getTotalIncome().compareTo(ccPnl.getTotalIncome()));
        assertEquals(0, pnl.getTotalExpenses().compareTo(ccPnl.getTotalExpenses()));
        assertEquals(0, pnl.getNetProfit().compareTo(ccPnl.getNetProfit()));
    }

    @Test
    void comparativeExportsWorkWithFormulaSanitizationAndEnforceSecurity() throws Exception {
        Fixture f = createFixture();
        postJe(f, LocalDate.of(2025, 4, 10), "Sales", f.cashId(), f.salesId(), new BigDecimal("2500.00"), f.ccEngId());

        // Unauthenticated -> 401
        mockMvc.perform(get("/api/accounting/reports/comparative/balance-sheet/export")
                        .param("organizationId", f.orgId().toString())
                        .param("asOfDate", "2025-04-30")
                        .param("comparisonAsOfDate", "2025-03-31"))
                .andExpect(status().isUnauthorized());

        // Cross-org access -> 403
        mockMvc.perform(get("/api/accounting/reports/comparative/trial-balance/export")
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .param("organizationId", f.otherOrgId().toString())
                        .param("startDate", "2025-04-01")
                        .param("endDate", "2025-04-30"))
                .andExpect(status().isForbidden());

        // Mismatched X-Org-Id -> 403
        mockMvc.perform(get("/api/accounting/reports/comparative/cash-flow/export")
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.otherOrgId().toString())
                        .param("organizationId", f.orgId().toString())
                        .param("startDate", "2025-04-01")
                        .param("endDate", "2025-04-30"))
                .andExpect(status().isForbidden());

        // Valid MEMBER read-only access succeeds for all 4 comparative exports
        String pnlCsv = mockMvc.perform(get("/api/accounting/reports/comparative/profit-loss/export")
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString())
                        .param("organizationId", f.orgId().toString())
                        .param("startDate", "2025-04-01")
                        .param("endDate", "2025-04-30"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("comparative-profit-loss.csv")))
                .andReturn().getResponse().getContentAsString();
        assertTrue(pnlCsv.contains("'+Sales Income"));
        assertTrue(pnlCsv.contains("N/A"));

        String bsCsv = mockMvc.perform(get("/api/accounting/reports/comparative/balance-sheet/export")
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString())
                        .param("organizationId", f.orgId().toString())
                        .param("asOfDate", "2025-04-30")
                        .param("comparisonAsOfDate", "2025-03-31"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("comparative-balance-sheet.csv")))
                .andReturn().getResponse().getContentAsString();
        assertTrue(bsCsv.contains("Total Assets"));
        assertTrue(bsCsv.contains("Total Liabilities"));
        assertTrue(bsCsv.contains("Total Equity"));

        String tbCsv = mockMvc.perform(get("/api/accounting/reports/comparative/trial-balance/export")
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString())
                        .param("organizationId", f.orgId().toString())
                        .param("startDate", "2025-04-01")
                        .param("endDate", "2025-04-30"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("comparative-trial-balance.csv")))
                .andReturn().getResponse().getContentAsString();
        assertTrue(tbCsv.contains("Total Debit"));
        assertTrue(tbCsv.contains("'+Sales Income"));

        String cfCsv = mockMvc.perform(get("/api/accounting/reports/comparative/cash-flow/export")
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString())
                        .param("organizationId", f.orgId().toString())
                        .param("startDate", "2025-04-01")
                        .param("endDate", "2025-04-30"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("comparative-cash-flow.csv")))
                .andReturn().getResponse().getContentAsString();
        assertTrue(cfCsv.contains("Opening Cash"));
        assertTrue(cfCsv.contains("Operating Activities"));
        assertTrue(cfCsv.contains("Closing Cash"));
    }
}
