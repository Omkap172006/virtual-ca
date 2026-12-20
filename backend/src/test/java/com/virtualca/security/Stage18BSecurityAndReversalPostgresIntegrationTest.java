package com.virtualca.security;

import com.virtualca.config.SecurityConfig;
import com.virtualca.dto.AuthResponse;
import com.virtualca.dto.LoginRequest;
import com.virtualca.dto.accounting.*;
import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.RefreshToken;
import com.virtualca.model.User;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.RefreshTokenRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.repository.accounting.*;
import com.virtualca.service.AuthService;
import com.virtualca.service.RefreshTokenService;
import com.virtualca.service.accounting.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-test")
@EnabledIfEnvironmentVariable(named = "TEST_POSTGRES_JDBC_URL", matches = ".+")
public class Stage18BSecurityAndReversalPostgresIntegrationTest {

    @DynamicPropertySource
    static void postgresProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("TEST_POSTGRES_JDBC_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("TEST_POSTGRES_USERNAME"));
        registry.add("spring.datasource.password", () -> System.getenv("TEST_POSTGRES_PASSWORD"));
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private AuthService authService;
    @Autowired private RefreshTokenService refreshTokenService;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserRepository userRepository;
    @Autowired private OrganizationRepository organizationRepository;
    @Autowired private OrganizationMemberRepository memberRepository;
    @Autowired private ChartOfAccountRepository accountRepository;
    @Autowired private FinancialYearRepository fyRepository;
    @Autowired private AccountingPeriodRepository periodRepository;
    @Autowired private CostCentreService costCentreService;
    @Autowired private DoubleEntryAccountingEngine doubleEntryEngine;
    @Autowired private FinancialReportService reportService;

    private User createUser(String prefix, String password) {
        String s = UUID.randomUUID().toString().substring(0, 8);
        User u = new User();
        u.setEmail(prefix + "-" + s + "@example.com");
        u.setPasswordHash(passwordEncoder.encode(password));
        u.setFullName("Stage 18B User " + s);
        u.setActive(true);
        return userRepository.save(u);
    }

    @Test
    void refreshTokenRotationReuseDetectionLogoutAndExpiry() {
        User u = createUser("rt", "StrongPass#123");
        LoginRequest req = new LoginRequest();
        req.setEmail(u.getEmail());
        req.setPassword("StrongPass#123");

        AuthResponse loginResp = authService.login(req);
        assertNotNull(loginResp.getToken());
        assertNotNull(loginResp.getRefreshToken());
        assertTrue(loginResp.getExpiresIn() > 0);

        // Only SHA-256 hash is stored in DB, never raw token
        String origRaw = loginResp.getRefreshToken();
        String origHash = RefreshTokenService.sha256Hex(origRaw);
        assertNotEquals(origRaw, origHash);
        RefreshToken stored = refreshTokenRepository.findByTokenHash(origHash).orElseThrow();
        assertEquals(u.getId(), stored.getUserId());

        // Rotate successfully
        AuthResponse rotated = authService.refresh(origRaw);
        assertNotNull(rotated.getRefreshToken());
        assertNotEquals(origRaw, rotated.getRefreshToken());

        // Reusing already-rotated token triggers family revocation
        assertThrows(BadCredentialsException.class, () -> authService.refresh(origRaw));
        assertThrows(BadCredentialsException.class, () -> authService.refresh(rotated.getRefreshToken()));

        // Logout revokes single refresh token
        AuthResponse login2 = authService.login(req);
        authService.logout(login2.getRefreshToken());
        assertThrows(BadCredentialsException.class, () -> authService.refresh(login2.getRefreshToken()));

        // Expired token is rejected
        RefreshTokenService.IssuedRefreshToken expIssued = refreshTokenService.issueNewFamily(u.getId());
        RefreshToken expEntity = refreshTokenRepository.findByTokenHash(RefreshTokenService.sha256Hex(expIssued.rawToken())).orElseThrow();
        expEntity.setExpiresAt(OffsetDateTime.now().minusMinutes(5));
        refreshTokenRepository.save(expEntity);
        assertThrows(BadCredentialsException.class, () -> authService.refresh(expIssued.rawToken()));

        // Logout-all revokes multiple sessions
        AuthResponse s1 = authService.login(req);
        AuthResponse s2 = authService.login(req);
        assertTrue(authService.logoutAll(u.getId()) >= 2);
        assertThrows(BadCredentialsException.class, () -> authService.refresh(s1.getRefreshToken()));
        assertThrows(BadCredentialsException.class, () -> authService.refresh(s2.getRefreshToken()));

        // Inactive user cannot refresh
        AuthResponse s3 = authService.login(req);
        u.setActive(false);
        userRepository.save(u);
        assertThrows(BadCredentialsException.class, () -> authService.refresh(s3.getRefreshToken()));
    }

    @Test
    void concurrentRefreshAllowsOnlyOneRotation() throws Exception {
        User u = createUser("conc-rt", "StrongPass#123");
        RefreshTokenService.IssuedRefreshToken issued = refreshTokenService.issueNewFamily(u.getId());

        ExecutorService pool = Executors.newFixedThreadPool(4);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger failure = new AtomicInteger();

        List<? extends Future<?>> futures = java.util.stream.IntStream.range(0, 4).mapToObj(i -> pool.submit(() -> {
            try {
                start.await();
                refreshTokenService.rotate(issued.rawToken());
                success.incrementAndGet();
            } catch (Exception e) {
                failure.incrementAndGet();
            }
        })).toList();

        start.countDown();
        for (Future<?> f : futures) f.get(15, TimeUnit.SECONDS);
        pool.shutdown();

        assertEquals(1, success.get());
        assertEquals(3, failure.get());
    }

    @Test
    void rateLimiterAndSwaggerProfileGatingEnforced() throws Exception {
        // Unit check on Swagger gating across prod vs dev vs explicit override
        SecurityConfig prodDefault = new SecurityConfig(jwtTokenProvider, "", new InMemoryRateLimiterService(), true, 30, 30, 120, "", "prod");
        assertFalse(prodDefault.isSwaggerPublicAccess());
        SecurityConfig devDefault = new SecurityConfig(jwtTokenProvider, "", new InMemoryRateLimiterService(), true, 30, 30, 120, "", "dev");
        assertTrue(devDefault.isSwaggerPublicAccess());
        SecurityConfig prodOverride = new SecurityConfig(jwtTokenProvider, "", new InMemoryRateLimiterService(), true, 30, 30, 120, "true", "prod");
        assertTrue(prodOverride.isSwaggerPublicAccess());

        // Concurrent rate limiter test
        InMemoryRateLimiterService limiter = new InMemoryRateLimiterService();
        ExecutorService pool = Executors.newFixedThreadPool(6);
        AtomicInteger allowed = new AtomicInteger();
        AtomicInteger blocked = new AtomicInteger();
        List<? extends Future<?>> futures = java.util.stream.IntStream.range(0, 12).mapToObj(i -> pool.submit(() -> {
            var d = limiter.tryAcquire("auth:test:127.0.0.1", 5);
            if (d.allowed()) allowed.incrementAndGet();
            else {
                assertTrue(d.retryAfterSeconds() >= 1);
                blocked.incrementAndGet();
            }
        })).toList();
        for (Future<?> f : futures) f.get(10, TimeUnit.SECONDS);
        pool.shutdown();
        assertEquals(5, allowed.get());
        assertEquals(7, blocked.get());

        // Separate keys do not starve each other
        assertTrue(limiter.tryAcquire("export:127.0.0.1:org-a", 1).allowed());
        assertFalse(limiter.tryAcquire("export:127.0.0.1:org-a", 1).allowed());
        assertTrue(limiter.tryAcquire("export:127.0.0.1:org-b", 1).allowed());

        // Unauthenticated /api/auth/refresh without token returns 401
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"invalid-token\"}"))
                .andExpect(status().isUnauthorized());

        // Unauthenticated /api/auth/logout-all returns 401
        mockMvc.perform(post("/api/auth/logout-all"))
                .andExpect(status().isUnauthorized());

        // Unauthenticated /api/accounting/reports/trial-balance returns 401
        mockMvc.perform(get("/api/accounting/reports/trial-balance")
                        .param("organizationId", UUID.randomUUID().toString()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void explicitReversalDateValidatesPeriodPreservesCostCentreAndPreventsDuplicates() throws Exception {
        String s = UUID.randomUUID().toString().substring(0, 8);
        User owner = createUser("rev-own", "StrongPass#123");
        Organization org = organizationRepository.save(Organization.builder()
                .businessName("Rev Org " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());
        OrganizationMember m = new OrganizationMember();
        m.setOrganizationId(org.getId()); m.setUserId(owner.getId()); m.setRole("OWNER");
        memberRepository.save(m);

        ChartOfAccount cash = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("1010").accountName("Cash")
                .accountType(AccountType.ASSET).accountSubtype("CASH").normalBalance(NormalBalance.DEBIT).isActive(true).build());
        ChartOfAccount sales = accountRepository.save(ChartOfAccount.builder()
                .organizationId(org.getId()).accountCode("4010").accountName("Sales")
                .accountType(AccountType.REVENUE).normalBalance(NormalBalance.CREDIT).isActive(true).build());

        // Closed period FY1 (2024-04 to 2025-03)
        FinancialYear fy1 = fyRepository.save(FinancialYear.builder()
                .organizationId(org.getId()).name("FY 2024-25-" + s)
                .startDate(LocalDate.of(2024, 4, 1)).endDate(LocalDate.of(2025, 3, 31)).isClosed(false).build());
        periodRepository.save(AccountingPeriod.builder()
                .organizationId(org.getId()).financialYearId(fy1.getId())
                .periodNumber(1).periodName("FY1 Closed")
                .startDate(LocalDate.of(2024, 4, 1)).endDate(LocalDate.of(2025, 3, 31)).isClosed(true).build());

        // Open FY2 (2025-04 to 2026-03)
        FinancialYear fy2 = fyRepository.save(FinancialYear.builder()
                .organizationId(org.getId()).name("FY 2025-26-" + s)
                .startDate(LocalDate.of(2025, 4, 1)).endDate(LocalDate.of(2026, 3, 31)).isClosed(false).build());
        periodRepository.save(AccountingPeriod.builder()
                .organizationId(org.getId()).financialYearId(fy2.getId())
                .periodNumber(1).periodName("FY2 Open")
                .startDate(LocalDate.of(2025, 4, 1)).endDate(LocalDate.of(2026, 3, 31)).isClosed(false).build());

        CostCentreRequest ccReq = new CostCentreRequest();
        ccReq.setCode("OPS"); ccReq.setName("Operations");
        CostCentreResponse cc = costCentreService.create(org.getId(), ccReq, owner.getId(), owner.getEmail());

        JournalEntryLineRequest dr = new JournalEntryLineRequest(cash.getId(), new BigDecimal("1000.00"), BigDecimal.ZERO, "Dr");
        dr.setCostCentreId(cc.getId());
        JournalEntryLineRequest cr = new JournalEntryLineRequest(sales.getId(), BigDecimal.ZERO, new BigDecimal("1000.00"), "Cr");
        cr.setCostCentreId(cc.getId());
        JournalEntryRequest jeReq = new JournalEntryRequest();
        jeReq.setEntryDate(LocalDate.of(2025, 4, 10));
        jeReq.setDescription("Original sale");
        jeReq.setAutoPost(true);
        jeReq.setLines(List.of(dr, cr));
        JournalEntryResponse orig = doubleEntryEngine.createJournalEntry(org.getId(), jeReq, owner.getId(), owner.getEmail());

        // Reversal into closed period must fail
        assertThrows(IllegalStateException.class, () ->
                doubleEntryEngine.reverseJournalEntry(org.getId(), orig.getId(), "Too early",
                        LocalDate.of(2025, 2, 15), owner.getId(), owner.getEmail()));

        // Reversal on explicit open date in same FY succeeds and preserves cost centre
        LocalDate revDate = LocalDate.of(2025, 4, 25);
        JournalEntryResponse rev = doubleEntryEngine.reverseJournalEntry(
                org.getId(), orig.getId(), "Correction", revDate, owner.getId(), owner.getEmail());
        assertEquals(revDate, rev.getEntryDate());
        assertTrue(rev.getLines().stream().allMatch(l -> cc.getId().equals(l.getCostCentreId())));

        // Duplicate reversal fails
        assertThrows(IllegalStateException.class, () ->
                doubleEntryEngine.reverseJournalEntry(org.getId(), orig.getId(), "Duplicate",
                        revDate, owner.getId(), owner.getEmail()));

        // Historical report before reversal shows 1000; full month nets to 0
        ProfitLossResponse before = reportService.getProfitAndLoss(org.getId(), LocalDate.of(2025, 4, 1), LocalDate.of(2025, 4, 20));
        assertEquals(0, new BigDecimal("1000.0000").compareTo(before.getTotalIncome()));

        ProfitLossResponse after = reportService.getProfitAndLoss(org.getId(), LocalDate.of(2025, 4, 1), LocalDate.of(2025, 4, 30));
        assertEquals(0, BigDecimal.ZERO.compareTo(after.getTotalIncome()));
    }
}
