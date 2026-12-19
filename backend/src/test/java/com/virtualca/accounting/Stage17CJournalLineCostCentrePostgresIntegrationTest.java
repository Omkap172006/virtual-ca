package com.virtualca.accounting;

import com.virtualca.dto.accounting.*;
import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.repository.accounting.*;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.service.accounting.CostCentreService;
import com.virtualca.service.accounting.DoubleEntryAccountingEngine;
import com.virtualca.service.accounting.VoucherService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-test")
@EnabledIfEnvironmentVariable(named = "TEST_POSTGRES_JDBC_URL", matches = ".+")
public class Stage17CJournalLineCostCentrePostgresIntegrationTest {

    @DynamicPropertySource
    static void postgresProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("TEST_POSTGRES_JDBC_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("TEST_POSTGRES_USERNAME"));
        registry.add("spring.datasource.password", () -> System.getenv("TEST_POSTGRES_PASSWORD"));
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private JwtTokenProvider tokenProvider;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserRepository userRepository;
    @Autowired private OrganizationRepository organizationRepository;
    @Autowired private OrganizationMemberRepository memberRepository;
    @Autowired private ChartOfAccountRepository accountRepository;
    @Autowired private FinancialYearRepository fyRepository;
    @Autowired private AccountingPeriodRepository periodRepository;
    @Autowired private JournalEntryRepository journalEntryRepository;
    @Autowired private CostCentreService costCentreService;
    @Autowired private DoubleEntryAccountingEngine doubleEntryEngine;
    @Autowired private VoucherService voucherService;

    private record Fixture(UUID orgId, UUID otherOrgId, UUID ownerId, String ownerEmail,
                           UUID bankAccId, UUID rentExpAccId, UUID ccEngId, UUID ccOpsId, UUID otherCcId,
                           String ownerToken, String memberToken) {}

    private Fixture createFixture() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        User owner = saveUser("s17c-own-" + s + "@example.com", "S17C Owner");
        User member = saveUser("s17c-mem-" + s + "@example.com", "S17C Member");

        Organization org = organizationRepository.save(Organization.builder()
                .businessName("S17C Org " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());
        Organization otherOrg = organizationRepository.save(Organization.builder()
                .businessName("S17C Other " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());

        addMember(org.getId(), owner.getId(), "OWNER");
        addMember(org.getId(), member.getId(), "MEMBER");

        ChartOfAccount bank = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("1010").accountName("Bank")
                .accountType(AccountType.ASSET).normalBalance(NormalBalance.DEBIT).isActive(true).build());
        ChartOfAccount rent = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("5010").accountName("Rent Expense")
                .accountType(AccountType.EXPENSE).normalBalance(NormalBalance.DEBIT).isActive(true).build());

        FinancialYear fy = fyRepository.save(FinancialYear.builder()
                .organizationId(org.getId()).name("FY 2026-27-" + s)
                .startDate(LocalDate.of(2026, 4, 1)).endDate(LocalDate.of(2027, 3, 31)).isClosed(false).build());
        periodRepository.save(AccountingPeriod.builder()
                .organizationId(org.getId()).financialYearId(fy.getId())
                .periodNumber(1).periodName("FY Open")
                .startDate(LocalDate.of(2026, 4, 1)).endDate(LocalDate.of(2027, 3, 31)).isClosed(false).build());

        var ccEng = costCentreService.create(org.getId(), ccReq("ENG", "Engineering"), owner.getId(), owner.getEmail());
        var ccOps = costCentreService.create(org.getId(), ccReq("OPS", "Operations"), owner.getId(), owner.getEmail());
        var otherCc = costCentreService.create(otherOrg.getId(), ccReq("ENG", "Other Eng"), owner.getId(), owner.getEmail());

        return new Fixture(org.getId(), otherOrg.getId(), owner.getId(), owner.getEmail(),
                bank.getId(), rent.getId(), ccEng.getId(), ccOps.getId(), otherCc.getId(),
                tokenProvider.generateToken(owner.getId(), owner.getEmail()),
                tokenProvider.generateToken(member.getId(), member.getEmail()));
    }

    private User saveUser(String email, String name) {
        User u = new User();
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode("StrongPass#123"));
        u.setFullName(name);
        return userRepository.save(u);
    }

    private void addMember(UUID orgId, UUID userId, String role) {
        OrganizationMember m = new OrganizationMember();
        m.setOrganizationId(orgId);
        m.setUserId(userId);
        m.setRole(role);
        memberRepository.save(m);
    }

    private CostCentreRequest ccReq(String code, String name) {
        CostCentreRequest r = new CostCentreRequest();
        r.setCode(code);
        r.setName(name);
        return r;
    }

    private JournalEntryRequest jeReq(LocalDate date, boolean autoPost, UUID drAcc, UUID drCc, UUID crAcc, UUID crCc, BigDecimal amount) {
        JournalEntryLineRequest dr = new JournalEntryLineRequest(drAcc, amount, BigDecimal.ZERO, "Debit line");
        dr.setCostCentreId(drCc);
        JournalEntryLineRequest cr = new JournalEntryLineRequest(crAcc, BigDecimal.ZERO, amount, "Credit line");
        cr.setCostCentreId(crCc);
        JournalEntryRequest req = new JournalEntryRequest();
        req.setEntryDate(date);
        req.setDescription("Cost centre JE");
        req.setAutoPost(autoPost);
        req.setLines(List.of(dr, cr));
        return req;
    }

    @Test
    void journalLifecycleValidationReversalPropagationAndHistoricalInactiveDisplay() throws Exception {
        Fixture f = createFixture();

        // 1. Legacy/optional NULL costCentreId continues to work
        var nullCcJe = doubleEntryEngine.createJournalEntry(f.orgId(),
                jeReq(LocalDate.of(2026, 6, 1), true, f.rentExpAccId(), null, f.bankAccId(), null, new BigDecimal("100.00")),
                f.ownerId(), f.ownerEmail());
        assertNull(nullCcJe.getLines().get(0).getCostCentreId());

        // 2. Draft with cost centres -> update draft -> post
        var draft = doubleEntryEngine.createJournalEntry(f.orgId(),
                jeReq(LocalDate.of(2026, 6, 2), false, f.rentExpAccId(), f.ccEngId(), f.bankAccId(), null, new BigDecimal("500.00")),
                f.ownerId(), f.ownerEmail());
        assertEquals("ENG", draft.getLines().get(0).getCostCentreCode());

        var updated = doubleEntryEngine.updateDraftJournalEntry(f.orgId(), draft.getId(),
                jeReq(LocalDate.of(2026, 6, 2), false, f.rentExpAccId(), f.ccOpsId(), f.bankAccId(), f.ccEngId(), new BigDecimal("600.00")),
                f.ownerId(), f.ownerEmail());
        assertEquals("OPS", updated.getLines().get(0).getCostCentreCode());
        assertEquals("ENG", updated.getLines().get(1).getCostCentreCode());

        var posted = doubleEntryEngine.postJournalEntry(f.orgId(), updated.getId(), f.ownerId(), f.ownerEmail());
        assertEquals(JournalEntryStatus.POSTED, posted.getStatus());

        // 3. Posted journal cannot be edited to alter cost centre
        assertThrows(IllegalStateException.class, () ->
                doubleEntryEngine.updateDraftJournalEntry(f.orgId(), posted.getId(),
                        jeReq(LocalDate.of(2026, 6, 2), false, f.rentExpAccId(), null, f.bankAccId(), null, new BigDecimal("600.00")),
                        f.ownerId(), f.ownerEmail()));

        // 4. Cross-organization cost centre rejected
        assertThrows(IllegalArgumentException.class, () ->
                doubleEntryEngine.createJournalEntry(f.orgId(),
                        jeReq(LocalDate.of(2026, 6, 3), true, f.rentExpAccId(), f.otherCcId(), f.bankAccId(), null, new BigDecimal("100.00")),
                        f.ownerId(), f.ownerEmail()));

        // 5. Reversal propagates costCentreId and nets to zero per cost centre
        var reversed = doubleEntryEngine.reverseJournalEntry(f.orgId(), posted.getId(), "Correct allocation", f.ownerId(), f.ownerEmail());
        assertEquals(JournalEntryStatus.POSTED, reversed.getStatus());
        assertEquals(f.ccOpsId(), reversed.getLines().get(0).getCostCentreId());
        assertEquals(0, reversed.getLines().get(0).getCreditAmount().compareTo(new BigDecimal("600.00")));
        assertEquals(f.ccEngId(), reversed.getLines().get(1).getCostCentreId());
        assertEquals(0, reversed.getLines().get(1).getDebitAmount().compareTo(new BigDecimal("600.00")));

        // 6. Deactivate OPS -> new assignment rejected, historical journal detail still shows OPS marked inactive
        costCentreService.deactivate(f.orgId(), f.ccOpsId(), f.ownerId(), f.ownerEmail());
        assertThrows(IllegalArgumentException.class, () ->
                doubleEntryEngine.createJournalEntry(f.orgId(),
                        jeReq(LocalDate.of(2026, 6, 4), true, f.rentExpAccId(), f.ccOpsId(), f.bankAccId(), null, new BigDecimal("50.00")),
                        f.ownerId(), f.ownerEmail()));

        mockMvc.perform(get("/api/accounting/journal-entries/" + posted.getId())
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lines[0].costCentreCode").value("OPS"))
                .andExpect(jsonPath("$.lines[0].costCentreActive").value(false));
    }

    @Test
    void voucherIntegrationPassesCostCentresThroughAndPropagatesOnReversal() {
        Fixture f = createFixture();
        VoucherLineRequest dr = new VoucherLineRequest(f.rentExpAccId(), new BigDecimal("250.00"), BigDecimal.ZERO, "Rent split");
        dr.setCostCentreId(f.ccEngId());
        VoucherLineRequest cr = new VoucherLineRequest(f.bankAccId(), BigDecimal.ZERO, new BigDecimal("250.00"), "Bank out");
        cr.setCostCentreId(f.ccOpsId());

        VoucherRequest vr = new VoucherRequest();
        vr.setVoucherType(VoucherType.JOURNAL);
        vr.setVoucherDate(LocalDate.of(2026, 6, 5));
        vr.setNarration("Split voucher");
        vr.setAutoPost(true);
        vr.setLines(List.of(dr, cr));

        var posted = voucherService.createVoucher(f.orgId(), vr, f.ownerId(), f.ownerEmail());
        assertEquals("POSTED", posted.getStatus());
        assertEquals(f.ccEngId(), posted.getLines().get(0).getCostCentreId());
        assertEquals("ENG", posted.getLines().get(0).getCostCentreCode());
        assertNotNull(posted.getJournalEntryId());

        var je = doubleEntryEngine.getJournalEntryById(f.orgId(), posted.getJournalEntryId());
        assertEquals(f.ccEngId(), je.getLines().get(0).getCostCentreId());
        assertEquals(f.ccOpsId(), je.getLines().get(1).getCostCentreId());

        var revVoucher = voucherService.reverseVoucher(f.orgId(), posted.getId(), "Reverse voucher", f.ownerId(), f.ownerEmail());
        assertEquals(f.ccEngId(), revVoucher.getLines().get(0).getCostCentreId());
        assertEquals(f.ccOpsId(), revVoucher.getLines().get(1).getCostCentreId());
    }

    @Test
    void caseInsensitiveDbUniqueIndexAndConcurrentDeactivationVsPosting() {
        Fixture f = createFixture();

        // Direct case-insensitive duplicate insert must fail at DB level (uq_cost_centre_org_lower_code)
        assertThrows(DataIntegrityViolationException.class, () ->
                jdbcTemplate.update(
                        "INSERT INTO cost_centre (id, organization_id, code, name, is_active) VALUES (?, ?, ?, ?, true)",
                        UUID.randomUUID(), f.orgId(), "eng", "Lower Duplicate"));

        // Concurrent deactivation vs journal posting must serialize cleanly
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch go = new CountDownLatch(1);
            Future<Boolean> postF = pool.submit(() -> {
                ready.countDown();
                go.await(5, TimeUnit.SECONDS);
                try {
                    doubleEntryEngine.createJournalEntry(f.orgId(),
                            jeReq(LocalDate.of(2026, 6, 10), true, f.rentExpAccId(), f.ccEngId(), f.bankAccId(), null, new BigDecimal("77.00")),
                            f.ownerId(), f.ownerEmail());
                    return true;
                } catch (IllegalArgumentException ex) {
                    return false;
                }
            });
            Future<Boolean> deactF = pool.submit(() -> {
                ready.countDown();
                go.await(5, TimeUnit.SECONDS);
                costCentreService.deactivate(f.orgId(), f.ccEngId(), f.ownerId(), f.ownerEmail());
                return true;
            });
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            go.countDown();

            assertTrue(deactF.get(15, TimeUnit.SECONDS));
            postF.get(15, TimeUnit.SECONDS); // Either succeeded before deactivation OR rejected cleanly
            assertFalse(costCentreService.getById(f.orgId(), f.ccEngId()).isActive());
        } catch (Exception e) {
            fail("Unexpected concurrency failure: " + e.getMessage());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void enforcesSecurityOnJournalCostCentreEndpoints() throws Exception {
        Fixture f = createFixture();
        // 401 unauthenticated
        mockMvc.perform(get("/api/accounting/journal-entries")
                        .param("organizationId", f.orgId().toString()))
                .andExpect(status().isUnauthorized());

        // 403 mismatched X-Org-Id
        mockMvc.perform(get("/api/accounting/journal-entries")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.otherOrgId().toString()))
                .andExpect(status().isForbidden());
    }
}
