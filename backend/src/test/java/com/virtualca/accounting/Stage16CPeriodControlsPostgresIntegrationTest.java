package com.virtualca.accounting;

import com.virtualca.dto.accounting.PeriodCloseChecklistResponse;
import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.model.accounting.*;
import com.virtualca.model.gst.*;
import com.virtualca.repository.AuditLogRepository;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.repository.accounting.AccountingPeriodRepository;
import com.virtualca.repository.accounting.FinancialYearRepository;
import com.virtualca.repository.accounting.JournalEntryRepository;
import com.virtualca.repository.accounting.PeriodReopenLogRepository;
import com.virtualca.repository.gst.GstDocumentRepository;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.service.accounting.AccountingPeriodService;
import com.virtualca.service.accounting.PeriodCloseChecklistService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-test")
@EnabledIfEnvironmentVariable(named = "TEST_POSTGRES_JDBC_URL", matches = ".+")
public class Stage16CPeriodControlsPostgresIntegrationTest {

    @DynamicPropertySource
    static void postgresProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("TEST_POSTGRES_JDBC_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("TEST_POSTGRES_USERNAME"));
        registry.add("spring.datasource.password", () -> System.getenv("TEST_POSTGRES_PASSWORD"));
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider tokenProvider;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserRepository userRepository;
    @Autowired private OrganizationRepository organizationRepository;
    @Autowired private OrganizationMemberRepository memberRepository;
    @Autowired private FinancialYearRepository fyRepository;
    @Autowired private AccountingPeriodRepository periodRepository;
    @Autowired private JournalEntryRepository journalEntryRepository;
    @Autowired private GstDocumentRepository gstDocumentRepository;
    @Autowired private PeriodReopenLogRepository reopenLogRepository;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private PeriodCloseChecklistService checklistService;
    @Autowired private AccountingPeriodService periodService;

    private record Fixture(UUID orgId, UUID otherOrgId, UUID ownerId, String ownerEmail,
                           UUID fyId, UUID periodId, String ownerToken, String adminToken, String memberToken) {}

    private Fixture createFixture() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        User owner = new User();
        owner.setEmail("s16c-own-" + s + "@example.com");
        owner.setPasswordHash(passwordEncoder.encode("StrongPass#123"));
        owner.setFullName("S16C Owner");
        owner = userRepository.save(owner);

        User admin = new User();
        admin.setEmail("s16c-adm-" + s + "@example.com");
        admin.setPasswordHash(passwordEncoder.encode("StrongPass#123"));
        admin.setFullName("S16C Admin");
        admin = userRepository.save(admin);

        User member = new User();
        member.setEmail("s16c-mem-" + s + "@example.com");
        member.setPasswordHash(passwordEncoder.encode("StrongPass#123"));
        member.setFullName("S16C Member");
        member = userRepository.save(member);

        Organization org = organizationRepository.save(Organization.builder()
                .businessName("S16C Org " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());
        Organization otherOrg = organizationRepository.save(Organization.builder()
                .businessName("S16C Other " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());

        OrganizationMember om = new OrganizationMember();
        om.setOrganizationId(org.getId()); om.setUserId(owner.getId()); om.setRole("OWNER");
        memberRepository.save(om);

        OrganizationMember am = new OrganizationMember();
        am.setOrganizationId(org.getId()); am.setUserId(admin.getId()); am.setRole("ADMIN");
        memberRepository.save(am);

        OrganizationMember mm = new OrganizationMember();
        mm.setOrganizationId(org.getId()); mm.setUserId(member.getId()); mm.setRole("MEMBER");
        memberRepository.save(mm);

        FinancialYear fy = fyRepository.save(FinancialYear.builder()
                .organizationId(org.getId()).name("FY 2026-27-" + s)
                .startDate(LocalDate.of(2026, 4, 1)).endDate(LocalDate.of(2027, 3, 31)).isClosed(false).build());
        AccountingPeriod period = periodRepository.save(AccountingPeriod.builder()
                .organizationId(org.getId()).financialYearId(fy.getId())
                .periodNumber(1).periodName("April 2026")
                .startDate(LocalDate.of(2026, 4, 1)).endDate(LocalDate.of(2026, 4, 30)).isClosed(false).build());

        return new Fixture(org.getId(), otherOrg.getId(), owner.getId(), owner.getEmail(), fy.getId(), period.getId(),
                tokenProvider.generateToken(owner.getId(), owner.getEmail()),
                tokenProvider.generateToken(admin.getId(), admin.getEmail()),
                tokenProvider.generateToken(member.getId(), member.getEmail()));
    }

    private JournalEntry saveDraftJournalEntry(UUID orgId, String ref) {
        JournalEntry je = new JournalEntry();
        je.setOrganizationId(orgId);
        je.setEntryNumber("JE-16C-" + ref);
        je.setEntryDate(LocalDate.of(2026, 4, 15));
        je.setStatus(JournalEntryStatus.DRAFT);
        je.setTotalDebit(new BigDecimal("100.00"));
        je.setTotalCredit(new BigDecimal("100.00"));
        return journalEntryRepository.save(je);
    }

    private GstDocument saveDraftGstDocument(UUID orgId, String ref) {
        GstDocument doc = new GstDocument();
        doc.setOrganizationId(orgId);
        doc.setDocumentType(GstDocumentType.SALES_INVOICE);
        doc.setDocumentNumber("INV-16C-" + ref);
        doc.setDocumentDate(LocalDate.of(2026, 4, 10));
        doc.setPartyType(GstPartyType.CUSTOMER);
        doc.setPartyId(UUID.randomUUID());
        doc.setPartyName("Test Customer");
        doc.setSupplierStateCode("27");
        doc.setPlaceOfSupplyStateCode("27");
        doc.setSupplyType(GstSupplyType.INTRA_STATE);
        doc.setStatus(GstDocumentStatus.DRAFT);
        return gstDocumentRepository.save(doc);
    }

    @Test
    void blockerAndUnacknowledgedWarningPreventCloseUntilResolvedAndAcknowledged() throws Exception {
        Fixture f = createFixture();
        String suffix = UUID.randomUUID().toString().substring(0, 6);

        JournalEntry je = saveDraftJournalEntry(f.orgId(), suffix);
        saveDraftGstDocument(f.orgId(), suffix);

        // Hard blocker prevents closure
        mockMvc.perform(post("/api/accounting/periods/" + f.periodId() + "/close")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("ACC_DRAFT_JOURNAL_ENTRIES")));
        assertFalse(periodRepository.findById(f.periodId()).orElseThrow().isClosed());

        // Clear blocker, leave GST warning unacknowledged -> still blocked from closing
        je.setStatus(JournalEntryStatus.POSTED);
        journalEntryRepository.save(je);

        mockMvc.perform(post("/api/accounting/periods/" + f.periodId() + "/close")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("GST_DRAFT_DOCUMENTS")));
        assertFalse(periodRepository.findById(f.periodId()).orElseThrow().isClosed());

        // Evaluate checklist and acknowledge the warning
        PeriodCloseChecklistResponse checklist = checklistService.evaluate(
                f.orgId(), f.periodId(), f.ownerId(), f.ownerEmail());
        UUID gstItemId = checklist.getItems().stream()
                .filter(i -> "GST_DRAFT_DOCUMENTS".equals(i.getCheckCode()))
                .findFirst().orElseThrow().getId();
        checklistService.acknowledgeItem(
                f.orgId(), checklist.getId(), gstItemId,
                "Draft invoice carried forward to May review", f.ownerId(), f.ownerEmail());

        // Fresh evaluation check: adding a NEW blocker after acknowledgement must still prevent close
        JournalEntry lateJe = saveDraftJournalEntry(f.orgId(), suffix + "L");
        mockMvc.perform(post("/api/accounting/periods/" + f.periodId() + "/close")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("ACC_DRAFT_JOURNAL_ENTRIES")));

        lateJe.setStatus(JournalEntryStatus.POSTED);
        journalEntryRepository.save(lateJe);

        // Now close succeeds
        mockMvc.perform(post("/api/accounting/periods/" + f.periodId() + "/close")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isNoContent());

        assertTrue(periodRepository.findById(f.periodId()).orElseThrow().isClosed());

        // Closed period rejects posting validation
        assertThrows(IllegalStateException.class,
                () -> periodService.validatePeriodIsOpenForDate(f.orgId(), LocalDate.of(2026, 4, 15)));

        // Audit log recorded PERIOD_CLOSED
        assertTrue(auditLogRepository.findByOrganizationIdOrderByCreatedAtDesc(f.orgId()).stream()
                .anyMatch(a -> "PERIOD_CLOSED".equals(a.getEventType())));
    }

    @Test
    void reopenRequiresReasonBlocksClosedFyAndPersistsAuditHistory() throws Exception {
        Fixture f = createFixture();

        // Close clean period
        mockMvc.perform(post("/api/accounting/periods/" + f.periodId() + "/close")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.adminToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isNoContent());

        // Missing body / blank / too-short reason rejected
        mockMvc.perform(post("/api/accounting/periods/" + f.periodId() + "/reopen")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/accounting/periods/" + f.periodId() + "/reopen")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.orgId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"no\"}"))
                .andExpect(status().isBadRequest());

        // Valid reopen succeeds and records reopen log
        mockMvc.perform(post("/api/accounting/periods/" + f.periodId() + "/reopen")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.orgId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Late supplier invoice approved by CA\"}"))
                .andExpect(status().isNoContent());

        assertFalse(periodRepository.findById(f.periodId()).orElseThrow().isClosed());
        List<PeriodReopenLog> logs = reopenLogRepository
                .findByOrganizationIdAndAccountingPeriodIdOrderByReopenedAtDesc(f.orgId(), f.periodId());
        assertEquals(1, logs.size());
        assertEquals("Late supplier invoice approved by CA", logs.get(0).getReason());

        // GET reopen-logs returns persisted history
        mockMvc.perform(get("/api/accounting/periods/" + f.periodId() + "/reopen-logs")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reason").value("Late supplier invoice approved by CA"));

        // Close again, then mark parent FY closed -> reopen must be rejected
        mockMvc.perform(post("/api/accounting/periods/" + f.periodId() + "/close")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isNoContent());

        FinancialYear fy = fyRepository.findById(f.fyId()).orElseThrow();
        fy.setClosed(true);
        fyRepository.save(fy);

        mockMvc.perform(post("/api/accounting/periods/" + f.periodId() + "/reopen")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.orgId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Trying to reopen under closed FY\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("closed")));

        assertTrue(periodRepository.findById(f.periodId()).orElseThrow().isClosed());
        assertEquals(1, reopenLogRepository
                .findByOrganizationIdAndAccountingPeriodIdOrderByReopenedAtDesc(f.orgId(), f.periodId()).size());
    }

    @Test
    void concurrentCloseAndReopenSerializeCleanly() throws Exception {
        Fixture f = createFixture();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch closeReady = new CountDownLatch(2);
            CountDownLatch closeGo = new CountDownLatch(1);
            Callable<Boolean> closeTask = () -> {
                closeReady.countDown();
                closeGo.await(5, TimeUnit.SECONDS);
                periodService.closePeriod(f.orgId(), f.periodId(), f.ownerId(), f.ownerEmail());
                return true;
            };
            Future<Boolean> c1 = pool.submit(closeTask);
            Future<Boolean> c2 = pool.submit(closeTask);
            assertTrue(closeReady.await(5, TimeUnit.SECONDS));
            closeGo.countDown();
            assertTrue(c1.get(15, TimeUnit.SECONDS));
            assertTrue(c2.get(15, TimeUnit.SECONDS));
            assertTrue(periodRepository.findById(f.periodId()).orElseThrow().isClosed());

            CountDownLatch reopenReady = new CountDownLatch(2);
            CountDownLatch reopenGo = new CountDownLatch(1);
            Callable<Boolean> reopenTask = () -> {
                reopenReady.countDown();
                reopenGo.await(5, TimeUnit.SECONDS);
                periodService.reopenPeriod(f.orgId(), f.periodId(), "Concurrent audit adjustment", f.ownerId(), f.ownerEmail());
                return true;
            };
            Future<Boolean> r1 = pool.submit(reopenTask);
            Future<Boolean> r2 = pool.submit(reopenTask);
            assertTrue(reopenReady.await(5, TimeUnit.SECONDS));
            reopenGo.countDown();
            assertTrue(r1.get(15, TimeUnit.SECONDS));
            assertTrue(r2.get(15, TimeUnit.SECONDS));

            assertFalse(periodRepository.findById(f.periodId()).orElseThrow().isClosed());
            assertEquals(1, reopenLogRepository
                    .findByOrganizationIdAndAccountingPeriodIdOrderByReopenedAtDesc(f.orgId(), f.periodId()).size());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void enforcesSecurityAndTenantIsolation() throws Exception {
        Fixture f = createFixture();

        // 401 unauthenticated
        mockMvc.perform(post("/api/accounting/periods/" + f.periodId() + "/close")
                        .param("organizationId", f.orgId().toString()))
                .andExpect(status().isUnauthorized());

        // 403 MEMBER role on close & reopen
        mockMvc.perform(post("/api/accounting/periods/" + f.periodId() + "/close")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/accounting/periods/" + f.periodId() + "/reopen")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Member attempt to reopen\"}"))
                .andExpect(status().isForbidden());

        // 403 cross-org
        mockMvc.perform(post("/api/accounting/periods/" + f.periodId() + "/close")
                        .param("organizationId", f.otherOrgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.otherOrgId().toString()))
                .andExpect(status().isForbidden());

        // 403 mismatched X-Org-Id
        mockMvc.perform(post("/api/accounting/periods/" + f.periodId() + "/close")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.otherOrgId().toString()))
                .andExpect(status().isForbidden());
    }
}
