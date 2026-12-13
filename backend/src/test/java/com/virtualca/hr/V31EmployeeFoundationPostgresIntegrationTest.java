package com.virtualca.hr;

import com.virtualca.dto.hr.*;
import com.virtualca.model.AuditLog;
import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.model.hr.Employee;
import com.virtualca.model.hr.EmploymentStatus;
import com.virtualca.model.hr.EmploymentType;
import com.virtualca.repository.AuditLogRepository;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.repository.hr.EmployeeRepository;
import com.virtualca.security.JwtTokenProvider;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.Filter;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Disposable PostgreSQL 17 integration test for Stage 13B Employee, Department & Designation Foundation (V31).
 */
class V31EmployeeFoundationPostgresIntegrationTest {

    private static final String TEST_ENC_KEY = Base64.getEncoder().encodeToString(new byte[]{
            31, 32, 33, 34, 35, 36, 37, 38, 39, 40, 41, 42, 43, 44, 45, 46,
            47, 48, 49, 50, 51, 52, 53, 54, 55, 56, 57, 58, 59, 60, 61, 62
    });

    @Test
    void v31EmployeeFoundation_crudSecurityEncryptionAuditAndConcurrency() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL Stage 13B test");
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

            ObjectMapper mapper = ctx.getBean(ObjectMapper.class);
            JwtTokenProvider jwt = ctx.getBean(JwtTokenProvider.class);
            OrganizationRepository orgRepo = ctx.getBean(OrganizationRepository.class);
            UserRepository userRepo = ctx.getBean(UserRepository.class);
            OrganizationMemberRepository memberRepo = ctx.getBean(OrganizationMemberRepository.class);
            EmployeeRepository empRepo = ctx.getBean(EmployeeRepository.class);
            AuditLogRepository auditRepo = ctx.getBean(AuditLogRepository.class);

            String suffix = UUID.randomUUID().toString().substring(0, 8);
            Organization orgA = orgRepo.save(Organization.builder().businessName("HR Org A " + suffix).businessCategory("Services").country("India").interfaceLanguage("en").currency("INR").isActive(true).build());
            Organization orgB = orgRepo.save(Organization.builder().businessName("HR Org B " + suffix).businessCategory("Services").country("India").interfaceLanguage("en").currency("INR").isActive(true).build());

            User ownerA = userRepo.save(User.builder().email("hr-owner-" + suffix + "@test.in").passwordHash("hash").fullName("Owner A").build());
            User adminA = userRepo.save(User.builder().email("hr-admin-" + suffix + "@test.in").passwordHash("hash").fullName("Admin A").build());
            User memberA = userRepo.save(User.builder().email("hr-member-" + suffix + "@test.in").passwordHash("hash").fullName("Member A").build());
            User ownerB = userRepo.save(User.builder().email("hr-ownerb-" + suffix + "@test.in").passwordHash("hash").fullName("Owner B").build());

            memberRepo.save(OrganizationMember.builder().organizationId(orgA.getId()).userId(ownerA.getId()).role("OWNER").build());
            memberRepo.save(OrganizationMember.builder().organizationId(orgA.getId()).userId(adminA.getId()).role("ADMIN").build());
            memberRepo.save(OrganizationMember.builder().organizationId(orgA.getId()).userId(memberA.getId()).role("MEMBER").build());
            memberRepo.save(OrganizationMember.builder().organizationId(orgB.getId()).userId(ownerB.getId()).role("OWNER").build());

            String ownerAToken = jwt.generateToken(ownerA.getId(), ownerA.getEmail());
            String adminAToken = jwt.generateToken(adminA.getId(), adminA.getEmail());
            String memberAToken = jwt.generateToken(memberA.getId(), memberA.getEmail());
            String ownerBToken = jwt.generateToken(ownerB.getId(), ownerB.getEmail());

            // 1. Unauthenticated & MEMBER rejection on ALL HR endpoints (including GET!)
            mockMvc.perform(get("/api/hr/employees").param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/hr/employees")
                            .header("Authorization", "Bearer " + memberAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/hr/departments")
                            .header("Authorization", "Bearer " + memberAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/hr/designations")
                            .header("Authorization", "Bearer " + memberAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isForbidden());

            // 2. OWNER creates Department & ADMIN creates Designation
            DepartmentRequest deptReq = new DepartmentRequest();
            deptReq.setCode("ENG");
            deptReq.setName("Engineering");
            MvcResult deptRes = mockMvc.perform(post("/api/hr/departments")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(mapper.writeValueAsString(deptReq)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code", is("ENG")))
                    .andReturn();
            DepartmentResponse dept = mapper.readValue(deptRes.getResponse().getContentAsString(), DepartmentResponse.class);

            DesignationRequest desigReq = new DesignationRequest();
            desigReq.setCode("CA");
            desigReq.setName("Chartered Accountant");
            MvcResult desigRes = mockMvc.perform(post("/api/hr/designations")
                            .header("Authorization", "Bearer " + adminAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(mapper.writeValueAsString(desigReq)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code", is("CA")))
                    .andReturn();
            DesignationResponse desig = mapper.readValue(desigRes.getResponse().getContentAsString(), DesignationResponse.class);

            // 3. OWNER creates Employee with PAN, Bank details, and same-org userId
            EmployeeRequest empReq = new EmployeeRequest();
            empReq.setEmployeeCode("EMP-101");
            empReq.setFirstName("Rohan");
            empReq.setLastName("Deshmukh");
            empReq.setWorkEmail("rohan@test.in");
            empReq.setPhone("9876543210");
            empReq.setCity("Pune");
            empReq.setStateCode("27");
            empReq.setPincode("411001");
            empReq.setDepartmentId(dept.getId());
            empReq.setDesignationId(desig.getId());
            empReq.setJoiningDate(LocalDate.of(2026, 4, 1));
            empReq.setEmploymentType(EmploymentType.FULL_TIME);
            empReq.setWorkLocation("Pune HQ");
            empReq.setUserId(memberA.getId());
            empReq.setPan("abcde1234f");
            empReq.setBankAccountNumber("123456789012");
            empReq.setBankIfsc("hdfc0001234");
            empReq.setBankAccountHolderName("Rohan Deshmukh");

            MvcResult empRes = mockMvc.perform(post("/api/hr/employees")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(mapper.writeValueAsString(empReq)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.employeeCode", is("EMP-101")))
                    .andExpect(jsonPath("$.panMasked", is("XXXXXX234F")))
                    .andExpect(jsonPath("$.bankAccountMasked", is("XXXXXXXX9012")))
                    .andExpect(jsonPath("$.bankIfsc", is("HDFC0001234")))
                    .andExpect(jsonPath("$.pan").doesNotExist())
                    .andExpect(jsonPath("$.bankAccountNumber").doesNotExist())
                    .andReturn();

            EmployeeResponse created = mapper.readValue(empRes.getResponse().getContentAsString(), EmployeeResponse.class);

            // Verify DB stores ciphertext (not plaintext)
            Employee entity = empRepo.findByIdAndOrganizationId(created.getId(), orgA.getId()).orElseThrow();
            assertNotNull(entity.getPanEnc());
            assertNotEquals("ABCDE1234F", entity.getPanEnc());
            assertNotNull(entity.getBankAccountEnc());
            assertNotEquals("123456789012", entity.getBankAccountEnc());

            // 4. Explicit sensitive reveal by ADMIN + audit check (no plaintext in audit logs)
            mockMvc.perform(get("/api/hr/employees/{id}/sensitive-details", created.getId())
                            .header("Authorization", "Bearer " + adminAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.pan", is("ABCDE1234F")))
                    .andExpect(jsonPath("$.bankAccountNumber", is("123456789012")));

            List<AuditLog> logs = auditRepo.findByOrganizationIdOrderByCreatedAtDesc(orgA.getId());
            assertTrue(logs.stream().anyMatch(l -> "HR_EMPLOYEE_SENSITIVE_REVEALED".equals(l.getEventType())));
            assertTrue(logs.stream().noneMatch(l ->
                    l.getDescription() != null && (l.getDescription().contains("ABCDE1234F") || l.getDescription().contains("123456789012"))));

            // 5. Cross-organization access & cross-org userId linkage rejected
            mockMvc.perform(get("/api/hr/employees/{id}", created.getId())
                            .header("Authorization", "Bearer " + ownerBToken)
                            .header("X-Org-Id", orgB.getId().toString())
                            .param("organizationId", orgB.getId().toString()))
                    .andExpect(status().isNotFound());

            EmployeeRequest crossUserReq = new EmployeeRequest();
            crossUserReq.setEmployeeCode("EMP-102");
            crossUserReq.setFirstName("Sneha");
            crossUserReq.setLastName("Joshi");
            crossUserReq.setWorkEmail("sneha@test.in");
            crossUserReq.setPhone("9876543211");
            crossUserReq.setJoiningDate(LocalDate.of(2026, 4, 1));
            crossUserReq.setUserId(ownerB.getId()); // belongs to Org B!
            mockMvc.perform(post("/api/hr/employees")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(mapper.writeValueAsString(crossUserReq)))
                    .andExpect(status().isBadRequest());

            // 6. Status transition & invalid exit date
            EmployeeStatusRequest badExit = new EmployeeStatusRequest();
            badExit.setEmploymentStatus(EmploymentStatus.EXITED);
            badExit.setExitDate(LocalDate.of(2026, 3, 1));
            mockMvc.perform(patch("/api/hr/employees/{id}/status", created.getId())
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(mapper.writeValueAsString(badExit)))
                    .andExpect(status().isBadRequest());

            EmployeeStatusRequest leaveReq = new EmployeeStatusRequest();
            leaveReq.setEmploymentStatus(EmploymentStatus.ON_LEAVE);
            mockMvc.perform(patch("/api/hr/employees/{id}/status", created.getId())
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(mapper.writeValueAsString(leaveReq)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.employmentStatus", is("ON_LEAVE")));

            // 7. Concurrent duplicate employeeCode creation -> exactly 1 succeeds
            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch gate = new CountDownLatch(1);
            Callable<Integer> task = () -> {
                gate.await();
                EmployeeRequest dup = new EmployeeRequest();
                dup.setEmployeeCode("EMP-CONC-1");
                dup.setFirstName("Conc");
                dup.setLastName("User");
                dup.setWorkEmail("conc@test.in");
                dup.setPhone("9876543219");
                dup.setJoiningDate(LocalDate.of(2026, 4, 1));
                return mockMvc.perform(post("/api/hr/employees")
                                .header("Authorization", "Bearer " + ownerAToken)
                                .header("X-Org-Id", orgA.getId().toString())
                                .param("organizationId", orgA.getId().toString())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(mapper.writeValueAsString(dup)))
                        .andReturn().getResponse().getStatus();
            };
            Future<Integer> f1 = pool.submit(task);
            Future<Integer> f2 = pool.submit(task);
            gate.countDown();
            int s1 = f1.get(10, TimeUnit.SECONDS);
            int s2 = f2.get(10, TimeUnit.SECONDS);
            pool.shutdown();

            assertTrue((s1 == 201 && (s2 == 400 || s2 == 409)) || (s2 == 201 && (s1 == 400 || s1 == 409)),
                    "Expected 1 created and 1 rejected, got " + s1 + " and " + s2);
        }
    }
}
