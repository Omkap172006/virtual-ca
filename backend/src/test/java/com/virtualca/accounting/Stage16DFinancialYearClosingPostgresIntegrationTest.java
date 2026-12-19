package com.virtualca.accounting;

import com.virtualca.dto.accounting.PeriodCloseChecklistResponse;
import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.model.accounting.*;
import com.virtualca.model.gst.*;
import com.virtualca.repository.AuditLogRepository;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.repository.accounting.*;
import com.virtualca.repository.gst.GstDocumentRepository;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.service.accounting.AccountingPeriodService;
import com.virtualca.service.accounting.DoubleEntryAccountingEngine;
import com.virtualca.service.accounting.FinancialYearClosingService;
import com.virtualca.service.accounting.PeriodCloseChecklistService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-test")
@EnabledIfEnvironmentVariable(named = "TEST_POSTGRES_JDBC_URL", matches = ".+")
public class Stage16DFinancialYearClosingPostgresIntegrationTest {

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
    @Autowired private FinancialYearClosingRepository fyClosingRepository;
    @Autowired private JournalEntryRepository journalEntryRepository;
    @Autowired private JournalEntryLineRepository lineRepository;
    @Autowired private GstDocumentRepository gstDocumentRepository;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private AccountingPeriodService periodService;
    @Autowired private PeriodCloseChecklistService checklistService;
    @Autowired private DoubleEntryAccountingEngine doubleEntryEngine;
    @Autowired private FinancialYearClosingService fyClosingService;

    private record Fixture(UUID orgId, UUID otherOrgId, UUID ownerId, String ownerEmail,
                           UUID fyId, UUID p1Id, UUID p2Id,
                           UUID bankAccId, UUID salesAccId, UUID otherIncomeAccId,
                           UUID rentExpAccId, UUID salaryExpAccId, UUID retainedEarningsId,
                           UUID otherOrgEquityId,
                           String ownerToken, String adminToken, String memberToken) {}

    private Fixture createFixture() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        User owner = new User();
        owner.setEmail("s16d-own-" + s + "@example.com");
        owner.setPasswordHash(passwordEncoder.encode("StrongPass#123"));
        owner.setFullName("S16D Owner");
        owner = userRepository.save(owner);

        User admin = new User();
        admin.setEmail("s16d-adm-" + s + "@example.com");
        admin.setPasswordHash(passwordEncoder.encode("StrongPass#123"));
        admin.setFullName("S16D Admin");
        admin = userRepository.save(admin);

        User member = new User();
        member.setEmail("s16d-mem-" + s + "@example.com");
        member.setPasswordHash(passwordEncoder.encode("StrongPass#123"));
        member.setFullName("S16D Member");
        member = userRepository.save(member);

        Organization org = organizationRepository.save(Organization.builder()
                .businessName("S16D Org " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());
        Organization otherOrg = organizationRepository.save(Organization.builder()
                .businessName("S16D Other " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());

        OrganizationMember om = new OrganizationMember();
        om.setOrganizationId(org.getId()); om.setUserId(owner.getId()); om.setRole("OWNER");
        memberRepository.save(om);

        OrganizationMember am = new OrganizationMember();
        am.setOrganizationId(org.getId()); am.setUserId(admin.getId()); am.setRole("ADMIN");
        memberRepository.save(am);

        OrganizationMember mm = new OrganizationMember();
        mm.setOrganizationId(org.getId()); mm.setUserId(member.getId()); mm.setRole("MEMBER");
        memberRepository.save(mm);

        ChartOfAccount bank = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("1010").accountName("Bank")
                .accountType(AccountType.ASSET).normalBalance(NormalBalance.DEBIT).isActive(true).build());
        ChartOfAccount sales = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("4010").accountName("Sales Revenue")
                .accountType(AccountType.REVENUE).normalBalance(NormalBalance.CREDIT).isActive(true).build());
        ChartOfAccount otherInc = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("4020").accountName("Other Income")
                .accountType(AccountType.INCOME).normalBalance(NormalBalance.CREDIT).isActive(true).build());
        ChartOfAccount rent = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("5010").accountName("Rent Expense")
                .accountType(AccountType.EXPENSE).normalBalance(NormalBalance.DEBIT).isActive(true).build());
        ChartOfAccount salary = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("5020").accountName("Salary Expense")
                .accountType(AccountType.EXPENSE).normalBalance(NormalBalance.DEBIT).isActive(true).build());
        ChartOfAccount re = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("3020").accountName("Retained Earnings")
                .accountType(AccountType.EQUITY).normalBalance(NormalBalance.CREDIT).isActive(true).build());
        ChartOfAccount otherRe = accountRepository.save(ChartOfAccount.builder()
                .organizationId(otherOrg.getId()).accountCode("3020").accountName("Retained Earnings")
                .accountType(AccountType.EQUITY).normalBalance(NormalBalance.CREDIT).isActive(true).build());

        FinancialYear fy = fyRepository.save(FinancialYear.builder()
                .organizationId(org.getId()).name("FY 2025-26-" + s)
                .startDate(LocalDate.of(2025, 4, 1)).endDate(LocalDate.of(2026, 3, 31)).isClosed(false).build());
        AccountingPeriod p1 = periodRepository.save(AccountingPeriod.builder()
                .organizationId(org.getId()).financialYearId(fy.getId())
                .periodNumber(1).periodName("April 2025")
                .startDate(LocalDate.of(2025, 4, 1)).endDate(LocalDate.of(2025, 9, 30)).isClosed(false).build());
        AccountingPeriod p2 = periodRepository.save(AccountingPeriod.builder()
                .organizationId(org.getId()).financialYearId(fy.getId())
                .periodNumber(2).periodName("October 2025 - March 2026")
                .startDate(LocalDate.of(2025, 10, 1)).endDate(LocalDate.of(2026, 3, 31)).isClosed(false).build());

        return new Fixture(org.getId(), otherOrg.getId(), owner.getId(), owner.getEmail(),
                fy.getId(), p1.getId(), p2.getId(),
                bank.getId(), sales.getId(), otherInc.getId(), rent.getId(), salary.getId(),
                re.getId(), otherRe.getId(),
                tokenProvider.generateToken(owner.getId(), owner.getEmail()),
                tokenProvider.generateToken(admin.getId(), admin.getEmail()),
                tokenProvider.generateToken(member.getId(), member.getEmail()));
    }

    private JournalEntry postBalancedEntry(UUID orgId, UUID fyId, UUID periodId, LocalDate date,
                                           UUID debitAcc, UUID creditAcc, BigDecimal amount, String suffix) {
        JournalEntry je = new JournalEntry();
        je.setOrganizationId(orgId);
        je.setEntryNumber("JE-16D-" + suffix);
        je.setEntryDate(date);
        je.setPostingDate(OffsetDateTime.now());
        je.setFinancialYearId(fyId);
        je.setFinancialPeriodId(periodId);
        je.setStatus(JournalEntryStatus.POSTED);
        je.setTotalDebit(amount);
        je.setTotalCredit(amount);

        JournalEntryLine d = new JournalEntryLine();
        d.setAccountId(debitAcc);
        d.setDebitAmount(amount);
        d.setCreditAmount(BigDecimal.ZERO);
        je.addLine(d);

        JournalEntryLine c = new JournalEntryLine();
        c.setAccountId(creditAcc);
        c.setDebitAmount(BigDecimal.ZERO);
        c.setCreditAmount(amount);
        je.addLine(c);

        return journalEntryRepository.save(je);
    }

    @Test
    void profitYearClosesCleanlyPostsOnceLocksFyAndBlocksReopenOrReversal() throws Exception {
        Fixture f = createFixture();
        String s = UUID.randomUUID().toString().substring(0, 6);

        // Income: Sales 500,000 + Other Income 50,000 = 550,000
        // Expenses: Rent 150,000 + Salary 200,000 = 350,000
        // Net Profit = 200,000
        JournalEntry salesJe = postBalancedEntry(f.orgId(), f.fyId(), f.p1Id(), LocalDate.of(2025, 5, 10),
                f.bankAccId(), f.salesAccId(), new BigDecimal("500000.00"), s + "1");
        postBalancedEntry(f.orgId(), f.fyId(), f.p2Id(), LocalDate.of(2025, 11, 15),
                f.bankAccId(), f.otherIncomeAccId(), new BigDecimal("50000.00"), s + "2");
        postBalancedEntry(f.orgId(), f.fyId(), f.p1Id(), LocalDate.of(2025, 6, 1),
                f.rentExpAccId(), f.bankAccId(), new BigDecimal("150000.00"), s + "3");
        postBalancedEntry(f.orgId(), f.fyId(), f.p2Id(), LocalDate.of(2026, 2, 1),
                f.salaryExpAccId(), f.bankAccId(), new BigDecimal("200000.00"), s + "4");

        // Open periods block year-end close
        mockMvc.perform(post("/api/accounting/financial-years/" + f.fyId() + "/close")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.orgId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"retainedEarningsAccountId\":\"" + f.retainedEarningsId() + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("FY_ALL_PERIODS_CLOSED")));

        // Close both periods
        periodService.closePeriod(f.orgId(), f.p1Id(), f.ownerId(), f.ownerEmail());
        periodService.closePeriod(f.orgId(), f.p2Id(), f.ownerId(), f.ownerEmail());

        // Preview endpoint verifies exact numbers without modifying DB
        mockMvc.perform(get("/api/accounting/financial-years/" + f.fyId() + "/closing-preview")
                        .param("organizationId", f.orgId().toString())
                        .param("retainedEarningsAccountId", f.retainedEarningsId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalIncome").value(550000.0))
                .andExpect(jsonPath("$.totalExpenses").value(350000.0))
                .andExpect(jsonPath("$.netProfitOrLoss").value(200000.0))
                .andExpect(jsonPath("$.transferDirection").value("CREDIT"))
                .andExpect(jsonPath("$.balanced").value(true));

        // Invalid retained earnings account (expense or cross-org) rejected
        mockMvc.perform(post("/api/accounting/financial-years/" + f.fyId() + "/close")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.orgId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"retainedEarningsAccountId\":\"" + f.rentExpAccId() + "\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/accounting/financial-years/" + f.fyId() + "/close")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.orgId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"retainedEarningsAccountId\":\"" + f.otherOrgEquityId() + "\"}"))
                .andExpect(status().isBadRequest());

        // Close financial year
        mockMvc.perform(post("/api/accounting/financial-years/" + f.fyId() + "/close")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.adminToken())
                        .header("X-Org-Id", f.orgId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"retainedEarningsAccountId\":\"" + f.retainedEarningsId() + "\",\"notes\":\"Statutory close\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.closed").value(true))
                .andExpect(jsonPath("$.closingEntryPosted").value(true))
                .andExpect(jsonPath("$.netProfitOrLoss").value(200000.0));

        FinancialYear closedFy = fyRepository.findById(f.fyId()).orElseThrow();
        assertTrue(closedFy.isClosed());
        assertNotNull(closedFy.getClosingJournalEntryId());

        JournalEntry closingJe = journalEntryRepository.findById(closedFy.getClosingJournalEntryId()).orElseThrow();
        assertEquals(JournalEntryStatus.POSTED, closingJe.getStatus());
        assertEquals(0, closingJe.getTotalDebit().compareTo(closingJe.getTotalCredit()));
        assertEquals(0, closingJe.getTotalDebit().compareTo(new BigDecimal("550000.00")));

        // Verify Retained Earnings account balance credited by 200,000
        ChartOfAccount reAfter = accountRepository.findById(f.retainedEarningsId()).orElseThrow();
        assertEquals(0, reAfter.getCurrentBalance().compareTo(new BigDecimal("200000.00")));

        // Historical posted journal untouched
        JournalEntry salesAfter = journalEntryRepository.findById(salesJe.getId()).orElseThrow();
        assertEquals(JournalEntryStatus.POSTED, salesAfter.getStatus());
        assertEquals(0, salesAfter.getTotalDebit().compareTo(new BigDecimal("500000.00")));

        // Duplicate close rejected
        mockMvc.perform(post("/api/accounting/financial-years/" + f.fyId() + "/close")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.orgId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"retainedEarningsAccountId\":\"" + f.retainedEarningsId() + "\"}"))
                .andExpect(status().isBadRequest());

        // Closed FY prevents period reopening
        mockMvc.perform(post("/api/accounting/periods/" + f.p2Id() + "/reopen")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.orgId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Should fail under closed FY\"}"))
                .andExpect(status().isBadRequest());

        // Generic reversal of closing journal entry is blocked
        assertThrows(IllegalStateException.class, () ->
                doubleEntryEngine.reverseJournalEntry(f.orgId(), closingJe.getId(), "Attempt reverse", f.ownerId(), f.ownerEmail()));

        // Audit log recorded FINANCIAL_YEAR_CLOSED
        assertTrue(auditLogRepository.findByOrganizationIdOrderByCreatedAtDesc(f.orgId()).stream()
                .anyMatch(a -> "FINANCIAL_YEAR_CLOSED".equals(a.getEventType())));
    }

    @Test
    void lossYearAndZeroProfitYearAndWarningBlockerChecks() throws Exception {
        // 1. Loss year with contra/credit-balance expense variation
        Fixture lossFx = createFixture();
        String s = UUID.randomUUID().toString().substring(0, 6);
        postBalancedEntry(lossFx.orgId(), lossFx.fyId(), lossFx.p1Id(), LocalDate.of(2025, 5, 1),
                lossFx.bankAccId(), lossFx.salesAccId(), new BigDecimal("100000.00"), s + "1");
        postBalancedEntry(lossFx.orgId(), lossFx.fyId(), lossFx.p1Id(), LocalDate.of(2025, 6, 1),
                lossFx.rentExpAccId(), lossFx.bankAccId(), new BigDecimal("160000.00"), s + "2");
        // Credit-balance expense (recovery) of 10,000 -> net expense 150,000, net loss = -50,000
        postBalancedEntry(lossFx.orgId(), lossFx.fyId(), lossFx.p2Id(), LocalDate.of(2025, 11, 1),
                lossFx.bankAccId(), lossFx.salaryExpAccId(), new BigDecimal("10000.00"), s + "3");

        periodService.closePeriod(lossFx.orgId(), lossFx.p1Id(), lossFx.ownerId(), lossFx.ownerEmail());
        periodService.closePeriod(lossFx.orgId(), lossFx.p2Id(), lossFx.ownerId(), lossFx.ownerEmail());

        var closeLoss = fyClosingService.closeFinancialYear(
                lossFx.orgId(), lossFx.fyId(),
                createCloseReq(lossFx.retainedEarningsId()),
                lossFx.ownerId(), lossFx.ownerEmail());
        assertEquals(0, closeLoss.getNetProfitOrLoss().compareTo(new BigDecimal("-50000.00")));
        assertTrue(closeLoss.isClosingEntryPosted());
        ChartOfAccount lossRe = accountRepository.findById(lossFx.retainedEarningsId()).orElseThrow();
        assertEquals(0, lossRe.getCurrentBalance().compareTo(new BigDecimal("-50000.00")));

        // 2. Zero-profit year with no P&L activity -> no artificial journal generated
        Fixture zeroFx = createFixture();
        periodService.closePeriod(zeroFx.orgId(), zeroFx.p1Id(), zeroFx.ownerId(), zeroFx.ownerEmail());
        periodService.closePeriod(zeroFx.orgId(), zeroFx.p2Id(), zeroFx.ownerId(), zeroFx.ownerEmail());
        var closeZero = fyClosingService.closeFinancialYear(
                zeroFx.orgId(), zeroFx.fyId(),
                createCloseReq(zeroFx.retainedEarningsId()),
                zeroFx.ownerId(), zeroFx.ownerEmail());
        assertFalse(closeZero.isClosingEntryPosted());
        assertNull(closeZero.getClosingJournalEntryId());
        assertTrue(fyRepository.findById(zeroFx.fyId()).orElseThrow().isClosed());
    }

    @Test
    void concurrentYearEndCloseAllowsExactlyOneSuccess() throws Exception {
        Fixture f = createFixture();
        String s = UUID.randomUUID().toString().substring(0, 6);
        postBalancedEntry(f.orgId(), f.fyId(), f.p1Id(), LocalDate.of(2025, 5, 1),
                f.bankAccId(), f.salesAccId(), new BigDecimal("75000.00"), s);

        periodService.closePeriod(f.orgId(), f.p1Id(), f.ownerId(), f.ownerEmail());
        periodService.closePeriod(f.orgId(), f.p2Id(), f.ownerId(), f.ownerEmail());

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch go = new CountDownLatch(1);
            Callable<Boolean> task = () -> {
                ready.countDown();
                go.await(5, TimeUnit.SECONDS);
                try {
                    fyClosingService.closeFinancialYear(
                            f.orgId(), f.fyId(),
                            createCloseReq(f.retainedEarningsId()),
                            f.ownerId(), f.ownerEmail());
                    return true;
                } catch (IllegalStateException expected) {
                    return false;
                }
            };
            Future<Boolean> r1 = pool.submit(task);
            Future<Boolean> r2 = pool.submit(task);
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            go.countDown();

            int successes = (r1.get(15, TimeUnit.SECONDS) ? 1 : 0) + (r2.get(15, TimeUnit.SECONDS) ? 1 : 0);
            assertEquals(1, successes, "Exactly one concurrent year-end close must succeed");
            assertTrue(fyClosingRepository.findByOrganizationIdAndFinancialYearId(f.orgId(), f.fyId()).isPresent());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void enforcesSecurityAndTenantIsolationOnYearEndEndpoints() throws Exception {
        Fixture f = createFixture();

        // 401 unauthenticated
        mockMvc.perform(get("/api/accounting/financial-years/" + f.fyId() + "/closing-readiness")
                        .param("organizationId", f.orgId().toString()))
                .andExpect(status().isUnauthorized());

        // 403 MEMBER role
        mockMvc.perform(post("/api/accounting/financial-years/" + f.fyId() + "/close")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"retainedEarningsAccountId\":\"" + f.retainedEarningsId() + "\"}"))
                .andExpect(status().isForbidden());

        // 403 cross-org
        mockMvc.perform(get("/api/accounting/financial-years/" + f.fyId() + "/closing-readiness")
                        .param("organizationId", f.otherOrgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.otherOrgId().toString()))
                .andExpect(status().isForbidden());

        // 403 mismatched X-Org-Id
        mockMvc.perform(get("/api/accounting/financial-years/" + f.fyId() + "/closing-readiness")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.otherOrgId().toString()))
                .andExpect(status().isForbidden());
    }

    private com.virtualca.dto.accounting.FinancialYearCloseRequest createCloseReq(UUID reId) {
        com.virtualca.dto.accounting.FinancialYearCloseRequest req =
                new com.virtualca.dto.accounting.FinancialYearCloseRequest();
        req.setRetainedEarningsAccountId(reId);
        return req;
    }
}
