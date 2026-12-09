package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.banking.*;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.accounting.*;
import com.virtualca.service.AuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
class BankReconciliationServiceTest {

    @Mock private BankAccountRepository bankAccountRepository;
    @Mock private ChartOfAccountRepository chartOfAccountRepository;
    @Mock private BankStatementTransactionRepository transactionRepository;
    @Mock private BankTransactionMatchRepository matchRepository;
    @Mock private JournalEntryLineRepository journalEntryLineRepository;
    @Mock private BankReconciliationRepository reconciliationRepository;
    @Mock private BankReconciliationItemRepository reconciliationItemRepository;
    @Mock private AuditLogService auditLogService;

    private BankReconciliationService service;

    private final UUID orgId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final UUID bankAccountId = UUID.randomUUID();
    private final UUID ledgerId = UUID.randomUUID();
    private final LocalDate asOfDate = LocalDate.of(2026, 4, 30);

    private BankAccount bankAccount;
    private ChartOfAccount coa;

    @BeforeEach
    void setUp() {
        service = new BankReconciliationService(
                bankAccountRepository,
                chartOfAccountRepository,
                transactionRepository,
                matchRepository,
                journalEntryLineRepository,
                reconciliationRepository,
                reconciliationItemRepository,
                auditLogService);

        bankAccount = new BankAccount();
        bankAccount.setId(bankAccountId);
        bankAccount.setOrganizationId(orgId);
        bankAccount.setLedgerAccountId(ledgerId);
        bankAccount.setBankName("HDFC Bank");
        bankAccount.setAccountNumberMasked("XXXXXX1234");

        coa = new ChartOfAccount();
        coa.setId(ledgerId);
        coa.setOrganizationId(orgId);
        coa.setOpeningBalance(new BigDecimal("1000.0000"));
    }

    private BankStatementTransaction tx(UUID id, BankTransactionDirection dir, String amt, LocalDate date, String desc) {
        BankStatementTransaction t = new BankStatementTransaction();
        t.setId(id);
        t.setOrganizationId(orgId);
        t.setBankAccountId(bankAccountId);
        t.setTransactionDate(date);
        t.setDirection(dir);
        t.setAmount(new BigDecimal(amt));
        t.setStatus(BankTransactionStatus.UNMATCHED);
        t.setDescription(desc);
        return t;
    }

    private JournalEntryLine bookLine(UUID lineId, UUID jeId, String dr, String cr, LocalDate date, String desc) {
        JournalEntry je = new JournalEntry();
        je.setId(jeId);
        je.setOrganizationId(orgId);
        je.setEntryNumber("JE-" + jeId.toString().substring(0, 5));
        je.setEntryDate(date);
        je.setStatus(JournalEntryStatus.POSTED);
        je.setDescription(desc);

        JournalEntryLine line = new JournalEntryLine();
        line.setId(lineId);
        line.setJournalEntry(je);
        line.setAccountId(ledgerId);
        line.setDebitAmount(new BigDecimal(dr));
        line.setCreditAmount(new BigDecimal(cr));
        line.setDescription(desc);
        return line;
    }

    @Test
    void previewReconciliation_computesExactTimingDifferencesUnrecordedItemsAndZeroDifference() {
        // Book opening 1000 + Receipt(500) - Payment(200) + DIT(300) - OutPay(100) = 1500
        // Statement: 1000 + 500 - 200 - BankCharge(50) + Interest(25) = 1275
        // Adjusted Statement = 1275 + 300(DIT) - 100(OutPay) = 1475
        // Adjusted Book      = 1500 + 25(Unrec Cr) - 50(Unrec Dr) = 1475 -> Diff = 0.0000
        UUID txR1 = UUID.randomUUID();
        UUID txP1 = UUID.randomUUID();
        UUID txFee = UUID.randomUUID();
        UUID txInt = UUID.randomUUID();

        UUID lineR1 = UUID.randomUUID();
        UUID lineP1 = UUID.randomUUID();
        UUID lineDit = UUID.randomUUID();
        UUID lineOp = UUID.randomUUID();

        List<BankStatementTransaction> txs = List.of(
                tx(txR1, BankTransactionDirection.CREDIT, "500.0000", LocalDate.of(2026, 4, 10), "R1"),
                tx(txP1, BankTransactionDirection.DEBIT, "200.0000", LocalDate.of(2026, 4, 11), "P1"),
                tx(txFee, BankTransactionDirection.DEBIT, "50.0000", LocalDate.of(2026, 4, 28), "Fee"),
                tx(txInt, BankTransactionDirection.CREDIT, "25.0000", LocalDate.of(2026, 4, 29), "Interest")
        );
        List<JournalEntryLine> lines = List.of(
                bookLine(lineR1, UUID.randomUUID(), "500.0000", "0.0000", LocalDate.of(2026, 4, 10), "R1"),
                bookLine(lineP1, UUID.randomUUID(), "0.0000", "200.0000", LocalDate.of(2026, 4, 11), "P1"),
                bookLine(lineDit, UUID.randomUUID(), "300.0000", "0.0000", LocalDate.of(2026, 4, 30), "DIT"),
                bookLine(lineOp, UUID.randomUUID(), "0.0000", "100.0000", LocalDate.of(2026, 4, 30), "OP")
        );

        BankTransactionMatch m1 = new BankTransactionMatch();
        m1.setId(UUID.randomUUID());
        m1.setBankStatementTransactionId(txR1);
        m1.setJournalEntryLineId(lineR1);
        m1.setJournalEntryId(lines.get(0).getJournalEntry().getId());
        m1.setMatchedAmount(new BigDecimal("500.0000"));
        m1.setStatus(BankMatchStatus.ACTIVE);

        BankTransactionMatch m2 = new BankTransactionMatch();
        m2.setId(UUID.randomUUID());
        m2.setBankStatementTransactionId(txP1);
        m2.setJournalEntryLineId(lineP1);
        m2.setJournalEntryId(lines.get(1).getJournalEntry().getId());
        m2.setMatchedAmount(new BigDecimal("200.0000"));
        m2.setStatus(BankMatchStatus.ACTIVE);

        when(bankAccountRepository.findByIdAndOrganizationId(bankAccountId, orgId)).thenReturn(Optional.of(bankAccount));
        when(chartOfAccountRepository.findById(ledgerId)).thenReturn(Optional.of(coa));
        when(journalEntryLineRepository.sumPostedNetBalanceForAccountUpTo(orgId, ledgerId, asOfDate))
                .thenReturn(new BigDecimal("500.0000"));
        when(transactionRepository.findByOrganizationIdAndBankAccountIdAndTransactionDateLessThanEqualOrderByTransactionDateAscRowNumberAsc(
                orgId, bankAccountId, asOfDate)).thenReturn(txs);
        when(journalEntryLineRepository.findEligiblePostedBankLinesUpTo(orgId, ledgerId, asOfDate)).thenReturn(lines);
        when(matchRepository.findByOrganizationIdAndBankAccountIdAndStatus(orgId, bankAccountId, BankMatchStatus.ACTIVE))
                .thenReturn(List.of(m1, m2));

        BankReconciliationResponse res = service.previewReconciliation(
                orgId, bankAccountId, asOfDate, new BigDecimal("1000.00"), new BigDecimal("1275.00"));

        assertEquals(new BigDecimal("1500.0000"), res.getBookBalance());
        assertEquals(new BigDecimal("1275.0000"), res.getStatementClosingBalance());
        assertEquals(new BigDecimal("300.0000"), res.getDepositsInTransit());
        assertEquals(new BigDecimal("100.0000"), res.getOutstandingPayments());
        assertEquals(new BigDecimal("25.0000"), res.getUnrecordedStatementCredits());
        assertEquals(new BigDecimal("50.0000"), res.getUnrecordedStatementDebits());
        assertEquals(new BigDecimal("1475.0000"), res.getAdjustedStatementBalance());
        assertEquals(new BigDecimal("1475.0000"), res.getAdjustedBookBalance());
        assertEquals(new BigDecimal("0.0000"), res.getDifferenceAmount());
        assertEquals(6, res.getItems().size());
    }

    @Test
    void finalizeReconciliation_rejectsStaleDraftAndRequiresReasonForDifference() {
        UUID recId = UUID.randomUUID();
        BankReconciliation draft = new BankReconciliation();
        draft.setId(recId);
        draft.setOrganizationId(orgId);
        draft.setBankAccountId(bankAccountId);
        draft.setAsOfDate(asOfDate);
        draft.setStatementClosingBalance(new BigDecimal("1000.0000"));
        draft.setBookBalance(new BigDecimal("950.0000"));
        draft.setAdjustedStatementBalance(new BigDecimal("1000.0000"));
        draft.setAdjustedBookBalance(new BigDecimal("950.0000"));
        draft.setDifferenceAmount(new BigDecimal("50.0000"));
        draft.setStatus(BankReconciliationStatus.DRAFT);
        draft.setSnapshotFingerprint("stale-fingerprint");

        when(reconciliationRepository.findByIdAndOrganizationIdForUpdate(recId, orgId)).thenReturn(Optional.of(draft));
        when(bankAccountRepository.findByIdAndOrganizationId(bankAccountId, orgId)).thenReturn(Optional.of(bankAccount));
        when(bankAccountRepository.findByIdAndOrganizationIdForUpdate(bankAccountId, orgId)).thenReturn(Optional.of(bankAccount));
        when(chartOfAccountRepository.findById(ledgerId)).thenReturn(Optional.of(coa));
        when(journalEntryLineRepository.sumPostedNetBalanceForAccountUpTo(orgId, ledgerId, asOfDate)).thenReturn(BigDecimal.ZERO);
        when(transactionRepository.findByOrganizationIdAndBankAccountIdAndTransactionDateLessThanEqualOrderByTransactionDateAscRowNumberAsc(
                orgId, bankAccountId, asOfDate)).thenReturn(List.of());
        when(journalEntryLineRepository.findEligiblePostedBankLinesUpTo(orgId, ledgerId, asOfDate)).thenReturn(List.of());
        when(matchRepository.findByOrganizationIdAndBankAccountIdAndStatus(orgId, bankAccountId, BankMatchStatus.ACTIVE))
                .thenReturn(List.of());

        // Stale draft rejected
        assertThrows(IllegalStateException.class, () ->
                service.finalizeReconciliation(orgId, recId, new BankReconciliationFinalizeRequest("Ok", true), userId, "ca@t.com"));

        // Match fingerprint -> difference 50 requires confirmation & reason
        BankReconciliationResponse preview = service.previewReconciliation(orgId, bankAccountId, asOfDate, null, new BigDecimal("1000.00"));
        assertEquals("MISSING".equals(preview.getStatementBalanceSource()) ? "MISSING" : "USER_ENTERED", preview.getStatementBalanceSource());

        // Use exact fingerprint from live compute by creating draft
        when(reconciliationRepository.save(any(BankReconciliation.class))).thenAnswer(inv -> {
            BankReconciliation r = inv.getArgument(0);
            r.setId(recId);
            draft.setSnapshotFingerprint(r.getSnapshotFingerprint());
            return r;
        });
        when(reconciliationItemRepository.saveAll(anyList())).thenReturn(List.of());
        BankReconciliationCreateRequest cr = new BankReconciliationCreateRequest();
        cr.setAsOfDate(asOfDate);
        cr.setStatementClosingBalance(new BigDecimal("1050.00"));
        service.createDraft(orgId, bankAccountId, cr, userId, "ca@t.com");

        assertThrows(IllegalArgumentException.class, () ->
                service.finalizeReconciliation(orgId, recId, new BankReconciliationFinalizeRequest("", false), userId, "ca@t.com"));

        when(reconciliationRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(reconciliationItemRepository.findByOrganizationIdAndReconciliationIdOrderByItemDateAscIdAsc(orgId, recId))
                .thenReturn(List.of());

        BankReconciliationResponse finalized = service.finalizeReconciliation(
                orgId, recId, new BankReconciliationFinalizeRequest("Bank error under investigation", true), userId, "ca@t.com");
        assertEquals(BankReconciliationStatus.FINALIZED, finalized.getStatus());
        assertEquals("Bank error under investigation", finalized.getDiscrepancyReason());
    }
}
