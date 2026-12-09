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
import com.virtualca.service.accounting.FixedAssetCategoryService;
import com.virtualca.service.accounting.FixedAssetDepreciationScheduleService;
import com.virtualca.service.accounting.FixedAssetService;
import jakarta.servlet.Filter;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Disposable PostgreSQL 17 integration test for Stage 11D Depreciation Schedule Engine (V25).
 */
class V25DepreciationSchedulePostgresIntegrationTest {

    @Test
    void v25DepreciationSchedule_generationVersioningPostedPreservationConcurrencyAndRbac_verifiedOnRealPostgres() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL Stage 11D test");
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
            FixedAssetRepository assetRepo = ctx.getBean(FixedAssetRepository.class);
            FixedAssetDepreciationScheduleRepository schedRepo = ctx.getBean(FixedAssetDepreciationScheduleRepository.class);
            FixedAssetCategoryService categoryService = ctx.getBean(FixedAssetCategoryService.class);
            FixedAssetService assetService = ctx.getBean(FixedAssetService.class);
            FixedAssetDepreciationScheduleService schedService = ctx.getBean(FixedAssetDepreciationScheduleService.class);

            Organization orgA = createOrg(orgRepo, "11D Org A");
            Organization orgB = createOrg(orgRepo, "11D Org B");

            String suffix = UUID.randomUUID().toString().substring(0, 8);
            User ownerA = createUser(userRepo, "owner11d-" + suffix + "@example.com");
            User memberA = createUser(userRepo, "member11d-" + suffix + "@example.com");
            User ownerB = createUser(userRepo, "owner11db-" + suffix + "@example.com");
            addMember(memberRepo, orgA.getId(), ownerA.getId(), "OWNER");
            addMember(memberRepo, orgA.getId(), memberA.getId(), "MEMBER");
            addMember(memberRepo, orgB.getId(), ownerB.getId(), "OWNER");

            String ownerAToken = jwt.generateToken(ownerA.getId(), ownerA.getEmail());
            String memberAToken = jwt.generateToken(memberA.getId(), memberA.getEmail());
            String ownerBToken = jwt.generateToken(ownerB.getId(), ownerB.getEmail());

            FinancialYear fy = new FinancialYear();
            fy.setOrganizationId(orgA.getId());
            fy.setName("FY-11D");
            fy.setStartDate(LocalDate.of(2026, 4, 1));
            fy.setEndDate(LocalDate.of(2027, 3, 31));
            fy = fyRepo.saveAndFlush(fy);

            AccountingPeriod period = new AccountingPeriod();
            period.setOrganizationId(orgA.getId());
            period.setFinancialYearId(fy.getId());
            period.setPeriodNumber(1);
            period.setPeriodName("FY26-27");
            period.setStartDate(LocalDate.of(2026, 4, 1));
            period.setEndDate(LocalDate.of(2027, 3, 31));
            period.setClosed(false);
            periodRepo.saveAndFlush(period);

            ChartOfAccount assetAcc = saveCoa(coaRepo, orgA.getId(), "1510", "IT Asset", AccountType.ASSET, NormalBalance.DEBIT);
            ChartOfAccount accumAcc = saveCoa(coaRepo, orgA.getId(), "1590", "Accum Depr", AccountType.ASSET, NormalBalance.CREDIT);
            ChartOfAccount expAcc = saveCoa(coaRepo, orgA.getId(), "5510", "Depr Exp", AccountType.EXPENSE, NormalBalance.DEBIT);
            ChartOfAccount dispAcc = saveCoa(coaRepo, orgA.getId(), "5590", "Disp Loss", AccountType.EXPENSE, NormalBalance.DEBIT);
            ChartOfAccount bankAcc = saveCoa(coaRepo, orgA.getId(), "1020", "Bank", AccountType.ASSET, NormalBalance.DEBIT);

            FixedAssetCategoryRequest catReq = new FixedAssetCategoryRequest();
            catReq.setCode("IT-11D");
            catReq.setName("IT Equipment");
            catReq.setDefaultMethod(DepreciationMethod.SLM);
            catReq.setDefaultUsefulLifeMonths(12);
            catReq.setDefaultResidualPercent(BigDecimal.ZERO);
            catReq.setAssetAccountId(assetAcc.getId());
            catReq.setAccumDeprAccountId(accumAcc.getId());
            catReq.setDeprExpenseAccountId(expAcc.getId());
            catReq.setDisposalGainLossAccountId(dispAcc.getId());
            FixedAssetCategoryResponse cat = categoryService.createCategory(orgA.getId(), catReq, ownerA.getId(), ownerA.getEmail());

            // 1. DRAFT asset cannot generate schedule
            FixedAssetRequest assetReq = new FixedAssetRequest();
            assetReq.setCategoryId(cat.getId());
            assetReq.setAssetCode("FA-11D-001");
            assetReq.setName("Server Rack");
            assetReq.setAcquisitionDate(LocalDate.of(2026, 4, 1));
            assetReq.setCost(new BigDecimal("120000.0000"));
            FixedAssetResponse draftAsset = assetService.createAsset(orgA.getId(), assetReq, ownerA.getId(), ownerA.getEmail());

            DepreciationScheduleGenerateRequest genReq = new DepreciationScheduleGenerateRequest();
            genReq.setEndDate(LocalDate.of(2026, 6, 30));
            assertThrows(IllegalStateException.class, () -> schedService.generateSchedule(
                    orgA.getId(), draftAsset.getId(), genReq, ownerA.getId(), ownerA.getEmail()));

            // Capitalize asset
            FixedAssetCapitalizeRequest capReq = new FixedAssetCapitalizeRequest();
            capReq.setSourceType(CapitalizationSource.DIRECT_ACQUISITION);
            capReq.setFundingAccountId(bankAcc.getId());
            capReq.setCapitalizationDate(LocalDate.of(2026, 4, 1));
            capReq.setCapitalizationAmount(new BigDecimal("120000.0000"));
            assetService.capitalizeAsset(orgA.getId(), draftAsset.getId(), capReq, ownerA.getId(), ownerA.getEmail());

            // 2. Preview does not persist
            genReq.setPreviewOnly(true);
            List<DepreciationScheduleLineResponse> preview = schedService.generateSchedule(
                    orgA.getId(), draftAsset.getId(), genReq, ownerA.getId(), ownerA.getEmail());
            assertEquals(3, preview.size());
            assertTrue(schedService.getSchedule(orgA.getId(), draftAsset.getId(), false).isEmpty());

            // 3. Save v1 (Apr, May, Jun 2026 -> 10,000/month)
            genReq.setPreviewOnly(false);
            List<DepreciationScheduleLineResponse> v1 = schedService.generateSchedule(
                    orgA.getId(), draftAsset.getId(), genReq, ownerA.getId(), ownerA.getEmail());
            assertEquals(3, v1.size());
            assertEquals(1, v1.get(0).getScheduleVersion());

            // Mark Period 1 (Apr 2026) as POSTED, then regenerate prospectively with WDV 24% through Jul 2026
            FixedAssetDepreciationSchedule aprRow = schedRepo.findById(v1.get(0).getId()).orElseThrow();
            aprRow.setStatus(DepreciationScheduleStatus.POSTED);
            schedRepo.saveAndFlush(aprRow);

            DepreciationScheduleGenerateRequest regenReq = new DepreciationScheduleGenerateRequest();
            regenReq.setEndDate(LocalDate.of(2026, 7, 31));
            regenReq.setMethod(DepreciationMethod.WDV);
            regenReq.setWdvAnnualRate(new BigDecimal("24.0000"));
            List<DepreciationScheduleLineResponse> v2 = schedService.generateSchedule(
                    orgA.getId(), draftAsset.getId(), regenReq, ownerA.getId(), ownerA.getEmail());

            // Period 1 (POSTED v1) preserved, Periods 2..4 (May..Jul) are PLANNED v2
            assertEquals(4, v2.size());
            assertEquals(DepreciationScheduleStatus.POSTED, v2.get(0).getStatus());
            assertEquals(1, v2.get(0).getScheduleVersion());
            assertEquals(DepreciationScheduleStatus.PLANNED, v2.get(1).getStatus());
            assertEquals(2, v2.get(1).getScheduleVersion());
            assertEquals(new BigDecimal("110000.0000"), v2.get(1).getOpeningNbv());

            // Old v1 May & Jun are SUPERSEDED
            List<DepreciationScheduleLineResponse> allWithSuperseded = schedService.getSchedule(orgA.getId(), draftAsset.getId(), true);
            long supersededCount = allWithSuperseded.stream()
                    .filter(l -> l.getStatus() == DepreciationScheduleStatus.SUPERSEDED).count();
            assertEquals(2, supersededCount);

            // 4. DB-level unique active month constraint rejects duplicate active month
            FixedAssetDepreciationSchedule dupMonth = new FixedAssetDepreciationSchedule();
            dupMonth.setOrganizationId(orgA.getId());
            dupMonth.setAssetId(draftAsset.getId());
            dupMonth.setScheduleVersion(99);
            dupMonth.setPeriodNumber(99);
            dupMonth.setPeriodYear(2026);
            dupMonth.setPeriodMonth(5); // May 2026 already PLANNED in v2!
            dupMonth.setPeriodStartDate(LocalDate.of(2026, 5, 1));
            dupMonth.setPeriodEndDate(LocalDate.of(2026, 5, 31));
            dupMonth.setOpeningNbv(new BigDecimal("110000.0000"));
            dupMonth.setDepreciationAmount(new BigDecimal("1000.0000"));
            dupMonth.setClosingAccumulatedDepreciation(new BigDecimal("11000.0000"));
            dupMonth.setClosingNbv(new BigDecimal("109000.0000"));
            dupMonth.setCalculationMethod(DepreciationMethod.SLM);
            dupMonth.setStatus(DepreciationScheduleStatus.PLANNED);
            assertThrows(DataIntegrityViolationException.class, () -> schedRepo.saveAndFlush(dupMonth));

            // 5. Concurrent generation serializes cleanly with no duplicate active months
            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch latch = new CountDownLatch(1);
            Future<?> f1 = pool.submit(() -> {
                latch.await();
                DepreciationScheduleGenerateRequest r = new DepreciationScheduleGenerateRequest();
                r.setEndDate(LocalDate.of(2026, 8, 31));
                return schedService.generateSchedule(orgA.getId(), draftAsset.getId(), r, ownerA.getId(), ownerA.getEmail());
            });
            Future<?> f2 = pool.submit(() -> {
                latch.await();
                DepreciationScheduleGenerateRequest r = new DepreciationScheduleGenerateRequest();
                r.setEndDate(LocalDate.of(2026, 8, 31));
                return schedService.generateSchedule(orgA.getId(), draftAsset.getId(), r, ownerA.getId(), ownerA.getEmail());
            });
            latch.countDown();
            f1.get(20, TimeUnit.SECONDS);
            f2.get(20, TimeUnit.SECONDS);
            pool.shutdown();

            List<DepreciationScheduleLineResponse> finalActive = schedService.getSchedule(orgA.getId(), draftAsset.getId(), false);
            assertEquals(5, finalActive.size()); // Apr (POSTED) + May, Jun, Jul, Aug (PLANNED)

            // 6. DISPOSED asset restriction
            FixedAsset assetEntity = assetRepo.findByIdAndOrganizationId(draftAsset.getId(), orgA.getId()).orElseThrow();
            assetEntity.setStatus(FixedAssetStatus.DISPOSED);
            assetEntity = assetRepo.saveAndFlush(assetEntity);
            assertThrows(IllegalStateException.class, () -> schedService.generateSchedule(
                    orgA.getId(), draftAsset.getId(), genReq, ownerA.getId(), ownerA.getEmail()));
            assetEntity.setStatus(FixedAssetStatus.ACTIVE);
            assetEntity = assetRepo.saveAndFlush(assetEntity);

            // 7. HTTP RBAC & Cross-Tenant Checks
            String base = "/api/accounting/fixed-assets/assets/" + draftAsset.getId();
            mockMvc.perform(get(base + "/schedule/summary")
                            .param("organizationId", orgA.getId().toString())
                            .header("Authorization", "Bearer " + memberAToken)
                            .header("X-Org-Id", orgA.getId().toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.assetCode", is("FA-11D-001")));

            mockMvc.perform(post(base + "/schedule/generate")
                            .param("organizationId", orgA.getId().toString())
                            .header("Authorization", "Bearer " + memberAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"endDate\":\"2026-09-30\",\"previewOnly\":false}"))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post(base + "/schedule/generate")
                            .param("organizationId", orgA.getId().toString())
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"endDate\":\"2026-09-30\",\"previewOnly\":false}"))
                    .andExpect(status().isOk());

            mockMvc.perform(get(base + "/schedule")
                            .param("organizationId", orgA.getId().toString())
                            .header("Authorization", "Bearer " + ownerBToken)
                            .header("X-Org-Id", orgA.getId().toString()))
                    .andExpect(status().isForbidden());
        }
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
