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
import com.virtualca.repository.hr.*;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.service.accounting.DoubleEntryAccountingEngine;
import com.virtualca.service.accounting.VoucherService;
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
public class V34PayrollAccountingPostgresIntegrationTest {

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
    @Autowired private PayrollAccountingService accountingService;
    @Autowired private PayrollDisbursementService disbursementService;
    @Autowired private PayrollRunItemRepository runItemRepository;
    @Autowired private PayrollPaymentAllocationRepository allocationRepository;
    @Autowired private DoubleEntryAccountingEngine doubleEntryEngine;
    @Autowired private VoucherService voucherService;

    private User createUser(String email) {
        return userRepository.save(User.builder()
                .email(email)
                .fullName(email)
                .passwordHash(passwordEncoder.encode("Secret#1234"))
                .build());
    }

    private Organization createOrg(String name, User owner) {
        return organizationRepository.save(Organization.builder()
                .businessName(name)
                .businessCategory("Services")
                .country("India")
                .currency("INR")
                .interfaceLanguage("en")
                .isActive(true)
                .build());
    }

    private void addMember(Organization org, User u, String role) {
        memberRepository.save(OrganizationMember.builder()
                .organizationId(org.getId())
                .userId(u.getId())
                .role(role)
                .build());
    }

    private ChartOfAccount createAccount(UUID orgId, String code, String name, AccountType type, String subtype, NormalBalance nb) {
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
    void fullPayrollAccountingDisbursementReversalConcurrencyAndSecurityWorkflow() throws Exception {
        String sfx = UUID.randomUUID().toString().substring(0, 8);
        User owner = createUser("pay13e-owner-" + sfx + "@test.in");
        User member = createUser("pay13e-member-" + sfx + "@test.in");
        User outsider = createUser("pay13e-outsider-" + sfx + "@test.in");

        Organization org = createOrg("Payroll 13E Org " + sfx, owner);
        Organization otherOrg = createOrg("Other 13E Org " + sfx, outsider);
        addMember(org, owner, "OWNER");
        addMember(org, member, "MEMBER");
        addMember(otherOrg, outsider, "OWNER");

        String ownerToken = tokenProvider.generateToken(owner.getId(), owner.getEmail());
        String memberToken = tokenProvider.generateToken(member.getId(), member.getEmail());
        String outsiderToken = tokenProvider.generateToken(outsider.getId(), outsider.getEmail());

        // Open Financial Year & Accounting Period covering April-May 2026, plus closed April 2026
        FinancialYear fy = new FinancialYear();
        fy.setOrganizationId(org.getId());
        fy.setName("FY 2026-27");
        fy.setStartDate(LocalDate.of(2026, 4, 1));
        fy.setEndDate(LocalDate.of(2027, 3, 31));
        fy.setClosed(false);
        fy = financialYearRepository.save(fy);

        AccountingPeriod closedApr = new AccountingPeriod();
        closedApr.setOrganizationId(org.getId());
        closedApr.setFinancialYearId(fy.getId());
        closedApr.setPeriodNumber(1);
        closedApr.setPeriodName("April 2026");
        closedApr.setStartDate(LocalDate.of(2026, 4, 1));
        closedApr.setEndDate(LocalDate.of(2026, 4, 30));
        closedApr.setClosed(true);
        accountingPeriodRepository.save(closedApr);

        AccountingPeriod openMay = new AccountingPeriod();
        openMay.setOrganizationId(org.getId());
        openMay.setFinancialYearId(fy.getId());
        openMay.setPeriodNumber(2);
        openMay.setPeriodName("May 2026");
        openMay.setStartDate(LocalDate.of(2026, 5, 1));
        openMay.setEndDate(LocalDate.of(2026, 5, 31));
        openMay.setClosed(false);
        accountingPeriodRepository.save(openMay);

        // Chart of Accounts
        ChartOfAccount salExp = createAccount(org.getId(), "5100", "Salaries Expense", AccountType.EXPENSE, "EXPENSE", NormalBalance.DEBIT);
        ChartOfAccount ptPayable = createAccount(org.getId(), "2210", "PT Payable", AccountType.LIABILITY, "LIABILITY", NormalBalance.CREDIT);
        ChartOfAccount erPfExp = createAccount(org.getId(), "5210", "Employer PF Expense", AccountType.EXPENSE, "EXPENSE", NormalBalance.DEBIT);
        ChartOfAccount erPfPayable = createAccount(org.getId(), "2220", "Employer PF Payable", AccountType.LIABILITY, "LIABILITY", NormalBalance.CREDIT);
        ChartOfAccount netSalPayable = createAccount(org.getId(), "2100", "Net Salaries Payable", AccountType.LIABILITY, "LIABILITY", NormalBalance.CREDIT);
        ChartOfAccount bankAcct = createAccount(org.getId(), "1010", "HDFC Bank", AccountType.ASSET, "BANK", NormalBalance.DEBIT);

        // Salary components & structure
        SalaryComponentRequest c1 = new SalaryComponentRequest();
        c1.setCode("BASIC");
        c1.setName("Basic");
        c1.setCategory(SalaryComponentCategory.EARNING);
        c1.setCalculationMethod(SalaryCalculationMethod.FIXED);
        c1.setDefaultAmount(new BigDecimal("50000"));
        c1.setGlAccountId(salExp.getId());
        UUID compBasicId = componentService.createComponent(org.getId(), c1, owner.getId(), owner.getEmail()).getId();

        SalaryComponentRequest c2 = new SalaryComponentRequest();
        c2.setCode("PT");
        c2.setName("Prof Tax");
        c2.setCategory(SalaryComponentCategory.DEDUCTION);
        c2.setCalculationMethod(SalaryCalculationMethod.FIXED);
        c2.setDefaultAmount(new BigDecimal("200"));
        c2.setGlAccountId(ptPayable.getId());
        UUID compPtId = componentService.createComponent(org.getId(), c2, owner.getId(), owner.getEmail()).getId();

        SalaryComponentRequest c3 = new SalaryComponentRequest();
        c3.setCode("PF_ER");
        c3.setName("Employer PF");
        c3.setCategory(SalaryComponentCategory.EMPLOYER_CONTRIBUTION);
        c3.setCalculationMethod(SalaryCalculationMethod.FIXED);
        c3.setDefaultAmount(new BigDecimal("1800"));
        c3.setGlAccountId(erPfExp.getId());
        UUID compPfId = componentService.createComponent(org.getId(), c3, owner.getId(), owner.getEmail()).getId();

        SalaryStructureRequest sReq = new SalaryStructureRequest();
        sReq.setCode("STD");
        sReq.setName("Standard");
        SalaryStructureLineRequest l1 = new SalaryStructureLineRequest(); l1.setSalaryComponentId(compBasicId); l1.setCalculationMethod(SalaryCalculationMethod.FIXED); l1.setAmount(new BigDecimal("50000")); l1.setDisplayOrder(1);
        SalaryStructureLineRequest l2 = new SalaryStructureLineRequest(); l2.setSalaryComponentId(compPtId); l2.setCalculationMethod(SalaryCalculationMethod.FIXED); l2.setAmount(new BigDecimal("200")); l2.setDisplayOrder(2);
        SalaryStructureLineRequest l3 = new SalaryStructureLineRequest(); l3.setSalaryComponentId(compPfId); l3.setCalculationMethod(SalaryCalculationMethod.FIXED); l3.setAmount(new BigDecimal("1800")); l3.setDisplayOrder(3);
        sReq.setLines(List.of(l1, l2, l3));
        UUID structId = structureService.createStructure(org.getId(), sReq, owner.getId(), owner.getEmail()).getId();

        EmployeeRequest eReq = new EmployeeRequest();
        eReq.setEmployeeCode("EMP-100");
        eReq.setFirstName("Rohan");
        eReq.setLastName("Deshmukh");
        eReq.setWorkEmail("rohan-" + sfx + "@test.in");
        eReq.setPhone("9876543210");
        eReq.setJoiningDate(LocalDate.of(2026, 4, 1));
        eReq.setEmploymentStatus(EmploymentStatus.ACTIVE);
        eReq.setEmploymentType(EmploymentType.FULL_TIME);
        UUID empId = employeeService.createEmployee(org.getId(), eReq, owner.getId(), owner.getEmail()).getId();

        EmployeeSalaryAssignmentRequest aReq = new EmployeeSalaryAssignmentRequest();
        aReq.setSalaryStructureId(structId);
        aReq.setEffectiveFrom(LocalDate.of(2026, 4, 1));
        assignmentService.createAssignment(org.getId(), empId, aReq, owner.getId(), owner.getEmail());

        PayrollPeriodRequest pReq = new PayrollPeriodRequest();
        pReq.setPayrollYear(2026);
        pReq.setPayrollMonth(5);
        pReq.setPeriodName("May 2026");
        pReq.setPeriodStart(LocalDate.of(2026, 5, 1));
        pReq.setPeriodEnd(LocalDate.of(2026, 5, 31));
        UUID ppId = payrollPeriodService.createPeriod(org.getId(), pReq, owner.getId(), owner.getEmail()).getId();

        UUID runId = payrollRunService.createRun(org.getId(), ppId, owner.getId(), owner.getEmail()).getId();
        payrollRunService.calculateRun(org.getId(), runId, false, owner.getId(), owner.getEmail());
        payrollRunService.submitRun(org.getId(), runId, owner.getId(), owner.getEmail());
        payrollRunService.approveRun(org.getId(), runId, owner.getId(), owner.getEmail());
        payrollRunService.finalizeRun(org.getId(), runId, owner.getId(), owner.getEmail());

        UUID itemId = runItemRepository.findByOrganizationIdAndPayrollRunIdOrderByEmployeeCodeSnapshotAsc(org.getId(), runId).get(0).getId();

        // Security checks: Unauthenticated, MEMBER, cross-org rejected
        mockMvc.perform(get("/api/hr/payroll/reports/runs/" + runId + "/reconciliation")
                        .param("organizationId", org.getId().toString()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/hr/payroll/reports/runs/" + runId + "/reconciliation")
                        .header("Authorization", "Bearer " + memberToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/hr/payroll/reports/runs/" + runId + "/reconciliation")
                        .header("Authorization", "Bearer " + outsiderToken)
                        .header("X-Org-Id", otherOrg.getId().toString())
                        .param("organizationId", org.getId().toString()))
                .andExpect(status().isForbidden());

        // Closed period accrual posting rejected
        PayrollAccrualPostRequest closedAccReq = new PayrollAccrualPostRequest();
        closedAccReq.setPostingDate(LocalDate.of(2026, 4, 15));
        closedAccReq.setNetSalaryPayableAccountId(netSalPayable.getId());
        closedAccReq.setEmployerContributionPayableAccountId(erPfPayable.getId());

        mockMvc.perform(post("/api/hr/payroll/accounting/runs/" + runId + "/accrual")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(closedAccReq)))
                .andExpect(status().isBadRequest());

        // Concurrent accrual posting in open period -> exactly 1 succeeds, 1 rejected
        PayrollAccrualPostRequest openAccReq = new PayrollAccrualPostRequest();
        openAccReq.setPostingDate(LocalDate.of(2026, 5, 31));
        openAccReq.setNetSalaryPayableAccountId(netSalPayable.getId());
        openAccReq.setEmployerContributionPayableAccountId(erPfPayable.getId());

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch accLatch = new CountDownLatch(1);
        Future<Boolean> accF1 = pool.submit(() -> {
            accLatch.await();
            try {
                accountingService.postAccrual(org.getId(), runId, openAccReq, owner.getId(), owner.getEmail());
                return true;
            } catch (Exception ex) {
                return false;
            }
        });
        Future<Boolean> accF2 = pool.submit(() -> {
            accLatch.await();
            try {
                accountingService.postAccrual(org.getId(), runId, openAccReq, owner.getId(), owner.getEmail());
                return true;
            } catch (Exception ex) {
                return false;
            }
        });
        accLatch.countDown();
        int accSuccess = (accF1.get() ? 1 : 0) + (accF2.get() ? 1 : 0);
        assertEquals(1, accSuccess);

        PayrollAccountingRecordResponse accResp = accountingService.getAccrualByRun(org.getId(), runId);
        assertEquals(0, accResp.getTotalNetSalaryPayable().compareTo(new BigDecimal("49800")));
        assertEquals(0, accResp.getTotalDebit().compareTo(new BigDecimal("51800")));

        // Direct JE reversal on posted accrual must be blocked
        assertThrows(IllegalStateException.class, () ->
                doubleEntryEngine.reverseJournalEntry(org.getId(), accResp.getJournalEntryId(), "Direct bypass", owner.getId(), owner.getEmail()));

        // Failed voucher posting (e.g. non-cash/bank account salExp) must leave 0 allocations
        PayrollDisbursementRequest badPayReq = new PayrollDisbursementRequest();
        badPayReq.setPayrollRunId(runId);
        badPayReq.setPayrollRunItemId(itemId);
        badPayReq.setPaymentAccountId(salExp.getId());
        badPayReq.setPaymentAmount(new BigDecimal("10000"));
        badPayReq.setPaymentDate(LocalDate.of(2026, 5, 31));
        assertThrows(IllegalArgumentException.class, () ->
                disbursementService.disburseSalary(org.getId(), badPayReq, owner.getId(), owner.getEmail()));
        assertTrue(allocationRepository.findByOrganizationIdAndPayrollRunIdOrderByPaymentDateDescCreatedAtDesc(org.getId(), runId).isEmpty());

        // Concurrent disbursements of 30,000 each against 49,800 -> exactly 1 succeeds
        PayrollDisbursementRequest payReq1 = new PayrollDisbursementRequest();
        payReq1.setPayrollRunId(runId);
        payReq1.setPayrollRunItemId(itemId);
        payReq1.setPaymentAccountId(bankAcct.getId());
        payReq1.setPaymentAmount(new BigDecimal("30000"));
        payReq1.setPaymentDate(LocalDate.of(2026, 5, 31));
        payReq1.setPaymentReference("UTR-001");

        CountDownLatch payLatch = new CountDownLatch(1);
        Future<Boolean> payF1 = pool.submit(() -> {
            payLatch.await();
            try {
                disbursementService.disburseSalary(org.getId(), payReq1, owner.getId(), owner.getEmail());
                return true;
            } catch (Exception ex) {
                return false;
            }
        });
        Future<Boolean> payF2 = pool.submit(() -> {
            payLatch.await();
            try {
                disbursementService.disburseSalary(org.getId(), payReq1, owner.getId(), owner.getEmail());
                return true;
            } catch (Exception ex) {
                return false;
            }
        });
        payLatch.countDown();
        int paySuccess = (payF1.get() ? 1 : 0) + (payF2.get() ? 1 : 0);
        assertEquals(1, paySuccess);
        pool.shutdown();

        List<PayrollPaymentAllocationResponse> allocs = disbursementService.listRunAllocations(org.getId(), runId);
        assertEquals(1, allocs.size());
        UUID allocId = allocs.get(0).getId();

        // Accrual reversal while active payment exists must be rejected
        assertThrows(IllegalStateException.class, () ->
                accountingService.reverseAccrual(org.getId(), runId, "Cannot reverse yet", owner.getId(), owner.getEmail()));

        // Reverse payment via VoucherService directly -> allocation marked REVERSED & payable restored
        voucherService.reverseVoucher(org.getId(), allocs.get(0).getPaymentVoucherId(), "Bounced", owner.getId(), owner.getEmail());

        mockMvc.perform(get("/api/hr/payroll/reports/runs/" + runId + "/reconciliation")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalPayments").value(0))
                .andExpect(jsonPath("$.reversedPayments").value(30000))
                .andExpect(jsonPath("$.outstandingSalaryPayable").value(49800))
                .andExpect(jsonPath("$.reconciliationDifference").value(0));

        // Duplicate payment reversal rejected
        assertThrows(IllegalStateException.class, () ->
                disbursementService.reverseDisbursement(org.getId(), allocId, "Again", owner.getId(), owner.getEmail()));

        // Now accrual reversal succeeds and blocks further payments
        PayrollAccountingRecordResponse revAcc = accountingService.reverseAccrual(
                org.getId(), runId, "Period adjustment", owner.getId(), owner.getEmail());
        assertEquals(PayrollAccountingStatus.REVERSED, revAcc.getPostingStatus());
        assertNotNull(revAcc.getReversalJournalEntryId());

        assertThrows(IllegalStateException.class, () ->
                disbursementService.disburseSalary(org.getId(), payReq1, owner.getId(), owner.getEmail()));
    }
}
