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
import com.virtualca.service.hr.EmployeeService;
import com.virtualca.service.hr.ExpenseClaimService;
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
public class V36ExpenseClaimsPostgresIntegrationTest {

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
    @Autowired private ExpenseClaimService claimService;

    @Test
    void fullExpenseCategoryClaimSelfServiceConcurrencyAndSecurityWorkflow() throws Exception {
        String sfx = UUID.randomUUID().toString().substring(0, 8);
        User owner = userRepository.save(User.builder().email("exp-owner-" + sfx + "@test.in").fullName("Owner").passwordHash(passwordEncoder.encode("Secret#1234")).build());
        User empUserA = userRepository.save(User.builder().email("exp-empa-" + sfx + "@test.in").fullName("Emp A").passwordHash(passwordEncoder.encode("Secret#1234")).build());
        User empUserB = userRepository.save(User.builder().email("exp-empb-" + sfx + "@test.in").fullName("Emp B").passwordHash(passwordEncoder.encode("Secret#1234")).build());

        Organization org = organizationRepository.save(Organization.builder().businessName("Expense Org " + sfx).businessCategory("Services").country("India").currency("INR").interfaceLanguage("en").isActive(true).build());
        Organization otherOrg = organizationRepository.save(Organization.builder().businessName("Other Exp Org " + sfx).businessCategory("Services").country("India").currency("INR").interfaceLanguage("en").isActive(true).build());

        memberRepository.save(OrganizationMember.builder().organizationId(org.getId()).userId(owner.getId()).role("OWNER").build());
        memberRepository.save(OrganizationMember.builder().organizationId(org.getId()).userId(empUserA.getId()).role("MEMBER").build());
        memberRepository.save(OrganizationMember.builder().organizationId(org.getId()).userId(empUserB.getId()).role("MEMBER").build());
        memberRepository.save(OrganizationMember.builder().organizationId(otherOrg.getId()).userId(owner.getId()).role("OWNER").build());

        String ownerToken = tokenProvider.generateToken(owner.getId(), owner.getEmail());
        String empAToken = tokenProvider.generateToken(empUserA.getId(), empUserA.getEmail());
        String empBToken = tokenProvider.generateToken(empUserB.getId(), empUserB.getEmail());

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

        ChartOfAccount travelExp = new ChartOfAccount();
        travelExp.setOrganizationId(org.getId()); travelExp.setAccountCode("5300"); travelExp.setAccountName("Travel Expense");
        travelExp.setAccountType(AccountType.EXPENSE); travelExp.setAccountSubtype("EXPENSE");
        travelExp.setNormalBalance(NormalBalance.DEBIT); travelExp.setActive(true);
        travelExp = accountRepository.save(travelExp);

        EmployeeRequest eReqA = new EmployeeRequest();
        eReqA.setEmployeeCode("EMP-EA"); eReqA.setFirstName("Riya"); eReqA.setLastName("Patel");
        eReqA.setWorkEmail("riya-" + sfx + "@test.in"); eReqA.setPhone("9876543210");
        eReqA.setJoiningDate(LocalDate.of(2026, 4, 1)); eReqA.setEmploymentStatus(EmploymentStatus.ACTIVE);
        eReqA.setEmploymentType(EmploymentType.FULL_TIME); eReqA.setUserId(empUserA.getId());
        employeeService.createEmployee(org.getId(), eReqA, owner.getId(), owner.getEmail());

        EmployeeRequest eReqB = new EmployeeRequest();
        eReqB.setEmployeeCode("EMP-EB"); eReqB.setFirstName("Kabir"); eReqB.setLastName("Shah");
        eReqB.setWorkEmail("kabir-" + sfx + "@test.in"); eReqB.setPhone("9876543211");
        eReqB.setJoiningDate(LocalDate.of(2026, 4, 1)); eReqB.setEmploymentStatus(EmploymentStatus.ACTIVE);
        eReqB.setEmploymentType(EmploymentType.FULL_TIME); eReqB.setUserId(empUserB.getId());
        employeeService.createEmployee(org.getId(), eReqB, owner.getId(), owner.getEmail());

        // Security checks: unauthenticated, MEMBER blocked from admin endpoints, X-Org-Id mismatch
        mockMvc.perform(get("/api/hr/expenses/categories").param("organizationId", org.getId().toString()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/hr/expenses/categories")
                        .header("Authorization", "Bearer " + empAToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/hr/expenses/categories")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", otherOrg.getId().toString())
                        .param("organizationId", org.getId().toString()))
                .andExpect(status().isForbidden());

        // OWNER creates expense category
        ExpenseCategoryRequest catReq = new ExpenseCategoryRequest();
        catReq.setCode("TRAVEL");
        catReq.setName("Business Travel");
        catReq.setGlAccountId(travelExp.getId());
        catReq.setPerClaimLimit(new BigDecimal("10000"));
        catReq.setMonthlyLimit(new BigDecimal("15000"));

        String catJson = mockMvc.perform(post("/api/hr/expenses/categories")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(catReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        UUID catId = UUID.fromString(objectMapper.readTree(catJson).get("id").asText());

        // Closed period claim rejected
        ExpenseClaimLineRequest line1 = new ExpenseClaimLineRequest();
        line1.setExpenseCategoryId(catId);
        line1.setExpenseDate(LocalDate.of(2026, 4, 15));
        line1.setMerchantName("IndiGo");
        line1.setAmount(new BigDecimal("3500"));

        ExpenseClaimRequest closedReq = new ExpenseClaimRequest();
        closedReq.setClaimDate(LocalDate.of(2026, 4, 15));
        closedReq.setLines(List.of(line1));

        mockMvc.perform(post("/api/hr/self-service/expenses/claims")
                        .header("Authorization", "Bearer " + empAToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"claimDate\":\"2026-04-15\",\"lines\":[{\"expenseCategoryId\":\"" + catId + "\",\"expenseDate\":\"2026-04-15\",\"amount\":3500}]}"))
                .andExpect(status().isBadRequest());

        // Employee A creates multi-line DRAFT claim in Open May 2026
        String claimJson = mockMvc.perform(post("/api/hr/self-service/expenses/claims")
                        .header("Authorization", "Bearer " + empAToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"claimDate\":\"2026-05-10\",\"description\":\"Client trip\",\"lines\":["
                                + "{\"expenseCategoryId\":\"" + catId + "\",\"expenseDate\":\"2026-05-08\",\"merchantName\":\"IndiGo\",\"amount\":3500.50},"
                                + "{\"expenseCategoryId\":\"" + catId + "\",\"expenseDate\":\"2026-05-09\",\"merchantName\":\"Taj\",\"amount\":1499.50}"
                                + "]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(5000.0))
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn().getResponse().getContentAsString();
        UUID claimId = UUID.fromString(objectMapper.readTree(claimJson).get("id").asText());

        // Employee B CANNOT view, edit, or submit Employee A's claim
        mockMvc.perform(get("/api/hr/self-service/expenses/claims/" + claimId)
                        .header("Authorization", "Bearer " + empBToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString()))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/hr/self-service/expenses/claims/" + claimId + "/submit")
                        .header("Authorization", "Bearer " + empBToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString()))
                .andExpect(status().isNotFound());

        // Concurrent submission of same claim -> exactly 1 succeeds, 1 rejected
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch latch = new CountDownLatch(1);
        Future<Boolean> f1 = pool.submit(() -> {
            latch.await();
            try {
                claimService.submitClaim(org.getId(), claimId, empUserA.getId(), empUserA.getEmail());
                return true;
            } catch (Exception ex) {
                return false;
            }
        });
        Future<Boolean> f2 = pool.submit(() -> {
            latch.await();
            try {
                claimService.submitClaim(org.getId(), claimId, empUserA.getId(), empUserA.getEmail());
                return true;
            } catch (Exception ex) {
                return false;
            }
        });
        latch.countDown();
        int successes = (f1.get() ? 1 : 0) + (f2.get() ? 1 : 0);
        pool.shutdown();
        assertEquals(1, successes);

        // Modification after submission must be rejected
        mockMvc.perform(put("/api/hr/self-service/expenses/claims/" + claimId)
                        .header("Authorization", "Bearer " + empAToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"claimDate\":\"2026-05-10\",\"lines\":[{\"expenseCategoryId\":\"" + catId + "\",\"expenseDate\":\"2026-05-08\",\"amount\":100}]}"))
                .andExpect(status().isBadRequest());

        // OWNER can view claim in organization register
        mockMvc.perform(get("/api/hr/expenses/claims")
                        .header("Authorization", "Bearer " + ownerToken)
                        .header("X-Org-Id", org.getId().toString())
                        .param("organizationId", org.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].status").value("SUBMITTED"));
    }
}
