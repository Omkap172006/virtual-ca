package com.virtualca.accounting;

import com.virtualca.dto.accounting.PeriodCloseChecklistResponse;
import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.model.accounting.*;
import com.virtualca.model.gst.*;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.repository.accounting.AccountingPeriodRepository;
import com.virtualca.repository.accounting.FinancialYearRepository;
import com.virtualca.repository.accounting.JournalEntryRepository;
import com.virtualca.repository.gst.GstDocumentRepository;
import com.virtualca.security.JwtTokenProvider;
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
import java.util.UUID;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-test")
@EnabledIfEnvironmentVariable(named = "TEST_POSTGRES_JDBC_URL", matches = ".+")
public class V44PeriodCloseChecklistPostgresIntegrationTest {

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
    @Autowired private PeriodCloseChecklistService checklistService;

    private record Fixture(UUID orgId, UUID otherOrgId, UUID ownerId, String ownerEmail,
                           UUID periodId, String ownerToken, String memberToken) {}

    private Fixture createFixture() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        User owner = new User();
        owner.setEmail("pc-own-" + s + "@example.com");
        owner.setPasswordHash(passwordEncoder.encode("StrongPass#123"));
        owner.setFullName("PC Owner");
        owner = userRepository.save(owner);

        User member = new User();
        member.setEmail("pc-mem-" + s + "@example.com");
        member.setPasswordHash(passwordEncoder.encode("StrongPass#123"));
        member.setFullName("PC Member");
        member = userRepository.save(member);

        Organization org = organizationRepository.save(Organization.builder()
                .businessName("PC Org " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());
        Organization otherOrg = organizationRepository.save(Organization.builder()
                .businessName("PC Other " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());

        OrganizationMember om = new OrganizationMember();
        om.setOrganizationId(org.getId()); om.setUserId(owner.getId()); om.setRole("OWNER");
        memberRepository.save(om);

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

        return new Fixture(org.getId(), otherOrg.getId(), owner.getId(), owner.getEmail(), period.getId(),
                tokenProvider.generateToken(owner.getId(), owner.getEmail()),
                tokenProvider.generateToken(member.getId(), member.getEmail()));
    }

    @Test
    void evaluatesBlockersWarningsAcknowledgementAndIdempotency() {
        Fixture f = createFixture();
        // Clean period is READY
        PeriodCloseChecklistResponse ready = checklistService.evaluate(f.orgId(), f.periodId(), f.ownerId(), f.ownerEmail());
        assertEquals(PeriodCloseChecklistStatus.READY, ready.getStatus());
        assertEquals(9, ready.getItems().size());
        assertEquals(0, ready.getBlockerFailCount());

        // Add draft journal entry (BLOCKER) and draft GST document (WARNING)
        JournalEntry je = new JournalEntry();
        je.setOrganizationId(f.orgId());
        je.setEntryNumber("JE-PC-" + UUID.randomUUID().toString().substring(0, 6));
        je.setEntryDate(LocalDate.of(2026, 4, 12));
        je.setStatus(JournalEntryStatus.DRAFT);
        je.setTotalDebit(new BigDecimal("100.00"));
        je.setTotalCredit(new BigDecimal("100.00"));
        journalEntryRepository.save(je);

        GstDocument doc = new GstDocument();
        doc.setOrganizationId(f.orgId());
        doc.setDocumentType(GstDocumentType.SALES_INVOICE);
        doc.setDocumentNumber("INV-PC-" + UUID.randomUUID().toString().substring(0, 6));
        doc.setDocumentDate(LocalDate.of(2026, 4, 15));
        doc.setPartyType(GstPartyType.CUSTOMER);
        doc.setPartyId(UUID.randomUUID());
        doc.setPartyName("Test Party");
        doc.setSupplierStateCode("27");
        doc.setPlaceOfSupplyStateCode("27");
        doc.setSupplyType(GstSupplyType.INTRA_STATE);
        doc.setStatus(GstDocumentStatus.DRAFT);
        gstDocumentRepository.save(doc);

        PeriodCloseChecklistResponse blocked = checklistService.evaluate(f.orgId(), f.periodId(), f.ownerId(), f.ownerEmail());
        assertEquals(ready.getId(), blocked.getId(), "Re-evaluation must reuse checklist row");
        assertEquals(PeriodCloseChecklistStatus.BLOCKED, blocked.getStatus());
        assertEquals(1, blocked.getBlockerFailCount());
        assertEquals(1, blocked.getUnacknowledgedWarningCount());

        PeriodCloseChecklistResponse.ItemDto blocker = blocked.getItems().stream()
                .filter(i -> "ACC_DRAFT_JOURNAL_ENTRIES".equals(i.getCheckCode())).findFirst().orElseThrow();
        PeriodCloseChecklistResponse.ItemDto warning = blocked.getItems().stream()
                .filter(i -> "GST_DRAFT_DOCUMENTS".equals(i.getCheckCode())).findFirst().orElseThrow();

        // Blocker cannot be bypassed via acknowledgement
        assertThrows(IllegalStateException.class, () ->
                checklistService.acknowledgeItem(f.orgId(), blocked.getId(), blocker.getId(), "Trying to bypass", f.ownerId(), f.ownerEmail()));

        // Short reason rejected
        assertThrows(IllegalArgumentException.class, () ->
                checklistService.acknowledgeItem(f.orgId(), blocked.getId(), warning.getId(), "no", f.ownerId(), f.ownerEmail()));

        // Valid warning acknowledgement persists
        PeriodCloseChecklistResponse acked = checklistService.acknowledgeItem(
                f.orgId(), blocked.getId(), warning.getId(), "Deferred draft invoice to May", f.ownerId(), f.ownerEmail());
        assertEquals(1, acked.getAcknowledgedWarningCount());
        assertEquals(0, acked.getUnacknowledgedWarningCount());

        // Re-evaluation preserves acknowledgement and avoids duplicate items
        PeriodCloseChecklistResponse reeval = checklistService.evaluate(f.orgId(), f.periodId(), f.ownerId(), f.ownerEmail());
        assertEquals(9, reeval.getItems().size());
        assertEquals(1, reeval.getAcknowledgedWarningCount());
    }

    @Test
    void concurrentEvaluationsDoNotDuplicateChecklist() throws Exception {
        Fixture f = createFixture();
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<UUID> task = () -> {
                ready.countDown();
                start.await();
                try {
                    return checklistService.evaluate(f.orgId(), f.periodId(), f.ownerId(), f.ownerEmail()).getId();
                } catch (RuntimeException ex) {
                    return null;
                }
            };
            Future<UUID> r1 = pool.submit(task);
            Future<UUID> r2 = pool.submit(task);
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            UUID id1 = r1.get(15, TimeUnit.SECONDS);
            UUID id2 = r2.get(15, TimeUnit.SECONDS);
            assertTrue(id1 != null || id2 != null);
            if (id1 != null && id2 != null) {
                assertEquals(id1, id2);
            }
        } finally {
            pool.shutdownNow();
        }
        assertEquals(9, checklistService.getByPeriod(f.orgId(), f.periodId()).getItems().size());
    }

    @Test
    void securityFilterChainEnforcesRolesAndTenantIsolation() throws Exception {
        Fixture f = createFixture();
        String body = "{\"accountingPeriodId\":\"" + f.periodId() + "\"}";

        // Unauthenticated -> 401
        mockMvc.perform(post("/api/accounting/period-close/checklists/evaluate")
                        .param("organizationId", f.orgId().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());

        // MEMBER forbidden on evaluate -> 403
        mockMvc.perform(post("/api/accounting/period-close/checklists/evaluate")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());

        // Cross-org rejected -> 403
        mockMvc.perform(get("/api/accounting/period-close/checklists/period/" + f.periodId())
                        .param("organizationId", f.otherOrgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.otherOrgId().toString()))
                .andExpect(status().isForbidden());

        // Mismatched X-Org-Id -> 403
        mockMvc.perform(post("/api/accounting/period-close/checklists/evaluate")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.otherOrgId().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());

        // OWNER evaluate -> 200
        mockMvc.perform(post("/api/accounting/period-close/checklists/evaluate")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.orgId().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
    }
}
