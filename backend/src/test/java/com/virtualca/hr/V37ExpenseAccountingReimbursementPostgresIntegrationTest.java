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
import com.virtualca.repository.hr.ExpenseAccountingRecordRepository;
import com.virtualca.repository.hr.ExpenseReimbursementAllocationRepository;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.service.accounting.DoubleEntryAccountingEngine;
import com.virtualca.service.hr.EmployeeService;
import com.virtualca.service.hr.ExpenseAccountingService;
import com.virtualca.service.hr.ExpenseCategoryService;
import com.virtualca.service.hr.ExpenseClaimService;
import com.virtualca.service.hr.ExpenseReimbursementService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-test")
@EnabledIfEnvironmentVariable(named = "TEST_POSTGRES_JDBC_URL", matches = ".+")
public class V37ExpenseAccountingReimbursementPostgresIntegrationTest {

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
    @Autowired private EmployeeService employeeService;
    @Autowired private ExpenseCategoryService categoryService;
    @Autowired private ExpenseClaimService claimService;
    @Autowired private ExpenseAccountingService accountingService;
    @Autowired private ExpenseReimbursementService reimbursementService;
    @Autowired private ExpenseAccountingRecordRepository accountingRecordRepository;
    @Autowired private ExpenseReimbursementAllocationRepository allocationRepository;
    @Autowired private DoubleEntryAccountingEngine doubleEntryEngine;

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
    void fullApprovalAccrualReimbursementReversalConcurrencyAndSecurityWorkflow() throws Exception {
        String sfx = UUID.randomUUID().toString().substring(0, 8);
        User owner = userRepository.save(User.builder().email("e14c-own-" + sfx + "@test.in").fullName("Owner").passwordHash(passwordEncoder.encode("Secret#1234")).build());
        User adminEmp = userRepository.save(User.builder().email("e14c-adm-" + sfx + "@test.in").fullName("AdminEmp").passwordHash(passwordEncoder.encode("Secret#1234")).build());
        User member = userRepository.save(User.builder().email("e14c-mem-" + sfx + "@test.in").fullName("Member").passwordHash(passwordEncoder.encode("Secret#1234")).build());

        Organization org = organizationRepository.save(Organization.builder().businessName("Exp14C Org " + sfx).businessCategory("Services").country("India").currency("INR").interfaceLanguage("en").isActive(true).build());
        Organization otherOrg = organizationRepository.save(Organization.builder().businessName("Other14C Org " + sfx).businessCategory("Services").country("India").currency("INR").interfaceLanguage("en").isActive(true).build());

        memberRepository.save(OrganizationMember.builder().organizationId(org.getId()).userId(owner.getId()).role("OWNER").build());
        memberRepository.save(OrganizationMember.builder().organizationId(org.getId()).userId(adminEmp.getId()).role("ADMIN").build());
        memberRepository.save(OrganizationMember.builder().organizationId(org.getId()).userId(member.getId()).role("MEMBER").build());
        memberRepository.save(OrganizationMember.builder().organizationId(otherOrg.getId()).userId(owner.getId()).role("OWNER").build());

        String ownerToken = tokenProvider.generateToken(owner.getId(), owner.getEmail());
        String adminEmpToken = tokenProvider.generateToken(adminEmp.getId(), adminEmp.getEmail());
        String memberToken = tokenProvider.generateToken(member.getId(), member.getEmail());

        FinancialYear fy = new FinancialYear();
        fy.setOrganizationId(org.getId()); fy.setName("FY 2026-27");
        fy.setStartDate(LocalDate.of(2026, 4, 1)); fy.setEndDate(LocalDate.of(2027, 3, 31)); fy.setClosed(false);
        fy = financialYearRepository.save(fy);

        AccountingPeriod closedApr = new AccountingPeriod();
        closedApr.setOrganizationId(org.getId()); closedApr.setFinancialYearId(fy.getId()); closedApr.setPeriodNumber(1);
        closedApr.setPeriodName("April 2026"); closedApr.setStartDate(LocalDate.of(2026, 4, 1)); closedApr.setEndDate(LocalDate.of(2026, 4, 30)); closedApr.setClosed(true);
        accountingPeriodRepository.save(closedApr);

        AccountingPeriod openMay = new AccountingPeriod();
        openMay.setOrganizationId(org.getId()); openMay.setFinancialYearId(fy.getId()); openMay.setPeriodNumber(2);
        openMay.setPeriodName("May 2026"); openMay.setStartDate(LocalDate.of(2026, 5, 1)); openMay.setEndDate(LocalDate.of(2026, 5, 31)); openMay.setClosed(false);
        accountingPeriodRepository.save(openMay);

        ChartOfAccount travelExp = createCoa(org.getId(), "5110-" + sfx, "Travel Expense", AccountType.EXPENSE, "OPERATING_EXPENSE", NormalBalance.DEBIT);
        ChartOfAccount payableAcct = createCoa(org.getId(), "2150-" + sfx, "Employee Reimbursements Payable", AccountType.LIABILITY, "CURRENT_LIABILITY", NormalBalance.CREDIT);
        ChartOfAccount bankAcct = createCoa(org.getId(), "1010-" + sfx, "HDFC Bank", AccountType.ASSET, "BANK", NormalBalance.DEBIT);

        EmployeeRequest empReq = new EmployeeRequest();
        empReq.setEmployeeCode("EMP-" + sfx); empReq.setFirstName("Rohan"); empReq.setLastName("Desai");
        empReq.setWorkEmail(adminEmp.getEmail()); empReq.setPhone("9876543210");
        empReq.setEmploymentStatus(EmploymentStatus.ACTIVE); empReq.setEmploymentType(EmploymentType.FULL_TIME);
        empReq.setUserId(adminEmp.getId()); empReq.setJoiningDate(LocalDate.of(2026, 1, 1));
        EmployeeResponse emp = employeeService.createEmployee(org.getId(), empReq, owner.getId(), owner.getEmail());

        ExpenseCategoryRequest catReq = new ExpenseCategoryRequest();
        catReq.setCode("TRV-" + sfx); catReq.setName("Travel"); catReq.setGlAccountId(travelExp.getId()); catReq.setActive(true);
        ExpenseCategoryResponse cat = categoryService.create(org.getId(), catReq, owner.getId(), owner.getEmail());

        ExpenseClaimRequest claimReq = new ExpenseClaimRequest();
        claimReq.setEmployeeId(emp.getId());
        claimReq.setClaimDate(LocalDate.of(2026, 5, 10));
        claimReq.setDescription("Client visit");
        ExpenseClaimLineRequest l1 = new ExpenseClaimLineRequest();
        l1.setExpenseCategoryId(cat.getId()); l1.setExpenseDate(LocalDate.of(2026, 5, 10)); l1.setAmount(new BigDecimal("1000.00"));
        claimReq.setLines(List.of(l1));

        ExpenseClaimResponse draft = claimService.createDraft(org.getId(), claimReq, adminEmp.getId(), adminEmp.getEmail());
        claimService.submitClaim(org.getId(), draft.getId(), adminEmp.getId(), adminEmp.getEmail());

        // Security checks via real Spring Security filter chain
        mockMvc.perform(get("/api/hr/expenses/claims?organizationId=" + org.getId()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/hr/expenses/claims?organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + memberToken)
                        .header("X-Org-Id", org.getId().toString()))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/hr/expenses/claims/" + draft.getId() + "/approve?organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", otherOrg.getId().toString()))
                .andExpect(status().isForbidden());

        // Employee self-approval rejected even with ADMIN role
        mockMvc.perform(post("/api/hr/expenses/claims/" + draft.getId() + "/approve?organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + adminEmpToken)
                        .header("X-Org-Id", org.getId().toString()))
                .andExpect(status().isBadRequest());

        // Concurrent approval: 2 threads race on same SUBMITTED claim -> 1 succeeds, 1 fails
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch approveLatch = new CountDownLatch(1);
        Callable<Boolean> approveTask = () -> {
            approveLatch.await();
            try {
                claimService.approveClaim(org.getId(), draft.getId(), owner.getId(), owner.getEmail());
                return true;
            } catch (Exception ex) {
                return false;
            }
        };
        Future<Boolean> af1 = pool.submit(approveTask);
        Future<Boolean> af2 = pool.submit(approveTask);
        approveLatch.countDown();
        assertEquals(1, (af1.get() ? 1 : 0) + (af2.get() ? 1 : 0));

        // Closed accounting period rejected for accrual
        ExpenseAccrualRequest closedAccrual = new ExpenseAccrualRequest();
        closedAccrual.setPayableAccountId(payableAcct.getId());
        closedAccrual.setPostingDate(LocalDate.of(2026, 4, 15));
        mockMvc.perform(post("/api/hr/expenses/accounting/claims/" + draft.getId() + "/accrue?organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(closedAccrual)))
                .andExpect(status().isBadRequest());

        // Concurrent accrual: 2 threads race -> 1 succeeds, 1 fails, only 1 record created
        ExpenseAccrualRequest openAccrual = new ExpenseAccrualRequest();
        openAccrual.setPayableAccountId(payableAcct.getId());
        openAccrual.setPostingDate(LocalDate.of(2026, 5, 11));
        CountDownLatch accrueLatch = new CountDownLatch(1);
        Callable<Boolean> accrueTask = () -> {
            accrueLatch.await();
            try {
                accountingService.accrueClaim(org.getId(), draft.getId(), openAccrual, owner.getId(), owner.getEmail());
                return true;
            } catch (Exception ex) {
                return false;
            }
        };
        Future<Boolean> cf1 = pool.submit(accrueTask);
        Future<Boolean> cf2 = pool.submit(accrueTask);
        accrueLatch.countDown();
        assertEquals(1, (cf1.get() ? 1 : 0) + (cf2.get() ? 1 : 0));

        ExpenseAccountingRecord accRec = accountingRecordRepository
                .findByOrganizationIdAndExpenseClaimId(org.getId(), draft.getId())
                .orElseThrow();
        assertEquals(ExpenseAccountingStatus.POSTED, accRec.getAccountingStatus());

        // Direct journal entry reversal blocked
        assertThrows(IllegalStateException.class,
                () -> doubleEntryEngine.reverseJournalEntry(org.getId(), accRec.getJournalEntryId(), "Bypass", owner.getId(), owner.getEmail()));

        // Concurrent partial reimbursement: 2 threads each pay 600 on 1000 claim -> 1 succeeds, 1 fails (no overpayment!)
        ExpenseReimbursementRequest pay600 = new ExpenseReimbursementRequest();
        pay600.setExpenseClaimId(draft.getId());
        pay600.setPaymentAccountId(bankAcct.getId());
        pay600.setPaymentAmount(new BigDecimal("600.00"));
        pay600.setPaymentDate(LocalDate.of(2026, 5, 12));

        CountDownLatch payLatch = new CountDownLatch(1);
        Callable<Boolean> payTask = () -> {
            payLatch.await();
            try {
                reimbursementService.createReimbursement(org.getId(), pay600, owner.getId(), owner.getEmail());
                return true;
            } catch (Exception ex) {
                return false;
            }
        };
        Future<Boolean> pf1 = pool.submit(payTask);
        Future<Boolean> pf2 = pool.submit(payTask);
        payLatch.countDown();
        assertEquals(1, (pf1.get() ? 1 : 0) + (pf2.get() ? 1 : 0));
        pool.shutdown();

        mockMvc.perform(get("/api/hr/expenses/reimbursements/claims/" + draft.getId() + "/summary?organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claimStatus").value("PARTIALLY_PAID"))
                .andExpect(jsonPath("$.totalPaidAmount").value(600.0))
                .andExpect(jsonPath("$.outstandingPayable").value(400.0));

        // Accrual reversal blocked while active payment exists
        mockMvc.perform(post("/api/hr/expenses/accounting/claims/" + draft.getId() + "/reverse?organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Test reverse\"}"))
                .andExpect(status().isBadRequest());

        // Reverse payment voucher via existing VoucherService endpoint -> restores outstanding payable to 1000 & status ACCRUED
        List<ExpenseReimbursementAllocation> allocs = allocationRepository
                .findByOrganizationIdAndExpenseClaimIdOrderByPaymentDateDescCreatedAtDesc(org.getId(), draft.getId());
        assertEquals(1, allocs.size());
        UUID paymentVoucherId = allocs.get(0).getPaymentVoucherId();

        mockMvc.perform(post("/api/accounting/vouchers/" + paymentVoucherId + "/reverse?organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Paid wrong bank\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/hr/expenses/reimbursements/claims/" + draft.getId() + "/summary?organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claimStatus").value("ACCRUED"))
                .andExpect(jsonPath("$.totalPaidAmount").value(0.0))
                .andExpect(jsonPath("$.outstandingPayable").value(1000.0));

        // Now accrual reversal succeeds
        mockMvc.perform(post("/api/hr/expenses/accounting/claims/" + draft.getId() + "/reverse?organizationId=" + org.getId())
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Reclassifying expense\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountingStatus").value("REVERSED"));

        // Cross-org claim isolation check
        mockMvc.perform(get("/api/hr/expenses/claims/" + draft.getId() + "?organizationId=" + otherOrg.getId())
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", otherOrg.getId().toString()))
                .andExpect(status().isNotFound());
    }
}
