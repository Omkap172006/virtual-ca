package com.virtualca.accounting;

import com.virtualca.dto.accounting.CostCentreRequest;
import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.repository.AuditLogRepository;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.repository.accounting.CostCentreRepository;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.service.accounting.CostCentreService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;
import java.util.concurrent.*;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-test")
@EnabledIfEnvironmentVariable(named = "TEST_POSTGRES_JDBC_URL", matches = ".+")
public class Stage17BCostCentrePostgresIntegrationTest {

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
    @Autowired private CostCentreRepository costCentreRepository;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private CostCentreService costCentreService;

    private record Fixture(UUID orgId, UUID otherOrgId, UUID ownerId, String ownerEmail,
                           String ownerToken, String adminToken, String memberToken, String otherOwnerToken) {}

    private Fixture createFixture() {
        String s = UUID.randomUUID().toString().substring(0, 8);
        User owner = saveUser("cc-own-" + s + "@example.com", "CC Owner");
        User admin = saveUser("cc-adm-" + s + "@example.com", "CC Admin");
        User member = saveUser("cc-mem-" + s + "@example.com", "CC Member");
        User otherOwner = saveUser("cc-oth-" + s + "@example.com", "CC Other");

        Organization org = organizationRepository.save(Organization.builder()
                .businessName("CC Org " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());
        Organization otherOrg = organizationRepository.save(Organization.builder()
                .businessName("CC Other " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());

        addMember(org.getId(), owner.getId(), "OWNER");
        addMember(org.getId(), admin.getId(), "ADMIN");
        addMember(org.getId(), member.getId(), "MEMBER");
        addMember(otherOrg.getId(), otherOwner.getId(), "OWNER");

        return new Fixture(
                org.getId(), otherOrg.getId(), owner.getId(), owner.getEmail(),
                tokenProvider.generateToken(owner.getId(), owner.getEmail()),
                tokenProvider.generateToken(admin.getId(), admin.getEmail()),
                tokenProvider.generateToken(member.getId(), member.getEmail()),
                tokenProvider.generateToken(otherOwner.getId(), otherOwner.getEmail())
        );
    }

    private User saveUser(String email, String fullName) {
        User u = new User();
        u.setEmail(email);
        u.setPasswordHash(passwordEncoder.encode("StrongPass#123"));
        u.setFullName(fullName);
        return userRepository.save(u);
    }

    private void addMember(UUID orgId, UUID userId, String role) {
        OrganizationMember m = new OrganizationMember();
        m.setOrganizationId(orgId);
        m.setUserId(userId);
        m.setRole(role);
        memberRepository.save(m);
    }

    private CostCentreRequest req(String code, String name, String desc, UUID parentId) {
        CostCentreRequest r = new CostCentreRequest();
        r.setCode(code);
        r.setName(name);
        r.setDescription(desc);
        r.setParentId(parentId);
        return r;
    }

    @Test
    void crudHierarchyCycleProtectionActivationDeactivationAndAuditLogs() throws Exception {
        Fixture f = createFixture();

        // Create root in Org 1 and same code in Org 2 (allowed across tenants)
        var root = costCentreService.create(f.orgId(), req("hq", "Headquarters", "Main office", null), f.ownerId(), f.ownerEmail());
        assertEquals("HQ", root.getCode());
        var otherOrgRoot = costCentreService.create(f.otherOrgId(), req("HQ", "Other HQ", null, null), f.ownerId(), f.ownerEmail());
        assertNotEquals(root.getId(), otherOrgRoot.getId());

        // Duplicate code within same org rejected
        assertThrows(IllegalArgumentException.class, () ->
                costCentreService.create(f.orgId(), req("hq", "Duplicate", null, null), f.ownerId(), f.ownerEmail()));

        // Cross-org parent rejected
        assertThrows(IllegalArgumentException.class, () ->
                costCentreService.create(f.orgId(), req("SUB", "Sub", null, otherOrgRoot.getId()), f.ownerId(), f.ownerEmail()));

        // Create deep hierarchy (HQ -> L1 -> L2 -> L3 -> L4)
        var l1 = costCentreService.create(f.orgId(), req("L1", "Level 1", null, root.getId()), f.ownerId(), f.ownerEmail());
        var l2 = costCentreService.create(f.orgId(), req("L2", "Level 2", null, l1.getId()), f.ownerId(), f.ownerEmail());
        var l3 = costCentreService.create(f.orgId(), req("L3", "Level 3", null, l2.getId()), f.ownerId(), f.ownerEmail());
        var l4 = costCentreService.create(f.orgId(), req("L4", "Level 4", null, l3.getId()), f.ownerId(), f.ownerEmail());

        // Self-parent rejected
        assertThrows(IllegalArgumentException.class, () ->
                costCentreService.update(f.orgId(), l1.getId(), req("L1", "Level 1", null, l1.getId()), f.ownerId(), f.ownerEmail()));

        // Descendant cycle rejected (HQ parent -> L4)
        assertThrows(IllegalArgumentException.class, () ->
                costCentreService.update(f.orgId(), root.getId(), req("HQ", "Headquarters", null, l4.getId()), f.ownerId(), f.ownerEmail()));

        // Update with parent change triggers COST_CENTRE_PARENT_CHANGED audit event
        var moved = costCentreService.update(f.orgId(), l4.getId(), req("L4", "Level 4 Moved", "Moved", l1.getId()), f.ownerId(), f.ownerEmail());
        assertEquals(l1.getId(), moved.getParentId());

        // Cannot deactivate parent with active children
        assertThrows(IllegalStateException.class, () ->
                costCentreService.deactivate(f.orgId(), l1.getId(), f.ownerId(), f.ownerEmail()));

        // Deactivate leaf, then parent activation/deactivation rules
        var d4 = costCentreService.deactivate(f.orgId(), l4.getId(), f.ownerId(), f.ownerEmail());
        assertFalse(d4.isActive());
        costCentreService.deactivate(f.orgId(), l3.getId(), f.ownerId(), f.ownerEmail());
        costCentreService.deactivate(f.orgId(), l2.getId(), f.ownerId(), f.ownerEmail());
        var d1 = costCentreService.deactivate(f.orgId(), l1.getId(), f.ownerId(), f.ownerEmail());
        assertFalse(d1.isActive());

        // Cannot reactivate child while parent is inactive
        assertThrows(IllegalStateException.class, () ->
                costCentreService.activate(f.orgId(), l4.getId(), f.ownerId(), f.ownerEmail()));

        // Reactivate parent then child
        assertTrue(costCentreService.activate(f.orgId(), l1.getId(), f.ownerId(), f.ownerEmail()).isActive());
        assertTrue(costCentreService.activate(f.orgId(), l4.getId(), f.ownerId(), f.ownerEmail()).isActive());

        // Verify tree endpoint returns tenant-scoped hierarchy
        mockMvc.perform(get("/api/accounting/cost-centres/tree")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].code").value("HQ"));

        // Verify paginated search endpoint
        mockMvc.perform(get("/api/accounting/cost-centres")
                        .param("organizationId", f.orgId().toString())
                        .param("search", "Moved")
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].code").value("L4"));

        // Verify audit events recorded
        var events = auditLogRepository.findByOrganizationIdOrderByCreatedAtDesc(f.orgId())
                .stream().map(a -> a.getEventType()).toList();
        assertTrue(events.contains("COST_CENTRE_CREATED"));
        assertTrue(events.contains("COST_CENTRE_UPDATED"));
        assertTrue(events.contains("COST_CENTRE_PARENT_CHANGED"));
        assertTrue(events.contains("COST_CENTRE_DEACTIVATED"));
        assertTrue(events.contains("COST_CENTRE_ACTIVATED"));
    }

    @Test
    void concurrentDuplicateCodeAllowsExactlyOneSuccess() throws Exception {
        Fixture f = createFixture();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch go = new CountDownLatch(1);
            Callable<Boolean> task = () -> {
                ready.countDown();
                go.await(5, TimeUnit.SECONDS);
                try {
                    costCentreService.create(f.orgId(), req("RACE", "Race CC", null, null), f.ownerId(), f.ownerEmail());
                    return true;
                } catch (IllegalArgumentException | DataIntegrityViolationException ex) {
                    return false;
                }
            };
            Future<Boolean> r1 = pool.submit(task);
            Future<Boolean> r2 = pool.submit(task);
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            go.countDown();

            int wins = (r1.get(15, TimeUnit.SECONDS) ? 1 : 0) + (r2.get(15, TimeUnit.SECONDS) ? 1 : 0);
            assertEquals(1, wins, "Exactly one concurrent duplicate-code creation must succeed");
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void enforcesSecurityAndTenantIsolation() throws Exception {
        Fixture f = createFixture();

        // 401 unauthenticated
        mockMvc.perform(get("/api/accounting/cost-centres")
                        .param("organizationId", f.orgId().toString()))
                .andExpect(status().isUnauthorized());

        // 403 MEMBER mutation
        mockMvc.perform(post("/api/accounting/cost-centres")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.memberToken())
                        .header("X-Org-Id", f.orgId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"M1\",\"name\":\"Member Attempt\"}"))
                .andExpect(status().isForbidden());

        // 200 ADMIN create
        mockMvc.perform(post("/api/accounting/cost-centres")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.adminToken())
                        .header("X-Org-Id", f.orgId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"ADM1\",\"name\":\"Admin Created\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("ADM1"));

        // 403 cross-org read
        mockMvc.perform(get("/api/accounting/cost-centres")
                        .param("organizationId", f.otherOrgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.otherOrgId().toString()))
                .andExpect(status().isForbidden());

        // 403 mismatched X-Org-Id
        mockMvc.perform(get("/api/accounting/cost-centres")
                        .param("organizationId", f.orgId().toString())
                        .header("Authorization", "Bearer " + f.ownerToken())
                        .header("X-Org-Id", f.otherOrgId().toString()))
                .andExpect(status().isForbidden());
    }
}
