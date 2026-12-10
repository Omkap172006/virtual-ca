package com.virtualca.fixedassets;

import com.virtualca.dto.PaginatedResponse;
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
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Disposable PostgreSQL 17 integration test for Stage 11G Fixed Asset Reports, Exports & Lifecycle Hardening.
 */
class Stage11GFixedAssetReportsPostgresIntegrationTest {

    @Test
    void stage11gReportsExportsFormulaInjectionAndLifecycleReconciliation_verifiedOnRealPostgres() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL Stage 11G test");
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
            FixedAssetCategoryService categoryService = ctx.getBean(FixedAssetCategoryService.class);
            FixedAssetService assetService = ctx.getBean(FixedAssetService.class);
            FixedAssetDepreciationScheduleService schedService = ctx.getBean(FixedAssetDepreciationScheduleService.class);
            FixedAssetDepreciationPostingService postingService = ctx.getBean(FixedAssetDepreciationPostingService.class);
            FixedAssetDisposalService disposalService = ctx.getBean(FixedAssetDisposalService.class);
            FixedAssetReportService reportService = ctx.getBean(FixedAssetReportService.class);

            Organization orgA = createOrg(orgRepo, "11G Org A");
            Organization orgB = createOrg(orgRepo, "11G Org B");

            String suffix = UUID.randomUUID().toString().substring(0, 8);
            User ownerA = createUser(userRepo, "owner11g-" + suffix + "@example.com");
            User memberA = createUser(userRepo, "member11g-" + suffix + "@example.com");
            User ownerB = createUser(userRepo, "owner11gb-" + suffix + "@example.com");
            addMember(memberRepo, orgA.getId(), ownerA.getId(), "OWNER");
            addMember(memberRepo, orgA.getId(), memberA.getId(), "MEMBER");
            addMember(memberRepo, orgB.getId(), ownerB.getId(), "OWNER");

            String memberAToken = jwt.generateToken(memberA.getId(), memberA.getEmail());
            String ownerBToken = jwt.generateToken(ownerB.getId(), ownerB.getEmail());

            FinancialYear fy = new FinancialYear();
            fy.setOrganizationId(orgA.getId());
            fy.setName("FY-11G");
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
            ChartOfAccount dispAcc = saveCoa(coaRepo, orgA.getId(), "5590", "Disp Gain/Loss", AccountType.EXPENSE, NormalBalance.DEBIT);
            ChartOfAccount bankAcc = saveCoa(coaRepo, orgA.getId(), "1020", "Bank", AccountType.ASSET, NormalBalance.DEBIT);

            FixedAssetCategoryRequest catReq = new FixedAssetCategoryRequest();
            catReq.setCode("IT-11G");
            catReq.setName("IT Equipment");
            catReq.setDefaultMethod(DepreciationMethod.SLM);
            catReq.setDefaultUsefulLifeMonths(12);
            catReq.setDefaultResidualPercent(BigDecimal.ZERO);
            catReq.setAssetAccountId(assetAcc.getId());
            catReq.setAccumDeprAccountId(accumAcc.getId());
            catReq.setDeprExpenseAccountId(expAcc.getId());
            catReq.setDisposalGainLossAccountId(dispAcc.getId());
            FixedAssetCategoryResponse cat = categoryService.createCategory(orgA.getId(), catReq, ownerA.getId(), ownerA.getEmail());

            // Create Asset 1 with formula-injection attempt in name
            FixedAssetRequest a1Req = new FixedAssetRequest();
            a1Req.setCategoryId(cat.getId());
            a1Req.setAssetCode("FA-11G-01");
            a1Req.setName("=CMD|'/C calc'!A0");
            a1Req.setAcquisitionDate(LocalDate.of(2026, 4, 1));
            a1Req.setCost(new BigDecimal("120000.0000"));
            FixedAssetResponse a1 = assetService.createAsset(orgA.getId(), a1Req, ownerA.getId(), ownerA.getEmail());

            FixedAssetCapitalizeRequest cap1 = new FixedAssetCapitalizeRequest();
            cap1.setSourceType(CapitalizationSource.DIRECT_ACQUISITION);
            cap1.setFundingAccountId(bankAcc.getId());
            cap1.setCapitalizationDate(LocalDate.of(2026, 4, 1));
            cap1.setCapitalizationAmount(new BigDecimal("120000.0000"));
            assetService.capitalizeAsset(orgA.getId(), a1.getId(), cap1, ownerA.getId(), ownerA.getEmail());

            // Generate schedule & post Apr 2026 (10,000)
            DepreciationScheduleGenerateRequest genReq = new DepreciationScheduleGenerateRequest();
            genReq.setEndDate(LocalDate.of(2026, 5, 31));
            List<DepreciationScheduleLineResponse> sched = schedService.generateSchedule(
                    orgA.getId(), a1.getId(), genReq, ownerA.getId(), ownerA.getEmail());

            DepreciationPostRequest postApr = new DepreciationPostRequest();
            postApr.setScheduleLineIds(List.of(sched.get(0).getId()));
            postApr.setPostingDate(LocalDate.of(2026, 4, 30));
            postingService.postDepreciation(orgA.getId(), postApr, ownerA.getId(), ownerA.getEmail());

            // Summary before disposal: Cost 120,000, Accum 10,000, NBV 110,000
            FixedAssetSummaryReportResponse sum1 = reportService.getSummary(orgA.getId(), LocalDate.of(2026, 4, 1), LocalDate.of(2026, 5, 31));
            assertEquals(new BigDecimal("120000.0000"), sum1.getTotalAssetCost());
            assertEquals(new BigDecimal("10000.0000"), sum1.getTotalAccumulatedDepreciation());
            assertEquals(new BigDecimal("110000.0000"), sum1.getTotalNetBookValue());
            assertEquals(new BigDecimal("10000.0000"), sum1.getPeriodDepreciationPosted());
            assertEquals(1, sum1.getActiveCount());

            // Create & capitalize Asset 2 (60,000), then dispose at 65,000 (Gain 5,000)
            FixedAssetRequest a2Req = new FixedAssetRequest();
            a2Req.setCategoryId(cat.getId());
            a2Req.setAssetCode("FA-11G-02");
            a2Req.setName("Projector");
            a2Req.setAcquisitionDate(LocalDate.of(2026, 4, 10));
            a2Req.setCost(new BigDecimal("60000.0000"));
            FixedAssetResponse a2 = assetService.createAsset(orgA.getId(), a2Req, ownerA.getId(), ownerA.getEmail());

            FixedAssetCapitalizeRequest cap2 = new FixedAssetCapitalizeRequest();
            cap2.setSourceType(CapitalizationSource.DIRECT_ACQUISITION);
            cap2.setFundingAccountId(bankAcc.getId());
            cap2.setCapitalizationDate(LocalDate.of(2026, 4, 10));
            cap2.setCapitalizationAmount(new BigDecimal("60000.0000"));
            assetService.capitalizeAsset(orgA.getId(), a2.getId(), cap2, ownerA.getId(), ownerA.getEmail());

            FixedAssetDisposalRequest dispReq = new FixedAssetDisposalRequest();
            dispReq.setDisposalType(DisposalType.SALE);
            dispReq.setDisposalDate(LocalDate.of(2026, 5, 10));
            dispReq.setProceedsAmount(new BigDecimal("65000.0000"));
            dispReq.setProceedsAccountId(bankAcc.getId());
            dispReq.setReason("Upgraded");
            disposalService.disposeAsset(orgA.getId(), a2.getId(), dispReq, ownerA.getId(), ownerA.getEmail());

            // Summary after disposal: On-book cost still 120,000 (a1), disposedCount = 1, disposal gain = 5,000
            FixedAssetSummaryReportResponse sum2 = reportService.getSummary(orgA.getId(), LocalDate.of(2026, 4, 1), LocalDate.of(2026, 5, 31));
            assertEquals(new BigDecimal("120000.0000"), sum2.getTotalAssetCost());
            assertEquals(1, sum2.getDisposedCount());
            assertEquals(new BigDecimal("5000.0000"), sum2.getPeriodDisposalGainLoss());

            // Movement report has Capitalizations (2), Depreciation (1), Disposal (1) = 4
            PaginatedResponse<FixedAssetMovementReportItem> movements = reportService.getMovementReport(
                    orgA.getId(), null, null, LocalDate.of(2026, 4, 1), LocalDate.of(2026, 5, 31), 0, 20);
            assertEquals(4, movements.getTotalElements());

            // Empty-result filter check
            PaginatedResponse<FixedAssetResponse> emptyReg = reportService.getRegisterReport(
                    orgA.getId(), null, FixedAssetStatus.WRITTEN_OFF, null, null, null, "assetCode", "asc", 0, 20);
            assertEquals(0, emptyReg.getTotalElements());

            // HTTP RBAC & Exports (CSV, XLSX, PDF) + Formula-Injection verification
            String base = "/api/accounting/fixed-assets/reports";
            mockMvc.perform(get(base + "/summary")
                            .param("organizationId", orgA.getId().toString())
                            .header("Authorization", "Bearer " + memberAToken)
                            .header("X-Org-Id", orgA.getId().toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.activeCount", is(1)));

            mockMvc.perform(get(base + "/register/export")
                            .param("organizationId", orgA.getId().toString())
                            .header("Authorization", "Bearer " + ownerBToken)
                            .header("X-Org-Id", orgA.getId().toString()))
                    .andExpect(status().isForbidden());

            MvcResult csvRes = mockMvc.perform(get(base + "/register/export")
                            .param("organizationId", orgA.getId().toString())
                            .param("format", "csv")
                            .header("Authorization", "Bearer " + memberAToken)
                            .header("X-Org-Id", orgA.getId().toString()))
                    .andExpect(status().isOk())
                    .andReturn();
            String csvText = new String(csvRes.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
            assertTrue(csvText.contains("'=CMD|'/C calc'!A0"), "CSV must escape leading '=' formula injection");

            MvcResult xlsxRes = mockMvc.perform(get(base + "/register/export")
                            .param("organizationId", orgA.getId().toString())
                            .param("format", "xlsx")
                            .header("Authorization", "Bearer " + memberAToken)
                            .header("X-Org-Id", orgA.getId().toString()))
                    .andExpect(status().isOk())
                    .andReturn();
            try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsxRes.getResponse().getContentAsByteArray()))) {
                assertEquals("'=CMD|'/C calc'!A0", wb.getSheetAt(0).getRow(4).getCell(1).getStringCellValue());
            }

            MvcResult pdfRes = mockMvc.perform(get(base + "/disposals/export")
                            .param("organizationId", orgA.getId().toString())
                            .param("format", "pdf")
                            .header("Authorization", "Bearer " + memberAToken)
                            .header("X-Org-Id", orgA.getId().toString()))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType("application/pdf"))
                    .andReturn();
            byte[] pdfBytes = pdfRes.getResponse().getContentAsByteArray();
            assertTrue(pdfBytes.length > 100 && new String(pdfBytes, 0, 4, StandardCharsets.US_ASCII).equals("%PDF"));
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
