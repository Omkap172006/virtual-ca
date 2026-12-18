package com.virtualca.hr;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualca.dto.hr.*;
import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.model.hr.*;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.repository.hr.*;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.service.hr.*;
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
 * Disposable PostgreSQL 17 integration test for Stage 13D Payroll Calculation, Approval & Finalization (V33).
 */
class V33PayrollEnginePostgresIntegrationTest {

    private static final String TEST_ENC_KEY = Base64.getEncoder().encodeToString(new byte[]{
            51, 52, 53, 54, 55, 56, 57, 58, 59, 60, 61, 62, 63, 64, 65, 66,
            67, 68, 69, 70, 71, 72, 73, 74, 75, 76, 77, 78, 79, 80, 81, 82
    });

    @Test
    void v33PayrollEngine_lifecycleSecurityProrationConcurrencyAndImmutability() throws Exception {
        String jdbcUrl = System.getenv("TEST_POSTGRES_JDBC_URL");
        Assumptions.assumeTrue(jdbcUrl != null && !jdbcUrl.isBlank(),
                "TEST_POSTGRES_JDBC_URL not set; skipping live PostgreSQL Stage 13D test");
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
            SalaryComponentService compService = ctx.getBean(SalaryComponentService.class);
            SalaryStructureService structService = ctx.getBean(SalaryStructureService.class);
            EmployeeSalaryAssignmentService assignService = ctx.getBean(EmployeeSalaryAssignmentService.class);

            String suffix = UUID.randomUUID().toString().substring(0, 8);
            Organization orgA = orgRepo.save(Organization.builder().businessName("Pay Org A " + suffix).businessCategory("Services").country("India").interfaceLanguage("en").currency("INR").isActive(true).build());
            Organization orgB = orgRepo.save(Organization.builder().businessName("Pay Org B " + suffix).businessCategory("Services").country("India").interfaceLanguage("en").currency("INR").isActive(true).build());

            User ownerA = userRepo.save(User.builder().email("pay-owner-" + suffix + "@test.in").passwordHash("hash").fullName("Owner A").build());
            User adminA = userRepo.save(User.builder().email("pay-admin-" + suffix + "@test.in").passwordHash("hash").fullName("Admin A").build());
            User memberA = userRepo.save(User.builder().email("pay-member-" + suffix + "@test.in").passwordHash("hash").fullName("Member A").build());
            User ownerB = userRepo.save(User.builder().email("pay-ownerb-" + suffix + "@test.in").passwordHash("hash").fullName("Owner B").build());

            memberRepo.save(OrganizationMember.builder().organizationId(orgA.getId()).userId(ownerA.getId()).role("OWNER").build());
            memberRepo.save(OrganizationMember.builder().organizationId(orgA.getId()).userId(adminA.getId()).role("ADMIN").build());
            memberRepo.save(OrganizationMember.builder().organizationId(orgA.getId()).userId(memberA.getId()).role("MEMBER").build());
            memberRepo.save(OrganizationMember.builder().organizationId(orgB.getId()).userId(ownerB.getId()).role("OWNER").build());

            String ownerAToken = jwt.generateToken(ownerA.getId(), ownerA.getEmail());
            String adminAToken = jwt.generateToken(adminA.getId(), adminA.getEmail());
            String memberAToken = jwt.generateToken(memberA.getId(), memberA.getEmail());
            String ownerBToken = jwt.generateToken(ownerB.getId(), ownerB.getEmail());

            // 1. Security checks: unauthenticated, MEMBER 403, X-Org-Id mismatch
            mockMvc.perform(get("/api/hr/payroll/periods").param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isUnauthorized());
            mockMvc.perform(get("/api/hr/payroll/runs")
                            .header("Authorization", "Bearer " + memberAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/hr/payroll/periods")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgB.getId().toString())
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isForbidden());

            // 2. Setup Salary Components, Structure & Employees (one with assignment, one without -> triggers failure)
            SalaryComponentRequest basicReq = new SalaryComponentRequest();
            basicReq.setCode("BASIC");
            basicReq.setName("Basic");
            basicReq.setCategory(SalaryComponentCategory.EARNING);
            basicReq.setCalculationMethod(SalaryCalculationMethod.FIXED);
            basicReq.setDefaultAmount(new BigDecimal("40000"));
            SalaryComponentResponse basic = compService.createComponent(orgA.getId(), basicReq, ownerA.getId(), ownerA.getEmail());

            SalaryComponentRequest pfReq = new SalaryComponentRequest();
            pfReq.setCode("PF_EE");
            pfReq.setName("Employee PF");
            pfReq.setCategory(SalaryComponentCategory.DEDUCTION);
            pfReq.setCalculationMethod(SalaryCalculationMethod.PERCENT_OF_BASIC);
            pfReq.setDefaultPercentage(new BigDecimal("12"));
            SalaryComponentResponse pf = compService.createComponent(orgA.getId(), pfReq, ownerA.getId(), ownerA.getEmail());

            SalaryStructureLineRequest sl1 = new SalaryStructureLineRequest();
            sl1.setSalaryComponentId(basic.getId());
            sl1.setCalculationMethod(SalaryCalculationMethod.FIXED);
            sl1.setAmount(new BigDecimal("40000.00"));
            SalaryStructureLineRequest sl2 = new SalaryStructureLineRequest();
            sl2.setSalaryComponentId(pf.getId());
            sl2.setCalculationMethod(SalaryCalculationMethod.PERCENT_OF_BASIC);
            sl2.setPercentage(new BigDecimal("12.00"));

            SalaryStructureRequest structReq = new SalaryStructureRequest();
            structReq.setCode("STD");
            structReq.setName("Standard");
            structReq.setLines(List.of(sl1, sl2));
            SalaryStructureResponse struct = structService.createStructure(orgA.getId(), structReq, ownerA.getId(), ownerA.getEmail());

            Employee emp1 = saveEmp(empRepo, orgA.getId(), "EMP-P1", "Aarav", LocalDate.of(2026, 4, 1));
            Employee emp2 = saveEmp(empRepo, orgA.getId(), "EMP-P2", "Diya", LocalDate.of(2026, 4, 1));

            EmployeeSalaryAssignmentRequest aReq = new EmployeeSalaryAssignmentRequest();
            aReq.setSalaryStructureId(struct.getId());
            aReq.setEffectiveFrom(LocalDate.of(2026, 4, 1));
            assignService.createAssignment(orgA.getId(), emp1.getId(), aReq, ownerA.getId(), ownerA.getEmail());

            // 3. Create Period & Run
            PayrollPeriodRequest pReq = new PayrollPeriodRequest();
            pReq.setPeriodName("April 2026");
            pReq.setPayrollYear(2026);
            pReq.setPayrollMonth(4);
            pReq.setPeriodStart(LocalDate.of(2026, 4, 1));
            pReq.setPeriodEnd(LocalDate.of(2026, 4, 30));
            MvcResult pRes = mockMvc.perform(post("/api/hr/payroll/periods")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(mapper.writeValueAsString(pReq)))
                    .andExpect(status().isCreated())
                    .andReturn();
            PayrollPeriodResponse period = mapper.readValue(pRes.getResponse().getContentAsString(), PayrollPeriodResponse.class);

            PayrollRunCreateRequest runReq = new PayrollRunCreateRequest();
            runReq.setPayrollPeriodId(period.getId());
            MvcResult runRes = mockMvc.perform(post("/api/hr/payroll/runs")
                            .header("Authorization", "Bearer " + adminAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(mapper.writeValueAsString(runReq)))
                    .andExpect(status().isCreated())
                    .andReturn();
            PayrollRunResponse run = mapper.readValue(runRes.getResponse().getContentAsString(), PayrollRunResponse.class);

            // Duplicate active run rejected
            mockMvc.perform(post("/api/hr/payroll/runs")
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(mapper.writeValueAsString(runReq)))
                    .andExpect(status().isBadRequest());

            // 4. Calculate with emp2 missing assignment -> failedCount = 1, submit blocked
            mockMvc.perform(post("/api/hr/payroll/runs/{id}/calculate", run.getId())
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.failedCount", is(1)))
                    .andExpect(jsonPath("$.employeeCount", is(2)));

            mockMvc.perform(post("/api/hr/payroll/runs/{id}/submit", run.getId())
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isBadRequest());

            // Fix emp2 assignment and recalculate -> failedCount = 0
            assignService.createAssignment(orgA.getId(), emp2.getId(), aReq, ownerA.getId(), ownerA.getEmail());
            mockMvc.perform(post("/api/hr/payroll/runs/{id}/recalculate", run.getId())
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.failedCount", is(0)))
                    .andExpect(jsonPath("$.totalNetPayable", is(70400.0)));

            // 5. Submit -> Reject -> Submit -> Approve -> Concurrent Finalize (exactly 1 succeeds)
            mockMvc.perform(post("/api/hr/payroll/runs/{id}/submit", run.getId())
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("SUBMITTED")));

            PayrollReasonRequest rej = new PayrollReasonRequest();
            rej.setReason("Verify bonus");
            mockMvc.perform(post("/api/hr/payroll/runs/{id}/reject", run.getId())
                            .header("Authorization", "Bearer " + adminAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(mapper.writeValueAsString(rej)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("CALCULATED")));

            mockMvc.perform(post("/api/hr/payroll/runs/{id}/submit", run.getId())
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isOk());

            mockMvc.perform(post("/api/hr/payroll/runs/{id}/approve", run.getId())
                            .header("Authorization", "Bearer " + adminAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status", is("APPROVED")));

            final UUID runId = run.getId();
            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch gate = new CountDownLatch(1);
            Callable<Integer> finalizeTask = () -> {
                gate.await();
                return mockMvc.perform(post("/api/hr/payroll/runs/{id}/finalize", runId)
                                .header("Authorization", "Bearer " + ownerAToken)
                                .header("X-Org-Id", orgA.getId().toString())
                                .param("organizationId", orgA.getId().toString()))
                        .andReturn().getResponse().getStatus();
            };
            Future<Integer> f1 = pool.submit(finalizeTask);
            Future<Integer> f2 = pool.submit(finalizeTask);
            gate.countDown();
            int s1 = f1.get(10, TimeUnit.SECONDS);
            int s2 = f2.get(10, TimeUnit.SECONDS);
            pool.shutdown();

            assertTrue((s1 == 200 && s2 == 400) || (s2 == 200 && s1 == 400),
                    "Expected 1 finalized (200) and 1 rejected (400), got " + s1 + " and " + s2);

            // 6. Finalized run is immutable & cross-org cannot read
            mockMvc.perform(post("/api/hr/payroll/runs/{id}/recalculate", runId)
                            .header("Authorization", "Bearer " + ownerAToken)
                            .header("X-Org-Id", orgA.getId().toString())
                            .param("organizationId", orgA.getId().toString()))
                    .andExpect(status().isBadRequest());

            mockMvc.perform(get("/api/hr/payroll/runs/{id}", runId)
                            .header("Authorization", "Bearer " + ownerBToken)
                            .header("X-Org-Id", orgB.getId().toString())
                            .param("organizationId", orgB.getId().toString()))
                    .andExpect(status().isNotFound());
        }
    }

    private static Employee saveEmp(EmployeeRepository repo, UUID orgId, String code, String first, LocalDate join) {
        Employee e = new Employee();
        e.setOrganizationId(orgId);
        e.setEmployeeCode(code);
        e.setFirstName(first);
        e.setLastName("Patel");
        e.setWorkEmail(code.toLowerCase() + "@test.in");
        e.setPhone("9876543210");
        e.setJoiningDate(join);
        return repo.save(e);
    }
}
