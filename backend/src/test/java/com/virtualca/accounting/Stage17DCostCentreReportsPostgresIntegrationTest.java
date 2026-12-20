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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-test")
@EnabledIfEnvironmentVariable(named = "TEST_POSTGRES_JDBC_URL", matches = ".+")
public class Stage17DCostCentreReportsPostgresIntegrationTest {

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
    @Autowired private AccountingPeriodService periodService;
    @Autowired private FinancialYearClosingService fyClosingService;
    @Autowired private FinancialReportService financialReportService;
    @Autowired private CostCentreReportService costCentreReportService;

    private record Fixture(UUID orgId, UUID otherOrgId, UUID ownerId, String ownerEmail,
                           UUID fy1Id, UUID p1Id, UUID fy2Id,
                           UUID bankId, UUID salesId, UUID rentId, UUID reId,
                           UUID ccEngId, UUID ccOpsId, UUID otherCcId,
                           String ownerToken, String memberToken) {}

    private Fixture createFixture() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        User owner = saveUser("s17d-own-" + s + "@example.com", "S17D Owner");
        User member = saveUser("s17d-mem-" + s + "@example.com", "S17D Member");

        Organization org = organizationRepository.save(Organization.builder()
                .businessName("S17D Org " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());
        Organization otherOrg = organizationRepository.save(Organization.builder()
                .businessName("S17D Other " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());

        addMember(org.getId(), owner.getId(), "OWNER");
        addMember(org.getId(), member.getId(), "MEMBER");

        ChartOfAccount bank = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("1010").accountName("Bank")
                .accountType(AccountType.ASSET).normalBalance(NormalBalance.DEBIT).isActive(true).build());
        ChartOfAccount sales = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("4010").accountName("Sales Revenue")
                .accountType(AccountType.REVENUE).normalBalance(NormalBalance.CREDIT).isActive(true).build());
        ChartOfAccount rent = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("5010").accountName("Rent Expense")
                .accountType(AccountType.EXPENSE).normalBalance(NormalBalance.DEBIT).isActive(true).build());
        ChartOfAccount re = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("3020").accountName("Retained Earnings")
                .accountType(AccountType.EQUITY).normalBalance(NormalBalance.CREDIT).isActive(true).build());

        FinancialYear fy1 = fyRepository.save(FinancialYear.builder()
                .organizationId(org.getId()).name("FY 2025-26-" + s)
                .startDate(LocalDate.of(2025, 4, 1)).endDate(LocalDate.of(2026, 3, 31)).isClosed(false).build());
        AccountingPeriod p1 = periodRepository.save(AccountingPeriod.builder()
                .organizationId(org.getId()).financialYearId(fy1.getId())
                .periodNumber(1).periodName("FY1 Full")
                .startDate(LocalDate.of(2025, 4, 1)).endDate(LocalDate.of(2026, 3, 31)).isClosed(false).build());
        FinancialYear fy2 = fyRepository.save(FinancialYear.builder()
                .organizationId(org.getId()).name("FY 2026-27-" + s)
                .startDate(LocalDate.of(2026, 4, 1)).endDate(LocalDate.of(2027, 3, 31)).isClosed(false).build());
        periodRepository.save(AccountingPeriod.builder()
                .organizationId(org.getId()).financialYearId(fy2.getId())
                .periodNumber(1).periodName("FY2 Full")
                .startDate(LocalDate.of(2026, 4, 1)).endDate(LocalDate.of(2027, 3, 31)).isClosed(false).build());

        var ccEng = costCentreService.create(org.getId(), ccReq("ENG", "Engineering"), owner.getId(), owner.getEmail());
        var ccOps = costCentreService.create(org.getId(), ccReq("OPS", "Operations"), owner.getId(), owner.getEmail());
        var otherCc = costCentreService.create(otherOrg.getId(), ccReq("ENG", "Other Eng"), owner.getId(), owner.getEmail());

        return new Fixture(org.getId(), otherOrg.getId(), owner.getId(), owner.getEmail(),
                fy1.getId(), p1.getId(), fy2.getId(),
                bank.getId(), sales.getId(), rent.getId(), re.getId(),
                ccEng.getId(), ccOps.getId(), otherCc.getId(),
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
        m.setOrganizationId(orgId);
        m.setUserId(userId);
        m.setRole(role);
        memberRepository.save(m);
    }

    private CostCentreRequest ccReq(String code, String name) {
        CostCentreRequest r = new CostCentreRequest();
        r.setCode(code);
        r.setName(name);
        return r;
    }

    private JournalEntryResponse postJe(UUID orgId, UUID actorId, String email, LocalDate date,
                                        UUID drAcc, UUID drCc, UUID crAcc, UUID crCc, BigDecimal amt) {
        JournalEntryLineRequest dr = new JournalEntryLineRequest(drAcc, amt, BigDecimal.ZERO, "Dr");
        dr.setCostCentreId(drCc);
        JournalEntryLineRequest cr = new JournalEntryLineRequest(crAcc, BigDecimal.ZERO, amt, "Cr");
        cr.setCostCentreId(crCc);
        JournalEntryRequest req = new JournalEntryRequest();
        req.setEntryDate(date);
        req.setDescription("S17D JE");
        req.setAutoPost(true);
        req.setLines(List.of(dr, cr));
        return doubleEntryEngine.createJournalEntry(orgId, req, actorId, email);
    }

    @Test
    void closedFyPnlUnchangedGlShowsClosingBalanceSheetBalancedAndCostCentreReportsReconcile() throws Exception {
        Fixture f = createFixture();

        // Sales: ENG = 300,000, Unallocated = 200,000 -> Total Income = 500,000
        postJe(f.orgId(), f.ownerId(), f.ownerEmail(), LocalDate.of(2025, 5, 10),
                f.bankId(), null, f.salesId(), f.ccEngId(), new BigDecimal("300000.00"));
        postJe(f.orgId(), f.ownerId(), f.ownerEmail(), LocalDate.of(2025, 6, 10),
                f.bankId(), null, f.salesId(), null, new BigDecimal("200000.00"));

        // Rent: ENG = 100,000, OPS = 80,000, Unallocated = 20,000 -> Total Expenses = 200,000
        // Net Profit = 300,000 (ENG=200k, OPS=-80k, UNALLOCATED=180k)
        postJe(f.orgId(), f.ownerId(), f.ownerEmail(), LocalDate.of(2025, 7, 1),
                f.rentId(), f.ccEngId(), f.bankId(), null, new BigDecimal("100000.00"));
        postJe(f.orgId(), f.ownerId(), f.ownerEmail(), LocalDate.of(2025, 8, 1),
                f.rentId(), f.ccOpsId(), f.bankId(), null, new BigDecimal("80000.00"));
        postJe(f.orgId(), f.ownerId(), f.ownerEmail(), LocalDate.of(2025, 9, 1),
                f.rentId(), null, f.bankId(), null, new BigDecimal("20000.00"));

        // FY2 activity stays isolated
        postJe(f.orgId(), f.ownerId(), f.ownerEmail(), LocalDate.of(2026, 5, 1),
                f.bankId(), null, f.salesId(), f.ccEngId(), new BigDecimal("40000.00"));

        // Deactivate OPS -> must still appear in historical cost centre reports!
        costCentreService.deactivate(f.orgId(), f.ccOpsId(), f.ownerId(), f.ownerEmail());

        // BEFORE close
        ProfitLossResponse pnlBefore = financialReportService.getProfitAndLoss(
                f.orgId(), LocalDate.of(2025, 4, 1), LocalDate.of(2026, 3, 31));
        assertEquals(0, pnlBefore.getTotalIncome().compareTo(new BigDecimal("500000.00")));
        assertEquals(0, pnlBefore.getTotalExpenses().compareTo(new BigDecimal("200000.00")));
        assertEquals(0, pnlBefore.getNetProfit().compareTo(new BigDecimal("300000.00")));

        BalanceSheetResponse bsBefore = financialReportService.getBalanceSheet(
                f.orgId(), LocalDate.of(2026, 3, 31));
        assertTrue(bsBefore.isBalanced());
        assertEquals(0, bsBefore.getTotalAssets().compareTo(new BigDecimal("300000.00")));
        assertEquals(0, bsBefore.getTotalEquity().compareTo(new BigDecimal("300000.00")));

        // Close period & FY1
        periodService.closePeriod(f.orgId(), f.p1Id(), f.ownerId(), f.ownerEmail());
        FinancialYearCloseRequest closeReq = new FinancialYearCloseRequest();
        closeReq.setRetainedEarningsAccountId(f.reId());
        var closeResp = fyClosingService.closeFinancialYear(f.orgId(), f.fy1Id(), closeReq, f.ownerId(), f.ownerEmail());
        assertTrue(closeResp.isClosingEntryPosted());

        // AFTER close: P&L MUST stay unchanged!
        ProfitLossResponse pnlAfter = financialReportService.getProfitAndLoss(
                f.orgId(), LocalDate.of(2025, 4, 1), LocalDate.of(2026, 3, 31));
        assertEquals(0, pnlAfter.getTotalIncome().compareTo(new BigDecimal("500000.00")));
        assertEquals(0, pnlAfter.getTotalExpenses().compareTo(new BigDecimal("200000.00")));
        assertEquals(0, pnlAfter.getNetProfit().compareTo(new BigDecimal("300000.00")));

        // General Ledger MUST still display the closing journal entry on Retained Earnings
        GeneralLedgerResponse reGl = financialReportService.getGeneralLedger(
                f.orgId(), f.reId(), LocalDate.of(2025, 4, 1), LocalDate.of(2026, 3, 31));
        assertEquals(0, reGl.getClosingBalance().compareTo(new BigDecimal("300000.00")));
        assertTrue(reGl.getEntries().stream().anyMatch(e -> closeResp.getClosingJournalEntryId().equals(e.getJournalEntryId())));

        // Balance Sheet MUST remain balanced without double-counting equity!
        BalanceSheetResponse bsAfter = financialReportService.getBalanceSheet(
                f.orgId(), LocalDate.of(2026, 3, 31));
        assertTrue(bsAfter.isBalanced(), "Balance sheet must remain balanced after year-end close");
        assertEquals(0, bsAfter.getCapitalEquity().compareTo(new BigDecimal("300000.00")));
        assertEquals(0, bsAfter.getTotalEquity().compareTo(new BigDecimal("300000.00")));
        assertEquals(0, bsAfter.getTotalAssets().compareTo(new BigDecimal("300000.00")));

        // FY2 P&L remains unaffected
        ProfitLossResponse fy2Pnl = financialReportService.getProfitAndLoss(
                f.orgId(), LocalDate.of(2026, 4, 1), LocalDate.of(2027, 3, 31));
        assertEquals(0, fy2Pnl.getNetProfit().compareTo(new BigDecimal("40000.00")));

        // Cost Centre P&L reconciles EXACTLY with org P&L (including Unallocated & Inactive OPS!)
        CostCentreProfitLossResponse ccPnl = costCentreReportService.getProfitAndLoss(
                f.orgId(), null, null, f.fy1Id(), null, false);
        assertEquals(0, ccPnl.getTotalIncome().compareTo(pnlAfter.getTotalIncome()));
        assertEquals(0, ccPnl.getTotalExpenses().compareTo(pnlAfter.getTotalExpenses()));
        assertEquals(0, ccPnl.getNetProfit().compareTo(pnlAfter.getNetProfit()));
        assertEquals(3, ccPnl.getBuckets().size()); // ENG, OPS (inactive), UNALLOCATED

        var opsBucket = ccPnl.getBuckets().stream().filter(b -> "OPS".equals(b.getCostCentreCode())).findFirst().orElseThrow();
        assertFalse(opsBucket.isActive());
        assertEquals(0, opsBucket.getExpenses().compareTo(new BigDecimal("80000.00")));

        var unallocBucket = ccPnl.getBuckets().stream().filter(CostCentreProfitLossResponse.CostCentreBucket::isUnallocated).findFirst().orElseThrow();
        assertEquals(0, unallocBucket.getIncome().compareTo(new BigDecimal("200000.00")));
        assertEquals(0, unallocBucket.getExpenses().compareTo(new BigDecimal("20000.00")));

        // Cash Flow batch aggregation matches cash balance
        CashFlowResponse cf = financialReportService.getCashFlowStatement(
                f.orgId(), LocalDate.of(2025, 4, 1), LocalDate.of(2026, 3, 31));
        assertEquals(0, cf.getClosingCashBalance().compareTo(new BigDecimal("300000.00")));

        // Cost centre comparison & account summary endpoints (MEMBER read allowed)
        mockMvc.perform(get("/api/accounting/reports/cost-centres/comparison")
                        .param("organizationId", f.orgId().toString())
                        .param("financialYearId", f.fy1Id().toString())
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.netProfit").value(300000.0));

        mockMvc.perform(get("/api/accounting/reports/cost-centres/account-summary")
                        .param("organizationId", f.orgId().toString())
                        .param("financialYearId", f.fy1Id().toString())
                        .param("unallocatedOnly", "true")
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void v48TriggerBlocksCrossTenantCostCentreInsertAndSecurityFiltersEnforced() throws Exception {
        Fixture f = createFixture();
        JournalEntryResponse je = postJe(f.orgId(), f.ownerId(), f.ownerEmail(), LocalDate.of(2026, 5, 1),
                f.rentId(), f.ccEngId(), f.bankId(), null, new BigDecimal("100.00"));
        UUID lineId = je.getLines().get(0).getId();

        // Direct SQL update attempting to link another org's cost_centre_id MUST be rejected by V48 trigger!
        assertThrows(DataIntegrityViolationException.class, () ->
                jdbcTemplate.update("UPDATE journal_entry_line SET cost_centre_id = ? WHERE id = ?",
                        f.otherCcId(), lineId));

        // 401 unauthenticated
        mockMvc.perform(get("/api/accounting/reports/cost-centres/profit-loss")
                        .param("organizationId", f.orgId().toString()))
                .andExpect(status().isUnauthorized());

        // 403 cross-org
        mockMvc.perform(get("/api/accounting/reports/cost-centres/profit-loss")
                        .param("organizationId", f.otherOrgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.otherOrgId().toString()))
                .andExpect(status().isForbidden());

        // 403 mismatched X-Org-Id
        mockMvc.perform(get("/api/accounting/reports/cost-centres/profit-loss")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.otherOrgId().toString()))
                .andExpect(status().isForbidden());

        // 400 invalid date range
        mockMvc.perform(get("/api/accounting/reports/cost-centres/profit-loss")
                        .param("organizationId", f.orgId().toString())
                        .param("startDate", "2026-12-31")
                        .param("endDate", "2026-01-01")
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isBadRequest());
    }
}
