package com.virtualca.fixedassets;

import com.virtualca.dto.accounting.fixedassets.FixedAssetCategoryRequest;
import com.virtualca.dto.accounting.fixedassets.FixedAssetCategoryResponse;
import com.virtualca.dto.accounting.fixedassets.FixedAssetRequest;
import com.virtualca.dto.accounting.fixedassets.FixedAssetResponse;
import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.accounting.FixedAssetCategoryRepository;
import com.virtualca.repository.accounting.FixedAssetRepository;
import com.virtualca.repository.accounting.SupplierRepository;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.service.accounting.FixedAssetCategoryService;
import com.virtualca.service.accounting.FixedAssetService;
import jakarta.servlet.Filter;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Disposable PostgreSQL 17 integration test for Stage 11A Fixed Assets Foundation (V23).
 */
class V23FixedAssetsPostgresIntegrationTest {

    @Test
    void v23FixedAssets_migrationSchemaConstraintsServicesAndHttpSecurity_verifiedOnRealPostgres() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL Stage 11A test");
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
            SupplierRepository supplierRepo = ctx.getBean(SupplierRepository.class);
            FixedAssetCategoryRepository catRepo = ctx.getBean(FixedAssetCategoryRepository.class);
            FixedAssetRepository assetRepo = ctx.getBean(FixedAssetRepository.class);
            FixedAssetCategoryService categoryService = ctx.getBean(FixedAssetCategoryService.class);
            FixedAssetService assetService = ctx.getBean(FixedAssetService.class);
            JdbcTemplate jdbc = ctx.getBean(JdbcTemplate.class);

            Organization orgA = createOrg(orgRepo, "11A Org A");
            Organization orgB = createOrg(orgRepo, "11A Org B");

            String suffix = UUID.randomUUID().toString().substring(0, 8);
            User ownerA = createUser(userRepo, "owner11a-" + suffix + "@example.com");
            User memberA = createUser(userRepo, "member11a-" + suffix + "@example.com");
            User ownerB = createUser(userRepo, "owner11b-" + suffix + "@example.com");

            addMember(memberRepo, orgA.getId(), ownerA.getId(), "OWNER");
            addMember(memberRepo, orgA.getId(), memberA.getId(), "MEMBER");
            addMember(memberRepo, orgB.getId(), ownerB.getId(), "OWNER");

            String ownerAToken = jwt.generateToken(ownerA.getId(), ownerA.getEmail());
            String memberAToken = jwt.generateToken(memberA.getId(), memberA.getEmail());
            String ownerBToken = jwt.generateToken(ownerB.getId(), ownerB.getEmail());

            ChartOfAccount assetAccA = saveCoa(coaRepo, orgA.getId(), "1510", "IT Hardware", AccountType.ASSET, NormalBalance.DEBIT);
            ChartOfAccount accumAccA = saveCoa(coaRepo, orgA.getId(), "1590", "Accum Depr IT", AccountType.ASSET, NormalBalance.CREDIT);
            ChartOfAccount expAccA = saveCoa(coaRepo, orgA.getId(), "5510", "Depr Expense IT", AccountType.EXPENSE, NormalBalance.DEBIT);
            ChartOfAccount dispAccA = saveCoa(coaRepo, orgA.getId(), "5590", "Disposal Loss/Gain", AccountType.EXPENSE, NormalBalance.DEBIT);

            ChartOfAccount assetAccB = saveCoa(coaRepo, orgB.getId(), "1510", "Org B Asset", AccountType.ASSET, NormalBalance.DEBIT);

            Supplier supplierA = new Supplier();
            supplierA.setOrganizationId(orgA.getId());
            supplierA.setSupplierCode("SUP-DELL");
            supplierA.setName("Dell India Pvt Ltd");
            supplierA.setActive(true);
            supplierA = supplierRepo.saveAndFlush(supplierA);

            // 1. Service-layer category & asset creation
            FixedAssetCategoryRequest catReq = new FixedAssetCategoryRequest();
            catReq.setCode("IT-HW");
            catReq.setName("IT Hardware");
            catReq.setDefaultMethod(DepreciationMethod.SLM);
            catReq.setDefaultUsefulLifeMonths(36);
            catReq.setDefaultResidualPercent(new BigDecimal("5.0000"));
            catReq.setAssetAccountId(assetAccA.getId());
            catReq.setAccumDeprAccountId(accumAccA.getId());
            catReq.setDeprExpenseAccountId(expAccA.getId());
            catReq.setDisposalGainLossAccountId(dispAccA.getId());

            FixedAssetCategoryResponse createdCat = categoryService.createCategory(
                    orgA.getId(), catReq, ownerA.getId(), ownerA.getEmail());
            assertNotNull(createdCat.getId());
            assertEquals("IT-HW", createdCat.getCode());

            FixedAssetRequest assetReq = new FixedAssetRequest();
            assetReq.setCategoryId(createdCat.getId());
            assetReq.setAssetCode("FA-LAP-001");
            assetReq.setName("ThinkPad X1 Carbon");
            assetReq.setSerialNumber("SN-X1-9988");
            assetReq.setSupplierId(supplierA.getId());
            assetReq.setAcquisitionDate(LocalDate.of(2026, 4, 10));
            assetReq.setCapitalizationDate(LocalDate.of(2026, 4, 15));
            assetReq.setCost(new BigDecimal("120000.0000"));

            FixedAssetResponse createdAsset = assetService.createAsset(
                    orgA.getId(), assetReq, ownerA.getId(), ownerA.getEmail());
            assertEquals("FA-LAP-001", createdAsset.getAssetCode());
            assertEquals(new BigDecimal("6000.0000"), createdAsset.getResidualValue());
            assertEquals(new BigDecimal("0.0000"), createdAsset.getAccumulatedDepreciation());
            assertEquals(FixedAssetStatus.DRAFT, createdAsset.getStatus());

            // Referenced category cannot change GL mappings or be deactivated
            catReq.setIsActive(false);
            catReq.setVersion(createdCat.getVersion());
            assertThrows(IllegalStateException.class, () -> categoryService.updateCategory(
                    orgA.getId(), createdCat.getId(), catReq, ownerA.getId(), ownerA.getEmail()));

            // 2. DB-level tenant-safe composite FK enforcement (cross-org GL account or category rejected by Postgres)
            FixedAssetCategory badCrossOrgCat = new FixedAssetCategory();
            badCrossOrgCat.setOrganizationId(orgA.getId());
            badCrossOrgCat.setCode("BAD-CROSS");
            badCrossOrgCat.setName("Cross Org");
            badCrossOrgCat.setDefaultMethod(DepreciationMethod.SLM);
            badCrossOrgCat.setDefaultUsefulLifeMonths(24);
            badCrossOrgCat.setDefaultResidualPercent(BigDecimal.ZERO);
            badCrossOrgCat.setAssetAccountId(assetAccB.getId()); // belongs to Org B!
            badCrossOrgCat.setAccumDeprAccountId(accumAccA.getId());
            badCrossOrgCat.setDeprExpenseAccountId(expAccA.getId());
            badCrossOrgCat.setDisposalGainLossAccountId(dispAccA.getId());
            assertThrows(DataIntegrityViolationException.class, () -> catRepo.saveAndFlush(badCrossOrgCat));

            FixedAsset badCrossOrgAsset = new FixedAsset();
            badCrossOrgAsset.setOrganizationId(orgB.getId()); // Org B asset referencing Org A category!
            badCrossOrgAsset.setCategoryId(createdCat.getId());
            badCrossOrgAsset.setAssetCode("FA-CROSS");
            badCrossOrgAsset.setName("Cross Asset");
            badCrossOrgAsset.setAcquisitionDate(LocalDate.of(2026, 4, 1));
            badCrossOrgAsset.setCost(new BigDecimal("10000.0000"));
            badCrossOrgAsset.setResidualValue(BigDecimal.ZERO);
            badCrossOrgAsset.setUsefulLifeMonths(12);
            badCrossOrgAsset.setDepreciationMethod(DepreciationMethod.SLM);
            badCrossOrgAsset.setAccumulatedDepreciation(BigDecimal.ZERO);
            badCrossOrgAsset.setStatus(FixedAssetStatus.DRAFT);
            assertThrows(DataIntegrityViolationException.class, () -> assetRepo.saveAndFlush(badCrossOrgAsset));

            // 3. HTTP RBAC & Tenant Isolation via MockMvc
            String base = "/api/accounting/fixed-assets";

            // Unauthenticated -> 401
            mockMvc.perform(get(base + "/categories")
                            .param("organizationId", orgA.getId().toString())
                            .header("X-Org-Id", orgA.getId().toString()))
                    .andExpect(status().isUnauthorized());

            // MEMBER can read categories and assets
            mockMvc.perform(get(base + "/categories")
                            .param("organizationId", orgA.getId().toString())
                            .header("Authorization", "Bearer " + memberAToken)
                            .header("X-Org-Id", orgA.getId().toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].code", is("IT-HW")));

            mockMvc.perform(get(base + "/assets")
                            .param("organizationId", orgA.getId().toString())
                            .param("search", "ThinkPad")
                            .header("Authorization", "Bearer " + memberAToken)
                            .header("X-Org-Id", orgA.getId().toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content", hasSize(1)))
                    .andExpect(jsonPath("$.content[0].assetCode", is("FA-LAP-001")));

            // MEMBER cannot create/update -> 403
            String memberCatJson = String.format(
                    "{\"code\":\"OFF-EQ\",\"name\":\"Office\",\"defaultUsefulLifeMonths\":60," +
                            "\"assetAccountId\":\"%s\",\"accumDeprAccountId\":\"%s\"," +
                            "\"deprExpenseAccountId\":\"%s\",\"disposalGainLossAccountId\":\"%s\"}",
                    assetAccA.getId(), accumAccA.getId(), expAccA.getId(), dispAccA.getId());
            mockMvc.perform(post(base + "/categories")
                            .param("organizationId", orgA.getId().toString())
                            .header("Authorization", "Bearer " + memberAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(memberCatJson))
                    .andExpect(status().isForbidden());

            // OWNER can create via HTTP
            mockMvc.perform(post(base + "/categories")
                            .param("organizationId", orgA.getId().toString())
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(memberCatJson))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code", is("OFF-EQ")));

            // Cross-tenant OWNER B cannot access Org A's resources
            mockMvc.perform(get(base + "/assets/" + createdAsset.getId())
                            .param("organizationId", orgA.getId().toString())
                            .header("Authorization", "Bearer " + ownerBToken)
                            .header("X-Org-Id", orgA.getId().toString()))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get(base + "/assets/" + createdAsset.getId())
                            .param("organizationId", orgB.getId().toString())
                            .header("Authorization", "Bearer " + ownerBToken)
                            .header("X-Org-Id", orgB.getId().toString()))
                    .andExpect(status().isNotFound());

            // Audit events recorded
            Integer auditCount = jdbc.queryForObject(
                    "SELECT COUNT(*) FROM audit_log WHERE organization_id = ? AND event_type IN ('FIXED_ASSET_CATEGORY_CREATED', 'FIXED_ASSET_CREATED')",
                    Integer.class,
                    orgA.getId());
            assertNotNull(auditCount);
            assertTrue(auditCount >= 2);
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
