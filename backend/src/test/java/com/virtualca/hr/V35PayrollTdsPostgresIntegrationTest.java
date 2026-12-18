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
import com.virtualca.repository.hr.PayrollRunItemRepository;
import com.virtualca.security.JwtTokenProvider;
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
public class V35PayrollTdsPostgresIntegrationTest {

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
    @Autowired private PayrollAccountingService payrollAccountingService;
    @Autowired private PayrollTdsService tdsService;
    @Autowired private PayrollRunItemRepository runItemRepository;

    private ChartOfAccount createAccount(UUID orgId, String code, String name, AccountType type, NormalBalance nb) {
        ChartOfAccount a = new ChartOfAccount();
        a.setOrganizationId(orgId);
        a.setAccountCode(code);
        a.setAccountName(name);
        a.setAccountType(type);
        a.setAccountSubtype(type.name());
        a.setNormalBalance(nb);
        a.setActive(true);
        return accountRepository.save(a);
    }

    @Test
    void fullTdsConfigDeclarationCalculationPayrollRunAndSecurityWorkflow() throws Exception {
        String sfx = UUID.randomUUID().toString().substring(0, 8);
        User owner = userRepository.save(User.builder().email("tds-owner-" + sfx + "@test.in").fullName("Owner").passwordHash(passwordEncoder.encode("Secret#1234")).build());
        User member = userRepository.save(User.builder().email("tds-member-" + sfx + "@test.in").fullName("Member").passwordHash(passwordEncoder.encode("Secret#1234")).build());
        User outsider = userRepository.save(User.builder().email("tds-outsider-" + sfx + "@test.in").fullName("Outsider").passwordHash(passwordEncoder.encode("Secret#1234")).build());

        Organization org = organizationRepository.save(Organization.builder().businessName("TDS Org " + sfx).businessCategory("Services").country("India").currency("INR").interfaceLanguage("en").isActive(true).build());
        Organization otherOrg = organizationRepository.save(Organization.builder().businessName("Other TDS Org " + sfx).businessCategory("Services").country("India").currency("INR").interfaceLanguage("en").isActive(true).build());

        memberRepository.save(OrganizationMember.builder().organizationId(org.getId()).userId(owner.getId()).role("OWNER").build());
        memberRepository.save(OrganizationMember.builder().organizationId(org.getId()).userId(member.getId()).role("MEMBER").build());
        memberRepository.save(OrganizationMember.builder().organizationId(otherOrg.getId()).userId(outsider.getId()).role("OWNER").build());

        String ownerToken = tokenProvider.generateToken(owner.getId(), owner.getEmail());
        String memberToken = tokenProvider.generateToken(member.getId(), member.getEmail());
        String outsiderToken = tokenProvider.generateToken(outsider.getId(), outsider.getEmail());

        // Security checks
        mockMvc.perform(get("/api/hr/payroll/tax-configurations").param("organizationId", org.getId().toString()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/hr/payroll/tax-configurations")
                        .header("Authorization", "Bearer " + memberToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/hr/payroll/tax-configurations")
                        .header("Authorization", "Bearer " + outsiderToken)
                        .header("X-Org-Id", otherOrg.getId().toString())
                        .param("organizationId", org.getId().toString()))
                .andExpect(status().isForbidden());

        // Create & publish synthetic FY 2026-27 OLD_REGIME tax configuration
        PayrollTaxConfigRequest cfgReq = new PayrollTaxConfigRequest();
        cfgReq.setFinancialYear("2026-27");
        cfgReq.setAssessmentYear("2027-28");
        cfgReq.setRegime(TaxRegime.OLD_REGIME);
        cfgReq.setEffectiveStartDate(LocalDate.of(2026, 4, 1));
        cfgReq.setEffectiveEndDate(LocalDate.of(2027, 3, 31));
        cfgReq.setStandardDeduction(new BigDecimal("50000"));
        cfgReq.setCessRatePercent(new BigDecimal("4"));
        cfgReq.setSampleConfig(true);

        TaxSlabDto s1 = new TaxSlabDto(); s1.setLowerBound(BigDecimal.ZERO); s1.setUpperBound(new BigDecimal("250000")); s1.setTaxRatePercent(BigDecimal.ZERO); s1.setDisplayOrder(1);
        TaxSlabDto s2 = new TaxSlabDto(); s2.setLowerBound(new BigDecimal("250000")); s2.setUpperBound(new BigDecimal("500000")); s2.setTaxRatePercent(new BigDecimal("5")); s2.setDisplayOrder(2);
        TaxSlabDto s3 = new TaxSlabDto(); s3.setLowerBound(new BigDecimal("500000")); s3.setUpperBound(new BigDecimal("1000000")); s3.setTaxRatePercent(new BigDecimal("20")); s3.setDisplayOrder(3);
        TaxSlabDto s4 = new TaxSlabDto(); s4.setLowerBound(new BigDecimal("1000000")); s4.setUpperBound(null); s4.setTaxRatePercent(new BigDecimal("30")); s4.setDisplayOrder(4);
        cfgReq.setSlabs(List.of(s1, s2, s3, s4));

        TaxRuleDto r80c = new TaxRuleDto();
        r80c.setRuleType(TaxRuleType.DEDUCTION_LIMIT);
        r80c.setCategoryCode("80C");
        r80c.setCategoryName("Section 80C Investments");
        r80c.setMaxLimitAmount(new BigDecimal("150000"));
        cfgReq.setRules(List.of(r80c));

        String cfgJson = mockMvc.perform(post("/api/hr/payroll/tax-configurations")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(cfgReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn().getResponse().getContentAsString();
        UUID cfgId = UUID.fromString(objectMapper.readTree(cfgJson).get("id").asText());

        mockMvc.perform(post("/api/hr/payroll/tax-configurations/" + cfgId + "/publish")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // Accounting setup + Employee + Salary Assignment + TDS Deduction Component
        FinancialYear fy = new FinancialYear();
        fy.setOrganizationId(org.getId());
        fy.setName("FY 2026-27");
        fy.setStartDate(LocalDate.of(2026, 4, 1));
        fy.setEndDate(LocalDate.of(2027, 3, 31));
        fy.setClosed(false);
        fy = financialYearRepository.save(fy);

        AccountingPeriod ap = new AccountingPeriod();
        ap.setOrganizationId(org.getId());
        ap.setFinancialYearId(fy.getId());
        ap.setPeriodNumber(1);
        ap.setPeriodName("April 2026");
        ap.setStartDate(LocalDate.of(2026, 4, 1));
        ap.setEndDate(LocalDate.of(2026, 4, 30));
        ap.setClosed(false);
        accountingPeriodRepository.save(ap);

        ChartOfAccount salExp = createAccount(org.getId(), "5100", "Salaries Expense", AccountType.EXPENSE, NormalBalance.DEBIT);
        ChartOfAccount tdsPayable = createAccount(org.getId(), "2230", "TDS Payable", AccountType.LIABILITY, NormalBalance.CREDIT);
        ChartOfAccount netPayable = createAccount(org.getId(), "2100", "Net Salaries Payable", AccountType.LIABILITY, NormalBalance.CREDIT);

        SalaryComponentRequest cBasic = new SalaryComponentRequest();
        cBasic.setCode("BASIC"); cBasic.setName("Basic"); cBasic.setCategory(SalaryComponentCategory.EARNING);
        cBasic.setCalculationMethod(SalaryCalculationMethod.FIXED); cBasic.setDefaultAmount(new BigDecimal("100000"));
        cBasic.setTaxable(true); cBasic.setGlAccountId(salExp.getId());
        UUID compBasicId = componentService.createComponent(org.getId(), cBasic, owner.getId(), owner.getEmail()).getId();

        SalaryComponentRequest cTds = new SalaryComponentRequest();
        cTds.setCode("TDS"); cTds.setName("TDS Section 192"); cTds.setCategory(SalaryComponentCategory.DEDUCTION);
        cTds.setCalculationMethod(SalaryCalculationMethod.FIXED); cTds.setTaxable(false);
        cTds.setGlAccountId(tdsPayable.getId());
        UUID compTdsId = componentService.createComponent(org.getId(), cTds, owner.getId(), owner.getEmail()).getId();

        SalaryStructureRequest sReq = new SalaryStructureRequest();
        sReq.setCode("EXEC"); sReq.setName("Executive");
        SalaryStructureLineRequest sl1 = new SalaryStructureLineRequest();
        sl1.setSalaryComponentId(compBasicId); sl1.setCalculationMethod(SalaryCalculationMethod.FIXED);
        sl1.setAmount(new BigDecimal("100000")); sl1.setDisplayOrder(1);
        sReq.setLines(List.of(sl1));
        UUID structId = structureService.createStructure(org.getId(), sReq, owner.getId(), owner.getEmail()).getId();

        EmployeeRequest eReq = new EmployeeRequest();
        eReq.setEmployeeCode("EMP-TDS1"); eReq.setFirstName("Vikram"); eReq.setLastName("Rao");
        eReq.setWorkEmail("vikram-" + sfx + "@test.in"); eReq.setPhone("9876543210");
        eReq.setJoiningDate(LocalDate.of(2026, 4, 1));
        eReq.setEmploymentStatus(EmploymentStatus.ACTIVE); eReq.setEmploymentType(EmploymentType.FULL_TIME);
        UUID empId = employeeService.createEmployee(org.getId(), eReq, owner.getId(), owner.getEmail()).getId();

        EmployeeSalaryAssignmentRequest aReq = new EmployeeSalaryAssignmentRequest();
        aReq.setSalaryStructureId(structId); aReq.setEffectiveFrom(LocalDate.of(2026, 4, 1));
        assignmentService.createAssignment(org.getId(), empId, aReq, owner.getId(), owner.getEmail());

        // Select regime -> submit & approve 80C declaration
        EmployeeTaxRegimeSelectionRequest regReq = new EmployeeTaxRegimeSelectionRequest();
        regReq.setEmployeeId(empId); regReq.setFinancialYear("2026-27"); regReq.setRegime(TaxRegime.OLD_REGIME);
        mockMvc.perform(post("/api/hr/payroll/tax-regime-selections")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(regReq)))
                .andExpect(status().isCreated());

        EmployeeTaxDeclarationRequest dReq = new EmployeeTaxDeclarationRequest();
        dReq.setEmployeeId(empId); dReq.setFinancialYear("2026-27");
        dReq.setCategoryCode("80C"); dReq.setCategoryType(TaxDeclarationCategoryType.DEDUCTION);
        dReq.setDeclaredAmount(new BigDecimal("150000"));
        String declJson = mockMvc.perform(post("/api/hr/payroll/tax-declarations")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(dReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        UUID declId = UUID.fromString(objectMapper.readTree(declJson).get("id").asText());

        mockMvc.perform(post("/api/hr/payroll/tax-declarations/" + declId + "/submit")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));

        mockMvc.perform(post("/api/hr/payroll/tax-declarations/" + declId + "/approve")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        // Create & calculate April 2026 Payroll Run -> apply TDS -> Finalize -> Post Accrual
        PayrollPeriodRequest pReq = new PayrollPeriodRequest();
        pReq.setPayrollYear(2026); pReq.setPayrollMonth(4); pReq.setPeriodName("April 2026");
        pReq.setPeriodStart(LocalDate.of(2026, 4, 1)); pReq.setPeriodEnd(LocalDate.of(2026, 4, 30));
        UUID ppId = payrollPeriodService.createPeriod(org.getId(), pReq, owner.getId(), owner.getEmail()).getId();

        UUID runId = payrollRunService.createRun(org.getId(), ppId, owner.getId(), owner.getEmail()).getId();
        payrollRunService.calculateRun(org.getId(), runId, false, owner.getId(), owner.getEmail());

        ApplyTdsToRunRequest applyReq = new ApplyTdsToRunRequest();
        applyReq.setTdsComponentId(compTdsId);
        applyReq.setFinancialYear("2026-27");

        mockMvc.perform(post("/api/hr/payroll/tax-calculations/runs/" + runId + "/apply")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(applyReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].annualEstimatedTax").value(117000))
                .andExpect(jsonPath("$[0].suggestedMonthlyTds").value(9750));

        // Verify payroll item net payable reduced by 9750 (100000 - 9750 = 90250)
        PayrollRunItem item = runItemRepository.findByOrganizationIdAndPayrollRunIdOrderByEmployeeCodeSnapshotAsc(org.getId(), runId).get(0);
        assertEquals(0, item.getTotalDeductions().compareTo(new BigDecimal("9750")));
        assertEquals(0, item.getNetPayable().compareTo(new BigDecimal("90250")));

        // Submit, approve, finalize & post GL accrual -> verify balanced JE (100000 DR = 90250 + 9750 CR)
        payrollRunService.submitRun(org.getId(), runId, owner.getId(), owner.getEmail());
        payrollRunService.approveRun(org.getId(), runId, owner.getId(), owner.getEmail());
        payrollRunService.finalizeRun(org.getId(), runId, owner.getId(), owner.getEmail());

        // Attempting to re-apply TDS to FINALIZED run must fail
        assertThrows(IllegalStateException.class, () ->
                tdsService.applyTdsToPayrollRun(org.getId(), runId, applyReq, owner.getId(), owner.getEmail()));

        PayrollAccrualPostRequest accReq = new PayrollAccrualPostRequest();
        accReq.setPostingDate(LocalDate.of(2026, 4, 30));
        accReq.setNetSalaryPayableAccountId(netPayable.getId());
        PayrollAccountingRecordResponse accResp = payrollAccountingService.postAccrual(org.getId(), runId, accReq, owner.getId(), owner.getEmail());
        assertEquals(0, accResp.getTotalSalaryExpense().compareTo(new BigDecimal("100000")));
        assertEquals(0, accResp.getTotalEmployeeDeductionLiability().compareTo(new BigDecimal("9750")));
        assertEquals(0, accResp.getTotalNetSalaryPayable().compareTo(new BigDecimal("90250")));
        assertEquals(0, accResp.getTotalDebit().compareTo(accResp.getTotalCredit()));
    }
}
