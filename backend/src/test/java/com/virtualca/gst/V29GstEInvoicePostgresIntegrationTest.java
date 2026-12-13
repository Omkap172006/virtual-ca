package com.virtualca.gst;

import com.virtualca.dto.gst.GstEInvoiceCancelRequest;
import com.virtualca.dto.gst.GstEInvoiceGenerateRequest;
import com.virtualca.dto.gst.GstEInvoiceResponse;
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
import com.virtualca.service.gst.CredentialEncryptionService;
import com.virtualca.service.gst.GstDocumentService;
import com.virtualca.service.gst.GstEInvoiceService;
import com.virtualca.service.gst.GstinValidator;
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
 * Disposable PostgreSQL 17 integration test for Stage 12C GST E-Invoice Engine (V29).
 */
class V29GstEInvoicePostgresIntegrationTest {

    private static final String TEST_ENC_KEY = Base64.getEncoder().encodeToString(new byte[]{
            21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32, 33, 34, 35, 36,
            37, 38, 39, 40, 41, 42, 43, 44, 45, 46, 47, 48, 49, 50, 51, 52
    });

    @Test
    void v29EInvoice_lifecycleIdempotencyConcurrencyReconciliationReversalGuardAndSecurity() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL Stage 12C test");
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
            GstEInvoiceRepository eInvRepo = ctx.getBean(GstEInvoiceRepository.class);
            GstEInvoiceAttemptRepository attRepo = ctx.getBean(GstEInvoiceAttemptRepository.class);
            GstComplianceApiLogRepository apiLogRepo = ctx.getBean(GstComplianceApiLogRepository.class);
            AuditLogRepository auditRepo = ctx.getBean(AuditLogRepository.class);
            CredentialEncryptionService enc = ctx.getBean(CredentialEncryptionService.class);
            AccountingPeriodService periodService = ctx.getBean(AccountingPeriodService.class);
            GstDocumentService docService = ctx.getBean(GstDocumentService.class);
            GstEInvoiceService eInvoiceService = ctx.getBean(GstEInvoiceService.class);

            String mhGstin = "27AABCU9603R1Z" + GstinValidator.computeCheckDigit("27AABCU9603R1Z");
            String kaGstin = "29AABCU9603R1Z" + GstinValidator.computeCheckDigit("29AABCU9603R1Z");

            Organization orgA = createOrg(orgRepo, "EInv Org A " + UUID.randomUUID().toString().substring(0, 6));
            Organization orgB = createOrg(orgRepo, "EInv Org B " + UUID.randomUUID().toString().substring(0, 6));

            User ownerA = createUser(userRepo, "einv-owner-a-" + UUID.randomUUID() + "@test.in");
            User adminA = createUser(userRepo, "einv-admin-a-" + UUID.randomUUID() + "@test.in");
            User memberA = createUser(userRepo, "einv-member-a-" + UUID.randomUUID() + "@test.in");
            User ownerB = createUser(userRepo, "einv-owner-b-" + UUID.randomUUID() + "@test.in");

            addMember(memberRepo, orgA.getId(), ownerA.getId(), "OWNER");
            addMember(memberRepo, orgA.getId(), adminA.getId(), "ADMIN");
            addMember(memberRepo, orgA.getId(), memberA.getId(), "MEMBER");
            addMember(memberRepo, orgB.getId(), ownerB.getId(), "OWNER");

            String ownerAToken = jwt.generateToken(ownerA.getId(), ownerA.getEmail());
            String adminAToken = jwt.generateToken(adminA.getId(), adminA.getEmail());
            String memberAToken = jwt.generateToken(memberA.getId(), memberA.getEmail());
            String ownerBToken = jwt.generateToken(ownerB.getId(), ownerB.getEmail());

            // Setup accounting periods & COA for Org A
            LocalDate today = LocalDate.now();
            LocalDate fyStart = today.getMonthValue() >= 4
                    ? LocalDate.of(today.getYear(), 4, 1)
                    : LocalDate.of(today.getYear() - 1, 4, 1);
            periodService.createFinancialYear(
                    orgA.getId(),
                    new com.virtualca.dto.accounting.FinancialYearRequest("FY", fyStart, fyStart.plusYears(1).minusDays(1)),
                    ownerA.getId(),
                    ownerA.getEmail());

            ChartOfAccount arAcc = createAccount(coaRepo, orgA.getId(), "1100", "Accounts Receivable", AccountType.ASSET, NormalBalance.DEBIT);
            ChartOfAccount salesAcc = createAccount(coaRepo, orgA.getId(), "4000", "Sales Revenue", AccountType.REVENUE, NormalBalance.CREDIT);
            ChartOfAccount igstOutAcc = createAccount(coaRepo, orgA.getId(), "2200", "Output IGST", AccountType.LIABILITY, NormalBalance.CREDIT);

            GstSettings settingsA = new GstSettings();
            settingsA.setId(UUID.randomUUID());
            settingsA.setOrganizationId(orgA.getId());
            settingsA.setGstin(mhGstin);
            settingsA.setLegalName("EInv Org A Pvt Ltd");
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
            cfgA.setClientId("einv-client");
            cfgA.setClientSecretEnc(enc.encrypt("top-secret-einv"));
            cfgA.setApiUsernameEnc(enc.encrypt("einv-user"));
            cfgA.setApiPasswordEnc(enc.encrypt("einv-pass"));
            cfgA.setEinvoiceEnabled(true);
            cfgA.setActive(true);
            cfgA = cfgRepo.save(cfgA);

            GstComplianceConfig cfgB = new GstComplianceConfig();
            cfgB.setOrganizationId(orgB.getId());
            cfgB.setGstin(kaGstin);
            cfgB.setEnvironment(GstComplianceEnvironment.MOCK);
            cfgB.setProviderCode("MOCK");
            cfgB.setEinvoiceEnabled(true);
            cfgB.setActive(true);
            cfgB = cfgRepo.save(cfgB);

            Customer custA = new Customer();
            custA.setOrganizationId(orgA.getId());
            custA.setCustomerCode("CUST-E1");
            custA.setName("Buyer KA");
            custA.setAddressLine1("Indiranagar");
            custA.setCity("Bengaluru");
            custA.setPincode("560038");
            custA.setStateCode("29");
            custA.setGstin(kaGstin);
            custA.setReceivableAccountId(arAcc.getId());
            custA = customerRepo.save(custA);

            // Create and POST a valid sales invoice
            GstDocument inv1 = createAndPostInvoice(docRepo, orgA.getId(), custA, salesAcc.getId(),
                    "INV-OK-001", today, kaGstin, docService, ownerA);

            // 1. Security checks: unauthenticated, MEMBER, cross-tenant, cross-org config
            mockMvc.perform(post("/api/gst/e-invoice/" + inv1.getId() + "/generate")
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(post("/api/gst/e-invoice/" + inv1.getId() + "/generate")
                            .header("Authorization", "Bearer " + memberAToken)
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/gst/e-invoice/" + inv1.getId())
                            .header("Authorization", "Bearer " + ownerBToken)
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isForbidden());

            // Cross-org complianceConfigId rejected
            mockMvc.perform(post("/api/gst/e-invoice/" + inv1.getId() + "/generate")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"complianceConfigId\":\"" + cfgB.getId() + "\"}"))
                    .andExpect(status().isNotFound());

            // 2. Idempotent generation via HTTP (OWNER)
            String genBody = "{\"complianceConfigId\":\"" + cfgA.getId() + "\",\"idempotencyKey\":\"idem-gen-1\"}";
            mockMvc.perform(post("/api/gst/e-invoice/" + inv1.getId() + "/generate")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(genBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("GENERATED"))
                    .andExpect(jsonPath("$.simulated").value(true))
                    .andExpect(jsonPath("$.irn", startsWith("MOCK-IRN-")))
                    .andExpect(jsonPath("$.ackNo", startsWith("MOCK-ACK-")))
                    .andExpect(jsonPath("$.signedQrCode", startsWith("MOCK_QR|")))
                    .andExpect(content().string(not(containsString("top-secret-einv"))))
                    .andExpect(content().string(not(containsString("einv-pass"))));

            // Replay with same idempotencyKey returns same IRN without creating a new attempt
            mockMvc.perform(post("/api/gst/e-invoice/" + inv1.getId() + "/generate")
                            .header("Authorization", "Bearer " + adminAToken)
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(genBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.attemptCount").value(1));

            // Second generation without idempotency key is rejected
            mockMvc.perform(post("/api/gst/e-invoice/" + inv1.getId() + "/generate")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isBadRequest());

            // MEMBER can read E-Invoice and history
            mockMvc.perform(get("/api/gst/e-invoice/" + inv1.getId())
                            .header("Authorization", "Bearer " + memberAToken)
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("GENERATED"));

            mockMvc.perform(get("/api/gst/e-invoice/" + inv1.getId() + "/history")
                            .header("Authorization", "Bearer " + memberAToken)
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)));

            // Reversal of GST document is blocked while GENERATED E-Invoice exists
            assertThrows(IllegalStateException.class,
                    () -> docService.reverseDocument(orgA.getId(), inv1.getId(), "Mistake", ownerA.getId(), ownerA.getEmail()));

            // Status check appends history and preserves IRN
            mockMvc.perform(post("/api/gst/e-invoice/" + inv1.getId() + "/status-check")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("GENERATED"))
                    .andExpect(jsonPath("$.attemptCount").value(2));

            // 3. Cancellation & history preservation
            String cancelBody = "{\"cancelReasonCode\":\"1\",\"cancelRemark\":\"Duplicate invoice\",\"idempotencyKey\":\"idem-cancel-1\"}";
            mockMvc.perform(post("/api/gst/e-invoice/" + inv1.getId() + "/cancel")
                            .header("Authorization", "Bearer " + memberAToken)
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(cancelBody))
                    .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/gst/e-invoice/" + inv1.getId() + "/cancel")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(cancelBody))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("CANCELLED"))
                    .andExpect(jsonPath("$.irn", startsWith("MOCK-IRN-")))
                    .andExpect(jsonPath("$.ackNo", startsWith("MOCK-ACK-")))
                    .andExpect(jsonPath("$.cancelReasonCode").value("1"));

            // Cancellation after already cancelled (different key) rejected
            mockMvc.perform(post("/api/gst/e-invoice/" + inv1.getId() + "/cancel")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"cancelReasonCode\":\"1\",\"cancelRemark\":\"Again\"}"))
                    .andExpect(status().isBadRequest());

            // Now GST document reversal is allowed!
            assertDoesNotThrow(() -> docService.reverseDocument(orgA.getId(), inv1.getId(), "Cancelled IRN first", ownerA.getId(), ownerA.getEmail()));

            // 4. UNKNOWN timeout + reconciliation via status-check
            GstDocument invTimeout = createAndPostInvoice(docRepo, orgA.getId(), custA, salesAcc.getId(),
                    "INV-TIMEOUT-002", today, kaGstin, docService, ownerA);
            GstEInvoiceResponse timeoutResp = eInvoiceService.generateIrn(
                    orgA.getId(), invTimeout.getId(), new GstEInvoiceGenerateRequest(), ownerA.getId(), ownerA.getEmail());
            assertEquals(GstEInvoiceStatus.UNKNOWN, timeoutResp.getStatus());

            // Cannot generate again or cancel while UNKNOWN
            assertThrows(IllegalStateException.class, () -> eInvoiceService.generateIrn(
                    orgA.getId(), invTimeout.getId(), new GstEInvoiceGenerateRequest(), ownerA.getId(), ownerA.getEmail()));
            GstEInvoiceCancelRequest cancelReq = new GstEInvoiceCancelRequest();
            cancelReq.setCancelReasonCode("1");
            cancelReq.setCancelRemark("Test");
            assertThrows(IllegalStateException.class, () -> eInvoiceService.cancelIrn(
                    orgA.getId(), invTimeout.getId(), cancelReq, ownerA.getId(), ownerA.getEmail()));

            // Reconcile via status-check -> GENERATED
            GstEInvoiceResponse reconciled = eInvoiceService.checkStatus(
                    orgA.getId(), invTimeout.getId(), ownerA.getId(), ownerA.getEmail());
            assertEquals(GstEInvoiceStatus.GENERATED, reconciled.getStatus());
            assertNotNull(reconciled.getIrn());

            // 5. Definite failure -> FAILED, then retryable
            GstDocument invFail = createAndPostInvoice(docRepo, orgA.getId(), custA, salesAcc.getId(),
                    "INV-FAIL-003", today, kaGstin, docService, ownerA);
            GstEInvoiceResponse failResp = eInvoiceService.generateIrn(
                    orgA.getId(), invFail.getId(), new GstEInvoiceGenerateRequest(), ownerA.getId(), ownerA.getEmail());
            assertEquals(GstEInvoiceStatus.FAILED, failResp.getStatus());
            assertEquals("MOCK_IRN_REJECTED", failResp.getLastErrorCode());

            // 6. Concurrent generation race (2 threads, same document)
            GstDocument invConc = createAndPostInvoice(docRepo, orgA.getId(), custA, salesAcc.getId(),
                    "INV-CONC-004", today, kaGstin, docService, ownerA);
            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Boolean>> futures = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await(5, TimeUnit.SECONDS);
                    try {
                        eInvoiceService.generateIrn(orgA.getId(), invConc.getId(),
                                new GstEInvoiceGenerateRequest(), ownerA.getId(), ownerA.getEmail());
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
            assertEquals(1, successes, "Exactly one concurrent generation request may succeed");
            GstEInvoice concRecord = eInvRepo.findByOrganizationIdAndDocumentId(orgA.getId(), invConc.getId()).orElseThrow();
            assertEquals(GstEInvoiceStatus.GENERATED, concRecord.getStatus());
            assertEquals(1, concRecord.getAttemptCount());

            // Verify no secrets leaked in API logs or audit logs
            assertTrue(apiLogRepo.findByOrganizationIdOrderByAttemptedAtDesc(orgA.getId()).stream()
                    .noneMatch(l -> (l.getRedactedRequest() != null && l.getRedactedRequest().contains("top-secret-einv"))
                            || (l.getRedactedResponse() != null && l.getRedactedResponse().contains("einv-pass"))));
            assertTrue(auditRepo.findByOrganizationIdOrderByCreatedAtDesc(orgA.getId()).stream()
                    .anyMatch(a -> "E_INVOICE_CANCELLED".equals(a.getEventType())));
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
        l.setDescription("Software Advisory");
        l.setHsnSacCode("998314");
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
