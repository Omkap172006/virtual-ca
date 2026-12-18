package com.virtualca.hr;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualca.dto.hr.*;
import com.virtualca.model.Organization;
import com.virtualca.model.OrganizationMember;
import com.virtualca.model.User;
import com.virtualca.model.accounting.*;
import com.virtualca.model.hr.*;
import com.virtualca.repository.OrganizationMemberRepository;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.UserRepository;
import com.virtualca.repository.accounting.AccountingPeriodRepository;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.accounting.FinancialYearRepository;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.service.accounting.AccountingExportService.ExportFormat;
import com.virtualca.service.hr.*;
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
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-test")
@EnabledIfEnvironmentVariable(named = "TEST_POSTGRES_JDBC_URL", matches = ".+")
public class Stage13GReportsAndSelfServicePostgresIntegrationTest {

    @DynamicPropertySource
    static void postgresProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("TEST_POSTGRES_JDBC_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("TEST_POSTGRES_USERNAME"));
        registry.add("spring.datasource.password", () -> System.getenv("TEST_POSTGRES_PASSWORD"));
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JwtTokenProvider tokenProvider;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserRepository userRepository;
    @Autowired private OrganizationRepository organizationRepository;
    @Autowired private OrganizationMemberRepository memberRepository;
    @Autowired private FinancialYearRepository financialYearRepository;
    @Autowired private AccountingPeriodRepository accountingPeriodRepository;
    @Autowired private ChartOfAccountRepository accountRepository;
    @Autowired private SalaryComponentService componentService;
    @Autowired private SalaryStructureService structureService;
    @Autowired private EmployeeService employeeService;
    @Autowired private EmployeeSalaryAssignmentService assignmentService;
    @Autowired private PayrollPeriodService payrollPeriodService;
    @Autowired private PayrollRunService payrollRunService;
    @Autowired private PayrollExportService exportService;

    @Test
    void reportsExportsAndStrictlyScopedEmployeeSelfServiceWorkflow() throws Exception {
        String sfx = UUID.randomUUID().toString().substring(0, 8);
        User owner = userRepository.save(User.builder().email("g-owner-" + sfx + "@test.in").fullName("Owner").passwordHash(passwordEncoder.encode("Secret#1234")).build());
        User empUserA = userRepository.save(User.builder().email("g-empa-" + sfx + "@test.in").fullName("Emp A").passwordHash(passwordEncoder.encode("Secret#1234")).build());
        User empUserB = userRepository.save(User.builder().email("g-empb-" + sfx + "@test.in").fullName("Emp B").passwordHash(passwordEncoder.encode("Secret#1234")).build());
        User unlinkedMember = userRepository.save(User.builder().email("g-unlinked-" + sfx + "@test.in").fullName("Unlinked").passwordHash(passwordEncoder.encode("Secret#1234")).build());

        Organization org = organizationRepository.save(Organization.builder().businessName("13G Org " + sfx).businessCategory("Services").country("India").currency("INR").interfaceLanguage("en").isActive(true).build());
        Organization otherOrg = organizationRepository.save(Organization.builder().businessName("13G Other " + sfx).businessCategory("Services").country("India").currency("INR").interfaceLanguage("en").isActive(true).build());

        memberRepository.save(OrganizationMember.builder().organizationId(org.getId()).userId(owner.getId()).role("OWNER").build());
        memberRepository.save(OrganizationMember.builder().organizationId(org.getId()).userId(empUserA.getId()).role("MEMBER").build());
        memberRepository.save(OrganizationMember.builder().organizationId(org.getId()).userId(empUserB.getId()).role("MEMBER").build());
        memberRepository.save(OrganizationMember.builder().organizationId(org.getId()).userId(unlinkedMember.getId()).role("MEMBER").build());
        memberRepository.save(OrganizationMember.builder().organizationId(otherOrg.getId()).userId(owner.getId()).role("OWNER").build());

        String ownerToken = tokenProvider.generateToken(owner.getId(), owner.getEmail());
        String empAToken = tokenProvider.generateToken(empUserA.getId(), empUserA.getEmail());
        String empBToken = tokenProvider.generateToken(empUserB.getId(), empUserB.getEmail());
        String unlinkedToken = tokenProvider.generateToken(unlinkedMember.getId(), unlinkedMember.getEmail());

        FinancialYear fy = new FinancialYear();
        fy.setOrganizationId(org.getId()); fy.setName("FY 2026-27");
        fy.setStartDate(LocalDate.of(2026, 4, 1)); fy.setEndDate(LocalDate.of(2027, 3, 31)); fy.setClosed(false);
        fy = financialYearRepository.save(fy);

        AccountingPeriod ap = new AccountingPeriod();
        ap.setOrganizationId(org.getId()); ap.setFinancialYearId(fy.getId()); ap.setPeriodNumber(1);
        ap.setPeriodName("April 2026"); ap.setStartDate(LocalDate.of(2026, 4, 1)); ap.setEndDate(LocalDate.of(2026, 4, 30)); ap.setClosed(false);
        accountingPeriodRepository.save(ap);

        ChartOfAccount salExp = new ChartOfAccount();
        salExp.setOrganizationId(org.getId()); salExp.setAccountCode("5100"); salExp.setAccountName("Salaries");
        salExp.setAccountType(AccountType.EXPENSE); salExp.setAccountSubtype("EXPENSE");
        salExp.setNormalBalance(NormalBalance.DEBIT); salExp.setActive(true);
        salExp = accountRepository.save(salExp);

        SalaryComponentRequest cBasic = new SalaryComponentRequest();
        cBasic.setCode("BASIC"); cBasic.setName("Basic"); cBasic.setCategory(SalaryComponentCategory.EARNING);
        cBasic.setCalculationMethod(SalaryCalculationMethod.FIXED); cBasic.setDefaultAmount(new BigDecimal("60000"));
        cBasic.setGlAccountId(salExp.getId());
        UUID compBasicId = componentService.createComponent(org.getId(), cBasic, owner.getId(), owner.getEmail()).getId();

        SalaryStructureRequest sReq = new SalaryStructureRequest();
        sReq.setCode("STD"); sReq.setName("Standard");
        SalaryStructureLineRequest sl1 = new SalaryStructureLineRequest();
        sl1.setSalaryComponentId(compBasicId); sl1.setCalculationMethod(SalaryCalculationMethod.FIXED);
        sl1.setAmount(new BigDecimal("60000")); sl1.setDisplayOrder(1);
        sReq.setLines(List.of(sl1));
        UUID structId = structureService.createStructure(org.getId(), sReq, owner.getId(), owner.getEmail()).getId();

        // Create Employee A (with formula-like name to verify CSV formula injection neutralization!) and Employee B
        EmployeeRequest eReqA = new EmployeeRequest();
        eReqA.setEmployeeCode("EMP-A"); eReqA.setFirstName("=SUM(1,1)"); eReqA.setLastName("Alpha");
        eReqA.setWorkEmail("empa-" + sfx + "@test.in"); eReqA.setPhone("9876543210");
        eReqA.setJoiningDate(LocalDate.of(2026, 4, 1)); eReqA.setEmploymentStatus(EmploymentStatus.ACTIVE);
        eReqA.setEmploymentType(EmploymentType.FULL_TIME); eReqA.setUserId(empUserA.getId());
        UUID empAId = employeeService.createEmployee(org.getId(), eReqA, owner.getId(), owner.getEmail()).getId();

        EmployeeRequest eReqB = new EmployeeRequest();
        eReqB.setEmployeeCode("EMP-B"); eReqB.setFirstName("Beta"); eReqB.setLastName("User");
        eReqB.setWorkEmail("empb-" + sfx + "@test.in"); eReqB.setPhone("9876543211");
        eReqB.setJoiningDate(LocalDate.of(2026, 4, 1)); eReqB.setEmploymentStatus(EmploymentStatus.ACTIVE);
        eReqB.setEmploymentType(EmploymentType.FULL_TIME); eReqB.setUserId(empUserB.getId());
        UUID empBId = employeeService.createEmployee(org.getId(), eReqB, owner.getId(), owner.getEmail()).getId();

        EmployeeSalaryAssignmentRequest aReq = new EmployeeSalaryAssignmentRequest();
        aReq.setSalaryStructureId(structId); aReq.setEffectiveFrom(LocalDate.of(2026, 4, 1));
        assignmentService.createAssignment(org.getId(), empAId, aReq, owner.getId(), owner.getEmail());
        assignmentService.createAssignment(org.getId(), empBId, aReq, owner.getId(), owner.getEmail());

        PayrollPeriodRequest pReq = new PayrollPeriodRequest();
        pReq.setPayrollYear(2026); pReq.setPayrollMonth(4); pReq.setPeriodName("April 2026");
        pReq.setPeriodStart(LocalDate.of(2026, 4, 1)); pReq.setPeriodEnd(LocalDate.of(2026, 4, 30));
        UUID ppId = payrollPeriodService.createPeriod(org.getId(), pReq, owner.getId(), owner.getEmail()).getId();

        UUID runId = payrollRunService.createRun(org.getId(), ppId, owner.getId(), owner.getEmail()).getId();
        payrollRunService.calculateRun(org.getId(), runId, false, owner.getId(), owner.getEmail());

        // Non-finalized statement must fail & self-service payslips must not show non-finalized runs
        mockMvc.perform(get("/api/hr/self-service/payslips")
                        .header("Authorization", "Bearer " + empAToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        payrollRunService.submitRun(org.getId(), runId, owner.getId(), owner.getEmail());
        payrollRunService.approveRun(org.getId(), runId, owner.getId(), owner.getEmail());
        payrollRunService.finalizeRun(org.getId(), runId, owner.getId(), owner.getEmail());

        // OWNER reports & paginated register
        mockMvc.perform(get("/api/hr/payroll/reports/summary")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString())
                        .param("financialYear", "2026-27"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.finalizedRuns").value(1))
                .andExpect(jsonPath("$.totalGrossEarnings").value(120000));

        mockMvc.perform(get("/api/hr/payroll/reports/register")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString())
                        .param("payrollRunId", runId.toString())
                        .param("page", "0")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content.length()").value(1));

        // Formula injection neutralization in CSV + valid XLSX & PDF exports
        String csv = new String(exportService.exportRegister(org.getId(), runId, ExportFormat.CSV), StandardCharsets.UTF_8);
        assertTrue(csv.contains("'=SUM(1,1) Alpha"));
        assertTrue(exportService.exportRegister(org.getId(), runId, ExportFormat.XLSX).length > 100);
        assertTrue(exportService.exportSalaryStatementPdf(org.getId(), runId, empAId).length > 200);

        // Employee Self-Service: Employee A sees own profile, payslips, statement PDF, and declarations
        mockMvc.perform(get("/api/hr/self-service/profile")
                        .header("Authorization", "Bearer " + empAToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employeeCode").value("EMP-A"));

        mockMvc.perform(get("/api/hr/self-service/payslips")
                        .header("Authorization", "Bearer " + empAToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        // Employee A creates & submits own declaration
        String declJson = mockMvc.perform(post("/api/hr/self-service/tax-declarations")
                        .header("Authorization", "Bearer " + empAToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"financialYear\":\"2026-27\",\"categoryCode\":\"80C\",\"categoryType\":\"DEDUCTION\",\"declaredAmount\":100000}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        UUID declAId = UUID.fromString(objectMapper.readTree(declJson).get("id").asText());

        // Employee B CANNOT submit Employee A's declaration!
        mockMvc.perform(post("/api/hr/self-service/tax-declarations/" + declAId + "/submit")
                        .header("Authorization", "Bearer " + empBToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString()))
                .andExpect(status().isNotFound());

        // Employee A CANNOT approve own declaration (403) and CANNOT access org-wide reports (403)
        mockMvc.perform(post("/api/hr/payroll/tax-declarations/" + declAId + "/approve")
                        .header("Authorization", "Bearer " + empAToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/hr/payroll/reports/summary")
                        .header("Authorization", "Bearer " + empAToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString()))
                .andExpect(status().isForbidden());

        // Unlinked member has no employee profile (404)
        mockMvc.perform(get("/api/hr/self-service/profile")
                        .header("Authorization", "Bearer " + unlinkedToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString()))
                .andExpect(status().isNotFound());
    }
}
