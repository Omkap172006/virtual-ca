package com.virtualca.gst;

import com.virtualca.dto.OrganizationUpdateRequest;
import com.virtualca.dto.accounting.CustomerRequest;
import com.virtualca.dto.accounting.SupplierRequest;
import com.virtualca.dto.gst.GstSettingsRequest;
import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.model.gst.GstComplianceApiLog;
import com.virtualca.model.gst.GstComplianceConfig;
import com.virtualca.model.gst.GstRegistrationType;
import com.virtualca.repository.AuditLogRepository;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.repository.gst.GstComplianceApiLogRepository;
import com.virtualca.repository.gst.GstComplianceConfigRepository;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.service.OrganizationService;
import com.virtualca.service.accounting.CustomerSupplierService;
import com.virtualca.service.gst.GstFoundationService;
import jakarta.servlet.Filter;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Disposable PostgreSQL 17 integration test for Stage 12B GST Compliance Foundation (V28).
 */
class V28GstCompliancePostgresIntegrationTest {

    private static final String TEST_ENC_KEY = Base64.getEncoder().encodeToString(new byte[]{
            11, 22, 33, 44, 55, 66, 77, 88, 99, 10, 20, 30, 40, 50, 60, 70,
            80, 90, 12, 23, 34, 45, 56, 67, 78, 89, 13, 24, 35, 46, 57, 68
    });

    @Test
    void v28GstCompliance_addressesMultiGstinConfigEncryptionRbacAndLogs_verifiedOnPostgres() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL Stage 12B test");
        String dbUser = System.getenv("TEST_POSTGRES_USER") != null ? System.getenv("TEST_POSTGRES_USER") : "postgres";
        String dbPass = System.getenv("TEST_POSTGRES_PASSWORD") != null ? System.getenv("TEST_POSTGRES_PASSWORD") : "postgres";

        Flyway.configure().dataSource(jdbcUrl, dbUser, dbPass).locations("classpath:db/migration").load().migrate();

        try (ConfigurableApplicationContext ctx = SpringApplication.run(
                com.virtualca.VirtualCaApplication.class,
                "--server.port=0",
                "--spring.datasource.url=" + jdbcUrl,
                "--spring.datasource.username=" + dbUser,
                "--spring.datasource.password=" + dbPass,
                "--spring.jpa.hibernate.ddl-auto=validate",
                "--app.encryption.key=" + TEST_ENC_KEY,
                "--app.encryption.required=true")) {

            Filter springSecurityFilterChain = ctx.getBean("springSecurityFilterChain", Filter.class);
            MockMvc mockMvc = MockMvcBuilders.webAppContextSetup((WebApplicationContext) ctx)
                    .addFilters(springSecurityFilterChain)
                    .build();

            JwtTokenProvider jwt = ctx.getBean(JwtTokenProvider.class);
            OrganizationRepository orgRepo = ctx.getBean(OrganizationRepository.class);
            UserRepository userRepo = ctx.getBean(UserRepository.class);
            OrganizationMemberRepository memberRepo = ctx.getBean(OrganizationMemberRepository.class);
            OrganizationService orgService = ctx.getBean(OrganizationService.class);
            GstFoundationService gstFoundationService = ctx.getBean(GstFoundationService.class);
            CustomerSupplierService partyService = ctx.getBean(CustomerSupplierService.class);
            GstComplianceConfigRepository cfgRepo = ctx.getBean(GstComplianceConfigRepository.class);
            GstComplianceApiLogRepository apiLogRepo = ctx.getBean(GstComplianceApiLogRepository.class);
            AuditLogRepository auditRepo = ctx.getBean(AuditLogRepository.class);

            Organization orgA = createOrg(orgRepo, "GST Comp Org A " + UUID.randomUUID().toString().substring(0, 6));
            Organization orgB = createOrg(orgRepo, "GST Comp Org B " + UUID.randomUUID().toString().substring(0, 6));
            UUID orgAId = orgA.getId();
            UUID orgBId = orgB.getId();

            User ownerA = createUser(userRepo, "owner-a-" + UUID.randomUUID() + "@test.in");
            User adminA = createUser(userRepo, "admin-a-" + UUID.randomUUID() + "@test.in");
            User memberA = createUser(userRepo, "member-a-" + UUID.randomUUID() + "@test.in");
            User ownerB = createUser(userRepo, "owner-b-" + UUID.randomUUID() + "@test.in");

            addMember(memberRepo, orgAId, ownerA.getId(), "OWNER");
            addMember(memberRepo, orgAId, adminA.getId(), "ADMIN");
            addMember(memberRepo, orgAId, memberA.getId(), "MEMBER");
            addMember(memberRepo, orgBId, ownerB.getId(), "OWNER");

            String ownerAToken = jwt.generateToken(ownerA.getId(), ownerA.getEmail());
            String adminAToken = jwt.generateToken(adminA.getId(), adminA.getEmail());
            String memberAToken = jwt.generateToken(memberA.getId(), memberA.getEmail());
            String ownerBToken = jwt.generateToken(ownerB.getId(), ownerB.getEmail());

            String mhGstin = "27AABCU9603R1Z" + com.virtualca.service.gst.GstinValidator.computeCheckDigit("27AABCU9603R1Z");
            String kaGstin = "29AABCU9603R1Z" + com.virtualca.service.gst.GstinValidator.computeCheckDigit("29AABCU9603R1Z");

            // 1. Structured address fields on Org, GstSettings, Customer, Supplier (backward compatible + validated)
            OrganizationUpdateRequest orgUpd = new OrganizationUpdateRequest(
                    orgA.getBusinessName(), "Services", "India", "en", "INR");
            orgUpd.setAddressLine1("101 MG Road");
            orgUpd.setCity("Mumbai");
            orgUpd.setPincode("400001");
            orgUpd.setStateCode("27");
            var orgResp = orgService.updateOrganization(orgAId, orgUpd, ownerA.getId(), ownerA.getEmail());
            assertEquals("400001", orgResp.getPincode());
            assertEquals("27", orgResp.getStateCode());

            GstSettingsRequest gstSettingsReq = new GstSettingsRequest();
            gstSettingsReq.setGstin(mhGstin);
            gstSettingsReq.setLegalName("Virtual CA Test Pvt Ltd");
            gstSettingsReq.setRegistrationType(GstRegistrationType.REGULAR);
            gstSettingsReq.setEffectiveFrom(LocalDate.of(2025, 4, 1));
            gstSettingsReq.setAddressLine1("Plot 5 BKC");
            gstSettingsReq.setCity("Mumbai");
            gstSettingsReq.setPincode("400051");
            var settingsResp = gstFoundationService.upsertSettings(orgAId, gstSettingsReq, ownerA.getId());
            assertEquals("400051", settingsResp.getPincode());

            CustomerRequest custReq = new CustomerRequest("Cust 1", "c1@test.in", "9876543210", "Legacy Addr", kaGstin, null);
            custReq.setAddressLine1("Indiranagar 100ft Rd");
            custReq.setCity("Bengaluru");
            custReq.setPincode("560038");
            custReq.setStateCode("29");
            var custResp = partyService.createCustomer(orgAId, custReq, ownerA.getId(), ownerA.getEmail());
            assertEquals("560038", custResp.getPincode());
            assertEquals("Legacy Addr", custResp.getBillingAddress());

            SupplierRequest suppReq = new SupplierRequest("Supp 1", "s1@test.in", "9876543211", "Supp Legacy", mhGstin, null);
            suppReq.setPincode("411001");
            suppReq.setStateCode("27");
            var suppResp = partyService.createSupplier(orgAId, suppReq, ownerA.getId(), ownerA.getEmail());
            assertEquals("411001", suppResp.getPincode());

            // 2. Unauthenticated & RBAC checks
            mockMvc.perform(get("/api/gst/compliance/config").param("organizationId", orgAId.toString()))
                    .andExpect(status().isUnauthorized());

            String cfgPayload1 = """
                    {
                      "gstin": "%s",
                      "environment": "MOCK",
                      "providerCode": "MOCK",
                      "clientId": "client-mh-1",
                      "clientSecret": "super-secret-mh-123",
                      "apiUsername": "gsp_user_mh_01",
                      "apiPassword": "gsp_pass_mh_999"
                    }
                    """.formatted(mhGstin);

            // MEMBER cannot mutate
            mockMvc.perform(put("/api/gst/compliance/config")
                            .header("Authorization", "Bearer " + memberAToken)
                            .param("organizationId", orgAId.toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(cfgPayload1))
                    .andExpect(status().isForbidden());

            // OWNER can create config; response masks secrets
            mockMvc.perform(put("/api/gst/compliance/config")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .param("organizationId", orgAId.toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(cfgPayload1))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.gstin").value(mhGstin))
                    .andExpect(jsonPath("$.environment").value("MOCK"))
                    .andExpect(jsonPath("$.hasClientSecret").value(true))
                    .andExpect(jsonPath("$.hasApiPassword").value(true))
                    .andExpect(jsonPath("$.hasCredentials").value(true))
                    .andExpect(jsonPath("$.maskedApiUsername").value("gs****01"))
                    .andExpect(content().string(not(containsString("super-secret-mh-123"))))
                    .andExpect(content().string(not(containsString("gsp_pass_mh_999"))))
                    .andExpect(content().string(not(containsString("gsp_user_mh_01"))));

            // 3. Multiple GSTINs & multiple environments within the same org
            String cfgPayload2 = """
                    {
                      "gstin": "%s",
                      "environment": "SANDBOX",
                      "providerCode": "GSP_CLEARTAX",
                      "clientId": "client-ka-sb",
                      "clientSecret": "ka-sandbox-secret"
                    }
                    """.formatted(kaGstin);
            mockMvc.perform(put("/api/gst/compliance/config")
                            .header("Authorization", "Bearer " + adminAToken)
                            .param("organizationId", orgAId.toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(cfgPayload2))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.gstin").value(kaGstin))
                    .andExpect(jsonPath("$.environment").value("SANDBOX"));

            // Update without secret fields preserves existing encrypted secrets
            String cfgUpdateNoSecret = """
                    {
                      "gstin": "%s",
                      "environment": "MOCK",
                      "providerCode": "MOCK",
                      "clientId": "client-mh-updated",
                      "einvoiceEnabled": true,
                      "ewayBillEnabled": false
                    }
                    """.formatted(mhGstin);
            mockMvc.perform(put("/api/gst/compliance/config")
                            .header("Authorization", "Bearer " + adminAToken)
                            .param("organizationId", orgAId.toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(cfgUpdateNoSecret))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.clientId").value("client-mh-updated"))
                    .andExpect(jsonPath("$.hasClientSecret").value(true))
                    .andExpect(jsonPath("$.hasApiPassword").value(true))
                    .andExpect(jsonPath("$.maskedApiUsername").value("gs****01"));

            // MEMBER can read GET /config
            mockMvc.perform(get("/api/gst/compliance/config")
                            .header("Authorization", "Bearer " + memberAToken)
                            .param("organizationId", orgAId.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(2)));

            // Cross-tenant & X-Org-Id mismatch blocked
            mockMvc.perform(get("/api/gst/compliance/config")
                            .header("Authorization", "Bearer " + ownerBToken)
                            .param("organizationId", orgAId.toString()))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/gst/compliance/config")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgBId.toString())
                            .param("organizationId", orgAId.toString()))
                    .andExpect(status().isForbidden());

            // 4. Test Auth on MOCK returns simulated=true, logs redacted API call & audit log
            String testAuthReq = """
                    {
                      "gstin": "%s",
                      "environment": "MOCK"
                    }
                    """.formatted(mhGstin);
            mockMvc.perform(post("/api/gst/compliance/config/test-auth")
                            .header("Authorization", "Bearer " + memberAToken)
                            .param("organizationId", orgAId.toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(testAuthReq))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/gst/compliance/config/test-auth")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .param("organizationId", orgAId.toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(testAuthReq))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.outcome").value("SUCCESS"))
                    .andExpect(jsonPath("$.simulated").value(true))
                    .andExpect(jsonPath("$.message", containsString("Simulated")));

            // Non-MOCK providerCode in MOCK environment is rejected explicitly
            mockMvc.perform(put("/api/gst/compliance/config")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .param("organizationId", orgAId.toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "gstin": "%s",
                                      "environment": "MOCK",
                                      "providerCode": "CLEARTAX"
                                    }
                                    """.formatted(mhGstin)))
                    .andExpect(status().isBadRequest());

            // SANDBOX test-auth returns 501 Not Implemented cleanly (no 500, no live call)
            mockMvc.perform(post("/api/gst/compliance/config/test-auth")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .param("organizationId", orgAId.toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "gstin": "%s",
                                      "environment": "SANDBOX"
                                    }
                                    """.formatted(kaGstin)))
                    .andExpect(status().isNotImplemented())
                    .andExpect(jsonPath("$.status").value(501))
                    .andExpect(jsonPath("$.message", containsString("MOCK")));

            // Verify DB encryption & redacted API logs
            GstComplianceConfig storedMh = cfgRepo.findByOrganizationIdAndGstinAndEnvironment(
                    orgAId, mhGstin, com.virtualca.model.gst.GstComplianceEnvironment.MOCK).orElseThrow();
            assertTrue(storedMh.getClientSecretEnc().startsWith("v1:"));
            assertFalse(storedMh.getClientSecretEnc().contains("super-secret-mh-123"));

            List<GstComplianceApiLog> logs = apiLogRepo.findByOrganizationIdOrderByAttemptedAtDesc(orgAId);
            assertEquals(1, logs.size());
            assertFalse(logs.get(0).getRedactedRequest().contains("super-secret-mh-123"));
            assertFalse(logs.get(0).getRedactedRequest().contains("gsp_pass_mh_999"));

            assertTrue(auditRepo.findByOrganizationIdOrderByCreatedAtDesc(orgAId).stream()
                    .anyMatch(a -> "GST_COMPLIANCE_AUTH_TESTED".equals(a.getEventType())));
        }
    }

    private static Organization createOrg(OrganizationRepository repo, String name) {
        Organization o = new Organization();
        o.setBusinessName(name);
        o.setBusinessCategory("Services");
        o.setCountry("India");
        o.setInterfaceLanguage("en");
        o.setCurrency("INR");
        o.setActive(true);
        return repo.save(o);
    }

    private static User createUser(UserRepository repo, String email) {
        User u = new User();
        u.setEmail(email);
        u.setPasswordHash("hashed");
        u.setFullName("Test User");
        return repo.save(u);
    }

    private static void addMember(OrganizationMemberRepository repo, UUID orgId, UUID userId, String role) {
        OrganizationMember m = new OrganizationMember();
        m.setOrganizationId(orgId);
        m.setUserId(userId);
        m.setRole(role);
        repo.save(m);
    }
}
