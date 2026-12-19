package com.virtualca.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualca.config.SecurityConfig;
import com.virtualca.dto.accounting.*;
import com.virtualca.exception.GlobalExceptionHandler;
import com.virtualca.model.accounting.*;
import com.virtualca.security.JwtTokenProvider;
import com.virtualca.security.OrganizationSecurityEvaluator;
import com.virtualca.service.accounting.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AccountingController.class)
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class AccountingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ChartOfAccountService coaService;

    @MockBean
    private AccountingPeriodService periodService;

    @MockBean
    private FinancialYearClosingService fyClosingService;

    @MockBean
    private DoubleEntryAccountingEngine accountingEngine;

    @MockBean
    private VoucherService voucherService;

    @MockBean
    private FinancialReportService reportService;

    @MockBean
    private CustomerSupplierService customerSupplierService;

    @MockBean
    private IndustryTemplateService templateService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean(name = "orgSecurity")
    private OrganizationSecurityEvaluator orgSecurity;

    private final UUID testUserId = UUID.randomUUID();
    private final UUID testOrgId = UUID.randomUUID();
    private final String validToken = "valid.jwt.token";

    @BeforeEach
    void setUp() {
        when(jwtTokenProvider.validateToken(validToken)).thenReturn(true);
        when(jwtTokenProvider.getUserIdFromToken(validToken)).thenReturn(testUserId);
        when(jwtTokenProvider.getEmailFromToken(validToken)).thenReturn("user@virtualca.com");

        when(orgSecurity.hasAccess(any(), eq(testOrgId), any())).thenReturn(true);
        when(orgSecurity.hasRole(any(), eq(testOrgId), any(), any())).thenReturn(true);
        when(orgSecurity.hasRole(any(), eq(testOrgId), any(), eq("OWNER"), eq("ADMIN"))).thenReturn(true);
    }

    @Test
    void getSupportedIndustries_returnsList() throws Exception {
        when(templateService.getAvailableIndustries()).thenReturn(List.of("Retail and E-commerce", "Manufacturing"));

        mockMvc.perform(get("/api/accounting/templates/industries")
                        .header("Authorization", "Bearer " + validToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value("Retail and E-commerce"))
                .andExpect(jsonPath("$[1]").value("Manufacturing"));
    }

    @Test
    void getAllTemplates_returnsTemplateList() throws Exception {
        TemplateSummaryDto t1 = new TemplateSummaryDto("retail-ecommerce", "Retail and E-commerce", "Retail shop template", 20);
        TemplateSummaryDto t2 = new TemplateSummaryDto("manufacturing", "Manufacturing", "Factory template", 22);
        when(templateService.getAllTemplates()).thenReturn(List.of(t1, t2));

        mockMvc.perform(get("/api/accounting/templates")
                        .header("Authorization", "Bearer " + validToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("retail-ecommerce"))
                .andExpect(jsonPath("$[0].accountCount").value(20))
                .andExpect(jsonPath("$[1].id").value("manufacturing"));
    }

    @Test
    void applyTemplate_returnsSuccessResult() throws Exception {
        ApplyTemplateResult res = new ApplyTemplateResult("retail-ecommerce", "Retail and E-commerce", 18, 2, 20, "Template applied");
        when(coaService.applyTemplate(eq(testOrgId), eq("retail-ecommerce"), any(), any())).thenReturn(res);

        mockMvc.perform(post("/api/accounting/templates/retail-ecommerce/apply")
                        .param("organizationId", testOrgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", testOrgId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.templateId").value("retail-ecommerce"))
                .andExpect(jsonPath("$.accountsAdded").value(18))
                .andExpect(jsonPath("$.accountsSkipped").value(2));
    }

    @Test
    void getAccounts_returnsAccountList() throws Exception {
        ChartOfAccountResponse account = new ChartOfAccountResponse();
        account.setId(UUID.randomUUID());
        account.setAccountCode("1001");
        account.setAccountName("Cash on Hand");
        account.setAccountType(AccountType.ASSET);
        account.setNormalBalance(NormalBalance.DEBIT);
        account.setCurrentBalance(new BigDecimal("5000.0000"));
        account.setActive(true);

        when(coaService.getAccounts(testOrgId)).thenReturn(List.of(account));

        mockMvc.perform(get("/api/accounting/accounts")
                        .param("organizationId", testOrgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", testOrgId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].accountCode").value("1001"))
                .andExpect(jsonPath("$[0].accountName").value("Cash on Hand"))
                .andExpect(jsonPath("$[0].accountType").value("ASSET"));
    }

    @Test
    void getDashboardSummary_returnsMetrics() throws Exception {
        AccountingDashboardSummary summary = new AccountingDashboardSummary();
        summary.setTotalIncome(new BigDecimal("50000.0000"));
        summary.setTotalExpenses(new BigDecimal("30000.0000"));
        summary.setNetProfitOrLoss(new BigDecimal("20000.0000"));
        summary.setCashAndBankBalance(new BigDecimal("15000.0000"));
        summary.setAccountsReceivable(new BigDecimal("8000.0000"));
        summary.setAccountsPayable(new BigDecimal("3000.0000"));
        summary.setTrialBalanceBalanced(true);
        summary.setTotalAccountsCount(25);
        summary.setPostedEntriesCount(42);

        when(reportService.getDashboardSummary(testOrgId)).thenReturn(summary);

        mockMvc.perform(get("/api/accounting/dashboard")
                        .param("organizationId", testOrgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", testOrgId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.netProfitOrLoss").value(20000.0))
                .andExpect(jsonPath("$.cashAndBankBalance").value(15000.0))
                .andExpect(jsonPath("$.trialBalanceBalanced").value(true));
    }

    @Test
    void getTrialBalance_returnsReport() throws Exception {
        TrialBalanceResponse tb = new TrialBalanceResponse();
        tb.setAsOfDate(LocalDate.now());
        tb.setTotalDebit(new BigDecimal("100000.0000"));
        tb.setTotalCredit(new BigDecimal("100000.0000"));
        tb.setBalanced(true);

        when(reportService.getTrialBalance(eq(testOrgId), any())).thenReturn(tb);

        mockMvc.perform(get("/api/accounting/reports/trial-balance")
                        .param("organizationId", testOrgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", testOrgId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balanced").value(true))
                .andExpect(jsonPath("$.totalDebit").value(100000.0));
    }

    @Test
    void validateJournalEntry_returnsValidationResult() throws Exception {
        UUID entryId = UUID.randomUUID();
        JournalValidationResult result = new JournalValidationResult(
                true, true, new BigDecimal("1500.0000"), new BigDecimal("1500.0000"),
                BigDecimal.ZERO, List.of(), List.of()
        );
        when(accountingEngine.validateDraft(testOrgId, entryId)).thenReturn(result);

        mockMvc.perform(post("/api/accounting/journal-entries/" + entryId + "/validate")
                        .param("organizationId", testOrgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", testOrgId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.balanced").value(true))
                .andExpect(jsonPath("$.totalDebit").value(1500.0))
                .andExpect(jsonPath("$.difference").value(0.0));
    }

    @Test
    void validateJournalEntryRequest_returnsValidationResult() throws Exception {
        JournalValidationResult result = new JournalValidationResult(
                false, false, new BigDecimal("1000.0000"), new BigDecimal("900.0000"),
                new BigDecimal("100.0000"), List.of("Entry is unbalanced"), List.of()
        );
        when(accountingEngine.validateRequest(eq(testOrgId), any(JournalEntryRequest.class))).thenReturn(result);

        JournalEntryRequest req = new JournalEntryRequest();
        req.setEntryDate(LocalDate.now());
        JournalEntryLineRequest l1 = new JournalEntryLineRequest();
        l1.setAccountId(UUID.randomUUID());
        l1.setDebitAmount(new BigDecimal("1000.00"));
        JournalEntryLineRequest l2 = new JournalEntryLineRequest();
        l2.setAccountId(UUID.randomUUID());
        l2.setCreditAmount(new BigDecimal("900.00"));
        req.setLines(List.of(l1, l2));

        mockMvc.perform(post("/api/accounting/journal-entries/validate")
                        .param("organizationId", testOrgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", testOrgId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.balanced").value(false))
                .andExpect(jsonPath("$.difference").value(100.0));
    }

    @Test
    void createJournalEntry_memberCreatesDraft_succeeds() throws Exception {
        JournalEntryResponse response = new JournalEntryResponse();
        response.setId(UUID.randomUUID());
        response.setEntryNumber("JE-2026-000001");
        response.setStatus(JournalEntryStatus.DRAFT);
        response.setTotalDebit(new BigDecimal("500.0000"));
        response.setTotalCredit(new BigDecimal("500.0000"));

        when(accountingEngine.createJournalEntry(eq(testOrgId), any(), any(), any())).thenReturn(response);

        JournalEntryRequest req = new JournalEntryRequest();
        req.setEntryDate(LocalDate.now());
        req.setAutoPost(false); // Draft
        JournalEntryLineRequest l1 = new JournalEntryLineRequest();
        l1.setAccountId(UUID.randomUUID());
        l1.setDebitAmount(new BigDecimal("500.00"));
        JournalEntryLineRequest l2 = new JournalEntryLineRequest();
        l2.setAccountId(UUID.randomUUID());
        l2.setCreditAmount(new BigDecimal("500.00"));
        req.setLines(List.of(l1, l2));

        mockMvc.perform(post("/api/accounting/journal-entries")
                        .param("organizationId", testOrgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", testOrgId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.entryNumber").value("JE-2026-000001"));
    }

    @Test
    void postJournalEntry_ownerPosts_succeeds() throws Exception {
        UUID entryId = UUID.randomUUID();
        JournalEntryResponse response = new JournalEntryResponse();
        response.setId(entryId);
        response.setEntryNumber("JE-2026-000001");
        response.setStatus(JournalEntryStatus.POSTED);
        response.setTotalDebit(new BigDecimal("500.0000"));
        response.setTotalCredit(new BigDecimal("500.0000"));

        when(accountingEngine.postJournalEntry(eq(testOrgId), eq(entryId), any(), any())).thenReturn(response);

        mockMvc.perform(post("/api/accounting/journal-entries/" + entryId + "/post")
                        .param("organizationId", testOrgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", testOrgId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("POSTED"));
    }

    @Test
    void reverseJournalEntry_ownerReverses_succeeds() throws Exception {
        UUID entryId = UUID.randomUUID();
        JournalEntryResponse response = new JournalEntryResponse();
        response.setId(UUID.randomUUID());
        response.setEntryNumber("JE-2026-000002");
        response.setStatus(JournalEntryStatus.POSTED);
        response.setReversalOfEntryId(entryId);

        when(accountingEngine.reverseJournalEntry(eq(testOrgId), eq(entryId), any(), any(), any())).thenReturn(response);

        mockMvc.perform(post("/api/accounting/journal-entries/" + entryId + "/reverse")
                        .param("organizationId", testOrgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", testOrgId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Correction\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reversalOfEntryId").value(entryId.toString()));
    }

    @Test
    void getVouchers_returnsList() throws Exception {
        VoucherResponse v1 = new VoucherResponse();
        v1.setId(UUID.randomUUID());
        v1.setVoucherNumber("PV-2026-000001");
        v1.setVoucherType(VoucherType.PAYMENT);
        v1.setVoucherDate(LocalDate.now());
        v1.setAmount(new BigDecimal("1500.0000"));
        v1.setStatus("POSTED");

        when(voucherService.getVouchers(eq(testOrgId), any(), any(), any(), any(), any())).thenReturn(List.of(v1));

        mockMvc.perform(get("/api/accounting/vouchers")
                        .param("organizationId", testOrgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", testOrgId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].voucherNumber").value("PV-2026-000001"))
                .andExpect(jsonPath("$[0].voucherType").value("PAYMENT"));
    }

    @Test
    void createVoucher_memberCreatesDraft_succeeds() throws Exception {
        VoucherResponse resp = new VoucherResponse();
        resp.setId(UUID.randomUUID());
        resp.setVoucherNumber("PV-2026-000002");
        resp.setVoucherType(VoucherType.PAYMENT);
        resp.setStatus("DRAFT");
        resp.setAmount(new BigDecimal("2000.0000"));

        when(voucherService.createVoucher(eq(testOrgId), any(), any(), any())).thenReturn(resp);

        VoucherRequest req = new VoucherRequest();
        req.setVoucherType(VoucherType.PAYMENT);
        req.setVoucherDate(LocalDate.now());
        req.setAutoPost(false);
        VoucherLineRequest l1 = new VoucherLineRequest(UUID.randomUUID(), new BigDecimal("2000.00"), BigDecimal.ZERO, "Rent");
        VoucherLineRequest l2 = new VoucherLineRequest(UUID.randomUUID(), BigDecimal.ZERO, new BigDecimal("2000.00"), "Cash");
        req.setLines(List.of(l1, l2));

        mockMvc.perform(post("/api/accounting/vouchers")
                        .param("organizationId", testOrgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", testOrgId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.voucherNumber").value("PV-2026-000002"))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void validateVoucher_returnsValidationResult() throws Exception {
        UUID voucherId = UUID.randomUUID();
        VoucherValidationResult result = new VoucherValidationResult(
                true, true, new BigDecimal("2000.0000"), new BigDecimal("2000.0000"),
                BigDecimal.ZERO, List.of(), List.of()
        );
        when(voucherService.validateDraft(testOrgId, voucherId)).thenReturn(result);

        mockMvc.perform(post("/api/accounting/vouchers/" + voucherId + "/validate")
                        .param("organizationId", testOrgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", testOrgId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.balanced").value(true));
    }

    @Test
    void postVoucher_ownerPosts_succeeds() throws Exception {
        UUID voucherId = UUID.randomUUID();
        VoucherResponse resp = new VoucherResponse();
        resp.setId(voucherId);
        resp.setVoucherNumber("PV-2026-000001");
        resp.setStatus("POSTED");

        when(voucherService.postVoucher(eq(testOrgId), eq(voucherId), any(), any())).thenReturn(resp);

        mockMvc.perform(post("/api/accounting/vouchers/" + voucherId + "/post")
                        .param("organizationId", testOrgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", testOrgId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("POSTED"));
    }

    @Test
    void reverseVoucher_ownerReverses_succeeds() throws Exception {
        UUID voucherId = UUID.randomUUID();
        VoucherResponse resp = new VoucherResponse();
        resp.setId(UUID.randomUUID());
        resp.setVoucherNumber("PV-2026-000003");
        resp.setStatus("POSTED");
        resp.setReversalOfVoucherId(voucherId);

        when(voucherService.reverseVoucher(eq(testOrgId), eq(voucherId), any(), any(), any())).thenReturn(resp);

        mockMvc.perform(post("/api/accounting/vouchers/" + voucherId + "/reverse")
                        .param("organizationId", testOrgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", testOrgId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Cancel transaction\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reversalOfVoucherId").value(voucherId.toString()));
    }

    @Test
    void createCustomer_crossOrgDeniedWith403() throws Exception {
        UUID otherOrgId = UUID.randomUUID();
        when(orgSecurity.hasRole(any(), eq(otherOrgId), any(), eq("OWNER"), eq("ADMIN"))).thenReturn(false);

        CustomerRequest req = new CustomerRequest();
        req.setName("Unauthorized Customer");

        mockMvc.perform(post("/api/accounting/customers")
                        .param("organizationId", otherOrgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", otherOrgId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    void createCustomer_memberRoleRejectedWith403() throws Exception {
        when(orgSecurity.hasRole(any(), eq(testOrgId), any(), eq("OWNER"), eq("ADMIN"))).thenReturn(false);

        CustomerRequest req = new CustomerRequest();
        req.setName("Member Attempt");

        mockMvc.perform(post("/api/accounting/customers")
                        .param("organizationId", testOrgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", testOrgId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());
    }

    @Test
    void getCustomersAndSuppliers_returns200() throws Exception {
        CustomerResponse cust = new CustomerResponse();
        cust.setId(UUID.randomUUID());
        cust.setCustomerCode("CUST-0001");
        cust.setName("Acme Retail");
        cust.setCompanyName("Acme Pvt Ltd");
        cust.setOpeningBalance(new BigDecimal("500.00"));
        when(customerSupplierService.getCustomers(testOrgId)).thenReturn(List.of(cust));

        mockMvc.perform(get("/api/accounting/customers")
                        .param("organizationId", testOrgId.toString())
                        .header("Authorization", "Bearer " + validToken)
                        .header("X-Org-Id", testOrgId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].customerCode").value("CUST-0001"))
                .andExpect(jsonPath("$[0].companyName").value("Acme Pvt Ltd"));
    }
}
