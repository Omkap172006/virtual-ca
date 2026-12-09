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
 * Disposable PostgreSQL 17 integration test for Stage 11E Depreciation Journal Posting & Reversal (V26).
 */
class V26DepreciationPostingPostgresIntegrationTest {

    @Test
    void v26DepreciationPosting_balancedJeIdempotencyConcurrencyReversalAndRbac_verifiedOnRealPostgres() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL Stage 11E test");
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
            JournalEntryRepository jeRepo = ctx.getBean(JournalEntryRepository.class);
            JournalEntryLineRepository jeLineRepo = ctx.getBean(JournalEntryLineRepository.class);
            FixedAssetRepository assetRepo = ctx.getBean(FixedAssetRepository.class);
            FixedAssetDepreciationScheduleRepository schedRepo = ctx.getBean(FixedAssetDepreciationScheduleRepository.class);
            FixedAssetCategoryService categoryService = ctx.getBean(FixedAssetCategoryService.class);
            FixedAssetService assetService = ctx.getBean(FixedAssetService.class);
            FixedAssetDepreciationScheduleService schedService = ctx.getBean(FixedAssetDepreciationScheduleService.class);
            FixedAssetDepreciationPostingService postingService = ctx.getBean(FixedAssetDepreciationPostingService.class);
            DoubleEntryAccountingEngine jeEngine = ctx.getBean(DoubleEntryAccountingEngine.class);
            JdbcTemplate jdbc = ctx.getBean(JdbcTemplate.class);

            Organization orgA = createOrg(orgRepo, "11E Org A");
            Organization orgB = createOrg(orgRepo, "11E Org B");

            String suffix = UUID.randomUUID().toString().substring(0, 8);
            User ownerA = createUser(userRepo, "owner11e-" + suffix + "@example.com");
            User memberA = createUser(userRepo, "member11e-" + suffix + "@example.com");
            User ownerB = createUser(userRepo, "owner11eb-" + suffix + "@example.com");
            addMember(memberRepo, orgA.getId(), ownerA.getId(), "OWNER");
            addMember(memberRepo, orgA.getId(), memberA.getId(), "MEMBER");
            addMember(memberRepo, orgB.getId(), ownerB.getId(), "OWNER");

            String ownerAToken = jwt.generateToken(ownerA.getId(), ownerA.getEmail());
            String memberAToken = jwt.generateToken(memberA.getId(), memberA.getEmail());
            String ownerBToken = jwt.generateToken(ownerB.getId(), ownerB.getEmail());

            // Open FY covering 2026-04 to 2027-03, except May 2026 closed
            FinancialYear fy = new FinancialYear();
            fy.setOrganizationId(orgA.getId());
            fy.setName("FY-11E");
            fy.setStartDate(LocalDate.of(2026, 4, 1));
            fy.setEndDate(LocalDate.of(2027, 3, 31));
            fy = fyRepo.saveAndFlush(fy);

            savePeriod(periodRepo, orgA.getId(), fy.getId(), 1, "Apr 2026", LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 30), false);
            savePeriod(periodRepo, orgA.getId(), fy.getId(), 2, "May 2026 (Closed)", LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 31), true);
            savePeriod(periodRepo, orgA.getId(), fy.getId(), 3, "Jun 2026", LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 30), false);
            savePeriod(periodRepo, orgA.getId(), fy.getId(), 4, "FY-Open", LocalDate.of(2026, 7, 1), LocalDate.of(2027, 3, 31), false);

            ChartOfAccount assetAcc = saveCoa(coaRepo, orgA.getId(), "1510", "IT Asset", AccountType.ASSET, NormalBalance.DEBIT);
            ChartOfAccount accumAcc = saveCoa(coaRepo, orgA.getId(), "1590", "Accum Depr", AccountType.ASSET, NormalBalance.CREDIT);
            ChartOfAccount expAcc = saveCoa(coaRepo, orgA.getId(), "5510", "Depr Expense", AccountType.EXPENSE, NormalBalance.DEBIT);
            ChartOfAccount dispAcc = saveCoa(coaRepo, orgA.getId(), "5590", "Disposal Loss", AccountType.EXPENSE, NormalBalance.DEBIT);
            ChartOfAccount bankAcc = saveCoa(coaRepo, orgA.getId(), "1020", "Bank", AccountType.ASSET, NormalBalance.DEBIT);

            FixedAssetCategoryRequest catReq = new FixedAssetCategoryRequest();
            catReq.setCode("IT-11E");
            catReq.setName("IT Equipment");
            catReq.setDefaultMethod(DepreciationMethod.SLM);
            catReq.setDefaultUsefulLifeMonths(12);
            catReq.setDefaultResidualPercent(BigDecimal.ZERO);
            catReq.setAssetAccountId(assetAcc.getId());
            catReq.setAccumDeprAccountId(accumAcc.getId());
            catReq.setDeprExpenseAccountId(expAcc.getId());
            catReq.setDisposalGainLossAccountId(dispAcc.getId());
            FixedAssetCategoryResponse cat = categoryService.createCategory(orgA.getId(), catReq, ownerA.getId(), ownerA.getEmail());

            FixedAssetRequest assetReq = new FixedAssetRequest();
            assetReq.setCategoryId(cat.getId());
            assetReq.setAssetCode("FA-11E-001");
            assetReq.setName("CNC Machine");
            assetReq.setAcquisitionDate(LocalDate.of(2026, 4, 1));
            assetReq.setCost(new BigDecimal("120000.0000"));
            FixedAssetResponse asset = assetService.createAsset(orgA.getId(), assetReq, ownerA.getId(), ownerA.getEmail());

            FixedAssetCapitalizeRequest capReq = new FixedAssetCapitalizeRequest();
            capReq.setSourceType(CapitalizationSource.DIRECT_ACQUISITION);
            capReq.setFundingAccountId(bankAcc.getId());
            capReq.setCapitalizationDate(LocalDate.of(2026, 4, 1));
            capReq.setCapitalizationAmount(new BigDecimal("120000.0000"));
            assetService.capitalizeAsset(orgA.getId(), asset.getId(), capReq, ownerA.getId(), ownerA.getEmail());

            DepreciationScheduleGenerateRequest genReq = new DepreciationScheduleGenerateRequest();
            genReq.setEndDate(LocalDate.of(2026, 6, 30));
            List<DepreciationScheduleLineResponse> lines = schedService.generateSchedule(
                    orgA.getId(), asset.getId(), genReq, ownerA.getId(), ownerA.getEmail());
            assertEquals(3, lines.size());

            UUID p1Id = lines.get(0).getId(); // Apr 2026
            UUID p2Id = lines.get(1).getId(); // May 2026 (closed!)
            UUID p3Id = lines.get(2).getId(); // Jun 2026

            // 1. Preview & Balanced Posting of Period #1
            DepreciationPostRequest p1Req = new DepreciationPostRequest();
            p1Req.setScheduleLineIds(List.of(p1Id));
            p1Req.setPostingDate(LocalDate.of(2026, 4, 30));
            p1Req.setIdempotencyKey("idem-p1");

            DepreciationPostingPreviewResponse preview = postingService.previewPosting(orgA.getId(), p1Req);
            assertEquals(new BigDecimal("10000.0000"), preview.getTotalDepreciation());
            assertEquals("Apr 2026", preview.getAccountingPeriodName());

            List<DepreciationPostingResponse> posted1 = postingService.postDepreciation(
                    orgA.getId(), p1Req, ownerA.getId(), ownerA.getEmail());
            assertEquals(1, posted1.size());
            assertEquals(DepreciationScheduleStatus.POSTED, posted1.get(0).getStatus());
            assertFalse(posted1.get(0).isIdempotentReplay());
            UUID je1Id = posted1.get(0).getJournalEntryId();
            assertNotNull(je1Id);

            // Verify balanced JE: Debit Depr Expense 10,000, Credit Accum Depr 10,000
            List<JournalEntryLine> jeLines = jeLineRepo.findByJournalEntryIdOrderByLineNumberAsc(je1Id);
            assertEquals(2, jeLines.size());
            assertEquals(expAcc.getId(), jeLines.get(0).getAccountId());
            assertEquals(new BigDecimal("10000.0000"), jeLines.get(0).getDebitAmount());
            assertEquals(accumAcc.getId(), jeLines.get(1).getAccountId());
            assertEquals(new BigDecimal("10000.0000"), jeLines.get(1).getCreditAmount());

            // 2. Idempotent replay & duplicate prevention
            List<DepreciationPostingResponse> replay = postingService.postDepreciation(
                    orgA.getId(), p1Req, ownerA.getId(), ownerA.getEmail());
            assertTrue(replay.get(0).isIdempotentReplay());
            assertEquals(je1Id, replay.get(0).getJournalEntryId());

            DepreciationPostRequest dupP1 = new DepreciationPostRequest();
            dupP1.setScheduleLineIds(List.of(p1Id));
            dupP1.setIdempotencyKey("idem-p1-dup");
            assertThrows(IllegalStateException.class, () -> postingService.postDepreciation(
                    orgA.getId(), dupP1, ownerA.getId(), ownerA.getEmail()));

            // 3. Closed period rejection (Period #2 in May 2026) -> atomic rollback
            DepreciationPostRequest p2ClosedReq = new DepreciationPostRequest();
            p2ClosedReq.setScheduleLineIds(List.of(p2Id));
            p2ClosedReq.setPostingDate(LocalDate.of(2026, 5, 31));
            assertThrows(IllegalStateException.class, () -> postingService.postDepreciation(
                    orgA.getId(), p2ClosedReq, ownerA.getId(), ownerA.getEmail()));
            assertEquals(DepreciationScheduleStatus.PLANNED, schedRepo.findById(p2Id).orElseThrow().getStatus());

            // 4. Direct reversal of depreciation JE via DoubleEntryAccountingEngine is blocked
            assertThrows(IllegalStateException.class, () -> jeEngine.reverseJournalEntry(
                    orgA.getId(), je1Id, "Direct bypass", ownerA.getId(), ownerA.getEmail()));

            // 5. Reversal via Depreciation Posting workflow restores schedule & asset accumulated depreciation
            DepreciationPostingResponse reversed1 = postingService.reverseDepreciationPosting(
                    orgA.getId(), p1Id, "Incorrect capitalization date", ownerA.getId(), ownerA.getEmail());
            assertEquals(DepreciationScheduleStatus.REVERSED, reversed1.getStatus());
            assertNotNull(reversed1.getReversalJournalEntryId());
            assertEquals(0, BigDecimal.ZERO.compareTo(
                    assetRepo.findByIdAndOrganizationId(asset.getId(), orgA.getId()).orElseThrow().getAccumulatedDepreciation()));

            // Schedule now has a restored PLANNED Period #1
            List<FixedAssetDepreciationSchedule> plannedAfterRev = schedRepo
                    .findByOrganizationIdAndAssetIdAndStatusOrderByPeriodNumberAsc(
                            orgA.getId(), asset.getId(), DepreciationScheduleStatus.PLANNED);
            assertEquals(3, plannedAfterRev.size());
            UUID restoredP1Id = plannedAfterRev.get(0).getId();
            assertEquals(1, plannedAfterRev.get(0).getPeriodNumber());

            // 6. Concurrent posting race on restored Period #1 (only 1 succeeds)
            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch latch = new CountDownLatch(1);
            AtomicInteger okCount = new AtomicInteger(0);
            AtomicInteger failCount = new AtomicInteger(0);
            for (int i = 0; i < 2; i++) {
                final int idx = i;
                pool.submit(() -> {
                    try {
                        latch.await();
                        DepreciationPostRequest r = new DepreciationPostRequest();
                        r.setScheduleLineIds(List.of(restoredP1Id));
                        r.setPostingDate(LocalDate.of(2026, 4, 30));
                        r.setIdempotencyKey("conc-post-" + idx);
                        postingService.postDepreciation(orgA.getId(), r, ownerA.getId(), ownerA.getEmail());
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

            // 7. HTTP RBAC & Cross-Tenant Checks
            String base = "/api/accounting/fixed-assets/depreciation";
            mockMvc.perform(get(base + "/postings")
                            .param("organizationId", orgA.getId().toString())
                            .header("Authorization", "Bearer " + memberAToken)
                            .header("X-Org-Id", orgA.getId().toString()))
                    .andExpect(status().isOk());

            mockMvc.perform(post(base + "/post")
                            .param("organizationId", orgA.getId().toString())
                            .header("Authorization", "Bearer " + memberAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"scheduleLineIds\":[\"" + p3Id + "\"]}"))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post(base + "/" + restoredP1Id + "/reverse")
                            .param("organizationId", orgA.getId().toString())
                            .header("Authorization", "Bearer " + ownerBToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"reason\":\"Cross tenant\"}"))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post(base + "/" + restoredP1Id + "/reverse")
                            .param("organizationId", orgA.getId().toString())
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"reason\":\"HTTP test reversal\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("REVERSED")));

            Integer auditCount = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM audit_log WHERE organization_id = ? AND event_type IN ('FIXED_ASSET_DEPRECIATION_POSTED', 'FIXED_ASSET_DEPRECIATION_REVERSED')",
                    Integer.class, orgA.getId());
            assertNotNull(auditCount);
            assertTrue(auditCount >= 4);
        }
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
