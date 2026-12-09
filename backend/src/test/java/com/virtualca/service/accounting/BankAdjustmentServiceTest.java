package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.VoucherRequest;
import com.virtualca.dto.accounting.VoucherResponse;
import com.virtualca.dto.accounting.banking.*;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.accounting.*;
import com.virtualca.service.AuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BankAdjustmentServiceTest {

    @Mock private BankAccountRepository bankAccountRepository;
    @Mock private BankStatementTransactionRepository transactionRepository;
    @Mock private BankTransactionMatchRepository matchRepository;
    @Mock private BankAdjustmentRepository adjustmentRepository;
    @Mock private ChartOfAccountRepository chartOfAccountRepository;
    @Mock private AccountingVoucherRepository voucherRepository;
    @Mock private VoucherService voucherService;
    @Mock private AuditLogService auditLogService;

    private BankAdjustmentService service;

    private final UUID orgId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final UUID bankAccountId = UUID.randomUUID();
    private final UUID bankLedgerId = UUID.randomUUID();
    private final UUID expenseId = UUID.randomUUID();
    private final UUID incomeId = UUID.randomUUID();

    private BankAccount bankAccount;
    private ChartOfAccount bankLedger;
    private ChartOfAccount expenseAcc;
    private ChartOfAccount incomeAcc;

    @BeforeEach
    void setUp() {
        service = new BankAdjustmentService(
                bankAccountRepository,
                transactionRepository,
                matchRepository,
                adjustmentRepository,
                chartOfAccountRepository,
                voucherRepository,
                voucherService,
                auditLogService);

        bankAccount = new BankAccount();
        bankAccount.setId(bankAccountId);
        bankAccount.setOrganizationId(orgId);
        bankAccount.setLedgerAccountId(bankLedgerId);
        bankAccount.setBankName("HDFC Bank");
        bankAccount.setAccountNumberMasked("XXXXXX1234");

        bankLedger = new ChartOfAccount();
        bankLedger.setId(bankLedgerId);
        bankLedger.setOrganizationId(orgId);
        bankLedger.setAccountCode("1020");
        bankLedger.setAccountName("HDFC Current");
        bankLedger.setAccountType(AccountType.ASSET);
        bankLedger.setActive(true);

        expenseAcc = new ChartOfAccount();
        expenseAcc.setId(expenseId);
        expenseAcc.setOrganizationId(orgId);
        expenseAcc.setAccountCode("5010");
        expenseAcc.setAccountName("Bank Charges");
        expenseAcc.setAccountType(AccountType.EXPENSE);
        expenseAcc.setActive(true);

        incomeAcc = new ChartOfAccount();
        incomeAcc.setId(incomeId);
        incomeAcc.setOrganizationId(orgId);
        incomeAcc.setAccountCode("4050");
        incomeAcc.setAccountName("Bank Interest");
        incomeAcc.setAccountType(AccountType.REVENUE);
        incomeAcc.setActive(true);
    }

    @Test
    void bankChargeAndInterest_createCorrectBalancedVoucherLinesAndAudit() {
        UUID txId = UUID.randomUUID();
        BankStatementTransaction debitTx = new BankStatementTransaction();
        debitTx.setId(txId);
        debitTx.setOrganizationId(orgId);
        debitTx.setBankAccountId(bankAccountId);
        debitTx.setTransactionDate(LocalDate.of(2026, 4, 29));
        debitTx.setDirection(BankTransactionDirection.DEBIT);
        debitTx.setAmount(new BigDecimal("118.0000"));
        debitTx.setDescription("SMS Charges");
        debitTx.setStatus(BankTransactionStatus.UNMATCHED);

        when(bankAccountRepository.findByIdAndOrganizationId(bankAccountId, orgId)).thenReturn(Optional.of(bankAccount));
        when(transactionRepository.findByIdAndOrganizationIdForUpdate(txId, orgId)).thenReturn(Optional.of(debitTx));
        when(matchRepository.sumActiveMatchedForTransaction(orgId, txId)).thenReturn(BigDecimal.ZERO);
        when(adjustmentRepository.sumPostedAdjustmentAmountForTransaction(orgId, txId)).thenReturn(BigDecimal.ZERO);
        when(chartOfAccountRepository.findById(bankLedgerId)).thenReturn(Optional.of(bankLedger));
        when(chartOfAccountRepository.findById(expenseId)).thenReturn(Optional.of(expenseAcc));

        VoucherResponse vResp = new VoucherResponse();
        vResp.setId(UUID.randomUUID());
        vResp.setVoucherNumber("ADJ-001");
        vResp.setJournalEntryId(UUID.randomUUID());
        when(voucherService.createVoucher(eq(orgId), any(VoucherRequest.class), eq(userId), eq("ca@t.com")))
                .thenReturn(vResp);
        when(adjustmentRepository.saveAndFlush(any(BankAdjustment.class))).thenAnswer(inv -> {
            BankAdjustment a = inv.getArgument(0);
            a.setId(UUID.randomUUID());
            return a;
        });

        BankAdjustmentCreateRequest req = new BankAdjustmentCreateRequest();
        req.setCategory(BankAdjustmentCategory.BANK_CHARGE);
        req.setCounterpartAccountId(expenseId);
        req.setAmount(new BigDecimal("118.00"));
        req.setNarration("Monthly SMS charges");

        BankAdjustmentResponse res = service.postAdjustmentFromTransaction(orgId, bankAccountId, txId, req, userId, "ca@t.com");
        assertEquals(BankAdjustmentStatus.POSTED, res.getStatus());

        ArgumentCaptor<VoucherRequest> captor = ArgumentCaptor.forClass(VoucherRequest.class);
        verify(voucherService).createVoucher(eq(orgId), captor.capture(), eq(userId), eq("ca@t.com"));
        VoucherRequest posted = captor.getValue();
        assertEquals(VoucherType.ADJUSTMENT, posted.getVoucherType());
        assertEquals(expenseId, posted.getLines().get(0).getAccountId());
        assertEquals(new BigDecimal("118.0000"), posted.getLines().get(0).getDebitAmount());
        assertEquals(bankLedgerId, posted.getLines().get(1).getAccountId());
        assertEquals(new BigDecimal("118.0000"), posted.getLines().get(1).getCreditAmount());
        verify(auditLogService).logEvent(eq(orgId), eq(userId), eq("ca@t.com"), eq("BANK_ADJUSTMENT_POSTED"), anyString());
    }

    @Test
    void rejectsWrongCounterpartAccountZeroAmountDuplicateRemainingAndManualMissingNarration() {
        UUID txId = UUID.randomUUID();
        BankStatementTransaction debitTx = new BankStatementTransaction();
        debitTx.setId(txId);
        debitTx.setOrganizationId(orgId);
        debitTx.setBankAccountId(bankAccountId);
        debitTx.setTransactionDate(LocalDate.of(2026, 4, 29));
        debitTx.setDirection(BankTransactionDirection.DEBIT);
        debitTx.setAmount(new BigDecimal("100.0000"));
        debitTx.setDescription("Fee");
        debitTx.setStatus(BankTransactionStatus.UNMATCHED);

        when(bankAccountRepository.findByIdAndOrganizationId(bankAccountId, orgId)).thenReturn(Optional.of(bankAccount));
        when(transactionRepository.findByIdAndOrganizationIdForUpdate(txId, orgId)).thenReturn(Optional.of(debitTx));
        when(matchRepository.sumActiveMatchedForTransaction(orgId, txId)).thenReturn(BigDecimal.ZERO);
        when(adjustmentRepository.sumPostedAdjustmentAmountForTransaction(orgId, txId)).thenReturn(BigDecimal.ZERO);
        when(chartOfAccountRepository.findById(bankLedgerId)).thenReturn(Optional.of(bankLedger));
        when(chartOfAccountRepository.findById(incomeId)).thenReturn(Optional.of(incomeAcc));

        // Wrong counterpart type (REVENUE for BANK_CHARGE)
        BankAdjustmentCreateRequest wrongCp = new BankAdjustmentCreateRequest();
        wrongCp.setCategory(BankAdjustmentCategory.BANK_CHARGE);
        wrongCp.setCounterpartAccountId(incomeId);
        wrongCp.setAmount(new BigDecimal("50.00"));
        assertThrows(IllegalArgumentException.class, () ->
                service.postAdjustmentFromTransaction(orgId, bankAccountId, txId, wrongCp, userId, "ca@t.com"));

        // Zero amount
        BankAdjustmentCreateRequest zeroAmt = new BankAdjustmentCreateRequest();
        zeroAmt.setCategory(BankAdjustmentCategory.BANK_CHARGE);
        zeroAmt.setCounterpartAccountId(expenseId);
        zeroAmt.setAmount(BigDecimal.ZERO);
        assertThrows(IllegalArgumentException.class, () ->
                service.postAdjustmentFromTransaction(orgId, bankAccountId, txId, zeroAmt, userId, "ca@t.com"));

        // Duplicate posting when remaining == 0
        when(adjustmentRepository.sumPostedAdjustmentAmountForTransaction(orgId, txId)).thenReturn(new BigDecimal("100.0000"));
        BankAdjustmentCreateRequest dupReq = new BankAdjustmentCreateRequest();
        dupReq.setCategory(BankAdjustmentCategory.BANK_CHARGE);
        dupReq.setCounterpartAccountId(expenseId);
        dupReq.setAmount(new BigDecimal("50.00"));
        assertThrows(IllegalStateException.class, () ->
                service.postAdjustmentFromTransaction(orgId, bankAccountId, txId, dupReq, userId, "ca@t.com"));

        // Manual missing narration
        BankAdjustmentCreateRequest manualReq = new BankAdjustmentCreateRequest();
        manualReq.setCategory(BankAdjustmentCategory.BANK_INTEREST);
        manualReq.setCounterpartAccountId(incomeId);
        manualReq.setTransactionDate(LocalDate.now());
        manualReq.setAmount(new BigDecimal("25.00"));
        manualReq.setNarration("   ");
        assertThrows(IllegalArgumentException.class, () ->
                service.postManualAdjustment(orgId, bankAccountId, manualReq, userId, "ca@t.com"));
    }

    @Test
    void reverseAdjustment_callsVoucherServiceAndLogsAudit() {
        UUID adjId = UUID.randomUUID();
        UUID vId = UUID.randomUUID();
        BankAdjustment adj = new BankAdjustment();
        adj.setId(adjId);
        adj.setOrganizationId(orgId);
        adj.setBankAccountId(bankAccountId);
        adj.setVoucherId(vId);
        adj.setCategory(BankAdjustmentCategory.BANK_CHARGE);
        adj.setDirection(BankTransactionDirection.DEBIT);
        adj.setCounterpartAccountId(expenseId);
        adj.setTransactionDate(LocalDate.now());
        adj.setAmount(new BigDecimal("50.0000"));
        adj.setNarration("Fee");
        adj.setStatus(BankAdjustmentStatus.POSTED);

        when(adjustmentRepository.findByIdAndOrganizationIdForUpdate(adjId, orgId)).thenReturn(Optional.of(adj));
        when(adjustmentRepository.findByIdAndOrganizationId(adjId, orgId)).thenReturn(Optional.of(adj));

        BankAdjustmentResponse res = service.reverseAdjustment(orgId, adjId, new BankAdjustmentReverseRequest("Wrong"), userId, "ca@t.com");
        assertNotNull(res);
        verify(voucherService).reverseVoucher(orgId, vId, "Wrong", userId, "ca@t.com");
        verify(auditLogService).logEvent(eq(orgId), eq(userId), eq("ca@t.com"), eq("BANK_ADJUSTMENT_REVERSED"), anyString());
    }
}
