package com.virtualca.gst;

import com.virtualca.dto.accounting.FinancialYearRequest;
import com.virtualca.dto.gst.*;
import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.model.accounting.*;
import com.virtualca.model.gst.*;
import com.virtualca.repository.AuditLogRepository;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.accounting.CustomerRepository;
import com.virtualca.repository.gst.*;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.service.accounting.AccountingPeriodService;
import com.virtualca.service.gst.*;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Disposable PostgreSQL 17 integration test for Stage 12D GST E-Way Bill Engine (V30).
 */
class V30GstEwayBillPostgresIntegrationTest {

    private static final String TEST_ENC_KEY = Base64.getEncoder().encodeToString(new byte[]{
            31, 32, 33, 34, 35, 36, 37, 38, 39, 40, 41, 42, 43, 44, 45, 46,
            47, 48, 49, 50, 51, 52, 53, 54, 55, 56, 57, 58, 59, 60, 61, 62
    });

    @Test
    void v30EwayBill_standaloneByIrnUpdatesExtensionsCancelReconcileAndSecurity() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL Stage 12D test");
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
            ChartOfAccountRepository coaRepo = ctx.getBean(ChartOfAccountRepository.class);
            CustomerRepository customerRepo = ctx.getBean(CustomerRepository.class);
            GstSettingsRepository settingsRepo = ctx.getBean(GstSettingsRepository.class);
            GstComplianceConfigRepository cfgRepo = ctx.getBean(GstComplianceConfigRepository.class);
            GstDocumentRepository docRepo = ctx.getBean(GstDocumentRepository.class);
            GstEwayBillRepository ewbRepo = ctx.getBean(GstEwayBillRepository.class);
            GstEwayBillAttemptRepository attRepo = ctx.getBean(GstEwayBillAttemptRepository.class);
            GstComplianceApiLogRepository apiLogRepo = ctx.getBean(GstComplianceApiLogRepository.class);
            AuditLogRepository auditRepo = ctx.getBean(AuditLogRepository.class);
            CredentialEncryptionService enc = ctx.getBean(CredentialEncryptionService.class);
            AccountingPeriodService periodService = ctx.getBean(AccountingPeriodService.class);
            GstDocumentService docService = ctx.getBean(GstDocumentService.class);
            GstEInvoiceService eInvoiceService = ctx.getBean(GstEInvoiceService.class);
            GstEwayBillService ewbService = ctx.getBean(GstEwayBillService.class);

            String mhGstin = "27AABCU9603R1Z" + GstinValidator.computeCheckDigit("27AABCU9603R1Z");
            String kaGstin = "29AABCU9603R1Z" + GstinValidator.computeCheckDigit("29AABCU9603R1Z");
            String transGstin = "27AAACT2727Q1Z" + GstinValidator.computeCheckDigit("27AAACT2727Q1Z");

            Organization orgA = createOrg(orgRepo, "EWB Org A " + UUID.randomUUID().toString().substring(0, 6));
            Organization orgB = createOrg(orgRepo, "EWB Org B " + UUID.randomUUID().toString().substring(0, 6));

            User ownerA = createUser(userRepo, "ewb-owner-a-" + UUID.randomUUID() + "@test.in");
            User adminA = createUser(userRepo, "ewb-admin-a-" + UUID.randomUUID() + "@test.in");
            User memberA = createUser(userRepo, "ewb-member-a-" + UUID.randomUUID() + "@test.in");
            User ownerB = createUser(userRepo, "ewb-owner-b-" + UUID.randomUUID() + "@test.in");

            addMember(memberRepo, orgA.getId(), ownerA.getId(), "OWNER");
            addMember(memberRepo, orgA.getId(), adminA.getId(), "ADMIN");
            addMember(memberRepo, orgA.getId(), memberA.getId(), "MEMBER");
            addMember(memberRepo, orgB.getId(), ownerB.getId(), "OWNER");

            String ownerAToken = jwt.generateToken(ownerA.getId(), ownerA.getEmail());
            String adminAToken = jwt.generateToken(adminA.getId(), adminA.getEmail());
            String memberAToken = jwt.generateToken(memberA.getId(), memberA.getEmail());
            String ownerBToken = jwt.generateToken(ownerB.getId(), ownerB.getEmail());

            LocalDate today = LocalDate.now();
            LocalDate fyStart = today.getMonthValue() >= 4
                    ? LocalDate.of(today.getYear(), 4, 1)
                    : LocalDate.of(today.getYear() - 1, 4, 1);
            periodService.createFinancialYear(orgA.getId(),
                    new FinancialYearRequest("FY", fyStart, fyStart.plusYears(1).minusDays(1)),
                    ownerA.getId(), ownerA.getEmail());

            ChartOfAccount arAcc = createAccount(coaRepo, orgA.getId(), "1100", "AR", AccountType.ASSET, NormalBalance.DEBIT);
            ChartOfAccount salesAcc = createAccount(coaRepo, orgA.getId(), "4000", "Sales", AccountType.REVENUE, NormalBalance.CREDIT);
            ChartOfAccount igstOutAcc = createAccount(coaRepo, orgA.getId(), "2200", "Output IGST", AccountType.LIABILITY, NormalBalance.CREDIT);

            GstSettings settingsA = new GstSettings();
            settingsA.setId(UUID.randomUUID());
            settingsA.setOrganizationId(orgA.getId());
            settingsA.setGstin(mhGstin);
            settingsA.setLegalName("EWB Org A Pvt Ltd");
            settingsA.setStateCode("27");
            settingsA.setRegistrationType(GstRegistrationType.REGULAR);
            settingsA.setEffectiveFrom(fyStart);
            settingsA.setAddressLine1("BKC Plot 10");
            settingsA.setCity("Mumbai");
            settingsA.setPincode("400051");
            settingsA.setOutputIgstAccountId(igstOutAcc.getId());
            settingsA.setActive(true);
            settingsRepo.save(settingsA);

            GstComplianceConfig cfgA = new GstComplianceConfig();
            cfgA.setOrganizationId(orgA.getId());
            cfgA.setGstin(mhGstin);
            cfgA.setEnvironment(GstComplianceEnvironment.MOCK);
            cfgA.setProviderCode("MOCK");
            cfgA.setClientId("ewb-client");
            cfgA.setClientSecretEnc(enc.encrypt("top-secret-ewb"));
            cfgA.setApiUsernameEnc(enc.encrypt("ewb-user"));
            cfgA.setApiPasswordEnc(enc.encrypt("ewb-pass"));
            cfgA.setEinvoiceEnabled(true);
            cfgA.setEwayBillEnabled(true);
            cfgA.setActive(true);
            cfgA = cfgRepo.save(cfgA);

            GstComplianceConfig cfgB = new GstComplianceConfig();
            cfgB.setOrganizationId(orgB.getId());
            cfgB.setGstin(kaGstin);
            cfgB.setEnvironment(GstComplianceEnvironment.MOCK);
            cfgB.setProviderCode("MOCK");
            cfgB.setEwayBillEnabled(true);
            cfgB.setActive(true);
            cfgB = cfgRepo.save(cfgB);

            Customer custA = new Customer();
            custA.setOrganizationId(orgA.getId());
            custA.setCustomerCode("CUST-W1");
            custA.setName("Buyer KA");
            custA.setAddressLine1("Indiranagar");
            custA.setCity("Bengaluru");
            custA.setPincode("560038");
            custA.setStateCode("29");
            custA.setGstin(kaGstin);
            custA.setReceivableAccountId(arAcc.getId());
            custA = customerRepo.save(custA);

            // 1. Standalone EWB generation, security, vehicle/transporter updates, extension, cancellation
            GstDocument inv1 = createAndPostInvoice(docRepo, orgA.getId(), custA, salesAcc.getId(),
                    "INV-EWB-001", today, kaGstin, docService, ownerA);

            String genJson = """
                    {
                      "complianceConfigId": "%s",
                      "distanceKm": 950,
                      "transMode": "ROAD",
                      "vehicleNo": "MH-12-AB-1234",
                      "idempotencyKey": "ewb-idem-1"
                    }
                    """.formatted(cfgA.getId());

            // Unauthenticated & MEMBER forbidden
            mockMvc.perform(post("/api/gst/e-way-bill/" + inv1.getId() + "/generate")
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON).content(genJson))
                    .andExpect(status().isUnauthorized());
            mockMvc.perform(post("/api/gst/e-way-bill/" + inv1.getId() + "/generate")
                            .header("Authorization", "Bearer " + memberAToken)
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON).content(genJson))
                    .andExpect(status().isForbidden());

            // Cross-tenant config rejected
            mockMvc.perform(post("/api/gst/e-way-bill/" + inv1.getId() + "/generate")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"complianceConfigId\":\"" + cfgB.getId() + "\",\"distanceKm\":100,\"transMode\":\"ROAD\",\"vehicleNo\":\"MH12AB1234\"}"))
                    .andExpect(status().isNotFound());

            // OWNER generates standalone EWB
            mockMvc.perform(post("/api/gst/e-way-bill/" + inv1.getId() + "/generate")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON).content(genJson))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("ACTIVE"))
                    .andExpect(jsonPath("$.simulated").value(true))
                    .andExpect(jsonPath("$.ewbNo", startsWith("MOCK-EWB-")))
                    .andExpect(jsonPath("$.vehicleNo").value("MH12AB1234"))
                    .andExpect(content().string(not(containsString("top-secret-ewb"))));

            // Idempotent replay
            mockMvc.perform(post("/api/gst/e-way-bill/" + inv1.getId() + "/generate")
                            .header("Authorization", "Bearer " + adminAToken)
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON).content(genJson))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.attemptCount").value(1));

            // Vehicle update (Part B)
            String vehBody = """
                    {
                      "transMode": "ROAD",
                      "vehicleNo": "KA01CD5678",
                      "reasonCode": "1",
                      "reasonRemark": "Transshipment"
                    }
                    """;
            mockMvc.perform(put("/api/gst/e-way-bill/" + inv1.getId() + "/vehicle")
                            .header("Authorization", "Bearer " + adminAToken)
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON).content(vehBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.vehicleNo").value("KA01CD5678"))
                    .andExpect(jsonPath("$.status").value("ACTIVE"));

            // Transporter update
            String transBody = """
                    {
                      "transporterId": "%s",
                      "transporterName": "BlueDart Express"
                    }
                    """.formatted(transGstin);
            mockMvc.perform(put("/api/gst/e-way-bill/" + inv1.getId() + "/transporter")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON).content(transBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.transporterId").value(transGstin));

            // Extension
            String extBody = """
                    {
                      "remainingDistanceKm": 350,
                      "reasonCode": "1",
                      "reasonRemark": "Weather delay"
                    }
                    """;
            mockMvc.perform(post("/api/gst/e-way-bill/" + inv1.getId() + "/extend")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON).content(extBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.extensionCount").value(1))
                    .andExpect(jsonPath("$.status").value("ACTIVE"));

            // MEMBER can read EWB and history; cross-org blocked
            mockMvc.perform(get("/api/gst/e-way-bill/" + inv1.getId())
                            .header("Authorization", "Bearer " + memberAToken)
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/gst/e-way-bill/" + inv1.getId() + "/history")
                            .header("Authorization", "Bearer " + memberAToken)
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(4)));
            mockMvc.perform(get("/api/gst/e-way-bill/" + inv1.getId())
                            .header("Authorization", "Bearer " + ownerBToken)
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isForbidden());

            // GST document reversal blocked while ACTIVE EWB exists
            assertThrows(IllegalStateException.class,
                    () -> docService.reverseDocument(orgA.getId(), inv1.getId(), "Mistake", ownerA.getId(), ownerA.getEmail()));

            // Cancel EWB
            String cancelBody = "{\"cancelReasonCode\":\"1\",\"cancelRemark\":\"Order cancelled\"}";
            mockMvc.perform(post("/api/gst/e-way-bill/" + inv1.getId() + "/cancel")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON).content(cancelBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("CANCELLED"))
                    .andExpect(jsonPath("$.ewbNo", startsWith("MOCK-EWB-")));

            // Updates & extensions & duplicate cancellation after CANCELLED rejected
            mockMvc.perform(put("/api/gst/e-way-bill/" + inv1.getId() + "/vehicle")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON).content(vehBody))
                    .andExpect(status().isBadRequest());
            mockMvc.perform(post("/api/gst/e-way-bill/" + inv1.getId() + "/cancel")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON).content(cancelBody))
                    .andExpect(status().isBadRequest());

            // 2. Generation by IRN & IRN cancellation guard
            GstDocument invIrn = createAndPostInvoice(docRepo, orgA.getId(), custA, salesAcc.getId(),
                    "INV-EWB-IRN-002", today, kaGstin, docService, ownerA);
            // Without IRN -> generate-by-irn fails
            mockMvc.perform(post("/api/gst/e-way-bill/" + invIrn.getId() + "/generate-by-irn")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"distanceKm\":150,\"transMode\":\"ROAD\",\"vehicleNo\":\"MH12AB1234\"}"))
                    .andExpect(status().isBadRequest());

            // Generate IRN, then generate EWB by IRN
            GstEInvoiceResponse einvResp = eInvoiceService.generateIrn(
                    orgA.getId(), invIrn.getId(), new GstEInvoiceGenerateRequest(), ownerA.getId(), ownerA.getEmail());
            assertEquals(GstEInvoiceStatus.GENERATED, einvResp.getStatus());

            mockMvc.perform(post("/api/gst/e-way-bill/" + invIrn.getId() + "/generate-by-irn")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"distanceKm\":150,\"transMode\":\"ROAD\",\"vehicleNo\":\"MH12AB1234\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.einvoiceId").value(einvResp.getId().toString()))
                    .andExpect(jsonPath("$.status").value("ACTIVE"));

            // IRN cancellation blocked while EWB is ACTIVE
            GstEInvoiceCancelRequest einvCancel = new GstEInvoiceCancelRequest();
            einvCancel.setCancelReasonCode("1");
            einvCancel.setCancelRemark("Cancel IRN");
            assertThrows(IllegalStateException.class, () -> eInvoiceService.cancelIrn(
                    orgA.getId(), invIrn.getId(), einvCancel, ownerA.getId(), ownerA.getEmail()));

            // 3. Timeout UNKNOWN + status-check reconciliation
            GstDocument invTimeout = createAndPostInvoice(docRepo, orgA.getId(), custA, salesAcc.getId(),
                    "INV-TIMEOUT-EWB", today, kaGstin, docService, ownerA);
            GstEwayBillGenerateRequest toReq = new GstEwayBillGenerateRequest();
            toReq.setDistanceKm(100);
            toReq.setTransMode(GstEwayBillTransportMode.ROAD);
            toReq.setVehicleNo("MH12AB1234");
            GstEwayBillResponse toResp = ewbService.generateStandalone(
                    orgA.getId(), invTimeout.getId(), toReq, ownerA.getId(), ownerA.getEmail());
            assertEquals(GstEwayBillStatus.UNKNOWN, toResp.getStatus());

            // Reconcile via status-check
            GstEwayBillResponse reconciled = ewbService.checkStatus(
                    orgA.getId(), invTimeout.getId(), ownerA.getId(), ownerA.getEmail());
            assertEquals(GstEwayBillStatus.ACTIVE, reconciled.getStatus());
            assertNotNull(reconciled.getEwbNo());

            // 4. Concurrent generation race (2 threads)
            GstDocument invConc = createAndPostInvoice(docRepo, orgA.getId(), custA, salesAcc.getId(),
                    "INV-CONC-EWB", today, kaGstin, docService, ownerA);
            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Boolean>> futures = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await(5, TimeUnit.SECONDS);
                    try {
                        ewbService.generateStandalone(orgA.getId(), invConc.getId(), toReq, ownerA.getId(), ownerA.getEmail());
                        return true;
                    } catch (RuntimeException ex) {
                        return false;
                    }
                }));
            }
            ready.await(5, TimeUnit.SECONDS);
            start.countDown();
            int successes = 0;
            for (Future<Boolean> f : futures) {
                if (f.get(15, TimeUnit.SECONDS)) successes++;
            }
            pool.shutdownNow();
            assertEquals(1, successes);
            assertEquals(GstEwayBillStatus.ACTIVE,
                    ewbRepo.findByOrganizationIdAndDocumentId(orgA.getId(), invConc.getId()).orElseThrow().getStatus());

            // Verify no secrets in logs & audit trail recorded
            assertTrue(apiLogRepo.findByOrganizationIdOrderByAttemptedAtDesc(orgA.getId()).stream()
                    .noneMatch(l -> (l.getRedactedRequest() != null && l.getRedactedRequest().contains("top-secret-ewb"))
                            || (l.getRedactedResponse() != null && l.getRedactedResponse().contains("ewb-pass"))));
            assertTrue(auditRepo.findByOrganizationIdOrderByCreatedAtDesc(orgA.getId()).stream()
                    .anyMatch(a -> "EWAY_BILL_CANCELLED".equals(a.getEventType())));
            assertFalse(attRepo.findByOrganizationIdAndDocumentIdOrderByCreatedAtDesc(orgA.getId(), inv1.getId()).isEmpty());
        }
    }

    private static GstDocument createAndPostInvoice(GstDocumentRepository docRepo, UUID orgId, Customer cust,
                                                    UUID salesAccId, String docNum, LocalDate date, String buyerGstin,
                                                    GstDocumentService docService, User actor) {
        GstDocument d = new GstDocument();
        d.setOrganizationId(orgId);
        d.setDocumentType(GstDocumentType.SALES_INVOICE);
        d.setDocumentNumber(docNum);
        d.setDocumentDate(date);
        d.setPartyType(GstPartyType.CUSTOMER);
        d.setPartyId(cust.getId());
        d.setPartyName(cust.getName());
        d.setPartyGstin(buyerGstin);
        d.setSupplierStateCode("27");
        d.setPlaceOfSupplyStateCode("29");
        d.setSupplyType(GstSupplyType.INTER_STATE);
        d.setStatus(GstDocumentStatus.DRAFT);
        d.setTaxableTotal(new BigDecimal("1000.0000"));
        d.setIgstTotal(new BigDecimal("180.0000"));
        d.setGrandTotal(new BigDecimal("1180.0000"));

        GstDocumentLine l = new GstDocumentLine();
        l.setLineNumber(1);
        l.setDescription("Goods Supply");
        l.setHsnSacCode("84713010");
        l.setQuantity(new BigDecimal("1.0000"));
        l.setUnitPrice(new BigDecimal("1000.0000"));
        l.setTaxableValue(new BigDecimal("1000.0000"));
        l.setIgstAmount(new BigDecimal("180.0000"));
        l.setLineTotal(new BigDecimal("1180.0000"));
        l.setAccountId(salesAccId);
        d.addLine(l);

        GstDocument saved = docRepo.save(d);
        docService.postDocument(orgId, saved.getId(), actor.getId(), actor.getEmail());
        return docRepo.findByIdAndOrganizationId(saved.getId(), orgId).orElseThrow();
    }

    private static Organization createOrg(OrganizationRepository repo, String name) {
        Organization o = new Organization();
        o.setBusinessName(name);
        o.setBusinessCategory("Trading");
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

    private static ChartOfAccount createAccount(ChartOfAccountRepository repo, UUID orgId, String code,
                                                String name, AccountType type, NormalBalance nb) {
        ChartOfAccount a = new ChartOfAccount();
        a.setOrganizationId(orgId);
        a.setAccountCode(code);
        a.setAccountName(name);
        a.setAccountType(type);
        a.setNormalBalance(nb);
        a.setActive(true);
        return repo.save(a);
    }
}
