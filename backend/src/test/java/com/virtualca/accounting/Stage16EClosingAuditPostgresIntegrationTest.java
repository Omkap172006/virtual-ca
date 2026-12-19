package com.virtualca.accounting;

import com.virtualca.dto.accounting.FinancialYearCloseRequest;
import com.virtualca.dto.accounting.FinancialYearClosingPreviewResponse;
import com.virtualca.dto.accounting.JournalEntryLineRequest;
import com.virtualca.dto.accounting.JournalEntryRequest;
import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.repository.accounting.*;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.service.accounting.AccountingPeriodService;
import com.virtualca.service.accounting.DoubleEntryAccountingEngine;
import com.virtualca.service.accounting.FinancialYearClosingService;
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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-test")
@EnabledIfEnvironmentVariable(named = "TEST_POSTGRES_JDBC_URL", matches = ".+")
public class Stage16EClosingAuditPostgresIntegrationTest {

    @DynamicPropertySource
    static void postgresProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("TEST_POSTGRES_JDBC_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("TEST_POSTGRES_USERNAME"));
        registry.add("spring.datasource.password", () -> System.getenv("TEST_POSTGRES_PASSWORD"));
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider tokenProvider;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private PlatformTransactionManager txManager;
    @Autowired private UserRepository userRepository;
    @Autowired private OrganizationRepository organizationRepository;
    @Autowired private OrganizationMemberRepository memberRepository;
    @Autowired private ChartOfAccountRepository accountRepository;
    @Autowired private FinancialYearRepository fyRepository;
    @Autowired private AccountingPeriodRepository periodRepository;
    @Autowired private JournalEntryRepository journalEntryRepository;
    @Autowired private AccountingPeriodService periodService;
    @Autowired private DoubleEntryAccountingEngine doubleEntryEngine;
    @Autowired private FinancialYearClosingService fyClosingService;

    private record Fixture(UUID orgId, UUID otherOrgId, UUID ownerId, String ownerEmail,
                           UUID fy1Id, UUID p1Id, UUID fy2Id, UUID p2Id,
                           UUID bankAccId, UUID salesAccId, UUID rentExpAccId, UUID reAccId,
                           String ownerToken, String memberToken) {}

    private Fixture createTwoYearFixture() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        User owner = new User();
        owner.setEmail("s16e-own-" + s + "@example.com");
        owner.setPasswordHash(passwordEncoder.encode("StrongPass#123"));
        owner.setFullName("S16E Owner");
        owner = userRepository.save(owner);

        User member = new User();
        member.setEmail("s16e-mem-" + s + "@example.com");
        member.setPasswordHash(passwordEncoder.encode("StrongPass#123"));
        member.setFullName("S16E Member");
        member = userRepository.save(member);

        Organization org = organizationRepository.save(Organization.builder()
                .businessName("S16E Org " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());
        Organization otherOrg = organizationRepository.save(Organization.builder()
                .businessName("S16E Other " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());

        OrganizationMember om = new OrganizationMember();
        om.setOrganizationId(org.getId()); om.setUserId(owner.getId()); om.setRole("OWNER");
        memberRepository.save(om);

        OrganizationMember mm = new OrganizationMember();
        mm.setOrganizationId(org.getId()); mm.setUserId(member.getId()); mm.setRole("MEMBER");
        memberRepository.save(mm);

        ChartOfAccount bank = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("1010").accountName("Bank")
                .accountType(AccountType.ASSET).normalBalance(NormalBalance.DEBIT).isActive(true).build());
        ChartOfAccount sales = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("4010").accountName("Sales")
                .accountType(AccountType.REVENUE).normalBalance(NormalBalance.CREDIT).isActive(true).build());
        ChartOfAccount rent = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("5010").accountName("Rent")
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
        AccountingPeriod p2 = periodRepository.save(AccountingPeriod.builder()
                .organizationId(org.getId()).financialYearId(fy2.getId())
                .periodNumber(1).periodName("FY2 Full")
                .startDate(LocalDate.of(2025, 4, 1)).endDate(LocalDate.of(2026, 3, 31)).isClosed(false).build());

        return new Fixture(org.getId(), otherOrg.getId(), owner.getId(), owner.getEmail(),
                fy1.getId(), p1.getId(), fy2.getId(), p2.getId(),
                bank.getId(), sales.getId(), rent.getId(), re.getId(),
                tokenProvider.generateToken(owner.getId(), owner.getEmail()),
                tokenProvider.generateToken(member.getId(), member.getEmail()));
    }

    private JournalEntry saveEntry(UUID orgId, UUID fyId, UUID periodId, LocalDate date,
                                   JournalEntryStatus status, UUID debitAcc, UUID creditAcc,
                                   BigDecimal amount, String num) {
        JournalEntry je = new JournalEntry();
        je.setOrganizationId(orgId);
        je.setEntryNumber(num);
        je.setEntryDate(date);
        je.setPostingDate(status == JournalEntryStatus.DRAFT ? null : OffsetDateTime.now());
        je.setFinancialYearId(fyId);
        je.setFinancialPeriodId(periodId);
        je.setStatus(status);
        je.setTotalDebit(amount);
        je.setTotalCredit(amount);

        JournalEntryLine d = new JournalEntryLine();
        d.setAccountId(debitAcc); d.setDebitAmount(amount); d.setCreditAmount(BigDecimal.ZERO);
        je.addLine(d);

        JournalEntryLine c = new JournalEntryLine();
        c.setAccountId(creditAcc); c.setDebitAmount(BigDecimal.ZERO); c.setCreditAmount(amount);
        je.addLine(c);

        return journalEntryRepository.save(je);
    }

    @Test
    void reversalDateTreatmentSameFyCrossFyDraftAndPreviewExclusion() throws Exception {
        Fixture f = createTwoYearFixture();
        String s = UUID.randomUUID().toString().substring(0, 6);

        // 1. Same FY1: original +100,000 and reversal -100,000 both dated inside FY1 -> net 0
        JournalEntry sameOrig = saveEntry(f.orgId(), f.fy1Id(), f.p1Id(), LocalDate.of(2024, 5, 10),
                JournalEntryStatus.REVERSED, f.bankAccId(), f.salesAccId(), new BigDecimal("100000.00"), "JE-S1-" + s);
        JournalEntry sameRev = saveEntry(f.orgId(), f.fy1Id(), f.p1Id(), LocalDate.of(2024, 5, 20),
                JournalEntryStatus.POSTED, f.salesAccId(), f.bankAccId(), new BigDecimal("100000.00"), "JE-S2-" + s);
        sameOrig.setReversedByEntryId(sameRev.getId());
        sameRev.setReversalOfEntryId(sameOrig.getId());
        journalEntryRepository.saveAll(List.of(sameOrig, sameRev));

        // 2. Draft journal in FY1 -> must be excluded from closing preview
        JournalEntry draftJe = saveEntry(f.orgId(), f.fy1Id(), f.p1Id(), LocalDate.of(2024, 7, 1),
                JournalEntryStatus.DRAFT, f.bankAccId(), f.salesAccId(), new BigDecimal("99999.00"), "JE-DR-" + s);

        // 3. Cross-FY: original in FY1 (+50,000), reversal dated in FY2 (-50,000)
        JournalEntry crossOrig = saveEntry(f.orgId(), f.fy1Id(), f.p1Id(), LocalDate.of(2025, 3, 25),
                JournalEntryStatus.REVERSED, f.bankAccId(), f.salesAccId(), new BigDecimal("50000.00"), "JE-C1-" + s);
        JournalEntry crossRev = saveEntry(f.orgId(), f.fy2Id(), f.p2Id(), LocalDate.of(2025, 4, 5),
                JournalEntryStatus.POSTED, f.salesAccId(), f.bankAccId(), new BigDecimal("50000.00"), "JE-C2-" + s);
        crossOrig.setReversedByEntryId(crossRev.getId());
        crossRev.setReversalOfEntryId(crossOrig.getId());
        journalEntryRepository.saveAll(List.of(crossOrig, crossRev));

        // 4. FY2 also has normal expense of 20,000 -> total FY2 income = -50,000 (debit-balance reversal), expense = 20,000, net = -70,000
        saveEntry(f.orgId(), f.fy2Id(), f.p2Id(), LocalDate.of(2025, 6, 1),
                JournalEntryStatus.POSTED, f.rentExpAccId(), f.bankAccId(), new BigDecimal("20000.00"), "JE-E2-" + s);

        FinancialYearClosingPreviewResponse fy1Preview = fyClosingService.getClosingPreview(
                f.orgId(), f.fy1Id(), f.reAccId());
        assertEquals(0, fy1Preview.getTotalIncome().compareTo(new BigDecimal("50000.00")));
        assertEquals(0, fy1Preview.getNetProfitOrLoss().compareTo(new BigDecimal("50000.00")));

        FinancialYearClosingPreviewResponse fy2Preview = fyClosingService.getClosingPreview(
                f.orgId(), f.fy2Id(), f.reAccId());
        assertEquals(0, fy2Preview.getTotalIncome().compareTo(new BigDecimal("-50000.00")));
        assertEquals(0, fy2Preview.getTotalExpenses().compareTo(new BigDecimal("20000.00")));
        assertEquals(0, fy2Preview.getNetProfitOrLoss().compareTo(new BigDecimal("-70000.00")));
        assertTrue(fy2Preview.isBalanced());

        // Delete draft, close p1 & FY1 -> preview after close must exclude closing journal itself
        journalEntryRepository.delete(draftJe);
        periodService.closePeriod(f.orgId(), f.p1Id(), f.ownerId(), f.ownerEmail());

        FinancialYearCloseRequest req = new FinancialYearCloseRequest();
        req.setRetainedEarningsAccountId(f.reAccId());
        req.setNotes("FY1 Audit Close");
        var closedFy1 = fyClosingService.closeFinancialYear(f.orgId(), f.fy1Id(), req, f.ownerId(), f.ownerEmail());
        assertTrue(closedFy1.isClosingEntryPosted());

        FinancialYearClosingPreviewResponse postClosePreview = fyClosingService.getClosingPreview(
                f.orgId(), f.fy1Id(), f.reAccId());
        assertEquals(0, postClosePreview.getTotalIncome().compareTo(new BigDecimal("50000.00")),
                "Closing preview on closed FY must exclude its own closing journal entry");

        // Closing summary endpoint security & data
        mockMvc.perform(get("/api/accounting/financial-years/" + f.fy1Id() + "/closing-summary")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.closed").value(true))
                .andExpect(jsonPath("$.netProfitOrLoss").value(50000.0))
                .andExpect(jsonPath("$.notes").value("FY1 Audit Close"));

        mockMvc.perform(get("/api/accounting/financial-years/" + f.fy1Id() + "/closing-summary")
                        .param("organizationId", f.otherOrgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.otherOrgId().toString()))
                .andExpect(status().isForbidden());
    }

    @Test
    void postingVsYearEndCloseSerializesWithoutUnaccountedTransactions() throws Exception {
        Fixture f = createTwoYearFixture();
        // Close period first so FY is ready for year-end close; meanwhile test posting vs period/FY lock serialization.
        // Specifically: hold period open, start posting tx and closePeriod/closeFY deterministically.
        // Here we test posting on p1Id racing with closePeriod(p1Id) and closeFinancialYear(fy1Id):
        // 1. Thread A acquires FOR SHARE via validatePeriodIsOpenForDate and posts 12,345.00 revenue, pausing before commit?
        // Even better: run concurrent createJournalEntry(autoPost=true) against closePeriod + closeFinancialYear!
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch bothReady = new CountDownLatch(2);
            CountDownLatch go = new CountDownLatch(1);

            Callable<Boolean> postingTask = () -> {
                bothReady.countDown();
                go.await(5, TimeUnit.SECONDS);
                JournalEntryRequest jeReq = new JournalEntryRequest();
                jeReq.setEntryDate(LocalDate.of(2025, 3, 20));
                jeReq.setDescription("Concurrent Sale");
                jeReq.setAutoPost(true);
                JournalEntryLineRequest d = new JournalEntryLineRequest();
                d.setAccountId(f.bankAccId()); d.setDebitAmount(new BigDecimal("12345.00")); d.setCreditAmount(BigDecimal.ZERO);
                JournalEntryLineRequest c = new JournalEntryLineRequest();
                c.setAccountId(f.salesAccId()); c.setDebitAmount(BigDecimal.ZERO); c.setCreditAmount(new BigDecimal("12345.00"));
                jeReq.setLines(List.of(d, c));
                try {
                    doubleEntryEngine.createJournalEntry(f.orgId(), jeReq, f.ownerId(), f.ownerEmail());
                    return true;
                } catch (IllegalStateException ex) {
                    return false;
                }
            };

            Callable<Boolean> closeTask = () -> {
                bothReady.countDown();
                go.await(5, TimeUnit.SECONDS);
                TransactionTemplate tt = new TransactionTemplate(txManager);
                return Boolean.TRUE.equals(tt.execute(status -> {
                    periodService.closePeriod(f.orgId(), f.p1Id(), f.ownerId(), f.ownerEmail());
                    FinancialYearCloseRequest req = new FinancialYearCloseRequest();
                    req.setRetainedEarningsAccountId(f.reAccId());
                    fyClosingService.closeFinancialYear(f.orgId(), f.fy1Id(), req, f.ownerId(), f.ownerEmail());
                    return true;
                }));
            };

            Future<Boolean> postFuture = pool.submit(postingTask);
            Future<Boolean> closeFuture = pool.submit(closeTask);
            assertTrue(bothReady.await(5, TimeUnit.SECONDS));
            go.countDown();

            boolean postSucceeded = postFuture.get(20, TimeUnit.SECONDS);
            boolean closeSucceeded = closeFuture.get(20, TimeUnit.SECONDS);
            assertTrue(closeSucceeded, "Year-end close transaction must succeed");

            FinancialYear fyAfter = fyRepository.findById(f.fy1Id()).orElseThrow();
            assertTrue(fyAfter.isClosed());

            if (postSucceeded) {
                // If posting committed before close, it MUST be reflected in the closing journal!
                assertNotNull(fyAfter.getClosingJournalEntryId());
                JournalEntry closingJe = journalEntryRepository.findById(fyAfter.getClosingJournalEntryId()).orElseThrow();
                assertEquals(0, closingJe.getTotalDebit().compareTo(new BigDecimal("12345.00")),
                        "Committed posting must be included in closing journal");
            } else {
                // If close won first, posting was rejected and no P&L entry was unaccounted
                assertNull(fyAfter.getClosingJournalEntryId());
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void periodReopenVsYearEndCloseCannotProduceInconsistentState() throws Exception {
        Fixture f = createTwoYearFixture();
        periodService.closePeriod(f.orgId(), f.p1Id(), f.ownerId(), f.ownerEmail());

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch go = new CountDownLatch(1);

            Callable<Boolean> reopenTask = () -> {
                ready.countDown();
                go.await(5, TimeUnit.SECONDS);
                try {
                    periodService.reopenPeriod(f.orgId(), f.p1Id(), "Racing reopen", f.ownerId(), f.ownerEmail());
                    return true;
                } catch (IllegalStateException ex) {
                    return false;
                }
            };

            Callable<Boolean> fyCloseTask = () -> {
                ready.countDown();
                go.await(5, TimeUnit.SECONDS);
                try {
                    FinancialYearCloseRequest req = new FinancialYearCloseRequest();
                    req.setRetainedEarningsAccountId(f.reAccId());
                    fyClosingService.closeFinancialYear(f.orgId(), f.fy1Id(), req, f.ownerId(), f.ownerEmail());
                    return true;
                } catch (IllegalStateException ex) {
                    return false;
                }
            };

            Future<Boolean> reopenFuture = pool.submit(reopenTask);
            Future<Boolean> closeFuture = pool.submit(fyCloseTask);
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            go.countDown();

            boolean reopenWon = reopenFuture.get(20, TimeUnit.SECONDS);
            boolean closeWon = closeFuture.get(20, TimeUnit.SECONDS);
            assertTrue(reopenWon ^ closeWon, "Exactly one of reopenPeriod or closeFinancialYear must succeed");

            FinancialYear fy = fyRepository.findById(f.fy1Id()).orElseThrow();
            AccountingPeriod period = periodRepository.findById(f.p1Id()).orElseThrow();
            if (closeWon) {
                assertTrue(fy.isClosed() && period.isClosed(), "Closed FY must never contain an open period");
            } else {
                assertFalse(fy.isClosed() || period.isClosed(), "Reopened period must leave FY open");
            }
        } finally {
            pool.shutdownNow();
        }
    }
}
