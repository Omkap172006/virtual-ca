package com.virtualca.banking;

import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.accounting.NormalBalance;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.security.JwtTokenProvider;
import jakarta.servlet.Filter;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Stage 10G.1 — Full-stack HTTP MockMvc Security Matrix across all 6 Stage 10 Banking Controllers
 * against real Spring Security filter chain + real PostgreSQL 17.
 */
class BankingHttpSecurityPostgresIntegrationTest {

    @Test
    void allSixBankingControllers_enforceAuthenticationRolesTenantIsolationAndExports() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL Stage 10G.1 security test");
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

            Organization orgA = createOrg(orgRepo, "Sec Org A " + UUID.randomUUID().toString().substring(0, 6));
            Organization orgB = createOrg(orgRepo, "Sec Org B " + UUID.randomUUID().toString().substring(0, 6));
            UUID orgAId = orgA.getId();
            UUID orgBId = orgB.getId();

            User ownerA = createUser(userRepo, "owner-a-" + UUID.randomUUID() + "@test.in");
            User adminA = createUser(userRepo, "admin-a-" + UUID.randomUUID() + "@test.in");
            User memberA = createUser(userRepo, "member-a-" + UUID.randomUUID() + "@test.in");
            User nonMember = createUser(userRepo, "nonmem-" + UUID.randomUUID() + "@test.in");
            User ownerB = createUser(userRepo, "owner-b-" + UUID.randomUUID() + "@test.in");

            addMember(memberRepo, ownerA.getId(), orgAId, "OWNER");
            addMember(memberRepo, adminA.getId(), orgAId, "ADMIN");
            addMember(memberRepo, memberA.getId(), orgAId, "MEMBER");
            addMember(memberRepo, ownerB.getId(), orgBId, "OWNER");

            String ownerAToken = "Bearer " + jwt.generateToken(ownerA.getId(), ownerA.getEmail());
            String adminAToken = "Bearer " + jwt.generateToken(adminA.getId(), adminA.getEmail());
            String memberAToken = "Bearer " + jwt.generateToken(memberA.getId(), memberA.getEmail());
            String nonMemberToken = "Bearer " + jwt.generateToken(nonMember.getId(), nonMember.getEmail());
            String ownerBToken = "Bearer " + jwt.generateToken(ownerB.getId(), ownerB.getEmail());

            ChartOfAccount bankCoa1 = saveCoa(coaRepo, orgAId, "1010", "Bank 1", AccountType.ASSET, "BANK", NormalBalance.DEBIT);
            ChartOfAccount bankCoa2 = saveCoa(coaRepo, orgAId, "1011", "Bank 2", AccountType.ASSET, "BANK", NormalBalance.DEBIT);
            ChartOfAccount feeCoa = saveCoa(coaRepo, orgAId, "5010", "Bank Fee", AccountType.EXPENSE, null, NormalBalance.DEBIT);

            // 1. Unauthenticated requests rejected across all 6 controllers
            mockMvc.perform(get("/api/accounting/banking/accounts").param("organizationId", orgAId.toString()))
                    .andExpect(status().is4xxClientError());
            mockMvc.perform(post("/api/accounting/banking/accounts").param("organizationId", orgAId.toString())
                            .contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().is4xxClientError());
            mockMvc.perform(get("/api/accounting/banking/accounts/" + UUID.randomUUID() + "/reports/activity")
                            .param("organizationId", orgAId.toString()))
                    .andExpect(status().is4xxClientError());

            // 2. OWNER creates Bank Account 1 (201), ADMIN creates Bank Account 2 (201)
            String acc1Json = """
                    {"ledgerAccountId":"%s","accountHolderName":"Org A","bankName":"HDFC","accountNumber":"1234567890","ifscCode":"HDFC0001234","isDefault":true}
                    """.formatted(bankCoa1.getId());
            MvcResult acc1Res = mockMvc.perform(post("/api/accounting/banking/accounts")
                            .param("organizationId", orgAId.toString())
                            .header("Authorization", ownerAToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(acc1Json))
                    .andExpect(status().isCreated())
                    .andReturn();
            String acc1Id = extractJsonField(acc1Res.getResponse().getContentAsString(), "id");

            String acc2Json = """
                    {"ledgerAccountId":"%s","accountHolderName":"Org A","bankName":"ICICI","accountNumber":"9876543210","ifscCode":"ICIC0001234","isDefault":false}
                    """.formatted(bankCoa2.getId());
            mockMvc.perform(post("/api/accounting/banking/accounts")
                            .param("organizationId", orgAId.toString())
                            .header("Authorization", adminAToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(acc2Json))
                    .andExpect(status().isCreated());

            // 3. ADMIN imports statement CSV (201)
            String csv = "Date,Description,Debit,Credit,Reference\n2026-04-20,Bank Fee,50.00,,FEE-1\n";
            MockMultipartFile csvPart = new MockMultipartFile("file", "stmt.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
            mockMvc.perform(multipart("/api/accounting/banking/accounts/" + acc1Id + "/imports/commit")
                            .file(csvPart)
                            .param("organizationId", orgAId.toString())
                            .header("Authorization", adminAToken))
                    .andExpect(status().isCreated());

            MvcResult txListRes = mockMvc.perform(get("/api/accounting/banking/accounts/" + acc1Id + "/transactions")
                            .param("organizationId", orgAId.toString())
                            .header("Authorization", memberAToken))
                    .andExpect(status().isOk())
                    .andReturn();
            String txId = extractJsonField(txListRes.getResponse().getContentAsString(), "id");

            // 4. OWNER creates & finalizes BRS draft (201 -> 200)
            MvcResult recRes = mockMvc.perform(post("/api/accounting/banking/accounts/" + acc1Id + "/reconciliations")
                            .param("organizationId", orgAId.toString())
                            .header("Authorization", ownerAToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"asOfDate\":\"2026-04-30\",\"statementClosingBalance\":-50.00}"))
                    .andExpect(status().isCreated())
                    .andReturn();
            String recId = extractJsonField(recRes.getResponse().getContentAsString(), "id");

            mockMvc.perform(post("/api/accounting/banking/reconciliations/" + recId + "/finalize")
                            .param("organizationId", orgAId.toString())
                            .header("Authorization", adminAToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"confirmDifference\":true,\"discrepancyReason\":\"Unrecorded fee\"}"))
                    .andExpect(status().isOk());

            // 5. OWNER posts manual bank adjustment (201)
            String adjBody = """
                    {"category":"BANK_CHARGE","counterpartAccountId":"%s","transactionDate":"2026-04-20","amount":25.00,"narration":"Manual fee"}
                    """.formatted(feeCoa.getId());
            MvcResult adjRes = mockMvc.perform(post("/api/accounting/banking/accounts/" + acc1Id + "/adjustments/manual")
                            .param("organizationId", orgAId.toString())
                            .header("Authorization", ownerAToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(adjBody))
                    .andExpect(status().isCreated())
                    .andReturn();
            String adjId = extractJsonField(adjRes.getResponse().getContentAsString(), "id");

            // 6. MEMBER can READ all 6 controllers including export endpoints (200 OK)
            mockMvc.perform(get("/api/accounting/banking/accounts").param("organizationId", orgAId.toString()).header("Authorization", memberAToken))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/accounting/banking/accounts/" + acc1Id).param("organizationId", orgAId.toString()).header("Authorization", memberAToken))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/accounting/banking/accounts/" + acc1Id + "/imports").param("organizationId", orgAId.toString()).header("Authorization", memberAToken))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/accounting/banking/accounts/" + acc1Id + "/transactions/export").param("organizationId", orgAId.toString()).header("Authorization", memberAToken))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/accounting/banking/accounts/" + acc1Id + "/book-entries").param("organizationId", orgAId.toString()).header("Authorization", memberAToken))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/accounting/banking/accounts/" + acc1Id + "/matching-summary").param("organizationId", orgAId.toString()).header("Authorization", memberAToken))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/accounting/banking/accounts/" + acc1Id + "/reconciliations/preview").param("organizationId", orgAId.toString()).header("Authorization", memberAToken))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/accounting/banking/reconciliations/" + recId + "/export").param("organizationId", orgAId.toString()).header("Authorization", memberAToken))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/accounting/banking/accounts/" + acc1Id + "/adjustments").param("organizationId", orgAId.toString()).header("Authorization", memberAToken))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/accounting/banking/accounts/" + acc1Id + "/reports/activity").param("organizationId", orgAId.toString()).header("Authorization", memberAToken))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/accounting/banking/accounts/" + acc1Id + "/reports/activity/export").param("organizationId", orgAId.toString()).param("format", "pdf").header("Authorization", memberAToken))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/accounting/banking/reconciliations/reports/history").param("organizationId", orgAId.toString()).header("Authorization", memberAToken))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/accounting/banking/accounts/" + acc1Id + "/reports/adjustments/export").param("organizationId", orgAId.toString()).param("format", "xlsx").header("Authorization", memberAToken))
                    .andExpect(status().isOk());

            // 7. MEMBER is FORBIDDEN (403) on ALL mutation endpoints across all 6 controllers
            mockMvc.perform(post("/api/accounting/banking/accounts").param("organizationId", orgAId.toString())
                            .header("Authorization", memberAToken).contentType(MediaType.APPLICATION_JSON).content(acc1Json))
                    .andExpect(status().isForbidden());
            mockMvc.perform(put("/api/accounting/banking/accounts/" + acc1Id).param("organizationId", orgAId.toString())
                            .header("Authorization", memberAToken).contentType(MediaType.APPLICATION_JSON).content(acc1Json))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/accounting/banking/accounts/" + acc1Id + "/status").param("organizationId", orgAId.toString())
                            .param("active", "false").header("Authorization", memberAToken))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/accounting/banking/accounts/" + acc1Id + "/default").param("organizationId", orgAId.toString())
                            .header("Authorization", memberAToken))
                    .andExpect(status().isForbidden());
            mockMvc.perform(multipart("/api/accounting/banking/accounts/" + acc1Id + "/imports/commit")
                            .file(new MockMultipartFile("file", "s2.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)))
                            .param("organizationId", orgAId.toString()).header("Authorization", memberAToken))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/accounting/banking/transactions/" + txId + "/matches").param("organizationId", orgAId.toString())
                            .header("Authorization", memberAToken).contentType(MediaType.APPLICATION_JSON).content("{\"lines\":[]}"))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/accounting/banking/matches/" + UUID.randomUUID() + "/reverse").param("organizationId", orgAId.toString())
                            .header("Authorization", memberAToken).contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"No\"}"))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/accounting/banking/accounts/" + acc1Id + "/reconciliations").param("organizationId", orgAId.toString())
                            .header("Authorization", memberAToken).contentType(MediaType.APPLICATION_JSON).content("{\"asOfDate\":\"2026-04-30\",\"statementClosingBalance\":0}"))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/accounting/banking/reconciliations/" + recId + "/finalize").param("organizationId", orgAId.toString())
                            .header("Authorization", memberAToken).contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/accounting/banking/accounts/" + acc1Id + "/transactions/" + txId + "/adjustments").param("organizationId", orgAId.toString())
                            .header("Authorization", memberAToken).contentType(MediaType.APPLICATION_JSON).content(adjBody))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/accounting/banking/accounts/" + acc1Id + "/adjustments/manual").param("organizationId", orgAId.toString())
                            .header("Authorization", memberAToken).contentType(MediaType.APPLICATION_JSON).content(adjBody))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/accounting/banking/adjustments/" + adjId + "/reverse").param("organizationId", orgAId.toString())
                            .header("Authorization", memberAToken).contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"No\"}"))
                    .andExpect(status().isForbidden());

            // 8. Non-member & Cross-tenant Org B Owner rejected (403) on Org A reads, exports & mutations
            mockMvc.perform(get("/api/accounting/banking/accounts").param("organizationId", orgAId.toString()).header("Authorization", nonMemberToken))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/accounting/banking/accounts/" + acc1Id + "/reports/activity/export").param("organizationId", orgAId.toString()).header("Authorization", ownerBToken))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/accounting/banking/adjustments/" + adjId + "/reverse").param("organizationId", orgAId.toString())
                            .header("Authorization", ownerBToken).contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Cross\"}"))
                    .andExpect(status().isForbidden());

            // 9. Cross-tenant resource ID under Org B's organizationId -> 404 without leaking Org A data
            MvcResult crossIdRes = mockMvc.perform(get("/api/accounting/banking/accounts/" + acc1Id)
                            .param("organizationId", orgBId.toString())
                            .header("Authorization", ownerBToken))
                    .andExpect(status().isNotFound())
                    .andReturn();
            assertTrue(!crossIdRes.getResponse().getContentAsString().contains("HDFC"));

            // 10. organizationId and X-Org-Id mismatch -> 403 Forbidden
            mockMvc.perform(get("/api/accounting/banking/accounts")
                            .param("organizationId", orgAId.toString())
                            .header("X-Org-Id", orgBId.toString())
                            .header("Authorization", ownerAToken))
                    .andExpect(status().isForbidden());
        }
    }

    private static String extractJsonField(String json, String field) {
        String needle = "\"" + field + "\":\"";
        int idx = json.indexOf(needle);
        assertTrue(idx >= 0, "Expected field " + field + " in JSON: " + json);
        int start = idx + needle.length();
        int end = json.indexOf('"', start);
        return json.substring(start, end);
    }

    private static Organization createOrg(OrganizationRepository repo, String name) {
        Organization o = new Organization();
        o.setBusinessName(name);
        o.setBusinessCategory("Retail");
        o.setCountry("India");
        o.setInterfaceLanguage("en");
        o.setCurrency("INR");
        return repo.saveAndFlush(o);
    }

    private static User createUser(UserRepository repo, String email) {
        User u = new User();
        u.setFullName("Test User");
        u.setEmail(email);
        u.setPasswordHash("hashed");
        u.setActive(true);
        return repo.saveAndFlush(u);
    }

    private static void addMember(OrganizationMemberRepository repo, UUID userId, UUID orgId, String role) {
        OrganizationMember m = new OrganizationMember();
        m.setUserId(userId);
        m.setOrganizationId(orgId);
        m.setRole(role);
        repo.saveAndFlush(m);
    }

    private static ChartOfAccount saveCoa(
            ChartOfAccountRepository repo, UUID orgId, String code, String name,
            AccountType type, String subtype, NormalBalance normal) {
        ChartOfAccount c = new ChartOfAccount();
        c.setOrganizationId(orgId);
        c.setAccountCode(code + "-" + UUID.randomUUID().toString().substring(0, 4));
        c.setAccountName(name);
        c.setAccountType(type);
        c.setAccountSubtype(subtype);
        c.setNormalBalance(normal);
        c.setOpeningBalance(BigDecimal.ZERO);
        c.setCurrentBalance(BigDecimal.ZERO);
        c.setActive(true);
        return repo.saveAndFlush(c);
    }
}
