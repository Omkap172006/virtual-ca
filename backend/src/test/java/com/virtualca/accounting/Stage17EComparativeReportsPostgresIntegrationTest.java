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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-test")
@EnabledIfEnvironmentVariable(named = "TEST_POSTGRES_JDBC_URL", matches = ".+")
public class Stage17EComparativeReportsPostgresIntegrationTest {

    @DynamicPropertySource
    static void postgresProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("TEST_POSTGRES_JDBC_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("TEST_POSTGRES_USERNAME"));
        registry.add("spring.datasource.password", () -> System.getenv("TEST_POSTGRES_PASSWORD"));
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;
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
    @Autowired private VoucherService voucherService;
    @Autowired private AccountingPeriodService periodService;
    @Autowired private FinancialYearClosingService fyClosingService;
    @Autowired private ComparativeFinancialReportService comparativeService;

    private record Fixture(UUID orgId, UUID otherOrgId, UUID ownerId, String ownerEmail,
                           UUID fy1Id, UUID p1Id, UUID fy2Id,
                           UUID bankId, UUID salesId, UUID rentId, UUID reId,
                           UUID ccEngId, UUID otherCcId,
                           String ownerToken, String memberToken) {}

    private Fixture createFixture() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        User owner = saveUser("s17e-own-" + s + "@example.com", "S17E Owner");
        User member = saveUser("s17e-mem-" + s + "@example.com", "S17E Member");

        Organization org = organizationRepository.save(Organization.builder()
                .businessName("S17E Org " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());
        Organization otherOrg = organizationRepository.save(Organization.builder()
                .businessName("S17E Other " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());

        addMember(org.getId(), owner.getId(), "OWNER");
        addMember(org.getId(), member.getId(), "MEMBER");

        ChartOfAccount bank = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("1010").accountName("Bank")
                .accountType(AccountType.ASSET).normalBalance(NormalBalance.DEBIT).isActive(true).build());
        ChartOfAccount sales = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("4010").accountName("=Sales")
                .accountType(AccountType.REVENUE).normalBalance(NormalBalance.CREDIT).isActive(true).build());
        ChartOfAccount rent = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("5010").accountName("Rent Expense")
                .accountType(AccountType.EXPENSE).normalBalance(NormalBalance.DEBIT).isActive(true).build());
        ChartOfAccount re = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("3020").accountName("Retained Earnings")
                .accountType(AccountType.EQUITY).normalBalance(NormalBalance.CREDIT).isActive(true).build());

        FinancialYear fy1 = fyRepository.save(FinancialYear.builder()
                .organizationId(org.getId()).name("FY 2024-25-" + s)
                .startDate(LocalDate.of(2024, 4, 1)).endDate(LocalDate.of(2025, 3, 31)).isClosed(false).build());
        AccountingPeriod p1 = periodRepository.save(AccountingPeriod.builder()
                .organizationId(org.getId()).financialYearId(fy1.getId())
                .periodNumber(1).periodName("FY1 Full")
                .startDate(LocalDate.of(2024, 4, 1)).endDate(LocalDate.of(2025, 3, 31)).isClosed(false).build());

        FinancialYear fy2 = fyRepository.save(FinancialYear.builder()
                .organizationId(org.getId()).name("FY 2025-26-" + s)
                .startDate(LocalDate.of(2025, 4, 1)).endDate(LocalDate.of(2026, 3, 31)).isClosed(false).build());
        periodRepository.save(AccountingPeriod.builder()
                .organizationId(org.getId()).financialYearId(fy2.getId())
                .periodNumber(1).periodName("FY2 Full")
                .startDate(LocalDate.of(2025, 4, 1)).endDate(LocalDate.of(2026, 3, 31)).isClosed(false).build());

        var ccEng = costCentreService.create(org.getId(), ccReq("ENG", "Engineering"), owner.getId(), owner.getEmail());
        var otherCc = costCentreService.create(otherOrg.getId(), ccReq("ENG", "Other Eng"), owner.getId(), owner.getEmail());

        return new Fixture(org.getId(), otherOrg.getId(), owner.getId(), owner.getEmail(),
                fy1.getId(), p1.getId(), fy2.getId(),
                bank.getId(), sales.getId(), rent.getId(), re.getId(),
                ccEng.getId(), otherCc.getId(),
                tokenProvider.generateToken(owner.getId(), owner.getEmail()),
                tokenProvider.generateToken(member.getId(), member.getEmail()));
    }

    private User saveUser(String email, String name) {
        User u = new User();
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode("StrongPass#123"));
        u.setFullName(name);
        return userRepository.save(u);
    }

    private void addMember(UUID orgId, UUID userId, String role) {
        OrganizationMember m = new OrganizationMember();
        m.setOrganizationId(orgId); m.setUserId(userId); m.setRole(role);
        memberRepository.save(m);
    }

    private CostCentreRequest ccReq(String code, String name) {
        CostCentreRequest r = new CostCentreRequest();
        r.setCode(code); r.setName(name);
        return r;
    }

    private JournalEntryResponse postJe(UUID orgId, UUID actorId, String email, LocalDate date,
                                        UUID drAcc, UUID drCc, UUID crAcc, UUID crCc, BigDecimal amt) {
        JournalEntryLineRequest dr = new JournalEntryLineRequest(drAcc, amt, BigDecimal.ZERO, "Dr");
        dr.setCostCentreId(drCc);
        JournalEntryLineRequest cr = new JournalEntryLineRequest(crAcc, BigDecimal.ZERO, amt, "Cr");
        cr.setCostCentreId(crCc);
        JournalEntryRequest req = new JournalEntryRequest();
        req.setEntryDate(date); req.setDescription("S17E JE"); req.setAutoPost(true);
        req.setLines(List.of(dr, cr));
        return doubleEntryEngine.createJournalEntry(orgId, req, actorId, email);
    }

    @Test
    void varianceCalculatorHandlesZeroNaNInfinityAndFavorability() {
        VarianceMetric zeroZero = VarianceCalculator.compute(BigDecimal.ZERO, BigDecimal.ZERO, VarianceCalculator.Preference.HIGHER_IS_BETTER);
        assertEquals(0, zeroZero.getPercentageVariance().compareTo(new BigDecimal("0.00")));
        assertFalse(zeroZero.isPercentageNotApplicable());
        assertEquals(VarianceMetric.Favorability.NEUTRAL, zeroZero.getFavorability());

        VarianceMetric fromZero = VarianceCalculator.compute(new BigDecimal("100.00"), BigDecimal.ZERO, VarianceCalculator.Preference.HIGHER_IS_BETTER);
        assertNull(fromZero.getPercentageVariance());
        assertTrue(fromZero.isPercentageNotApplicable());
        assertEquals(VarianceMetric.Favorability.FAVORABLE, fromZero.getFavorability());

        VarianceMetric expIncrease = VarianceCalculator.compute(new BigDecimal("150.00"), new BigDecimal("100.00"), VarianceCalculator.Preference.LOWER_IS_BETTER);
        assertEquals(0, expIncrease.getAbsoluteVariance().compareTo(new BigDecimal("50.00")));
        assertEquals(0, expIncrease.getPercentageVariance().compareTo(new BigDecimal("50.00")));
        assertEquals(VarianceMetric.Direction.POSITIVE, expIncrease.getDirection());
        assertEquals(VarianceMetric.Favorability.UNFAVORABLE, expIncrease.getFavorability());
    }

    @Test
    void comparativeStatementsReconcileWithClosedFyAndExportsSanitizeFormulas() throws Exception {
        Fixture f = createFixture();

        // FY1 (2024-25): Sales 200,000 (ENG), Rent 100,000 (ENG) -> Net Profit = 100,000
        postJe(f.orgId(), f.ownerId(), f.ownerEmail(), LocalDate.of(2024, 6, 1),
                f.bankId(), null, f.salesId(), f.ccEngId(), new BigDecimal("200000.00"));
        postJe(f.orgId(), f.ownerId(), f.ownerEmail(), LocalDate.of(2024, 7, 1),
                f.rentId(), f.ccEngId(), f.bankId(), null, new BigDecimal("100000.00"));

        // Close FY1
        periodService.closePeriod(f.orgId(), f.p1Id(), f.ownerId(), f.ownerEmail());
        FinancialYearCloseRequest closeReq = new FinancialYearCloseRequest();
        closeReq.setRetainedEarningsAccountId(f.reId());
        fyClosingService.closeFinancialYear(f.orgId(), f.fy1Id(), closeReq, f.ownerId(), f.ownerEmail());

        // FY2 (2025-26): Sales 300,000 (ENG), Rent 120,000 (ENG) -> Net Profit = 180,000
        postJe(f.orgId(), f.ownerId(), f.ownerEmail(), LocalDate.of(2025, 6, 1),
                f.bankId(), null, f.salesId(), f.ccEngId(), new BigDecimal("300000.00"));
        postJe(f.orgId(), f.ownerId(), f.ownerEmail(), LocalDate.of(2025, 7, 1),
                f.rentId(), f.ccEngId(), f.bankId(), null, new BigDecimal("120000.00"));

        // Comparative P&L (FY2 vs PREVIOUS_FINANCIAL_YEAR = FY1)
        ComparativeProfitLossResponse cmpPnl = comparativeService.getComparativeProfitLoss(
                f.orgId(), ComparisonPreset.PREVIOUS_FINANCIAL_YEAR, null, null, f.fy2Id(),
                null, null, null, null, false);
        assertEquals(0, cmpPnl.getTotalIncome().getCurrentValue().compareTo(new BigDecimal("300000.00")));
        assertEquals(0, cmpPnl.getTotalIncome().getComparisonValue().compareTo(new BigDecimal("200000.00")));
        assertEquals(0, cmpPnl.getTotalIncome().getPercentageVariance().compareTo(new BigDecimal("50.00")));
        assertEquals(VarianceMetric.Favorability.FAVORABLE, cmpPnl.getTotalIncome().getFavorability());
        assertEquals(VarianceMetric.Favorability.UNFAVORABLE, cmpPnl.getTotalExpenses().getFavorability());
        assertEquals(0, cmpPnl.getNetProfit().getAbsoluteVariance().compareTo(new BigDecimal("80000.00")));

        // Cost-centre filtered comparative P&L matches ENG
        ComparativeProfitLossResponse ccCmpPnl = comparativeService.getComparativeProfitLoss(
                f.orgId(), ComparisonPreset.PREVIOUS_FINANCIAL_YEAR, null, null, f.fy2Id(),
                null, null, null, f.ccEngId(), false);
        assertEquals(0, ccCmpPnl.getNetProfit().getCurrentValue().compareTo(new BigDecimal("180000.00")));

        // Unequal period lengths explicitly flagged
        ComparativeProfitLossResponse unequal = comparativeService.getComparativeProfitLoss(
                f.orgId(), ComparisonPreset.CUSTOM,
                LocalDate.of(2025, 4, 1), LocalDate.of(2025, 6, 30), null,
                LocalDate.of(2024, 4, 1), LocalDate.of(2025, 3, 31), null, null, false);
        assertTrue(unequal.isUnequalPeriodLengths());

        // Comparative Balance Sheet independently balanced (no double-counted Retained Earnings!)
        ComparativeBalanceSheetResponse cmpBs = comparativeService.getComparativeBalanceSheet(
                f.orgId(), LocalDate.of(2026, 3, 31), LocalDate.of(2025, 3, 31));
        assertTrue(cmpBs.isCurrentBalanced());
        assertTrue(cmpBs.isComparisonBalanced());
        assertEquals(0, cmpBs.getTotalAssets().getCurrentValue().compareTo(new BigDecimal("280000.00")));
        assertEquals(0, cmpBs.getTotalAssets().getComparisonValue().compareTo(new BigDecimal("100000.00")));
        assertEquals(0, cmpBs.getTotalEquity().getCurrentValue().compareTo(new BigDecimal("280000.00")));

        // Comparative Trial Balance & Cash Flow
        ComparativeTrialBalanceResponse cmpTb = comparativeService.getComparativeTrialBalance(
                f.orgId(), ComparisonPreset.PREVIOUS_FINANCIAL_YEAR, null, null, f.fy2Id(),
                null, null, null, false);
        assertTrue(cmpTb.isCurrentBalanced());
        assertTrue(cmpTb.isComparisonBalanced());

        ComparativeCashFlowResponse cmpCf = comparativeService.getComparativeCashFlow(
                f.orgId(), ComparisonPreset.PREVIOUS_FINANCIAL_YEAR, null, null, f.fy2Id(),
                null, null, null);
        assertTrue(cmpCf.isCurrentReconciled());
        assertTrue(cmpCf.isComparisonReconciled());
        assertEquals(0, cmpCf.getClosingCashBalance().getCurrentValue().compareTo(new BigDecimal("280000.00")));

        // CSV Export sanitizes formula injection ('=Sales)
        mockMvc.perform(get("/api/accounting/reports/comparative/profit-loss/export")
                        .param("organizationId", f.orgId().toString())
                        .param("preset", "PREVIOUS_FINANCIAL_YEAR")
                        .param("financialYearId", f.fy2Id().toString())
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("'=Sales")));
    }

    @Test
    void v48TriggersBlockCrossTenantOnBothJournalAndVoucherLinesAndSecurityEnforced() throws Exception {
        Fixture f = createFixture();
        JournalEntryResponse je = postJe(f.orgId(), f.ownerId(), f.ownerEmail(), LocalDate.of(2025, 8, 1),
                f.rentId(), f.ccEngId(), f.bankId(), null, new BigDecimal("100.00"));
        UUID jelId = je.getLines().get(0).getId();

        // Cross-tenant UPDATE on journal_entry_line rejected
        assertThrows(DataIntegrityViolationException.class, () ->
                jdbcTemplate.update("UPDATE journal_entry_line SET cost_centre_id = ? WHERE id = ?",
                        f.otherCcId(), jelId));

        // Cross-tenant INSERT on journal_entry_line rejected
        assertThrows(DataIntegrityViolationException.class, () ->
                jdbcTemplate.update(
                        "INSERT INTO journal_entry_line (id, journal_entry_id, account_id, cost_centre_id, line_number, debit_amount, credit_amount) " +
                                "VALUES (?, ?, ?, ?, 99, 10.00, 0.00)",
                        UUID.randomUUID(), je.getId(), f.rentId(), f.otherCcId()));

        // Voucher line cross-tenant UPDATE & INSERT rejected
        VoucherLineRequest dr = new VoucherLineRequest(f.rentId(), new BigDecimal("50.00"), BigDecimal.ZERO, "V Dr");
        dr.setCostCentreId(f.ccEngId());
        VoucherLineRequest cr = new VoucherLineRequest(f.bankId(), BigDecimal.ZERO, new BigDecimal("50.00"), "V Cr");
        VoucherRequest vr = new VoucherRequest();
        vr.setVoucherType(VoucherType.JOURNAL);
        vr.setVoucherDate(LocalDate.of(2025, 8, 2));
        vr.setNarration("V48 check");
        vr.setAutoPost(true);
        vr.setLines(List.of(dr, cr));
        var v = voucherService.createVoucher(f.orgId(), vr, f.ownerId(), f.ownerEmail());
        UUID avlId = v.getLines().get(0).getId();

        assertThrows(DataIntegrityViolationException.class, () ->
                jdbcTemplate.update("UPDATE accounting_voucher_line SET cost_centre_id = ? WHERE id = ?",
                        f.otherCcId(), avlId));
        assertThrows(DataIntegrityViolationException.class, () ->
                jdbcTemplate.update(
                        "INSERT INTO accounting_voucher_line (id, voucher_id, account_id, cost_centre_id, line_number, debit_amount, credit_amount) " +
                                "VALUES (?, ?, ?, ?, 99, 10.00, 0.00)",
                        UUID.randomUUID(), v.getId(), f.rentId(), f.otherCcId()));

        // Security checks
        mockMvc.perform(get("/api/accounting/reports/comparative/balance-sheet")
                        .param("organizationId", f.orgId().toString())
                        .param("asOfDate", "2026-03-31")
                        .param("comparisonAsOfDate", "2025-03-31"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/accounting/reports/comparative/balance-sheet")
                        .param("organizationId", f.otherOrgId().toString())
                        .param("asOfDate", "2026-03-31")
                        .param("comparisonAsOfDate", "2025-03-31")
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.otherOrgId().toString()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/accounting/reports/comparative/balance-sheet")
                        .param("organizationId", f.orgId().toString())
                        .param("asOfDate", "2026-03-31")
                        .param("comparisonAsOfDate", "2025-03-31")
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.otherOrgId().toString()))
                .andExpect(status().isForbidden());
    }
}
