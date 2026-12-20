package com.virtualca.enterprise;

import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.model.enterprise.ApprovalWorkflowDefinition;
import com.virtualca.model.enterprise.ApprovalWorkflowInstance;
import com.virtualca.model.enterprise.OrganizationRole;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.repository.enterprise.OrganizationInvitationRepository;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.service.enterprise.*;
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
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-test")
@EnabledIfEnvironmentVariable(named = "TEST_POSTGRES_JDBC_URL", matches = ".+")
public class Stage18CEnterpriseOrgPostgresIntegrationTest {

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
    @Autowired private OrganizationInvitationRepository invitationRepository;
    @Autowired private OrganizationInvitationService invitationService;
    @Autowired private OwnershipTransferService transferService;
    @Autowired private OrganizationRoleService roleService;
    @Autowired private ApprovalWorkflowService workflowService;

    private User createUser(String prefix) {
        String s = UUID.randomUUID().toString().substring(0, 8);
        User u = new User();
        u.setEmail(prefix + "-" + s + "@example.com");
        u.setPasswordHash(passwordEncoder.encode("StrongPass#123"));
        u.setFullName("S18C " + prefix);
        u.setActive(true);
        return userRepository.save(u);
    }

    private Organization createOrg(String prefix) {
        String s = UUID.randomUUID().toString().substring(0, 8);
        return organizationRepository.save(Organization.builder()
                .businessName(prefix + " " + s).businessCategory("IT")
                .country("India").interfaceLanguage("en").currency("INR").isActive(true).build());
    }

    private void addMember(UUID orgId, UUID userId, String role) {
        OrganizationMember m = new OrganizationMember();
        m.setOrganizationId(orgId); m.setUserId(userId); m.setRole(role);
        memberRepository.save(m);
    }

    @Test
    void invitationsEnforceSecurityAndConcurrentAcceptance() throws Exception {
        Organization org = createOrg("InvOrg");
        Organization otherOrg = createOrg("OtherOrg");
        User owner = createUser("owner");
        User invitee = createUser("invitee");
        User wrongUser = createUser("wrong");
        addMember(org.getId(), owner.getId(), "OWNER");

        // Cannot invite OWNER
        assertThrows(IllegalArgumentException.class, () ->
                invitationService.invite(org.getId(), invitee.getEmail(), "OWNER", null, 7, owner.getId(), owner.getEmail()));

        var issued = invitationService.invite(org.getId(), invitee.getEmail(), "MEMBER", null, 7, owner.getId(), owner.getEmail());
        // Duplicate pending invitation rejected
        assertThrows(IllegalStateException.class, () ->
                invitationService.invite(org.getId(), invitee.getEmail(), "ADMIN", null, 7, owner.getId(), owner.getEmail()));

        // Wrong email rejected
        assertThrows(SecurityException.class, () ->
                invitationService.accept(org.getId(), issued.rawToken(), wrongUser.getId(), wrongUser.getEmail()));

        // Cross-org acceptance rejected
        assertThrows(SecurityException.class, () ->
                invitationService.accept(otherOrg.getId(), issued.rawToken(), invitee.getId(), invitee.getEmail()));

        // Concurrent acceptance allows exactly 1 winner
        ExecutorService pool = Executors.newFixedThreadPool(4);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger ok = new AtomicInteger();
        AtomicInteger fail = new AtomicInteger();
        List<? extends Future<?>> futures = java.util.stream.IntStream.range(0, 4).mapToObj(i -> pool.submit(() -> {
            try {
                start.await();
                invitationService.accept(org.getId(), issued.rawToken(), invitee.getId(), invitee.getEmail());
                ok.incrementAndGet();
            } catch (Exception e) {
                fail.incrementAndGet();
            }
        })).toList();
        start.countDown();
        for (Future<?> f : futures) f.get(15, TimeUnit.SECONDS);
        pool.shutdown();

        assertEquals(1, ok.get());
        assertEquals(3, fail.get());
        assertTrue(memberRepository.existsByUserIdAndOrganizationId(invitee.getId(), org.getId()));
    }

    @Test
    void ownershipTransferIsAtomicSingleOwnerAndSecure() {
        Organization org = createOrg("OwnOrg");
        User owner = createUser("cur-owner");
        User admin = createUser("admin");
        User outsider = createUser("outsider");
        addMember(org.getId(), owner.getId(), "OWNER");
        addMember(org.getId(), admin.getId(), "ADMIN");

        // Non-owner cannot initiate
        assertThrows(SecurityException.class, () ->
                transferService.initiate(org.getId(), admin.getId(), admin.getEmail(), owner.getId(), "ADMIN"));
        // Outsider target rejected
        assertThrows(IllegalArgumentException.class, () ->
                transferService.initiate(org.getId(), owner.getId(), owner.getEmail(), outsider.getId(), "ADMIN"));

        var t1 = transferService.initiate(org.getId(), owner.getId(), owner.getEmail(), admin.getId(), "ADMIN");
        // Concurrent second transfer rejected
        assertThrows(IllegalStateException.class, () ->
                transferService.initiate(org.getId(), owner.getId(), owner.getEmail(), admin.getId(), "MEMBER"));
        // Reject works
        transferService.reject(org.getId(), t1.rawToken(), admin.getId(), admin.getEmail(), "Not ready");

        var t2 = transferService.initiate(org.getId(), owner.getId(), owner.getEmail(), admin.getId(), "MEMBER");
        transferService.accept(org.getId(), t2.rawToken(), admin.getId(), admin.getEmail());
        // Repeated accept rejected
        assertThrows(IllegalStateException.class, () ->
                transferService.accept(org.getId(), t2.rawToken(), admin.getId(), admin.getEmail()));

        assertEquals(1L, memberRepository.countByOrganizationIdAndRole(org.getId(), "OWNER"));
        assertEquals("OWNER", memberRepository.findByUserIdAndOrganizationId(admin.getId(), org.getId()).orElseThrow().getRole());
        assertEquals("MEMBER", memberRepository.findByUserIdAndOrganizationId(owner.getId(), org.getId()).orElseThrow().getRole());
    }

    @Test
    void customRolesPreventEscalationAndCrossTenantAssignment() {
        Organization org = createOrg("RoleOrg");
        Organization otherOrg = createOrg("OtherRoleOrg");
        User owner = createUser("r-owner");
        User admin = createUser("r-admin");
        User member = createUser("r-member");
        addMember(org.getId(), owner.getId(), "OWNER");
        addMember(org.getId(), admin.getId(), "ADMIN");
        addMember(org.getId(), member.getId(), "MEMBER");

        // ADMIN cannot grant ORG_MANAGE_ROLES (privilege escalation)
        assertThrows(SecurityException.class, () ->
                roleService.createCustomRole(org.getId(), "ESCALATED", "Escalated", null,
                        Set.of("ORG_MANAGE_ROLES"), admin.getId(), admin.getEmail()));

        OrganizationRole auditor = roleService.createCustomRole(org.getId(), "AUDITOR", "Auditor", "Read/export",
                Set.of("REPORTS_EXPORT"), owner.getId(), owner.getEmail());
        roleService.assignCustomRole(org.getId(), member.getId(), auditor.getId(), owner.getId(), owner.getEmail());
        assertTrue(roleService.hasPermission(org.getId(), member.getId(), "REPORTS_EXPORT"));

        // Cannot assign custom role override to OWNER
        assertThrows(IllegalStateException.class, () ->
                roleService.assignCustomRole(org.getId(), owner.getId(), auditor.getId(), owner.getId(), owner.getEmail()));

        // Cross-org custom role rejected
        addMember(otherOrg.getId(), owner.getId(), "OWNER");
        OrganizationRole otherRole = roleService.createCustomRole(otherOrg.getId(), "OTHER", "Other", null,
                Set.of("REPORTS_VIEW"), owner.getId(), owner.getEmail());
        assertThrows(IllegalArgumentException.class, () ->
                roleService.assignCustomRole(org.getId(), member.getId(), otherRole.getId(), owner.getId(), owner.getEmail()));

        assertFalse(roleService.listAudit(org.getId()).isEmpty());
    }

    @Test
    void approvalWorkflowSequentialSelfApprovalAndSecurityFilterChain() throws Exception {
        Organization org = createOrg("WfOrg");
        Organization otherOrg = createOrg("OtherWfOrg");
        User owner = createUser("wf-owner");
        User admin = createUser("wf-admin");
        User member = createUser("wf-member");
        addMember(org.getId(), owner.getId(), "OWNER");
        addMember(org.getId(), admin.getId(), "ADMIN");
        addMember(org.getId(), member.getId(), "MEMBER");

        ApprovalWorkflowDefinition def = workflowService.createDefinition(
                org.getId(), "EXPENSE", "Two-Step Expense", "Manager then Owner",
                BigDecimal.ZERO, new BigDecimal("50000.00"), true,
                List.of(
                        new ApprovalWorkflowService.StepInput(1, "Admin Review", "ADMIN", null),
                        new ApprovalWorkflowService.StepInput(2, "Owner Signoff", "OWNER", null)
                ),
                owner.getId(), owner.getEmail());

        ApprovalWorkflowInstance inst = workflowService.startInstance(
                org.getId(), def.getId(), UUID.randomUUID(), "EXP-1001", new BigDecimal("1200.00"),
                member.getId(), member.getEmail());

        // Self-approval blocked
        assertThrows(SecurityException.class, () ->
                workflowService.decide(org.getId(), inst.getId(), "APPROVED", "Self", member.getId(), member.getEmail()));

        // Mandatory reason on reject
        assertThrows(IllegalArgumentException.class, () ->
                workflowService.decide(org.getId(), inst.getId(), "REJECTED", "", admin.getId(), admin.getEmail()));

        // Step 1: admin approves -> advances to step 2
        ApprovalWorkflowInstance after1 = workflowService.decide(
                org.getId(), inst.getId(), "APPROVED", "Looks good", admin.getId(), admin.getEmail());
        assertEquals("PENDING", after1.getStatus());
        assertEquals(2, after1.getCurrentStepOrder());

        // Step 2: admin cannot approve owner-only step
        assertThrows(SecurityException.class, () ->
                workflowService.decide(org.getId(), inst.getId(), "APPROVED", "Bypass", admin.getId(), admin.getEmail()));

        // Step 2: owner completes approval
        ApprovalWorkflowInstance after2 = workflowService.decide(
                org.getId(), inst.getId(), "APPROVED", "Final ok", owner.getId(), owner.getEmail());
        assertEquals("APPROVED", after2.getStatus());

        // Completed workflow is immutable
        assertThrows(IllegalStateException.class, () ->
                workflowService.decide(org.getId(), inst.getId(), "REJECTED", "Late", owner.getId(), owner.getEmail()));

        // Filter chain checks
        String memberToken = tokenProvider.generateToken(member.getId(), member.getEmail());
        mockMvc.perform(get("/api/enterprise/org/members").param("organizationId", org.getId().toString()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/enterprise/org/invitations")
                        .header("Authorization", "Bearer " + memberToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@b.com\",\"role\":\"MEMBER\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/enterprise/org/members")
                        .header("Authorization", "Bearer " + memberToken)
                        .header("X-Org-Id", otherOrg.getId().toString())
                        .param("organizationId", org.getId().toString()))
                .andExpect(status().isForbidden());
    }
}
