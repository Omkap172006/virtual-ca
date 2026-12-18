package com.virtualca.hr;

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
import com.virtualca.service.hr.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-test")
@EnabledIfEnvironmentVariable(named = "TEST_POSTGRES_JDBC_URL", matches = ".+")
public class V37ExpenseReportsPostgresIntegrationTest {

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
    @Autowired private FinancialYearRepository financialYearRepository;
    @Autowired private AccountingPeriodRepository accountingPeriodRepository;
    @Autowired private ChartOfAccountRepository accountRepository;
    @Autowired private DepartmentService departmentService;
    @Autowired private EmployeeService employeeService;
    @Autowired private ExpenseCategoryService categoryService;
    @Autowired private ExpenseClaimService claimService;
    @Autowired private ExpenseAccountingService accountingService;
    @Autowired private ExpenseReimbursementService reimbursementService;

    private ChartOfAccount createCoa(UUID orgId, String code, String name, AccountType type, String subtype, NormalBalance nb) {
        ChartOfAccount a = new ChartOfAccount();
        a.setOrganizationId(orgId);
        a.setAccountCode(code);
        a.setAccountName(name);
        a.setAccountType(type);
        a.setAccountSubtype(subtype);
        a.setNormalBalance(nb);
        a.setActive(true);
        return accountRepository.save(a);
    }

    @Test
    void expenseReportsReconciliationExportsAndSecurityWorkEndToEndOnPostgres17() throws Exception {
        String sfx = UUID.randomUUID().toString().substring(0, 8);
        User owner = userRepository.save(User.builder().email("r14d-own-" + sfx + "@test.in").fullName("Owner").passwordHash(passwordEncoder.encode("Secret#1234")).build());
        User member = userRepository.save(User.builder().email("r14d-mem-" + sfx + "@test.in").fullName("Member").passwordHash(passwordEncoder.encode("Secret#1234")).build());

        Organization org = organizationRepository.save(Organization.builder().businessName("Rep14D Org " + sfx).businessCategory("Services").country("India").currency("INR").interfaceLanguage("en").isActive(true).build());
        Organization otherOrg = organizationRepository.save(Organization.builder().businessName("Other14D Org " + sfx).businessCategory("Services").country("India").currency("INR").interfaceLanguage("en").isActive(true).build());

        memberRepository.save(OrganizationMember.builder().organizationId(org.getId()).userId(owner.getId()).role("OWNER").build());
        memberRepository.save(OrganizationMember.builder().organizationId(org.getId()).userId(member.getId()).role("MEMBER").build());
        memberRepository.save(OrganizationMember.builder().organizationId(otherOrg.getId()).userId(owner.getId()).role("OWNER").build());

        String ownerToken = tokenProvider.generateToken(owner.getId(), owner.getEmail());
        String memberToken = tokenProvider.generateToken(member.getId(), member.getEmail());

        FinancialYear fy = new FinancialYear();
        fy.setOrganizationId(org.getId()); fy.setName("FY 2026-27");
        fy.setStartDate(LocalDate.of(2026, 4, 1)); fy.setEndDate(LocalDate.of(2027, 3, 31)); fy.setClosed(false);
        fy = financialYearRepository.save(fy);

        AccountingPeriod mayPeriod = new AccountingPeriod();
        mayPeriod.setOrganizationId(org.getId()); mayPeriod.setFinancialYearId(fy.getId()); mayPeriod.setPeriodNumber(2);
        mayPeriod.setPeriodName("May 2026"); mayPeriod.setStartDate(LocalDate.of(2026, 5, 1)); mayPeriod.setEndDate(LocalDate.of(2026, 5, 31)); mayPeriod.setClosed(false);
        accountingPeriodRepository.save(mayPeriod);

        ChartOfAccount travelExp = createCoa(org.getId(), "5120-" + sfx, "Travel", AccountType.EXPENSE, "OPERATING_EXPENSE", NormalBalance.DEBIT);
        ChartOfAccount payableAcct = createCoa(org.getId(), "2160-" + sfx, "Emp Payable", AccountType.LIABILITY, "CURRENT_LIABILITY", NormalBalance.CREDIT);
        ChartOfAccount bankAcct = createCoa(org.getId(), "1020-" + sfx, "ICICI Bank", AccountType.ASSET, "BANK", NormalBalance.DEBIT);

        DepartmentRequest deptReq = new DepartmentRequest();
        deptReq.setCode("ENG-" + sfx); deptReq.setName("Engineering"); deptReq.setActive(true);
        DepartmentResponse dept = departmentService.createDepartment(org.getId(), deptReq, owner.getId(), owner.getEmail());

        EmployeeRequest empReq = new EmployeeRequest();
        empReq.setEmployeeCode("EMP-" + sfx); empReq.setFirstName("Meera"); empReq.setLastName("Joshi");
        empReq.setWorkEmail(member.getEmail()); empReq.setPhone("9876543219");
        empReq.setDepartmentId(dept.getId());
        empReq.setEmploymentStatus(EmploymentStatus.ACTIVE); empReq.setEmploymentType(EmploymentType.FULL_TIME);
        empReq.setUserId(member.getId()); empReq.setJoiningDate(LocalDate.of(2026, 1, 1));
        EmployeeResponse emp = employeeService.createEmployee(org.getId(), empReq, owner.getId(), owner.getEmail());

        ExpenseCategoryRequest catReq = new ExpenseCategoryRequest();
        catReq.setCode("TRV-" + sfx); catReq.setName("Travel"); catReq.setGlAccountId(travelExp.getId()); catReq.setActive(true);
        ExpenseCategoryResponse cat = categoryService.create(org.getId(), catReq, owner.getId(), owner.getEmail());

        // Claim 1: Accrued 1000, Paid 400 -> Outstanding 600
        ExpenseClaimRequest c1Req = new ExpenseClaimRequest();
        c1Req.setEmployeeId(emp.getId()); c1Req.setClaimDate(LocalDate.of(2026, 5, 10));
        c1Req.setDescription("=SUM(1,2) formula test");
        ExpenseClaimLineRequest l1 = new ExpenseClaimLineRequest();
        l1.setExpenseCategoryId(cat.getId()); l1.setExpenseDate(LocalDate.of(2026, 5, 10)); l1.setAmount(new BigDecimal("1000.00"));
        c1Req.setLines(List.of(l1));
        ExpenseClaimResponse c1 = claimService.createDraft(org.getId(), c1Req, member.getId(), member.getEmail());
        claimService.submitClaim(org.getId(), c1.getId(), member.getId(), member.getEmail());
        claimService.approveClaim(org.getId(), c1.getId(), owner.getId(), owner.getEmail());

        ExpenseAccrualRequest accReq = new ExpenseAccrualRequest();
        accReq.setPayableAccountId(payableAcct.getId()); accReq.setPostingDate(LocalDate.of(2026, 5, 11));
        accountingService.accrueClaim(org.getId(), c1.getId(), accReq, owner.getId(), owner.getEmail());

        ExpenseReimbursementRequest payReq = new ExpenseReimbursementRequest();
        payReq.setExpenseClaimId(c1.getId()); payReq.setPaymentAccountId(bankAcct.getId());
        payReq.setPaymentAmount(new BigDecimal("400.00")); payReq.setPaymentDate(LocalDate.of(2026, 5, 12));
        reimbursementService.createReimbursement(org.getId(), payReq, owner.getId(), owner.getEmail());

        // Security checks via real Spring Security filter chain
        mockMvc.perform(get("/api/hr/expenses/reports/summary?organizationId=" + org.getId()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/hr/expenses/reports/summary?organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + memberToken)
                        .header("X-Org-Id", org.getId().toString()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/hr/expenses/reports/export/SUMMARY?format=CSV&organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + memberToken)
                        .header("X-Org-Id", org.getId().toString()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/hr/expenses/reports/summary?organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", otherOrg.getId().toString()))
                .andExpect(status().isForbidden());

        // Report endpoints
        mockMvc.perform(get("/api/hr/expenses/reports/summary?organizationId=" + org.getId() + "&financialYearId=" + fy.getId())
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalClaimsSubmitted").value(1))
                .andExpect(jsonPath("$.totalAccruedAmount").value(1000.0))
                .andExpect(jsonPath("$.totalPaidAmount").value(400.0))
                .andExpect(jsonPath("$.totalOutstandingPayable").value(600.0));

        mockMvc.perform(get("/api/hr/expenses/reports/categories?organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].outstandingAmount").value(600.0));

        mockMvc.perform(get("/api/hr/expenses/reports/employees?organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].outstandingAmount").value(600.0));

        mockMvc.perform(get("/api/hr/expenses/reports/departments?organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].groupName").value("Engineering"))
                .andExpect(jsonPath("$[0].outstandingAmount").value(600.0));

        mockMvc.perform(get("/api/hr/expenses/reports/register?organizationId=" + org.getId() + "&page=0&size=10")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].claimNumber").value(c1.getClaimNumber()))
                .andExpect(jsonPath("$.content[0].outstandingAmount").value(600.0));

        mockMvc.perform(get("/api/hr/expenses/reports/aging?organizationId=" + org.getId() + "&asOfDate=2026-05-20")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalOutstandingPayable").value(600.0))
                .andExpect(jsonPath("$.buckets[0].claimCount").value(1));

        mockMvc.perform(get("/api/hr/expenses/reports/reconciliation?organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.postedAccrualsAmount").value(1000.0))
                .andExpect(jsonPath("$.postedAllocationsAmount").value(400.0))
                .andExpect(jsonPath("$.outstandingPayable").value(600.0))
                .andExpect(jsonPath("$.mismatches").isEmpty());

        // Cross-org isolation: otherOrg sees 0
        mockMvc.perform(get("/api/hr/expenses/reports/summary?organizationId=" + otherOrg.getId())
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", otherOrg.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalClaimsSubmitted").value(0));

        // Exports: CSV, XLSX, PDF
        for (String type : List.of("SUMMARY", "CLAIM_REGISTER", "CATEGORY", "EMPLOYEE", "DEPARTMENT", "AGING", "RECONCILIATION", "PAYMENTS")) {
            for (String fmt : List.of("CSV", "XLSX", "PDF")) {
                MvcResult res = mockMvc.perform(get("/api/hr/expenses/reports/export/" + type + "?format=" + fmt + "&organizationId=" + org.getId())
                                .header("Authorization", "Bearer " + ownerToken)
                                .header("X-Org-Id", org.getId().toString()))
                        .andExpect(status().isOk())
                        .andReturn();
                assertTrue(res.getResponse().getContentAsByteArray().length > 0);
            }
        }
    }
}
