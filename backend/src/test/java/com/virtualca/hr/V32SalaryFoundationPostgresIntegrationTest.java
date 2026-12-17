package com.virtualca.hr;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualca.dto.hr.*;
import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.accounting.NormalBalance;
import com.virtualca.model.hr.*;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.hr.EmployeeRepository;
import com.virtualca.security.JwtTokenProvider;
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

import java.math.BigDecimal;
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
 * Disposable PostgreSQL 17 integration test for Stage 13C Salary Components, Structures & Assignments (V32).
 */
class V32SalaryFoundationPostgresIntegrationTest {

    private static final String TEST_ENC_KEY = Base64.getEncoder().encodeToString(new byte[]{
            41, 42, 43, 44, 45, 46, 47, 48, 49, 50, 51, 52, 53, 54, 55, 56,
            57, 58, 59, 60, 61, 62, 63, 64, 65, 66, 67, 68, 69, 70, 71, 72
    });

    @Test
    void v32SalaryFoundation_securitySnapshotOverlapAndConcurrency() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL Stage 13C test");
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
            ChartOfAccountRepository coaRepo = ctx.getBean(ChartOfAccountRepository.class);
            EmployeeRepository empRepo = ctx.getBean(EmployeeRepository.class);

            String suffix = UUID.randomUUID().toString().substring(0, 8);
            Organization orgA = orgRepo.save(Organization.builder().businessName("Sal Org A " + suffix).businessCategory("Services").country("India").interfaceLanguage("en").currency("INR").isActive(true).build());
            Organization orgB = orgRepo.save(Organization.builder().businessName("Sal Org B " + suffix).businessCategory("Services").country("India").interfaceLanguage("en").currency("INR").isActive(true).build());

            User ownerA = userRepo.save(User.builder().email("sal-owner-" + suffix + "@test.in").passwordHash("hash").fullName("Owner A").build());
            User adminA = userRepo.save(User.builder().email("sal-admin-" + suffix + "@test.in").passwordHash("hash").fullName("Admin A").build());
            User memberA = userRepo.save(User.builder().email("sal-member-" + suffix + "@test.in").passwordHash("hash").fullName("Member A").build());
            User ownerB = userRepo.save(User.builder().email("sal-ownerb-" + suffix + "@test.in").passwordHash("hash").fullName("Owner B").build());

            memberRepo.save(OrganizationMember.builder().organizationId(orgA.getId()).userId(ownerA.getId()).role("OWNER").build());
            memberRepo.save(OrganizationMember.builder().organizationId(orgA.getId()).userId(adminA.getId()).role("ADMIN").build());
            memberRepo.save(OrganizationMember.builder().organizationId(orgA.getId()).userId(memberA.getId()).role("MEMBER").build());
            memberRepo.save(OrganizationMember.builder().organizationId(orgB.getId()).userId(ownerB.getId()).role("OWNER").build());

            String ownerAToken = jwt.generateToken(ownerA.getId(), ownerA.getEmail());
            String adminAToken = jwt.generateToken(adminA.getId(), adminA.getEmail());
            String memberAToken = jwt.generateToken(memberA.getId(), memberA.getEmail());
            String ownerBToken = jwt.generateToken(ownerB.getId(), ownerB.getEmail());

            ChartOfAccount salExp = coaRepo.save(new ChartOfAccount(
                    null, orgA.getId(), "5100", "Salaries Expense", AccountType.EXPENSE, "OPERATING_EXPENSE",
                    null, null, NormalBalance.DEBIT, BigDecimal.ZERO, BigDecimal.ZERO, true, false, null, null));
            ChartOfAccount pfLiab = coaRepo.save(new ChartOfAccount(
                    null, orgA.getId(), "2210", "PF Payable", AccountType.LIABILITY, "CURRENT_LIABILITY",
                    null, null, NormalBalance.CREDIT, BigDecimal.ZERO, BigDecimal.ZERO, true, false, null, null));

            Employee emp = new Employee();
            emp.setOrganizationId(orgA.getId());
            emp.setEmployeeCode("EMP-SAL-1");
            emp.setFirstName("Priya");
            emp.setLastName("Sharma");
            emp.setWorkEmail("priya-" + suffix + "@test.in");
            emp.setPhone("9876543210");
            emp.setJoiningDate(LocalDate.of(2026, 4, 1));
            emp.setUserId(memberA.getId()); // Linked member still must NOT get org salary endpoint access!
            emp = empRepo.save(emp);

            // 1. Security: Unauthenticated, MEMBER (even when linked to employee), and X-Org-Id mismatch rejected
            mockMvc.perform(get("/api/hr/salary-components").param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(get("/api/hr/salary-components")
                            .header("Authorization", "Bearer " + memberAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/hr/employees/{id}/salary-assignments", emp.getId())
                            .header("Authorization", "Bearer " + memberAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/hr/salary-components")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgB.getId().toString())
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isForbidden());

            // 2. OWNER & ADMIN create components with GL mapping
            SalaryComponentRequest basicReq = new SalaryComponentRequest();
            basicReq.setCode("BASIC");
            basicReq.setName("Basic Salary");
            basicReq.setCategory(SalaryComponentCategory.EARNING);
            basicReq.setCalculationMethod(SalaryCalculationMethod.FIXED);
            basicReq.setDefaultAmount(new BigDecimal("50000.00"));
            basicReq.setGlAccountId(salExp.getId());
            MvcResult basicRes = mockMvc.perform(post("/api/hr/salary-components")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(mapper.writeValueAsString(basicReq)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.glAccountCode", is("5100")))
                    .andReturn();
            SalaryComponentResponse basicComp = mapper.readValue(basicRes.getResponse().getContentAsString(), SalaryComponentResponse.class);

            SalaryComponentRequest pfReq = new SalaryComponentRequest();
            pfReq.setCode("PF_EE");
            pfReq.setName("Employee PF");
            pfReq.setCategory(SalaryComponentCategory.DEDUCTION);
            pfReq.setCalculationMethod(SalaryCalculationMethod.PERCENT_OF_BASIC);
            pfReq.setDefaultPercentage(new BigDecimal("12.00"));
            pfReq.setGlAccountId(pfLiab.getId());
            MvcResult pfRes = mockMvc.perform(post("/api/hr/salary-components")
                            .header("Authorization", "Bearer " + adminAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(mapper.writeValueAsString(pfReq)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.glAccountCode", is("2210")))
                    .andReturn();
            SalaryComponentResponse pfComp = mapper.readValue(pfRes.getResponse().getContentAsString(), SalaryComponentResponse.class);

            // 3. Create Salary Structure
            SalaryStructureLineRequest sl1 = new SalaryStructureLineRequest();
            sl1.setSalaryComponentId(basicComp.getId());
            sl1.setCalculationMethod(SalaryCalculationMethod.FIXED);
            sl1.setAmount(new BigDecimal("50000.00"));
            sl1.setDisplayOrder(1);

            SalaryStructureLineRequest sl2 = new SalaryStructureLineRequest();
            sl2.setSalaryComponentId(pfComp.getId());
            sl2.setCalculationMethod(SalaryCalculationMethod.PERCENT_OF_BASIC);
            sl2.setPercentage(new BigDecimal("12.00"));
            sl2.setDisplayOrder(2);

            SalaryStructureRequest structReq = new SalaryStructureRequest();
            structReq.setCode("STD-L1");
            structReq.setName("Standard Level 1");
            structReq.setLines(List.of(sl1, sl2));
            MvcResult structRes = mockMvc.perform(post("/api/hr/salary-structures")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(mapper.writeValueAsString(structReq)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.lines", hasSize(2)))
                    .andReturn();
            SalaryStructureResponse struct = mapper.readValue(structRes.getResponse().getContentAsString(), SalaryStructureResponse.class);

            // 4. Create Assignment effective 2026-04-01
            EmployeeSalaryAssignmentRequest assignReq = new EmployeeSalaryAssignmentRequest();
            assignReq.setSalaryStructureId(struct.getId());
            assignReq.setEffectiveFrom(LocalDate.of(2026, 4, 1));
            assignReq.setNotes("Initial offer");
            MvcResult assignRes = mockMvc.perform(post("/api/hr/employees/{id}/salary-assignments", emp.getId())
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(mapper.writeValueAsString(assignReq)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.lines[0].amount", is(50000.0)))
                    .andReturn();
            EmployeeSalaryAssignmentResponse initialAssign = mapper.readValue(
                    assignRes.getResponse().getContentAsString(), EmployeeSalaryAssignmentResponse.class);

            // 5. Edit Salary Structure to 65000 -> verify historical assignment snapshot stays 50000!
            sl1.setAmount(new BigDecimal("65000.00"));
            structReq.setLines(List.of(sl1, sl2));
            mockMvc.perform(put("/api/hr/salary-structures/{id}", struct.getId())
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(mapper.writeValueAsString(structReq)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.lines[0].amount", is(65000.0)));

            mockMvc.perform(get("/api/hr/employees/{id}/salary-assignments", emp.getId())
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].lines[0].amount", is(50000.0)));

            // 6. Overlapping assignment rejected; end initial assignment -> future assignment succeeds
            EmployeeSalaryAssignmentRequest overlapReq = new EmployeeSalaryAssignmentRequest();
            overlapReq.setSalaryStructureId(struct.getId());
            overlapReq.setEffectiveFrom(LocalDate.of(2026, 7, 1));
            mockMvc.perform(post("/api/hr/employees/{id}/salary-assignments", emp.getId())
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(mapper.writeValueAsString(overlapReq)))
                    .andExpect(status().isBadRequest());

            EmployeeSalaryAssignmentEndRequest endReq = new EmployeeSalaryAssignmentEndRequest();
            endReq.setEffectiveTo(LocalDate.of(2026, 6, 30));
            mockMvc.perform(post("/api/hr/employees/{id}/salary-assignments/{aid}/end", emp.getId(), initialAssign.getId())
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(mapper.writeValueAsString(endReq)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("ENDED")));

            // 7. Concurrent overlapping assignment requests starting 2026-07-01 -> exactly 1 succeeds
            final UUID empId = emp.getId();
            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch gate = new CountDownLatch(1);
            Callable<Integer> task = () -> {
                gate.await();
                return mockMvc.perform(post("/api/hr/employees/{id}/salary-assignments", empId)
                                .header("Authorization", "Bearer " + ownerAToken)
                                .header("X-Org-Id", orgA.getId().toString())
                                .param("organizationId", orgA.getId().toString())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(mapper.writeValueAsString(overlapReq)))
                        .andReturn().getResponse().getStatus();
            };
            Future<Integer> f1 = pool.submit(task);
            Future<Integer> f2 = pool.submit(task);
            gate.countDown();
            int s1 = f1.get(10, TimeUnit.SECONDS);
            int s2 = f2.get(10, TimeUnit.SECONDS);
            pool.shutdown();

            assertTrue((s1 == 201 && s2 == 400) || (s2 == 201 && s1 == 400),
                    "Expected 1 created (201) and 1 rejected (400), got " + s1 + " and " + s2);

            // 8. Cross-org isolation: Org B owner cannot read Org A's salary assignments
            mockMvc.perform(get("/api/hr/employees/{id}/salary-assignments", emp.getId())
                            .header("Authorization", "Bearer " + ownerBToken)
                            .header("X-Org-Id", orgB.getId().toString())
                            .param("organizationId", orgB.getId().toString()))
                    .andExpect(status().isNotFound());
        }
    }
}
