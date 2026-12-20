package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.*;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.OrganizationRepository;
import com.virtualca.repository.accounting.*;
import com.virtualca.service.AuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AccountingEngineTest {

    private ChartOfAccountRepository coaRepository;
    private JournalEntryRepository journalRepository;
    private JournalEntryLineRepository journalLineRepository;
    private JournalSequenceRepository sequenceRepository;
    private AccountingVoucherRepository voucherRepository;
    private AccountingVoucherLineRepository voucherLineRepository;
    private VoucherSequenceRepository voucherSequenceRepository;
    private FinancialYearRepository financialYearRepository;
    private AccountingPeriodRepository periodRepository;
    private CustomerRepository customerRepository;
    private SupplierRepository supplierRepository;
    private OrganizationRepository organizationRepository;
    private AuditLogService auditLogService;

    private IndustryTemplateService templateService;
    private ChartOfAccountService coaService;
    private AccountingPeriodService periodService;
    private DoubleEntryAccountingEngine accountingEngine;
    private VoucherService voucherService;
    private FinancialReportService reportService;

    private final UUID orgId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final String userEmail = "test@virtualca.com";

    @BeforeEach
    void setUp() {
        coaRepository = Mockito.mock(ChartOfAccountRepository.class);
        journalRepository = Mockito.mock(JournalEntryRepository.class);
        journalLineRepository = Mockito.mock(JournalEntryLineRepository.class);
        sequenceRepository = Mockito.mock(JournalSequenceRepository.class);
        voucherRepository = Mockito.mock(AccountingVoucherRepository.class);
        voucherLineRepository = Mockito.mock(AccountingVoucherLineRepository.class);
        voucherSequenceRepository = Mockito.mock(VoucherSequenceRepository.class);
        financialYearRepository = Mockito.mock(FinancialYearRepository.class);
        periodRepository = Mockito.mock(AccountingPeriodRepository.class);
        customerRepository = Mockito.mock(CustomerRepository.class);
        supplierRepository = Mockito.mock(SupplierRepository.class);
        organizationRepository = Mockito.mock(OrganizationRepository.class);
        auditLogService = Mockito.mock(AuditLogService.class);
        periodService = Mockito.mock(AccountingPeriodService.class);

        templateService = new IndustryTemplateService();
        coaService = new ChartOfAccountService(coaRepository, templateService, auditLogService);
        accountingEngine = new DoubleEntryAccountingEngine(journalRepository, journalLineRepository, coaRepository, sequenceRepository, periodService, auditLogService);
        voucherService = new VoucherService(voucherRepository, voucherLineRepository, coaRepository, voucherSequenceRepository, accountingEngine, periodService, journalRepository, auditLogService);
        reportService = new FinancialReportService(coaRepository, journalRepository, journalLineRepository, organizationRepository, accountingEngine);
    }

    // 1. Industry Templates
    @Test
    void industryTemplates_containsAll16Industries() {
        List<String> industries = templateService.getAvailableIndustries();
        assertTrue(industries.size() >= 16);
        assertTrue(industries.contains("Retail and E-commerce"));
        assertTrue(industries.contains("Manufacturing"));
        assertTrue(industries.contains("Healthcare and Clinics"));
        assertTrue(industries.contains("IT and Software Companies"));
        assertTrue(industries.contains("Consulting and Professional Services"));

        List<IndustryTemplateService.AccountDef> retailAccounts = templateService.getTemplateAccounts("Retail and E-commerce");
        assertFalse(retailAccounts.isEmpty());
        // Verify 5 main classifications present
        boolean hasAsset = retailAccounts.stream().anyMatch(a -> a.type() == AccountType.ASSET);
        boolean hasLiability = retailAccounts.stream().anyMatch(a -> a.type() == AccountType.LIABILITY);
        boolean hasEquity = retailAccounts.stream().anyMatch(a -> a.type() == AccountType.EQUITY);
        boolean hasRevenue = retailAccounts.stream().anyMatch(a -> a.type() == AccountType.REVENUE);
        boolean hasExpense = retailAccounts.stream().anyMatch(a -> a.type() == AccountType.EXPENSE);
        assertTrue(hasAsset && hasLiability && hasEquity && hasRevenue && hasExpense);
    }

    // 2. Chart of Accounts Management
    @Test
    void createAccount_duplicateCode_throwsException() {
        when(coaRepository.existsByOrganizationIdAndAccountCode(orgId, "1001")).thenReturn(true);

        ChartOfAccountRequest req = new ChartOfAccountRequest();
        req.setAccountCode("1001");
        req.setAccountName("Cash");
        req.setAccountType(AccountType.ASSET);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                coaService.createAccount(orgId, req, userId, userEmail)
        );
        assertTrue(ex.getMessage().contains("already exists"));
    }

    @Test
    void deleteAccount_referencedByTransactions_throwsException() {
        UUID accountId = UUID.randomUUID();
        ChartOfAccount account = ChartOfAccount.builder().id(accountId).organizationId(orgId).accountCode("1001").build();
        when(coaRepository.findById(accountId)).thenReturn(Optional.of(account));
        when(coaRepository.countJournalLinesUsingAccount(accountId)).thenReturn(3L);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                coaService.deleteAccount(orgId, accountId, userId, userEmail)
        );
        assertTrue(ex.getMessage().contains("Cannot delete account containing posted transactions"));
    }

    // 3. Double-Entry Accounting Engine: Balancing & Immutability
    @Test
    void postJournalEntry_unbalanced_throwsException() {
        JournalEntryRequest req = new JournalEntryRequest();
        req.setEntryDate(LocalDate.now());
        req.setDescription("Unbalanced test entry");
        req.setAutoPost(true);

        UUID a1 = UUID.randomUUID();
        UUID a2 = UUID.randomUUID();
        ChartOfAccount acc1 = ChartOfAccount.builder().id(a1).organizationId(orgId).build();
        ChartOfAccount acc2 = ChartOfAccount.builder().id(a2).organizationId(orgId).build();
        when(coaRepository.findAllById(any())).thenReturn(List.of(acc1, acc2));

        JournalEntryLineRequest line1 = new JournalEntryLineRequest();
        line1.setAccountId(a1);
        line1.setDebitAmount(new BigDecimal("1000.00"));
        line1.setCreditAmount(BigDecimal.ZERO);

        JournalEntryLineRequest line2 = new JournalEntryLineRequest();
        line2.setAccountId(a2);
        line2.setDebitAmount(BigDecimal.ZERO);
        line2.setCreditAmount(new BigDecimal("950.00")); // Mismatch!

        req.setLines(List.of(line1, line2));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                accountingEngine.createJournalEntry(orgId, req, userId, userEmail)
        );
        assertTrue(ex.getMessage().contains("Double-entry validation failed: Total Debits"));
    }

    @Test
    void postJournalEntry_balanced_updatesBalancesAndSaves() {
        UUID cashId = UUID.randomUUID();
        UUID salesId = UUID.randomUUID();

        ChartOfAccount cash = ChartOfAccount.builder()
                .id(cashId)
                .organizationId(orgId)
                .accountCode("1001")
                .accountName("Cash")
                .accountType(AccountType.ASSET)
                .normalBalance(NormalBalance.DEBIT)
                .currentBalance(new BigDecimal("5000.0000"))
                .isActive(true)
                .build();

        ChartOfAccount sales = ChartOfAccount.builder()
                .id(salesId)
                .organizationId(orgId)
                .accountCode("4001")
                .accountName("Sales Revenue")
                .accountType(AccountType.REVENUE)
                .normalBalance(NormalBalance.CREDIT)
                .currentBalance(new BigDecimal("20000.0000"))
                .isActive(true)
                .build();

        when(coaRepository.findAllById(any())).thenReturn(List.of(cash, sales));
        when(journalRepository.save(any(JournalEntry.class))).thenAnswer(i -> {
            JournalEntry je = i.getArgument(0);
            je.setId(UUID.randomUUID());
            return je;
        });

        JournalEntryRequest req = new JournalEntryRequest();
        req.setEntryDate(LocalDate.now());
        req.setDescription("Cash sale of merchandise");
        req.setAutoPost(true);

        JournalEntryLineRequest line1 = new JournalEntryLineRequest();
        line1.setAccountId(cashId);
        line1.setDebitAmount(new BigDecimal("1500.00"));
        line1.setCreditAmount(BigDecimal.ZERO);

        JournalEntryLineRequest line2 = new JournalEntryLineRequest();
        line2.setAccountId(salesId);
        line2.setDebitAmount(BigDecimal.ZERO);
        line2.setCreditAmount(new BigDecimal("1500.00"));

        req.setLines(List.of(line1, line2));

        JournalEntryResponse response = accountingEngine.createJournalEntry(orgId, req, userId, userEmail);

        assertNotNull(response);
        assertEquals(JournalEntryStatus.POSTED, response.getStatus());
        assertEquals(new BigDecimal("1500.0000"), response.getTotalDebit());
        assertEquals(new BigDecimal("1500.0000"), response.getTotalCredit());

        // Normal balance DEBIT: balance increases by debit (5000 + 1500 = 6500)
        assertEquals(new BigDecimal("6500.0000"), cash.getCurrentBalance());
        // Normal balance CREDIT: balance increases by credit (20000 + 1500 = 21500)
        assertEquals(new BigDecimal("21500.0000"), sales.getCurrentBalance());
    }

    @Test
    void reverseJournalEntry_atomicReversalSucceeds() {
        UUID entryId = UUID.randomUUID();
        UUID cashId = UUID.randomUUID();
        UUID rentId = UUID.randomUUID();

        ChartOfAccount cash = ChartOfAccount.builder()
                .id(cashId)
                .organizationId(orgId)
                .accountType(AccountType.ASSET)
                .normalBalance(NormalBalance.DEBIT)
                .currentBalance(new BigDecimal("8000.0000"))
                .isActive(true)
                .build();

        ChartOfAccount rent = ChartOfAccount.builder()
                .id(rentId)
                .organizationId(orgId)
                .accountType(AccountType.EXPENSE)
                .normalBalance(NormalBalance.DEBIT)
                .currentBalance(new BigDecimal("2000.0000"))
                .isActive(true)
                .build();

        JournalEntry original = new JournalEntry();
        original.setId(entryId);
        original.setOrganizationId(orgId);
        original.setEntryNumber("JE-0001");
        original.setEntryDate(LocalDate.now());
        original.setStatus(JournalEntryStatus.POSTED);
        original.setTotalDebit(new BigDecimal("2000.0000"));
        original.setTotalCredit(new BigDecimal("2000.0000"));

        JournalEntryLine l1 = new JournalEntryLine();
        l1.setAccountId(rentId);
        l1.setDebitAmount(new BigDecimal("2000.0000"));
        l1.setCreditAmount(BigDecimal.ZERO);
        original.addLine(l1);

        JournalEntryLine l2 = new JournalEntryLine();
        l2.setAccountId(cashId);
        l2.setDebitAmount(BigDecimal.ZERO);
        l2.setCreditAmount(new BigDecimal("2000.0000"));
        original.addLine(l2);

        when(journalRepository.findByIdAndOrganizationIdForUpdate(entryId, orgId)).thenReturn(Optional.of(original));
        when(journalLineRepository.findByJournalEntryIdOrderByLineNumberAsc(entryId)).thenReturn(List.of(l1, l2));
        when(coaRepository.findAllById(any())).thenReturn(List.of(cash, rent));
        when(journalRepository.save(any(JournalEntry.class))).thenAnswer(i -> {
            JournalEntry je = i.getArgument(0);
            if (je.getId() == null) je.setId(UUID.randomUUID());
            return je;
        });

        JournalEntryResponse reversal = accountingEngine.reverseJournalEntry(orgId, entryId, "Payment entered in error", userId, userEmail);

        assertEquals(JournalEntryStatus.REVERSED, original.getStatus());
        assertEquals(JournalEntryStatus.POSTED, reversal.getStatus());
        assertTrue(reversal.getDescription().contains("Reversal of JE-0001"));

        // Cash was credited 2000 originally; reversal debited 2000 => balance restored (8000 + 2000 = 10000)
        assertEquals(new BigDecimal("10000.0000"), cash.getCurrentBalance());
        // Rent was debited 2000 originally; reversal credited 2000 => expense restored (2000 - 2000 = 0)
        assertEquals(new BigDecimal("0.0000"), rent.getCurrentBalance());
    }

    // 4. Closed Period Posting Lock
    @Test
    void postJournalEntry_closedPeriod_throwsException() {
        LocalDate closedDate = LocalDate.of(2026, 4, 15);
        doThrow(new IllegalArgumentException("Cannot post entry: Accounting period for date 2026-04-15 is CLOSED"))
                .when(periodService).validatePeriodIsOpenForDate(eq(orgId), eq(closedDate));

        JournalEntryRequest req = new JournalEntryRequest();
        req.setEntryDate(closedDate);
        req.setDescription("Posting in closed period");

        JournalEntryLineRequest l1 = new JournalEntryLineRequest();
        l1.setAccountId(UUID.randomUUID());
        l1.setDebitAmount(new BigDecimal("100.00"));
        l1.setCreditAmount(BigDecimal.ZERO);

        JournalEntryLineRequest l2 = new JournalEntryLineRequest();
        l2.setAccountId(UUID.randomUUID());
        l2.setDebitAmount(BigDecimal.ZERO);
        l2.setCreditAmount(new BigDecimal("100.00"));
        req.setLines(List.of(l1, l2));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                accountingEngine.createJournalEntry(orgId, req, userId, userEmail)
        );
        assertTrue(ex.getMessage().contains("CLOSED"));
    }

    @Test
    void validateRequest_validBalancedEntry_returnsValidResult() {
        UUID a1 = UUID.randomUUID();
        UUID a2 = UUID.randomUUID();

        ChartOfAccount acc1 = ChartOfAccount.builder().id(a1).organizationId(orgId).accountCode("101").isActive(true).build();
        ChartOfAccount acc2 = ChartOfAccount.builder().id(a2).organizationId(orgId).accountCode("201").isActive(true).build();
        when(coaRepository.findAllById(any())).thenReturn(List.of(acc1, acc2));

        JournalEntryRequest req = new JournalEntryRequest();
        req.setEntryDate(LocalDate.now());

        JournalEntryLineRequest l1 = new JournalEntryLineRequest();
        l1.setAccountId(a1);
        l1.setDebitAmount(new BigDecimal("500.00"));
        l1.setCreditAmount(BigDecimal.ZERO);

        JournalEntryLineRequest l2 = new JournalEntryLineRequest();
        l2.setAccountId(a2);
        l2.setDebitAmount(BigDecimal.ZERO);
        l2.setCreditAmount(new BigDecimal("500.00"));

        req.setLines(List.of(l1, l2));

        JournalValidationResult result = accountingEngine.validateRequest(orgId, req);
        assertTrue(result.isValid());
        assertTrue(result.isBalanced());
        assertEquals(0, result.getErrors().size());
        assertEquals(new BigDecimal("500.0000"), result.getTotalDebit());
        assertEquals(new BigDecimal("500.0000"), result.getTotalCredit());
        assertEquals(new BigDecimal("0.0000"), result.getDifference());
    }

    @Test
    void validateRequest_unbalancedEntry_returnsError() {
        UUID a1 = UUID.randomUUID();
        UUID a2 = UUID.randomUUID();

        ChartOfAccount acc1 = ChartOfAccount.builder().id(a1).organizationId(orgId).accountCode("101").isActive(true).build();
        ChartOfAccount acc2 = ChartOfAccount.builder().id(a2).organizationId(orgId).accountCode("201").isActive(true).build();
        when(coaRepository.findAllById(any())).thenReturn(List.of(acc1, acc2));

        JournalEntryRequest req = new JournalEntryRequest();
        req.setEntryDate(LocalDate.now());

        JournalEntryLineRequest l1 = new JournalEntryLineRequest();
        l1.setAccountId(a1);
        l1.setDebitAmount(new BigDecimal("500.00"));
        l1.setCreditAmount(BigDecimal.ZERO);

        JournalEntryLineRequest l2 = new JournalEntryLineRequest();
        l2.setAccountId(a2);
        l2.setDebitAmount(BigDecimal.ZERO);
        l2.setCreditAmount(new BigDecimal("400.00"));

        req.setLines(List.of(l1, l2));

        JournalValidationResult result = accountingEngine.validateRequest(orgId, req);
        assertFalse(result.isValid());
        assertFalse(result.isBalanced());
        assertFalse(result.getErrors().isEmpty());
        assertEquals(new BigDecimal("100.0000"), result.getDifference());
    }

    @Test
    void validateRequest_inactiveAccount_returnsError() {
        UUID a1 = UUID.randomUUID();
        UUID a2 = UUID.randomUUID();

        ChartOfAccount acc1 = ChartOfAccount.builder().id(a1).organizationId(orgId).accountCode("101").isActive(false).build();
        ChartOfAccount acc2 = ChartOfAccount.builder().id(a2).organizationId(orgId).accountCode("201").isActive(true).build();
        when(coaRepository.findAllById(any())).thenReturn(List.of(acc1, acc2));

        JournalEntryRequest req = new JournalEntryRequest();
        req.setEntryDate(LocalDate.now());

        JournalEntryLineRequest l1 = new JournalEntryLineRequest();
        l1.setAccountId(a1);
        l1.setDebitAmount(new BigDecimal("500.00"));
        l1.setCreditAmount(BigDecimal.ZERO);

        JournalEntryLineRequest l2 = new JournalEntryLineRequest();
        l2.setAccountId(a2);
        l2.setDebitAmount(BigDecimal.ZERO);
        l2.setCreditAmount(new BigDecimal("500.00"));

        req.setLines(List.of(l1, l2));

        JournalValidationResult result = accountingEngine.validateRequest(orgId, req);
        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("inactive")));
    }

    @Test
    void validateRequest_crossTenantAccount_returnsError() {
        UUID a1 = UUID.randomUUID();
        UUID a2 = UUID.randomUUID();
        UUID otherOrg = UUID.randomUUID();

        ChartOfAccount acc1 = ChartOfAccount.builder().id(a1).organizationId(otherOrg).accountCode("101").isActive(true).build();
        ChartOfAccount acc2 = ChartOfAccount.builder().id(a2).organizationId(orgId).accountCode("201").isActive(true).build();
        when(coaRepository.findAllById(any())).thenReturn(List.of(acc1, acc2));

        JournalEntryRequest req = new JournalEntryRequest();
        req.setEntryDate(LocalDate.now());

        JournalEntryLineRequest l1 = new JournalEntryLineRequest();
        l1.setAccountId(a1);
        l1.setDebitAmount(new BigDecimal("500.00"));
        l1.setCreditAmount(BigDecimal.ZERO);

        JournalEntryLineRequest l2 = new JournalEntryLineRequest();
        l2.setAccountId(a2);
        l2.setDebitAmount(BigDecimal.ZERO);
        l2.setCreditAmount(new BigDecimal("500.00"));

        req.setLines(List.of(l1, l2));

        JournalValidationResult result = accountingEngine.validateRequest(orgId, req);
        assertFalse(result.isValid());
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("Cross-tenant")));
    }

    @Test
    void journalLifecycle_draftCreationEditAndImmutablePosted() {
        UUID a1 = UUID.randomUUID();
        UUID a2 = UUID.randomUUID();

        ChartOfAccount acc1 = ChartOfAccount.builder().id(a1).organizationId(orgId).accountCode("101").normalBalance(NormalBalance.DEBIT).currentBalance(BigDecimal.ZERO).isActive(true).build();
        ChartOfAccount acc2 = ChartOfAccount.builder().id(a2).organizationId(orgId).accountCode("201").normalBalance(NormalBalance.CREDIT).currentBalance(BigDecimal.ZERO).isActive(true).build();
        when(coaRepository.findAllById(any())).thenReturn(List.of(acc1, acc2));
        when(sequenceRepository.getNextSequenceNumber(eq(orgId), anyInt())).thenReturn(1L);

        JournalEntry savedDraft = new JournalEntry();
        savedDraft.setId(UUID.randomUUID());
        savedDraft.setOrganizationId(orgId);
        savedDraft.setEntryNumber("JE-2026-000001");
        savedDraft.setEntryDate(LocalDate.now());
        savedDraft.setStatus(JournalEntryStatus.DRAFT);
        savedDraft.setTotalDebit(new BigDecimal("1000.0000"));
        savedDraft.setTotalCredit(new BigDecimal("1000.0000"));

        when(journalRepository.save(any(JournalEntry.class))).thenReturn(savedDraft);
        when(journalRepository.findById(savedDraft.getId())).thenReturn(Optional.of(savedDraft));

        // 1. Create draft
        JournalEntryRequest draftReq = new JournalEntryRequest();
        draftReq.setEntryDate(LocalDate.now());
        draftReq.setAutoPost(false);

        JournalEntryLineRequest l1 = new JournalEntryLineRequest();
        l1.setAccountId(a1);
        l1.setDebitAmount(new BigDecimal("1000.00"));
        l1.setCreditAmount(BigDecimal.ZERO);

        JournalEntryLineRequest l2 = new JournalEntryLineRequest();
        l2.setAccountId(a2);
        l2.setDebitAmount(BigDecimal.ZERO);
        l2.setCreditAmount(new BigDecimal("1000.00"));

        draftReq.setLines(List.of(l1, l2));

        JournalEntryResponse response = accountingEngine.createJournalEntry(orgId, draftReq, userId, userEmail);
        assertEquals(JournalEntryStatus.DRAFT, response.getStatus());

        // 2. Edit draft
        draftReq.setDescription("Updated draft");
        JournalEntryResponse updated = accountingEngine.updateDraftJournalEntry(orgId, savedDraft.getId(), draftReq, userId, userEmail);
        assertNotNull(updated);

        // 3. Mark posted and ensure it is immutable (cannot be updated or deleted)
        savedDraft.setStatus(JournalEntryStatus.POSTED);
        assertThrows(IllegalStateException.class, () ->
                accountingEngine.updateDraftJournalEntry(orgId, savedDraft.getId(), draftReq, userId, userEmail)
        );
        assertThrows(IllegalStateException.class, () ->
                accountingEngine.deleteDraftJournalEntry(orgId, savedDraft.getId(), userId, userEmail)
        );
    }

    @Test
    void reverseJournalEntry_alreadyReversed_throwsIllegalStateException() {
        UUID entryId = UUID.randomUUID();
        JournalEntry reversedEntry = new JournalEntry();
        reversedEntry.setId(entryId);
        reversedEntry.setOrganizationId(orgId);
        reversedEntry.setEntryNumber("JE-2026-000001");
        reversedEntry.setStatus(JournalEntryStatus.REVERSED);
        reversedEntry.setReversedByEntryId(UUID.randomUUID());

        when(journalRepository.findByIdAndOrganizationIdForUpdate(entryId, orgId)).thenReturn(Optional.of(reversedEntry));

        assertThrows(IllegalStateException.class, () ->
                accountingEngine.reverseJournalEntry(orgId, entryId, "Duplicate attempt", userId, userEmail)
        );
    }

    // 5. Vouchers Processing
    @Test
    void createVoucher_paymentVoucher_createsAndPostsBalancedEntry() {
        UUID bankId = UUID.randomUUID();
        UUID officeExpenseId = UUID.randomUUID();

        ChartOfAccount bank = ChartOfAccount.builder()
                .id(bankId)
                .organizationId(orgId)
                .accountName("HDFC Bank")
                .accountType(AccountType.ASSET)
                .normalBalance(NormalBalance.DEBIT)
                .currentBalance(new BigDecimal("50000.0000"))
                .isActive(true)
                .build();

        ChartOfAccount officeExp = ChartOfAccount.builder()
                .id(officeExpenseId)
                .organizationId(orgId)
                .accountName("Office Supplies")
                .accountType(AccountType.EXPENSE)
                .normalBalance(NormalBalance.DEBIT)
                .currentBalance(BigDecimal.ZERO)
                .isActive(true)
                .build();

        when(coaRepository.findById(bankId)).thenReturn(Optional.of(bank));
        when(coaRepository.findById(officeExpenseId)).thenReturn(Optional.of(officeExp));
        when(coaRepository.findAllById(any())).thenReturn(List.of(bank, officeExp));

        when(voucherRepository.save(any(AccountingVoucher.class))).thenAnswer(i -> {
            AccountingVoucher v = i.getArgument(0);
            v.setId(UUID.randomUUID());
            return v;
        });
        when(journalRepository.save(any(JournalEntry.class))).thenAnswer(i -> {
            JournalEntry je = i.getArgument(0);
            je.setId(UUID.randomUUID());
            return je;
        });

        VoucherRequest req = new VoucherRequest();
        req.setVoucherType(VoucherType.PAYMENT);
        req.setVoucherDate(LocalDate.now());
        req.setAmount(new BigDecimal("2500.00"));
        req.setPrimaryAccountId(officeExpenseId); // Expense debited
        req.setContraAccountId(bankId);          // Bank credited
        req.setNarration("Purchased office stationery");

        VoucherResponse res = voucherService.createAndPostVoucher(orgId, req, userId, userEmail);

        assertNotNull(res);
        assertEquals(VoucherType.PAYMENT, res.getVoucherType());
        assertEquals(0, new BigDecimal("2500.00").compareTo(res.getAmount()));
        assertNotNull(res.getJournalEntryId());

        // Bank balance decreased by 2500 -> 47500
        assertEquals(new BigDecimal("47500.0000"), bank.getCurrentBalance());
        // Expense balance increased by 2500 -> 2500
        assertEquals(new BigDecimal("2500.0000"), officeExp.getCurrentBalance());
    }

    // 6. Financial Reports Math Verification
    @Test
    void financialReports_trialBalanceAndBalanceSheetEquilibrium() {
        LocalDate asOfDate = LocalDate.now();

        UUID cashId = UUID.randomUUID();
        UUID invId = UUID.randomUUID();
        UUID apId = UUID.randomUUID();
        UUID eqId = UUID.randomUUID();
        UUID revId = UUID.randomUUID();
        UUID expId = UUID.randomUUID();

        ChartOfAccount cash = ChartOfAccount.builder()
                .id(cashId)
                .organizationId(orgId)
                .accountCode("1001")
                .accountName("Cash")
                .accountType(AccountType.ASSET)
                .accountSubtype("Current Asset")
                .normalBalance(NormalBalance.DEBIT)
                .openingBalance(new BigDecimal("10000.0000"))
                .currentBalance(new BigDecimal("14000.0000"))
                .isActive(true)
                .build();

        ChartOfAccount inventory = ChartOfAccount.builder()
                .id(invId)
                .organizationId(orgId)
                .accountCode("1101")
                .accountName("Inventory")
                .accountType(AccountType.ASSET)
                .accountSubtype("Current Asset")
                .normalBalance(NormalBalance.DEBIT)
                .openingBalance(new BigDecimal("15000.0000"))
                .currentBalance(new BigDecimal("15000.0000"))
                .isActive(true)
                .build();

        ChartOfAccount ap = ChartOfAccount.builder()
                .id(apId)
                .organizationId(orgId)
                .accountCode("2001")
                .accountName("Accounts Payable")
                .accountType(AccountType.LIABILITY)
                .accountSubtype("Current Liability")
                .normalBalance(NormalBalance.CREDIT)
                .openingBalance(new BigDecimal("5000.0000"))
                .currentBalance(new BigDecimal("5000.0000"))
                .isActive(true)
                .build();

        ChartOfAccount equity = ChartOfAccount.builder()
                .id(eqId)
                .organizationId(orgId)
                .accountCode("3001")
                .accountName("Owner Equity")
                .accountType(AccountType.EQUITY)
                .accountSubtype("Owner Equity")
                .normalBalance(NormalBalance.CREDIT)
                .openingBalance(new BigDecimal("20000.0000"))
                .currentBalance(new BigDecimal("20000.0000"))
                .isActive(true)
                .build();

        ChartOfAccount revenue = ChartOfAccount.builder()
                .id(revId)
                .organizationId(orgId)
                .accountCode("4001")
                .accountName("Sales")
                .accountType(AccountType.REVENUE)
                .accountSubtype("Operating Revenue")
                .normalBalance(NormalBalance.CREDIT)
                .openingBalance(BigDecimal.ZERO)
                .currentBalance(new BigDecimal("5000.0000"))
                .isActive(true)
                .build();

        ChartOfAccount expense = ChartOfAccount.builder()
                .id(expId)
                .organizationId(orgId)
                .accountCode("6001")
                .accountName("Office Rent")
                .accountType(AccountType.EXPENSE)
                .accountSubtype("Operating Expense")
                .normalBalance(NormalBalance.DEBIT)
                .openingBalance(BigDecimal.ZERO)
                .currentBalance(new BigDecimal("1000.0000"))
                .isActive(true)
                .build();

        List<ChartOfAccount> allAccounts = List.of(cash, inventory, ap, equity, revenue, expense);
        when(coaRepository.findByOrganizationIdOrderByAccountCodeAsc(orgId)).thenReturn(allAccounts);

        // Posted entries in the period:
        // Entry 1: Cash sale 5000 (Debit Cash, Credit Revenue)
        JournalEntry je1 = new JournalEntry();
        je1.setStatus(JournalEntryStatus.POSTED);
        je1.setEntryDate(asOfDate);
        JournalEntryLine l1a = new JournalEntryLine();
        l1a.setAccountId(cashId);
        l1a.setDebitAmount(new BigDecimal("5000.0000"));
        l1a.setCreditAmount(BigDecimal.ZERO);
        je1.addLine(l1a);
        JournalEntryLine l1b = new JournalEntryLine();
        l1b.setAccountId(revId);
        l1b.setDebitAmount(BigDecimal.ZERO);
        l1b.setCreditAmount(new BigDecimal("5000.0000"));
        je1.addLine(l1b);

        // Entry 2: Rent payment 1000 (Debit Rent, Credit Cash)
        JournalEntry je2 = new JournalEntry();
        je2.setStatus(JournalEntryStatus.POSTED);
        je2.setEntryDate(asOfDate);
        JournalEntryLine l2a = new JournalEntryLine();
        l2a.setAccountId(expId);
        l2a.setDebitAmount(new BigDecimal("1000.0000"));
        l2a.setCreditAmount(BigDecimal.ZERO);
        je2.addLine(l2a);
        JournalEntryLine l2b = new JournalEntryLine();
        l2b.setAccountId(cashId);
        l2b.setDebitAmount(BigDecimal.ZERO);
        l2b.setCreditAmount(new BigDecimal("1000.0000"));
        je2.addLine(l2b);

        List<JournalEntry> postedList = List.of(je1, je2);
        when(journalRepository.findPostedEntriesForPeriod(eq(orgId), any(), any())).thenReturn(postedList);
        when(journalLineRepository.aggregatePostedByAccount(eq(orgId), any(), any(), anyBoolean()))
                .thenAnswer(inv -> {
                    LocalDate s = inv.getArgument(1);
                    LocalDate e = inv.getArgument(2);
                    java.util.Map<UUID, BigDecimal[]> m = new java.util.LinkedHashMap<>();
                    for (JournalEntry je : postedList) {
                        if ((s == null || !je.getEntryDate().isBefore(s)) && (e == null || !je.getEntryDate().isAfter(e))) {
                            for (JournalEntryLine l : je.getLines()) {
                                BigDecimal[] d = m.computeIfAbsent(l.getAccountId(), k -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
                                d[0] = d[0].add(l.getDebitAmount() != null ? l.getDebitAmount() : BigDecimal.ZERO);
                                d[1] = d[1].add(l.getCreditAmount() != null ? l.getCreditAmount() : BigDecimal.ZERO);
                            }
                        }
                    }
                    return m.entrySet().stream().map(en -> new Object[]{en.getKey(), en.getValue()[0], en.getValue()[1]}).toList();
                });

        // 1. Trial Balance test
        // Cash: 10000 (op) + 5000 (dr) - 1000 (cr) = 14000 Dr
        // Inv: 15000 Dr
        // AP: 5000 Cr
        // Equity: 20000 Cr
        // Rev: 5000 Cr
        // Exp: 1000 Dr
        // Total Dr: 14000 + 15000 + 1000 = 30000
        // Total Cr: 5000 + 20000 + 5000 = 30000
        TrialBalanceResponse tb = reportService.getTrialBalance(orgId, asOfDate);
        assertEquals(new BigDecimal("30000.0000"), tb.getTotalDebit());
        assertEquals(new BigDecimal("30000.0000"), tb.getTotalCredit());
        assertTrue(tb.isBalanced());

        // 2. Profit & Loss test
        // Revenue: 5000
        // Operating Expense: 1000
        // Net Profit: 4000
        ProfitLossResponse pl = reportService.getProfitAndLoss(orgId, LocalDate.of(2026, 4, 1), LocalDate.of(2027, 3, 31));
        assertEquals(new BigDecimal("5000.0000"), pl.getTotalRevenue());
        assertEquals(new BigDecimal("1000.0000"), pl.getOperatingExpenses());
        assertEquals(new BigDecimal("4000.0000"), pl.getNetProfit());

        // 3. Balance Sheet test
        // Assets: Cash (14000) + Inventory (15000) = 29000
        // Liabilities: AP (5000)
        // Equity: Equity (20000) + Retained Earnings (4000) = 24000
        // Liabilities + Equity: 5000 + 24000 = 29000
        // Assets (29000) == Liabilities + Equity (29000)
        BalanceSheetResponse bs = reportService.getBalanceSheet(orgId, asOfDate);
        assertEquals(new BigDecimal("29000.0000"), bs.getTotalAssets());
        assertEquals(new BigDecimal("5000.0000"), bs.getTotalLiabilities());
        assertEquals(new BigDecimal("4000.0000"), bs.getRetainedEarnings());
        assertEquals(new BigDecimal("24000.0000"), bs.getTotalEquity());
        assertTrue(bs.isBalanced());
    }

    // Phase A Tests: Hierarchy, Templates & Financial Year Overlap
    @Test
    void createAccount_circularHierarchy_throwsException() {
        UUID parentId = UUID.randomUUID();
        ChartOfAccount parent = ChartOfAccount.builder()
                .id(parentId)
                .organizationId(orgId)
                .accountCode("1000")
                .accountName("Assets")
                .accountType(AccountType.ASSET)
                .build();
        when(coaRepository.findById(parentId)).thenReturn(Optional.of(parent));

        ChartOfAccountRequest req = new ChartOfAccountRequest();
        req.setAccountCode("1001");
        req.setAccountName("Cash");
        req.setAccountType(AccountType.ASSET);
        req.setParentAccountId(parentId);

        when(coaRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        ChartOfAccountResponse created = coaService.createAccount(orgId, req, userId, userEmail);
        assertNotNull(created);

        // Now test cycle on update where account tries to become ancestor of itself
        ChartOfAccount existingChild = ChartOfAccount.builder()
                .id(UUID.randomUUID())
                .organizationId(orgId)
                .accountCode("1001")
                .accountName("Cash")
                .accountType(AccountType.ASSET)
                .parentAccountId(parentId)
                .build();
        when(coaRepository.findById(existingChild.getId())).thenReturn(Optional.of(existingChild));

        // Setting parent to itself
        ChartOfAccountRequest selfParentReq = new ChartOfAccountRequest();
        selfParentReq.setAccountCode("1001");
        selfParentReq.setAccountName("Cash");
        selfParentReq.setParentAccountId(existingChild.getId());

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                coaService.updateAccount(orgId, existingChild.getId(), selfParentReq, userId, userEmail)
        );
        assertTrue(ex.getMessage().contains("Circular account hierarchy"));
    }

    @Test
    void deleteAccount_withChildAccounts_throwsException() {
        UUID parentId = UUID.randomUUID();
        ChartOfAccount parent = ChartOfAccount.builder()
                .id(parentId)
                .organizationId(orgId)
                .accountCode("1000")
                .accountName("Current Assets")
                .build();
        when(coaRepository.findById(parentId)).thenReturn(Optional.of(parent));
        when(coaRepository.existsByParentAccountId(parentId)).thenReturn(true);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                coaService.deleteAccount(orgId, parentId, userId, userEmail)
        );
        assertTrue(ex.getMessage().contains("child sub-accounts depend on it"));
    }

    @Test
    void applyTemplate_preservesExistingAccounts_andAddsNew() {
        ChartOfAccount existingCash = ChartOfAccount.builder()
                .id(UUID.randomUUID())
                .organizationId(orgId)
                .accountCode("1010")
                .accountName("Custom Petty Cash")
                .accountType(AccountType.ASSET)
                .build();
        when(coaRepository.findByOrganizationIdOrderByAccountCodeAsc(orgId))
                .thenReturn(new ArrayList<>(List.of(existingCash)));

        ApplyTemplateResult result = coaService.applyTemplate(orgId, "retail-ecommerce", userId, userEmail);

        assertNotNull(result);
        assertEquals("retail-ecommerce", result.getTemplateId());
        assertTrue(result.getAccountsAdded() > 0);
        assertTrue(result.getAccountsSkipped() >= 1); // code 1010 was preserved and skipped
        verify(coaRepository, times(1)).saveAll(any());
    }

    @Test
    void financialYear_overlapDetection_throwsException() {
        AccountingPeriodService realPeriodService = new AccountingPeriodService(
                financialYearRepository,
                periodRepository,
                mock(com.virtualca.repository.accounting.PeriodReopenLogRepository.class),
                mock(com.virtualca.service.accounting.PeriodCloseChecklistService.class),
                auditLogService);

        FinancialYear existingFy = FinancialYear.builder()
                .id(UUID.randomUUID())
                .organizationId(orgId)
                .name("FY 2026-27")
                .startDate(LocalDate.of(2026, 4, 1))
                .endDate(LocalDate.of(2027, 3, 31))
                .build();
        when(financialYearRepository.findByOrganizationIdOrderByStartDateDesc(orgId))
                .thenReturn(List.of(existingFy));

        // Overlapping FY
        FinancialYearRequest req = new FinancialYearRequest();
        req.setName("FY Overlapping");
        req.setStartDate(LocalDate.of(2026, 10, 1));
        req.setEndDate(LocalDate.of(2027, 9, 30));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                realPeriodService.createFinancialYear(orgId, req, userId, userEmail)
        );
        assertTrue(ex.getMessage().contains("overlap"));
    }

    @Test
    void accountType_income_supported() {
        AccountType income = AccountType.fromString("INCOME");
        assertEquals(AccountType.INCOME, income);
        assertEquals(NormalBalance.CREDIT, income.getDefaultNormalBalance());
        assertTrue(income.isIncome());
    }
}
