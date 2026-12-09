package com.virtualca.fixedassets;

import com.virtualca.dto.accounting.fixedassets.*;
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
import jakarta.servlet.Filter;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Disposable PostgreSQL 17 integration test for Stage 11F Fixed Asset Disposal, Sale & Write-off (V27).
 */
class V27FixedAssetDisposalPostgresIntegrationTest {

    @Test
    void v27FixedAssetDisposal_saleGainLossBreakEvenWriteOffConcurrencyReversalAndRbac_verifiedOnRealPostgres() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL Stage 11F test");
        String dbUser = System.getenv("TEST_POSTGRES_USER") != null ? System.getenv("TEST_POSTGRES_USER") : "postgres";
        String dbPass = System.getenv("TEST_POSTGRES_PASSWORD") != null ? System.getenv("TEST_POSTGRES_PASSWORD") : "postgres";

        Flyway.configure().dataSource(jdbcUrl, dbUser, dbPass).locations("classpath:db/migration").load().migrate();

        try (ConfigurableApplicationContext ctx = SpringApplication.run(
                com.virtualca.VirtualCaApplication.class,
                "--server.port=0",
                "--spring.datasource.url=" + jdbcUrl,
                "--spring.datasource.username=" + dbUser,
                "--spring.datasource.password=" + dbPass,
                "--spring.jpa.hibernate.ddl-auto=validate")) {

            Filter springSecurityFilterChain = ctx.getBean("springSecurityFilterChain", Filter.class);
            MockMvc mockMvc = MockMvcBuilders.webAppContextSetup((WebApplicationContext) ctx)
                    .addFilters(springSecurityFilterChain)
                    .build();

            JwtTokenProvider jwt = ctx.getBean(JwtTokenProvider.class);
            OrganizationRepository orgRepo = ctx.getBean(OrganizationRepository.class);
            UserRepository userRepo = ctx.getBean(UserRepository.class);
            OrganizationMemberRepository memberRepo = ctx.getBean(OrganizationMemberRepository.class);
            ChartOfAccountRepository coaRepo = ctx.getBean(ChartOfAccountRepository.class);
            FinancialYearRepository fyRepo = ctx.getBean(FinancialYearRepository.class);
            AccountingPeriodRepository periodRepo = ctx.getBean(AccountingPeriodRepository.class);
            JournalEntryLineRepository jeLineRepo = ctx.getBean(JournalEntryLineRepository.class);
            FixedAssetRepository assetRepo = ctx.getBean(FixedAssetRepository.class);
            FixedAssetDepreciationScheduleRepository schedRepo = ctx.getBean(FixedAssetDepreciationScheduleRepository.class);
            FixedAssetCategoryService categoryService = ctx.getBean(FixedAssetCategoryService.class);
            FixedAssetService assetService = ctx.getBean(FixedAssetService.class);
            FixedAssetDepreciationScheduleService schedService = ctx.getBean(FixedAssetDepreciationScheduleService.class);
            FixedAssetDepreciationPostingService postingService = ctx.getBean(FixedAssetDepreciationPostingService.class);
            FixedAssetDisposalService disposalService = ctx.getBean(FixedAssetDisposalService.class);
            DoubleEntryAccountingEngine jeEngine = ctx.getBean(DoubleEntryAccountingEngine.class);
            JdbcTemplate jdbc = ctx.getBean(JdbcTemplate.class);

            Organization orgA = createOrg(orgRepo, "11F Org A");
            Organization orgB = createOrg(orgRepo, "11F Org B");

            String suffix = UUID.randomUUID().toString().substring(0, 8);
            User ownerA = createUser(userRepo, "owner11f-" + suffix + "@example.com");
            User memberA = createUser(userRepo, "member11f-" + suffix + "@example.com");
            User ownerB = createUser(userRepo, "owner11fb-" + suffix + "@example.com");
            addMember(memberRepo, orgA.getId(), ownerA.getId(), "OWNER");
            addMember(memberRepo, orgA.getId(), memberA.getId(), "MEMBER");
            addMember(memberRepo, orgB.getId(), ownerB.getId(), "OWNER");

            String ownerAToken = jwt.generateToken(ownerA.getId(), ownerA.getEmail());
            String memberAToken = jwt.generateToken(memberA.getId(), memberA.getEmail());
            String ownerBToken = jwt.generateToken(ownerB.getId(), ownerB.getEmail());

            FinancialYear fy = new FinancialYear();
            fy.setOrganizationId(orgA.getId());
            fy.setName("FY-11F");
            fy.setStartDate(LocalDate.of(2026, 4, 1));
            fy.setEndDate(LocalDate.of(2027, 3, 31));
            fy = fyRepo.saveAndFlush(fy);

            savePeriod(periodRepo, orgA.getId(), fy.getId(), 1, "Apr 2026", LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30), false);
            savePeriod(periodRepo, orgA.getId(), fy.getId(), 2, "May 2026", LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 31), false);
            savePeriod(periodRepo, orgA.getId(), fy.getId(), 3, "Jun 2026 (Closed)", LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 30), true);

            ChartOfAccount assetAcc = saveCoa(coaRepo, orgA.getId(), "1510", "Machinery", AccountType.ASSET, NormalBalance.DEBIT);
            ChartOfAccount accumAcc = saveCoa(coaRepo, orgA.getId(), "1590", "Accum Depr", AccountType.ASSET, NormalBalance.CREDIT);
            ChartOfAccount expAcc = saveCoa(coaRepo, orgA.getId(), "5510", "Depr Exp", AccountType.EXPENSE, NormalBalance.DEBIT);
            ChartOfAccount dispAcc = saveCoa(coaRepo, orgA.getId(), "5590", "Disposal Gain/Loss", AccountType.EXPENSE, NormalBalance.DEBIT);
            ChartOfAccount bankAcc = saveCoa(coaRepo, orgA.getId(), "1020", "HDFC Bank", AccountType.ASSET, NormalBalance.DEBIT);

            FixedAssetCategoryRequest catReq = new FixedAssetCategoryRequest();
            catReq.setCode("MACH-11F");
            catReq.setName("Machinery");
            catReq.setDefaultMethod(DepreciationMethod.SLM);
            catReq.setDefaultUsefulLifeMonths(12);
            catReq.setDefaultResidualPercent(BigDecimal.ZERO);
            catReq.setAssetAccountId(assetAcc.getId());
            catReq.setAccumDeprAccountId(accumAcc.getId());
            catReq.setDeprExpenseAccountId(expAcc.getId());
            catReq.setDisposalGainLossAccountId(dispAcc.getId());
            FixedAssetCategoryResponse cat = categoryService.createCategory(orgA.getId(), catReq, ownerA.getId(), ownerA.getEmail());

            // 1. Asset A1: Cost 120,000; post Apr 2026 (10,000) -> NBV 110,000; May 2026 planned (unposted)
            //    Test: unposted May blocks disposal on May 31, but disposal on May 15 succeeds (and supersedes May)!
            FixedAssetResponse a1 = createAndCapitalize(assetService, orgA.getId(), cat.getId(), bankAcc.getId(), "FA-11F-01", new BigDecimal("120000"), ownerA);
            DepreciationScheduleGenerateRequest genReq = new DepreciationScheduleGenerateRequest();
            genReq.setEndDate(LocalDate.of(2026, 5, 31));
            List<DepreciationScheduleLineResponse> a1Sched = schedService.generateSchedule(orgA.getId(), a1.getId(), genReq, ownerA.getId(), ownerA.getEmail());

            DepreciationPostRequest postApr = new DepreciationPostRequest();
            postApr.setScheduleLineIds(List.of(a1Sched.get(0).getId()));
            postApr.setPostingDate(LocalDate.of(2026, 4, 30));
            postingService.postDepreciation(orgA.getId(), postApr, ownerA.getId(), ownerA.getEmail());

            // Disposal on May 31 blocked because May planned depreciation is unposted
            FixedAssetDisposalRequest blockedMay31 = saleReq(LocalDate.of(2026, 5, 31), new BigDecimal("115000"), bankAcc.getId(), "Sale");
            assertThrows(IllegalStateException.class, () -> disposalService.disposeAsset(
                    orgA.getId(), a1.getId(), blockedMay31, ownerA.getId(), ownerA.getEmail()));

            // Closed period Jun 15 blocked
            FixedAssetDisposalRequest closedJun = saleReq(LocalDate.of(2026, 6, 15), new BigDecimal("115000"), bankAcc.getId(), "Sale");
            assertThrows(IllegalStateException.class, () -> disposalService.disposeAsset(
                    orgA.getId(), a1.getId(), closedJun, ownerA.getId(), ownerA.getEmail()));

            // Negative proceeds or write-off with proceeds rejected
            FixedAssetDisposalRequest negProceeds = saleReq(LocalDate.of(2026, 5, 15), new BigDecimal("-100"), bankAcc.getId(), "Bad");
            assertThrows(IllegalArgumentException.class, () -> disposalService.disposeAsset(
                    orgA.getId(), a1.getId(), negProceeds, ownerA.getId(), ownerA.getEmail()));

            FixedAssetDisposalRequest woWithProceeds = new FixedAssetDisposalRequest();
            woWithProceeds.setDisposalType(DisposalType.WRITE_OFF);
            woWithProceeds.setDisposalDate(LocalDate.of(2026, 5, 15));
            woWithProceeds.setProceedsAmount(new BigDecimal("1000"));
            woWithProceeds.setReason("Invalid write-off");
            assertThrows(IllegalArgumentException.class, () -> disposalService.disposeAsset(
                    orgA.getId(), a1.getId(), woWithProceeds, ownerA.getId(), ownerA.getEmail()));

            // Sale with GAIN: Cost 120,000, Accum 10,000, NBV 110,000, Proceeds 115,000 -> Gain 5,000
            FixedAssetDisposalRequest gainReq = saleReq(LocalDate.of(2026, 5, 15), new BigDecimal("115000"), bankAcc.getId(), "Sold at gain");
            gainReq.setIdempotencyKey("idem-gain-1");
            FixedAssetDisposalResponse gainResp = disposalService.disposeAsset(orgA.getId(), a1.getId(), gainReq, ownerA.getId(), ownerA.getEmail());
            assertEquals(DisposalStatus.POSTED, gainResp.getStatus());
            assertEquals(new BigDecimal("110000.0000"), gainResp.getNetBookValue());
            assertEquals(new BigDecimal("5000.0000"), gainResp.getGainLossAmount());
            assertEquals(FixedAssetStatus.DISPOSED, assetRepo.findByIdAndOrganizationId(a1.getId(), orgA.getId()).orElseThrow().getStatus());
            // May planned line was superseded; Apr posted line preserved
            assertEquals(1, schedRepo.findByOrganizationIdAndAssetIdAndStatusOrderByPeriodNumberAsc(orgA.getId(), a1.getId(), DepreciationScheduleStatus.POSTED).size());
            assertEquals(0, schedRepo.findByOrganizationIdAndAssetIdAndStatusOrderByPeriodNumberAsc(orgA.getId(), a1.getId(), DepreciationScheduleStatus.PLANNED).size());
            // Verify balanced JE (10k + 115k Dr = 120k + 5k Cr)
            assertBalancedJe(jeLineRepo.findByJournalEntryIdOrderByLineNumberAsc(gainResp.getJournalEntryId()), new BigDecimal("125000.0000"));

            // Idempotent replay
            FixedAssetDisposalResponse gainReplay = disposalService.disposeAsset(orgA.getId(), a1.getId(), gainReq, ownerA.getId(), ownerA.getEmail());
            assertTrue(gainReplay.isIdempotentReplay());
            assertEquals(gainResp.getId(), gainReplay.getId());

            // Direct JE reversal blocked
            assertThrows(IllegalStateException.class, () -> jeEngine.reverseJournalEntry(
                    orgA.getId(), gainResp.getJournalEntryId(), "Bypass", ownerA.getId(), ownerA.getEmail()));

            // Disposal reversal restores ACTIVE status and preserves history
            FixedAssetDisposalResponse revGain = disposalService.reverseDisposal(
                    orgA.getId(), gainResp.getId(), "Buyer cancelled", ownerA.getId(), ownerA.getEmail());
            assertEquals(DisposalStatus.REVERSED, revGain.getStatus());
            assertNotNull(revGain.getReversalJournalEntryId());
            assertEquals(FixedAssetStatus.ACTIVE, assetRepo.findByIdAndOrganizationId(a1.getId(), orgA.getId()).orElseThrow().getStatus());
            assertThrows(IllegalStateException.class, () -> disposalService.reverseDisposal(
                    orgA.getId(), gainResp.getId(), "Dup reverse", ownerA.getId(), ownerA.getEmail()));

            // 2. Sale with LOSS (Proceeds 40,000 < NBV 50,000 -> Loss -10,000)
            FixedAssetResponse a2 = createAndCapitalize(assetService, orgA.getId(), cat.getId(), bankAcc.getId(), "FA-11F-02", new BigDecimal("50000"), ownerA);
            FixedAssetDisposalResponse lossResp = disposalService.disposeAsset(
                    orgA.getId(), a2.getId(),
                    saleReq(LocalDate.of(2026, 5, 10), new BigDecimal("40000"), bankAcc.getId(), "Sold at loss"),
                    ownerA.getId(), ownerA.getEmail());
            assertEquals(new BigDecimal("-10000.0000"), lossResp.getGainLossAmount());
            assertBalancedJe(jeLineRepo.findByJournalEntryIdOrderByLineNumberAsc(lossResp.getJournalEntryId()), new BigDecimal("50000.0000"));

            // 3. Break-even Sale (Proceeds 30,000 == NBV 30,000 -> Gain/Loss 0)
            FixedAssetResponse a3 = createAndCapitalize(assetService, orgA.getId(), cat.getId(), bankAcc.getId(), "FA-11F-03", new BigDecimal("30000"), ownerA);
            FixedAssetDisposalResponse evenResp = disposalService.disposeAsset(
                    orgA.getId(), a3.getId(),
                    saleReq(LocalDate.of(2026, 5, 10), new BigDecimal("30000"), bankAcc.getId(), "Break-even sale"),
                    ownerA.getId(), ownerA.getEmail());
            assertEquals(new BigDecimal("0.0000"), evenResp.getGainLossAmount());
            assertEquals(2, jeLineRepo.findByJournalEntryIdOrderByLineNumberAsc(evenResp.getJournalEntryId()).size());

            // 4. Write-off with zero proceeds
            FixedAssetResponse a4 = createAndCapitalize(assetService, orgA.getId(), cat.getId(), bankAcc.getId(), "FA-11F-04", new BigDecimal("20000"), ownerA);
            FixedAssetDisposalRequest woReq = new FixedAssetDisposalRequest();
            woReq.setDisposalType(DisposalType.WRITE_OFF);
            woReq.setDisposalDate(LocalDate.of(2026, 5, 12));
            woReq.setReason("Damaged beyond repair");
            FixedAssetDisposalResponse woResp = disposalService.disposeAsset(
                    orgA.getId(), a4.getId(), woReq, ownerA.getId(), ownerA.getEmail());
            assertEquals(DisposalType.WRITE_OFF, woResp.getDisposalType());
            assertEquals(new BigDecimal("-20000.0000"), woResp.getGainLossAmount());
            assertEquals(FixedAssetStatus.WRITTEN_OFF, assetRepo.findByIdAndOrganizationId(a4.getId(), orgA.getId()).orElseThrow().getStatus());
            assertBalancedJe(jeLineRepo.findByJournalEntryIdOrderByLineNumberAsc(woResp.getJournalEntryId()), new BigDecimal("20000.0000"));

            // 5. Concurrent disposal race on a1 (only 1 succeeds)
            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch latch = new CountDownLatch(1);
            AtomicInteger okCount = new AtomicInteger(0);
            AtomicInteger failCount = new AtomicInteger(0);
            for (int i = 0; i < 2; i++) {
                final int idx = i;
                pool.submit(() -> {
                    try {
                        latch.await();
                        FixedAssetDisposalRequest r = saleReq(LocalDate.of(2026, 5, 20), new BigDecimal("112000"), bankAcc.getId(), "Conc " + idx);
                        r.setIdempotencyKey("conc-disp-" + idx);
                        disposalService.disposeAsset(orgA.getId(), a1.getId(), r, ownerA.getId(), ownerA.getEmail());
                        okCount.incrementAndGet();
                    } catch (Exception ex) {
                        failCount.incrementAndGet();
                    }
                });
            }
            latch.countDown();
            pool.shutdown();
            assertTrue(pool.awaitTermination(20, TimeUnit.SECONDS));
            assertEquals(1, okCount.get());
            assertEquals(1, failCount.get());

            // 6. HTTP RBAC & Cross-Tenant Checks
            mockMvc.perform(get("/api/accounting/fixed-assets/disposals")
                            .param("organizationId", orgA.getId().toString())
                            .header("Authorization", "Bearer " + memberAToken)
                            .header("X-Org-Id", orgA.getId().toString()))
                    .andExpect(status().isOk());

            mockMvc.perform(post("/api/accounting/fixed-assets/assets/" + a1.getId() + "/dispose")
                            .param("organizationId", orgA.getId().toString())
                            .header("Authorization", "Bearer " + memberAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"disposalType\":\"WRITE_OFF\",\"disposalDate\":\"2026-05-20\",\"reason\":\"Member attempt\"}"))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/accounting/fixed-assets/disposals")
                            .param("organizationId", orgA.getId().toString())
                            .header("Authorization", "Bearer " + ownerBToken)
                            .header("X-Org-Id", orgA.getId().toString()))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/accounting/fixed-assets/disposals/" + lossResp.getId() + "/reverse")
                            .param("organizationId", orgA.getId().toString())
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"reason\":\"HTTP reversal\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("REVERSED")));

            Integer auditCount = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM audit_log WHERE organization_id = ? AND event_type IN ('FIXED_ASSET_DISPOSED', 'FIXED_ASSET_DISPOSAL_REVERSED')",
                    Integer.class, orgA.getId());
            assertNotNull(auditCount);
            assertTrue(auditCount >= 6);
        }
    }

    private FixedAssetResponse createAndCapitalize(
            FixedAssetService service, UUID orgId, UUID catId, UUID bankId, String code, BigDecimal cost, User actor) {
        FixedAssetRequest req = new FixedAssetRequest();
        req.setCategoryId(catId);
        req.setAssetCode(code);
        req.setName("Asset " + code);
        req.setAcquisitionDate(LocalDate.of(2026, 4, 1));
        req.setCost(cost);
        FixedAssetResponse created = service.createAsset(orgId, req, actor.getId(), actor.getEmail());

        FixedAssetCapitalizeRequest cap = new FixedAssetCapitalizeRequest();
        cap.setSourceType(CapitalizationSource.DIRECT_ACQUISITION);
        cap.setFundingAccountId(bankId);
        cap.setCapitalizationDate(LocalDate.of(2026, 4, 1));
        cap.setCapitalizationAmount(cost);
        service.capitalizeAsset(orgId, created.getId(), cap, actor.getId(), actor.getEmail());
        return created;
    }

    private FixedAssetDisposalRequest saleReq(LocalDate date, BigDecimal proceeds, UUID bankId, String reason) {
        FixedAssetDisposalRequest r = new FixedAssetDisposalRequest();
        r.setDisposalType(DisposalType.SALE);
        r.setDisposalDate(date);
        r.setProceedsAmount(proceeds);
        r.setProceedsAccountId(bankId);
        r.setReason(reason);
        return r;
    }

    private void assertBalancedJe(List<JournalEntryLine> lines, BigDecimal expectedTotal) {
        BigDecimal dr = lines.stream().map(JournalEntryLine::getDebitAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal cr = lines.stream().map(JournalEntryLine::getCreditAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, expectedTotal.compareTo(dr));
        assertEquals(0, expectedTotal.compareTo(cr));
    }

    private void savePeriod(
            AccountingPeriodRepository repo, UUID orgId, UUID fyId, int num, String name, LocalDate start, LocalDate end, boolean closed) {
        AccountingPeriod p = new AccountingPeriod();
        p.setOrganizationId(orgId);
        p.setFinancialYearId(fyId);
        p.setPeriodNumber(num);
        p.setPeriodName(name);
        p.setStartDate(start);
        p.setEndDate(end);
        p.setClosed(closed);
        repo.saveAndFlush(p);
    }

    private Organization createOrg(OrganizationRepository repo, String name) {
        Organization org = new Organization();
        org.setBusinessName(name);
        org.setBusinessCategory("Retail");
        org.setCountry("India");
        org.setInterfaceLanguage("en");
        org.setCurrency("INR");
        return repo.saveAndFlush(org);
    }

    private User createUser(UserRepository repo, String email) {
        User u = new User();
        u.setEmail(email);
        u.setFullName(email);
        u.setPasswordHash("hashed");
        u.setActive(true);
        return repo.saveAndFlush(u);
    }

    private void addMember(OrganizationMemberRepository repo, UUID orgId, UUID userId, String role) {
        OrganizationMember m = new OrganizationMember();
        m.setOrganizationId(orgId);
        m.setUserId(userId);
        m.setRole(role);
        repo.saveAndFlush(m);
    }

    private ChartOfAccount saveCoa(
            ChartOfAccountRepository repo, UUID orgId, String code, String name, AccountType type, NormalBalance nb) {
        return repo.saveAndFlush(ChartOfAccount.builder()
                .organizationId(orgId)
                .accountCode(code)
                .accountName(name)
                .accountType(type)
                .normalBalance(nb)
                .openingBalance(BigDecimal.ZERO)
                .isActive(true)
                .build());
    }
}
