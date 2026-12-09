package com.virtualca.fixedassets;

import com.virtualca.dto.accounting.JournalEntryLineRequest;
import com.virtualca.dto.accounting.JournalEntryRequest;
import com.virtualca.dto.accounting.JournalEntryResponse;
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
import com.virtualca.service.accounting.DoubleEntryAccountingEngine;
import com.virtualca.service.accounting.FixedAssetCategoryService;
import com.virtualca.service.accounting.FixedAssetService;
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
 * Disposable PostgreSQL 17 integration test for Stage 11C Fixed Asset Acquisition & Capitalization (V24).
 */
class V24FixedAssetCapitalizationPostgresIntegrationTest {

    @Test
    void v24FixedAssetCapitalization_workflowsGuardsConcurrencyAndHttpSecurity_verifiedOnRealPostgres() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL Stage 11C test");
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
            FixedAssetRepository assetRepo = ctx.getBean(FixedAssetRepository.class);
            FixedAssetCategoryService categoryService = ctx.getBean(FixedAssetCategoryService.class);
            FixedAssetService assetService = ctx.getBean(FixedAssetService.class);
            DoubleEntryAccountingEngine jeEngine = ctx.getBean(DoubleEntryAccountingEngine.class);
            JdbcTemplate jdbc = ctx.getBean(JdbcTemplate.class);

            Organization orgA = createOrg(orgRepo, "11C Org A");
            Organization orgB = createOrg(orgRepo, "11C Org B");

            String suffix = UUID.randomUUID().toString().substring(0, 8);
            User ownerA = createUser(userRepo, "owner11c-" + suffix + "@example.com");
            User memberA = createUser(userRepo, "member11c-" + suffix + "@example.com");
            addMember(memberRepo, orgA.getId(), ownerA.getId(), "OWNER");
            addMember(memberRepo, orgA.getId(), memberA.getId(), "MEMBER");

            String ownerAToken = jwt.generateToken(ownerA.getId(), ownerA.getEmail());
            String memberAToken = jwt.generateToken(memberA.getId(), memberA.getEmail());

            // FY & Periods (P1 open: Apr 2026, P2 closed: May 2026)
            FinancialYear fy = new FinancialYear();
            fy.setOrganizationId(orgA.getId());
            fy.setName("FY-2026-27");
            fy.setStartDate(LocalDate.of(2026, 4, 1));
            fy.setEndDate(LocalDate.of(2027, 3, 31));
            fy = fyRepo.saveAndFlush(fy);

            AccountingPeriod openPeriod = new AccountingPeriod();
            openPeriod.setOrganizationId(orgA.getId());
            openPeriod.setFinancialYearId(fy.getId());
            openPeriod.setPeriodNumber(1);
            openPeriod.setPeriodName("Apr 2026");
            openPeriod.setStartDate(LocalDate.of(2026, 4, 1));
            openPeriod.setEndDate(LocalDate.of(2026, 4, 30));
            openPeriod.setClosed(false);
            periodRepo.saveAndFlush(openPeriod);

            AccountingPeriod closedPeriod = new AccountingPeriod();
            closedPeriod.setOrganizationId(orgA.getId());
            closedPeriod.setFinancialYearId(fy.getId());
            closedPeriod.setPeriodNumber(2);
            closedPeriod.setPeriodName("May 2026");
            closedPeriod.setStartDate(LocalDate.of(2026, 5, 1));
            closedPeriod.setEndDate(LocalDate.of(2026, 5, 31));
            closedPeriod.setClosed(true);
            periodRepo.saveAndFlush(closedPeriod);

            ChartOfAccount assetAcc = saveCoa(coaRepo, orgA.getId(), "1510", "IT Hardware", AccountType.ASSET, NormalBalance.DEBIT);
            ChartOfAccount accumAcc = saveCoa(coaRepo, orgA.getId(), "1590", "Accum Depr", AccountType.ASSET, NormalBalance.CREDIT);
            ChartOfAccount expAcc = saveCoa(coaRepo, orgA.getId(), "5510", "Depr Expense", AccountType.EXPENSE, NormalBalance.DEBIT);
            ChartOfAccount dispAcc = saveCoa(coaRepo, orgA.getId(), "5590", "Disposal Loss", AccountType.EXPENSE, NormalBalance.DEBIT);
            ChartOfAccount bankAcc = saveCoa(coaRepo, orgA.getId(), "1020", "HDFC Bank", AccountType.ASSET, NormalBalance.DEBIT);
            ChartOfAccount orgBBank = saveCoa(coaRepo, orgB.getId(), "1020", "OrgB Bank", AccountType.ASSET, NormalBalance.DEBIT);

            FixedAssetCategoryRequest catReq = new FixedAssetCategoryRequest();
            catReq.setCode("IT-EQ");
            catReq.setName("IT Equipment");
            catReq.setDefaultMethod(DepreciationMethod.SLM);
            catReq.setDefaultUsefulLifeMonths(36);
            catReq.setDefaultResidualPercent(new BigDecimal("5.0000"));
            catReq.setAssetAccountId(assetAcc.getId());
            catReq.setAccumDeprAccountId(accumAcc.getId());
            catReq.setDeprExpenseAccountId(expAcc.getId());
            catReq.setDisposalGainLossAccountId(dispAcc.getId());
            FixedAssetCategoryResponse cat = categoryService.createCategory(orgA.getId(), catReq, ownerA.getId(), ownerA.getEmail());

            // 1. Direct Acquisition + Idempotent Replay + Reversal Guard
            FixedAssetResponse asset1 = createDraftAsset(assetService, orgA.getId(), cat.getId(), "FA-CAP-001", new BigDecimal("50000"), ownerA);
            long jeCountBefore = jeRepo.findByOrganizationIdOrderByEntryDateDescCreatedAtDesc(orgA.getId()).size();

            // Closed period rejected & asset stays DRAFT (atomic rollback)
            FixedAssetCapitalizeRequest closedReq = new FixedAssetCapitalizeRequest();
            closedReq.setSourceType(CapitalizationSource.DIRECT_ACQUISITION);
            closedReq.setFundingAccountId(bankAcc.getId());
            closedReq.setCapitalizationDate(LocalDate.of(2026, 5, 10));
            closedReq.setCapitalizationAmount(new BigDecimal("50000"));
            assertThrows(IllegalStateException.class, () -> assetService.capitalizeAsset(
                    orgA.getId(), asset1.getId(), closedReq, ownerA.getId(), ownerA.getEmail()));
            assertEquals(FixedAssetStatus.DRAFT, assetService.getAsset(orgA.getId(), asset1.getId()).getStatus());

            // Cross-tenant funding account rejected
            FixedAssetCapitalizeRequest crossTenantReq = new FixedAssetCapitalizeRequest();
            crossTenantReq.setSourceType(CapitalizationSource.DIRECT_ACQUISITION);
            crossTenantReq.setFundingAccountId(orgBBank.getId());
            crossTenantReq.setCapitalizationDate(LocalDate.of(2026, 4, 15));
            assertThrows(RuntimeException.class, () -> assetService.capitalizeAsset(
                    orgA.getId(), asset1.getId(), crossTenantReq, ownerA.getId(), ownerA.getEmail()));

            // Valid Direct Acquisition
            FixedAssetCapitalizeRequest directReq = new FixedAssetCapitalizeRequest();
            directReq.setSourceType(CapitalizationSource.DIRECT_ACQUISITION);
            directReq.setFundingAccountId(bankAcc.getId());
            directReq.setCapitalizationDate(LocalDate.of(2026, 4, 15));
            directReq.setCapitalizationAmount(new BigDecimal("50000"));
            directReq.setIdempotencyKey("idem-direct-1");

            FixedAssetCapitalizationResponse cap1 = assetService.capitalizeAsset(
                    orgA.getId(), asset1.getId(), directReq, ownerA.getId(), ownerA.getEmail());
            assertEquals(FixedAssetStatus.ACTIVE, cap1.getStatus());
            assertFalse(cap1.isIdempotentReplay());
            assertNotNull(cap1.getJournalEntryId());
            assertEquals(jeCountBefore + 1, jeRepo.findByOrganizationIdOrderByEntryDateDescCreatedAtDesc(orgA.getId()).size());

            // Idempotent replay returns same result without extra JE
            FixedAssetCapitalizationResponse replay = assetService.capitalizeAsset(
                    orgA.getId(), asset1.getId(), directReq, ownerA.getId(), ownerA.getEmail());
            assertTrue(replay.isIdempotentReplay());
            assertEquals(cap1.getJournalEntryId(), replay.getJournalEntryId());
            assertEquals(jeCountBefore + 1, jeRepo.findByOrganizationIdOrderByEntryDateDescCreatedAtDesc(orgA.getId()).size());

            // Duplicate capitalization without matching idempotency key rejected
            directReq.setIdempotencyKey("idem-direct-2");
            assertThrows(IllegalStateException.class, () -> assetService.capitalizeAsset(
                    orgA.getId(), asset1.getId(), directReq, ownerA.getId(), ownerA.getEmail()));

            // Reversal of linked capitalization JE is blocked
            assertThrows(IllegalStateException.class, () -> jeEngine.reverseJournalEntry(
                    orgA.getId(), cap1.getJournalEntryId(), "Attempt reverse", ownerA.getId(), ownerA.getEmail()));

            // 2. Existing Posted Journal Entry Capitalization (no duplicate JE created)
            JournalEntryRequest existingJeReq = new JournalEntryRequest();
            existingJeReq.setEntryDate(LocalDate.of(2026, 4, 20));
            existingJeReq.setReferenceNumber("PUR-ASSET-100");
            existingJeReq.setDescription("Existing asset purchase JE");
            existingJeReq.setAutoPost(true);
            existingJeReq.setLines(List.of(
                    new JournalEntryLineRequest(assetAcc.getId(), new BigDecimal("80000"), BigDecimal.ZERO, "Asset"),
                    new JournalEntryLineRequest(bankAcc.getId(), BigDecimal.ZERO, new BigDecimal("80000"), "Bank")
            ));
            JournalEntryResponse postedJe = jeEngine.createJournalEntry(orgA.getId(), existingJeReq, ownerA.getId(), ownerA.getEmail());

            FixedAssetResponse asset2 = createDraftAsset(assetService, orgA.getId(), cat.getId(), "FA-CAP-002", new BigDecimal("80000"), ownerA);
            FixedAssetResponse asset3 = createDraftAsset(assetService, orgA.getId(), cat.getId(), "FA-CAP-003", new BigDecimal("80000"), ownerA);

            long countBeforeExistingCap = jeRepo.findByOrganizationIdOrderByEntryDateDescCreatedAtDesc(orgA.getId()).size();
            FixedAssetCapitalizeRequest existingCapReq = new FixedAssetCapitalizeRequest();
            existingCapReq.setSourceType(CapitalizationSource.EXISTING_TRANSACTION);
            existingCapReq.setJournalEntryId(postedJe.getId());
            existingCapReq.setCapitalizationDate(LocalDate.of(2026, 4, 20));
            existingCapReq.setCapitalizationAmount(new BigDecimal("80000"));

            FixedAssetCapitalizationResponse cap2 = assetService.capitalizeAsset(
                    orgA.getId(), asset2.getId(), existingCapReq, ownerA.getId(), ownerA.getEmail());
            assertEquals(postedJe.getId(), cap2.getJournalEntryId());
            assertEquals(countBeforeExistingCap, jeRepo.findByOrganizationIdOrderByEntryDateDescCreatedAtDesc(orgA.getId()).size());

            // Second asset cannot capitalize the same JE
            assertThrows(IllegalStateException.class, () -> assetService.capitalizeAsset(
                    orgA.getId(), asset3.getId(), existingCapReq, ownerA.getId(), ownerA.getEmail()));

            // 3. Concurrent capitalization race on same DRAFT asset (only 1 succeeds)
            FixedAssetResponse asset4 = createDraftAsset(assetService, orgA.getId(), cat.getId(), "FA-CAP-004", new BigDecimal("30000"), ownerA);
            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch startLatch = new CountDownLatch(1);
            AtomicInteger successCount = new AtomicInteger(0);
            AtomicInteger failureCount = new AtomicInteger(0);

            for (int i = 0; i < 2; i++) {
                final int idx = i;
                pool.submit(() -> {
                    try {
                        startLatch.await();
                        FixedAssetCapitalizeRequest r = new FixedAssetCapitalizeRequest();
                        r.setSourceType(CapitalizationSource.DIRECT_ACQUISITION);
                        r.setFundingAccountId(bankAcc.getId());
                        r.setCapitalizationDate(LocalDate.of(2026, 4, 22));
                        r.setCapitalizationAmount(new BigDecimal("30000"));
                        r.setIdempotencyKey("conc-" + idx);
                        assetService.capitalizeAsset(orgA.getId(), asset4.getId(), r, ownerA.getId(), ownerA.getEmail());
                        successCount.incrementAndGet();
                    } catch (Exception ex) {
                        failureCount.incrementAndGet();
                    }
                });
            }
            startLatch.countDown();
            pool.shutdown();
            assertTrue(pool.awaitTermination(20, TimeUnit.SECONDS));
            assertEquals(1, successCount.get());
            assertEquals(1, failureCount.get());
            assertEquals(FixedAssetStatus.ACTIVE, assetRepo.findByIdAndOrganizationId(asset4.getId(), orgA.getId()).orElseThrow().getStatus());

            // 4. HTTP RBAC & Endpoints
            String base = "/api/accounting/fixed-assets/assets/" + asset3.getId();
            mockMvc.perform(get(base + "/capitalization-options")
                            .param("organizationId", orgA.getId().toString())
                            .header("Authorization", "Bearer " + memberAToken)
                            .header("X-Org-Id", orgA.getId().toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.assetCode", is("FA-CAP-003")));

            String capJson = String.format(
                    "{\"sourceType\":\"DIRECT_ACQUISITION\",\"fundingAccountId\":\"%s\",\"capitalizationDate\":\"2026-04-25\",\"capitalizationAmount\":80000}",
                    bankAcc.getId());

            mockMvc.perform(post(base + "/capitalize")
                            .param("organizationId", orgA.getId().toString())
                            .header("Authorization", "Bearer " + memberAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(capJson))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post(base + "/capitalize")
                            .param("organizationId", orgA.getId().toString())
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(capJson))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("ACTIVE")));

            mockMvc.perform(get(base + "/capitalization")
                            .param("organizationId", orgA.getId().toString())
                            .header("Authorization", "Bearer " + memberAToken)
                            .header("X-Org-Id", orgA.getId().toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("ACTIVE")));

            Integer auditCount = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM audit_log WHERE organization_id = ? AND event_type = 'FIXED_ASSET_CAPITALIZED'",
                    Integer.class, orgA.getId());
            assertNotNull(auditCount);
            assertTrue(auditCount >= 4);
        }
    }

    private FixedAssetResponse createDraftAsset(
            FixedAssetService service, UUID orgId, UUID catId, String code, BigDecimal cost, User actor) {
        FixedAssetRequest req = new FixedAssetRequest();
        req.setCategoryId(catId);
        req.setAssetCode(code);
        req.setName("Asset " + code);
        req.setAcquisitionDate(LocalDate.of(2026, 4, 1));
        req.setCost(cost);
        return service.createAsset(orgId, req, actor.getId(), actor.getEmail());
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
