package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.*;
import com.virtualca.model.accounting.*;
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

class VoucherServiceTest {

    private AccountingVoucherRepository voucherRepository;
    private AccountingVoucherLineRepository lineRepository;
    private ChartOfAccountRepository accountRepository;
    private VoucherSequenceRepository sequenceRepository;
    private DoubleEntryAccountingEngine doubleEntryEngine;
    private AccountingPeriodService periodService;
    private JournalEntryRepository journalRepository;
    private AuditLogService auditLogService;

    private VoucherService voucherService;

    private final UUID orgId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final String userEmail = "admin@virtualca.com";

    private ChartOfAccount cashAccount;
    private ChartOfAccount bankAccount;
    private ChartOfAccount rentExpenseAccount;
    private ChartOfAccount salesIncomeAccount;

    @BeforeEach
    void setUp() {
        voucherRepository = mock(AccountingVoucherRepository.class);
        lineRepository = mock(AccountingVoucherLineRepository.class);
        accountRepository = mock(ChartOfAccountRepository.class);
        sequenceRepository = mock(VoucherSequenceRepository.class);
        doubleEntryEngine = mock(DoubleEntryAccountingEngine.class);
        periodService = mock(AccountingPeriodService.class);
        journalRepository = mock(JournalEntryRepository.class);
        auditLogService = mock(AuditLogService.class);

        voucherService = new VoucherService(
                voucherRepository, lineRepository, accountRepository, sequenceRepository,
                doubleEntryEngine, periodService, journalRepository, auditLogService
        );

        cashAccount = ChartOfAccount.builder()
                .id(UUID.randomUUID())
                .organizationId(orgId)
                .accountCode("1010")
                .accountName("Cash on Hand")
                .accountType(AccountType.ASSET)
                .accountSubtype("CASH")
                .normalBalance(NormalBalance.DEBIT)
                .isActive(true)
                .build();

        bankAccount = ChartOfAccount.builder()
                .id(UUID.randomUUID())
                .organizationId(orgId)
                .accountCode("1020")
                .accountName("HDFC Bank Account")
                .accountType(AccountType.ASSET)
                .accountSubtype("BANK")
                .normalBalance(NormalBalance.DEBIT)
                .isActive(true)
                .build();

        rentExpenseAccount = ChartOfAccount.builder()
                .id(UUID.randomUUID())
                .organizationId(orgId)
                .accountCode("5010")
                .accountName("Office Rent Expense")
                .accountType(AccountType.EXPENSE)
                .normalBalance(NormalBalance.DEBIT)
                .isActive(true)
                .build();

        salesIncomeAccount = ChartOfAccount.builder()
                .id(UUID.randomUUID())
                .organizationId(orgId)
                .accountCode("4010")
                .accountName("Product Sales")
                .accountType(AccountType.INCOME)
                .normalBalance(NormalBalance.CREDIT)
                .isActive(true)
                .build();

        when(accountRepository.findAllById(any())).thenAnswer(inv -> {
            Collection<UUID> ids = inv.getArgument(0);
            List<ChartOfAccount> list = new ArrayList<>();
            for (UUID id : ids) {
                if (id.equals(cashAccount.getId())) list.add(cashAccount);
                if (id.equals(bankAccount.getId())) list.add(bankAccount);
                if (id.equals(rentExpenseAccount.getId())) list.add(rentExpenseAccount);
                if (id.equals(salesIncomeAccount.getId())) list.add(salesIncomeAccount);
            }
            return list;
        });

        when(voucherRepository.save(any(AccountingVoucher.class))).thenAnswer(inv -> {
            AccountingVoucher v = inv.getArgument(0);
            if (v.getId() == null) v.setId(UUID.randomUUID());
            return v;
        });
    }

    @Test
    void createPaymentVoucher_validCashDisbursement_success() {
        VoucherRequest req = new VoucherRequest();
        req.setVoucherType(VoucherType.PAYMENT);
        req.setVoucherDate(LocalDate.now());
        req.setAutoPost(false); // Draft
        req.setLines(List.of(
                new VoucherLineRequest(rentExpenseAccount.getId(), new BigDecimal("2000.00"), BigDecimal.ZERO, "Rent"),
                new VoucherLineRequest(cashAccount.getId(), BigDecimal.ZERO, new BigDecimal("2000.00"), "Paid via Cash")
        ));

        VoucherResponse resp = voucherService.createVoucher(orgId, req, userId, userEmail);
        assertNotNull(resp);
        assertEquals("DRAFT", resp.getStatus());
        assertEquals(VoucherType.PAYMENT, resp.getVoucherType());
        assertTrue(resp.getVoucherNumber().startsWith("PV-"));
    }

    @Test
    void createPaymentVoucher_autoPost_linksSourceVoucherIdToJournalEntry() {
        VoucherRequest req = new VoucherRequest();
        req.setVoucherType(VoucherType.PAYMENT);
        req.setVoucherDate(LocalDate.now());
        req.setAutoPost(true);
        req.setLines(List.of(
                new VoucherLineRequest(rentExpenseAccount.getId(), new BigDecimal("2000.00"), BigDecimal.ZERO, "Rent"),
                new VoucherLineRequest(cashAccount.getId(), BigDecimal.ZERO, new BigDecimal("2000.00"), "Paid via Cash")
        ));

        UUID generatedJeId = UUID.randomUUID();
        JournalEntryResponse jeResp = new JournalEntryResponse();
        jeResp.setId(generatedJeId);
        when(doubleEntryEngine.createJournalEntry(eq(orgId), any(JournalEntryRequest.class), eq(userId), eq(userEmail)))
                .thenReturn(jeResp);

        JournalEntry mockJe = new JournalEntry();
        mockJe.setId(generatedJeId);
        when(journalRepository.findById(generatedJeId)).thenReturn(Optional.of(mockJe));

        VoucherResponse resp = voucherService.createVoucher(orgId, req, userId, userEmail);
        assertNotNull(resp);
        assertEquals("POSTED", resp.getStatus());
        assertNotNull(resp.getId());

        // Bidirectional link must be set with the non-null saved voucher ID
        assertEquals(resp.getId(), mockJe.getSourceVoucherId());
        verify(journalRepository).save(mockJe);
    }

    @Test
    void createPaymentVoucher_missingCashCredit_throwsException() {
        VoucherRequest req = new VoucherRequest();
        req.setVoucherType(VoucherType.PAYMENT);
        req.setVoucherDate(LocalDate.now());
        // Rent debited, Sales credited (no cash/bank credit)
        req.setLines(List.of(
                new VoucherLineRequest(rentExpenseAccount.getId(), new BigDecimal("2000.00"), BigDecimal.ZERO, "Rent"),
                new VoucherLineRequest(salesIncomeAccount.getId(), BigDecimal.ZERO, new BigDecimal("2000.00"), "Not a cash account")
        ));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                voucherService.createVoucher(orgId, req, userId, userEmail)
        );
        assertTrue(ex.getMessage().contains("Cash or Bank account"));
    }

    @Test
    void createReceiptVoucher_validCustomerReceipt_success() {
        VoucherRequest req = new VoucherRequest();
        req.setVoucherType(VoucherType.RECEIPT);
        req.setVoucherDate(LocalDate.now());
        req.setAutoPost(false);
        req.setLines(List.of(
                new VoucherLineRequest(bankAccount.getId(), new BigDecimal("5000.00"), BigDecimal.ZERO, "Bank deposit"),
                new VoucherLineRequest(salesIncomeAccount.getId(), BigDecimal.ZERO, new BigDecimal("5000.00"), "Sales Revenue")
        ));

        VoucherResponse resp = voucherService.createVoucher(orgId, req, userId, userEmail);
        assertNotNull(resp);
        assertEquals(VoucherType.RECEIPT, resp.getVoucherType());
        assertTrue(resp.getVoucherNumber().startsWith("RV-"));
    }

    @Test
    void createContraVoucher_cashToBankTransfer_success() {
        VoucherRequest req = new VoucherRequest();
        req.setVoucherType(VoucherType.CONTRA);
        req.setVoucherDate(LocalDate.now());
        req.setAutoPost(false);
        req.setLines(List.of(
                new VoucherLineRequest(bankAccount.getId(), new BigDecimal("10000.00"), BigDecimal.ZERO, "Deposit to Bank"),
                new VoucherLineRequest(cashAccount.getId(), BigDecimal.ZERO, new BigDecimal("10000.00"), "Withdraw from Cash")
        ));

        VoucherResponse resp = voucherService.createVoucher(orgId, req, userId, userEmail);
        assertNotNull(resp);
        assertEquals(VoucherType.CONTRA, resp.getVoucherType());
        assertTrue(resp.getVoucherNumber().startsWith("CV-"));
    }

    @Test
    void createContraVoucher_withExpenseAccount_throwsException() {
        VoucherRequest req = new VoucherRequest();
        req.setVoucherType(VoucherType.CONTRA);
        req.setVoucherDate(LocalDate.now());
        // Rent is an expense, not cash or bank
        req.setLines(List.of(
                new VoucherLineRequest(bankAccount.getId(), new BigDecimal("10000.00"), BigDecimal.ZERO, "Deposit to Bank"),
                new VoucherLineRequest(rentExpenseAccount.getId(), BigDecimal.ZERO, new BigDecimal("10000.00"), "Rent")
        ));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                voucherService.createVoucher(orgId, req, userId, userEmail)
        );
        assertTrue(ex.getMessage().contains("Contra Voucher rule"));
    }

    @Test
    void postVoucher_atomicPostingViaAccountingEngine() {
        AccountingVoucher voucher = new AccountingVoucher();
        voucher.setId(UUID.randomUUID());
        voucher.setOrganizationId(orgId);
        voucher.setVoucherNumber("PV-2026-000001");
        voucher.setVoucherType(VoucherType.PAYMENT);
        voucher.setVoucherDate(LocalDate.now());
        voucher.setStatus("DRAFT");
        voucher.setAmount(new BigDecimal("1500.0000"));

        AccountingVoucherLine l1 = new AccountingVoucherLine(rentExpenseAccount.getId(), 1, new BigDecimal("1500.0000"), BigDecimal.ZERO, "Rent");
        AccountingVoucherLine l2 = new AccountingVoucherLine(cashAccount.getId(), 2, BigDecimal.ZERO, new BigDecimal("1500.0000"), "Cash");
        voucher.addLine(l1);
        voucher.addLine(l2);

        when(voucherRepository.findById(voucher.getId())).thenReturn(Optional.of(voucher));

        JournalEntryResponse mockJe = new JournalEntryResponse();
        mockJe.setId(UUID.randomUUID());
        mockJe.setEntryNumber("JE-2026-000001");
        mockJe.setStatus(JournalEntryStatus.POSTED);
        when(doubleEntryEngine.createJournalEntry(eq(orgId), any(), eq(userId), eq(userEmail))).thenReturn(mockJe);

        VoucherResponse posted = voucherService.postVoucher(orgId, voucher.getId(), userId, userEmail);
        assertEquals("POSTED", posted.getStatus());
        assertEquals(mockJe.getId(), posted.getJournalEntryId());
        verify(doubleEntryEngine, times(1)).createJournalEntry(eq(orgId), any(), eq(userId), eq(userEmail));
    }

    @Test
    void updateDraftVoucher_whenPosted_throwsIllegalStateException() {
        AccountingVoucher postedVoucher = new AccountingVoucher();
        postedVoucher.setId(UUID.randomUUID());
        postedVoucher.setOrganizationId(orgId);
        postedVoucher.setStatus("POSTED");

        when(voucherRepository.findById(postedVoucher.getId())).thenReturn(Optional.of(postedVoucher));

        VoucherRequest req = new VoucherRequest();
        req.setVoucherDate(LocalDate.now());

        assertThrows(IllegalStateException.class, () ->
                voucherService.updateDraftVoucher(orgId, postedVoucher.getId(), req, userId, userEmail)
        );
    }

    @Test
    void deleteDraftVoucher_whenPosted_throwsIllegalStateException() {
        AccountingVoucher postedVoucher = new AccountingVoucher();
        postedVoucher.setId(UUID.randomUUID());
        postedVoucher.setOrganizationId(orgId);
        postedVoucher.setStatus("POSTED");

        when(voucherRepository.findById(postedVoucher.getId())).thenReturn(Optional.of(postedVoucher));

        assertThrows(IllegalStateException.class, () ->
                voucherService.deleteDraftVoucher(orgId, postedVoucher.getId(), userId, userEmail)
        );
    }

    @Test
    void reverseVoucher_reversesLinkedJournalEntryAndGeneratesReversalVoucher() {
        UUID vId = UUID.randomUUID();
        UUID jeId = UUID.randomUUID();
        UUID custId = UUID.randomUUID();

        AccountingVoucher original = new AccountingVoucher();
        original.setId(vId);
        original.setOrganizationId(orgId);
        original.setVoucherNumber("PV-2026-000001");
        original.setVoucherType(VoucherType.PAYMENT);
        original.setVoucherDate(LocalDate.now());
        original.setStatus("POSTED");
        original.setAmount(new BigDecimal("2000.0000"));
        original.setJournalEntryId(jeId);
        original.setCustomerId(custId);

        AccountingVoucherLine l1 = new AccountingVoucherLine(rentExpenseAccount.getId(), 1, new BigDecimal("2000.0000"), BigDecimal.ZERO, "Rent");
        AccountingVoucherLine l2 = new AccountingVoucherLine(cashAccount.getId(), 2, BigDecimal.ZERO, new BigDecimal("2000.0000"), "Cash");
        original.addLine(l1);
        original.addLine(l2);

        when(voucherRepository.findById(vId)).thenReturn(Optional.of(original));

        UUID revJeId = UUID.randomUUID();
        JournalEntryResponse revJe = new JournalEntryResponse();
        revJe.setId(revJeId);
        revJe.setEntryNumber("JE-2026-000002");
        when(doubleEntryEngine.reverseJournalEntry(eq(orgId), eq(jeId), anyString(), eq(userId), eq(userEmail))).thenReturn(revJe);

        JournalEntry mockRevJe = new JournalEntry();
        mockRevJe.setId(revJeId);
        when(journalRepository.findById(revJeId)).thenReturn(Optional.of(mockRevJe));

        VoucherResponse revVoucher = voucherService.reverseVoucher(orgId, vId, "Wrong amount", userId, userEmail);
        assertNotNull(revVoucher);
        assertEquals("POSTED", revVoucher.getStatus());
        assertEquals(vId, revVoucher.getReversalOfVoucherId());
        assertEquals(custId, revVoucher.getCustomerId());

        // Bidirectional link on reversal journal entry
        assertEquals(revVoucher.getId(), mockRevJe.getSourceVoucherId());
        verify(journalRepository).save(mockRevJe);

        // Original voucher marked REVERSED
        assertEquals("REVERSED", original.getStatus());
        assertEquals(revVoucher.getId(), original.getReversedByVoucherId());
    }

    @Test
    void validateRequest_validatesEquilibriumAndRules() {
        VoucherRequest req = new VoucherRequest();
        req.setVoucherType(VoucherType.PAYMENT);
        req.setVoucherDate(LocalDate.now());
        req.setLines(List.of(
                new VoucherLineRequest(rentExpenseAccount.getId(), new BigDecimal("1000.00"), BigDecimal.ZERO, "Rent"),
                new VoucherLineRequest(cashAccount.getId(), BigDecimal.ZERO, new BigDecimal("1000.00"), "Cash")
        ));

        VoucherValidationResult result = voucherService.validateRequest(orgId, req);
        assertTrue(result.isValid());
        assertTrue(result.isBalanced());
        assertEquals(0, result.getErrors().size());
    }
}

