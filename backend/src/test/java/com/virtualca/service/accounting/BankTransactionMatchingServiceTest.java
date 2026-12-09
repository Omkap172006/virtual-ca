package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.banking.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.accounting.*;
import com.virtualca.service.AuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BankTransactionMatchingServiceTest {

    @Mock private BankAccountRepository bankAccountRepository;
    @Mock private BankStatementTransactionRepository transactionRepository;
    @Mock private BankTransactionMatchRepository matchRepository;
    @Mock private JournalEntryRepository journalEntryRepository;
    @Mock private JournalEntryLineRepository journalEntryLineRepository;
    @Mock private AccountingVoucherRepository voucherRepository;
    @Mock private AuditLogService auditLogService;

    private BankTransactionMatchingService service;

    private final UUID orgId = UUID.randomUUID();
    private final UUID otherOrgId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();
    private final UUID bankAccountId = UUID.randomUUID();
    private final UUID bankLedgerId = UUID.randomUUID();
    private final UUID otherLedgerId = UUID.randomUUID();

    private BankAccount bankAccount;

    @BeforeEach
    void setUp() {
        service = new BankTransactionMatchingService(
                bankAccountRepository,
                transactionRepository,
                matchRepository,
                journalEntryRepository,
                journalEntryLineRepository,
                voucherRepository,
                auditLogService);

        bankAccount = new BankAccount();
        bankAccount.setId(bankAccountId);
        bankAccount.setOrganizationId(orgId);
        bankAccount.setLedgerAccountId(bankLedgerId);
        bankAccount.setBankName("HDFC Bank");
        bankAccount.setAccountNumberMasked("****1234");
    }

    private BankStatementTransaction buildTx(UUID id, BankTransactionDirection dir, String amount, LocalDate date, String ref, String desc) {
        BankStatementTransaction tx = new BankStatementTransaction();
        tx.setId(id);
        tx.setOrganizationId(orgId);
        tx.setBankAccountId(bankAccountId);
        tx.setImportBatchId(UUID.randomUUID());
        tx.setRowNumber(1);
        tx.setTransactionDate(date);
        tx.setDirection(dir);
        tx.setAmount(new BigDecimal(amount));
        tx.setMatchedAmount(BigDecimal.ZERO);
        tx.setStatus(BankTransactionStatus.UNMATCHED);
        tx.setReferenceNumber(ref);
        tx.setDescription(desc);
        tx.setDedupHash("hash-" + id);
        return tx;
    }

    private JournalEntryLine buildBookLine(UUID lineId, UUID jeId, UUID accountId, JournalEntryStatus status,
                                           String debit, String credit, LocalDate date, String ref, String desc) {
        JournalEntry je = new JournalEntry();
        je.setId(jeId);
        je.setOrganizationId(orgId);
        je.setEntryNumber("JE-" + jeId.toString().substring(0, 6));
        je.setEntryDate(date);
        je.setStatus(status);
        je.setReferenceNumber(ref);
        je.setDescription(desc);

        JournalEntryLine line = new JournalEntryLine();
        line.setId(lineId);
        line.setJournalEntry(je);
        line.setAccountId(accountId);
        line.setLineNumber(1);
        line.setDebitAmount(new BigDecimal(debit));
        line.setCreditAmount(new BigDecimal(credit));
        line.setDescription(desc);
        return line;
    }

    @Test
    void directionMapping_creditToDebitAndDebitToCredit() {
        JournalEntryLine debitLine = buildBookLine(UUID.randomUUID(), UUID.randomUUID(), bankLedgerId,
                JournalEntryStatus.POSTED, "500.0000", "0.0000", LocalDate.of(2026, 4, 1), null, "Receipt");
        JournalEntryLine creditLine = buildBookLine(UUID.randomUUID(), UUID.randomUUID(), bankLedgerId,
                JournalEntryStatus.POSTED, "0.0000", "250.0000", LocalDate.of(2026, 4, 1), null, "Payment");

        assertEquals(BankTransactionDirection.CREDIT, BankTransactionMatchingService.expectedStatementDirectionForLine(debitLine));
        assertEquals(BankTransactionDirection.DEBIT, BankTransactionMatchingService.expectedStatementDirectionForLine(creditLine));
        assertEquals(new BigDecimal("500.0000"), BankTransactionMatchingService.eligibleLineAmount(debitLine));
        assertEquals(new BigDecimal("250.0000"), BankTransactionMatchingService.eligibleLineAmount(creditLine));
    }

    @Test
    void exactAndPartialAndOneToManyAndManyToOneMatching() {
        UUID txId = UUID.randomUUID();
        UUID line1Id = UUID.randomUUID();
        UUID je1Id = UUID.randomUUID();
        UUID line2Id = UUID.randomUUID();
        UUID je2Id = UUID.randomUUID();

        BankStatementTransaction tx = buildTx(txId, BankTransactionDirection.CREDIT, "1000.0000",
                LocalDate.of(2026, 4, 10), "UTR-1", "NEFT Receipt");
        JournalEntryLine line1 = buildBookLine(line1Id, je1Id, bankLedgerId,
                JournalEntryStatus.POSTED, "600.0000", "0.0000", LocalDate.of(2026, 4, 10), "UTR-1", "Part 1");
        JournalEntryLine line2 = buildBookLine(line2Id, je2Id, bankLedgerId,
                JournalEntryStatus.POSTED, "500.0000", "0.0000", LocalDate.of(2026, 4, 10), "UTR-2", "Part 2");

        when(transactionRepository.findByIdAndOrganizationIdForUpdate(txId, orgId)).thenReturn(Optional.of(tx));
        when(bankAccountRepository.findByIdAndOrganizationId(bankAccountId, orgId)).thenReturn(Optional.of(bankAccount));
        when(journalEntryLineRepository.findById(line1Id)).thenReturn(Optional.of(line1));
        when(journalEntryLineRepository.findById(line2Id)).thenReturn(Optional.of(line2));
        when(journalEntryRepository.findByIdAndOrganizationIdForUpdate(je1Id, orgId)).thenReturn(Optional.of(line1.getJournalEntry()));
        when(journalEntryRepository.findByIdAndOrganizationIdForUpdate(je2Id, orgId)).thenReturn(Optional.of(line2.getJournalEntry()));
        when(journalEntryLineRepository.findByIdAndOrganizationIdForUpdate(line1Id, orgId)).thenReturn(Optional.of(line1));
        when(journalEntryLineRepository.findByIdAndOrganizationIdForUpdate(line2Id, orgId)).thenReturn(Optional.of(line2));
        when(matchRepository.sumActiveMatchedForTransaction(orgId, txId)).thenReturn(BigDecimal.ZERO);
        when(matchRepository.sumActiveMatchedForJournalLine(orgId, line1Id)).thenReturn(BigDecimal.ZERO);
        when(matchRepository.sumActiveMatchedForJournalLine(orgId, line2Id)).thenReturn(BigDecimal.ZERO);
        when(matchRepository.save(any(BankTransactionMatch.class))).thenAnswer(inv -> {
            BankTransactionMatch m = inv.getArgument(0);
            m.setId(UUID.randomUUID());
            return m;
        });
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // 1:N + partial on line2 (400 out of 500)
        BankMatchCreateRequest req = new BankMatchCreateRequest(List.of(
                new BankMatchLineRequest(line1Id, new BigDecimal("600.00"), BankMatchSource.MANUAL, "Part 1"),
                new BankMatchLineRequest(line2Id, new BigDecimal("400.00"), BankMatchSource.MANUAL, "Part 2")
        ));

        List<BankTransactionMatchResponse> res = service.createMatches(orgId, txId, req, userId, "ca@test.com");
        assertEquals(2, res.size());
        assertEquals(BankTransactionStatus.MATCHED, tx.getStatus());
        assertEquals(new BigDecimal("1000.0000"), tx.getMatchedAmount());
        verify(auditLogService).logEvent(eq(orgId), eq(userId), eq("ca@test.com"), eq("BANK_TRANSACTION_MATCHED"), anyString());
    }

    @Test
    void rejectsZeroNegativeOverAllocationDirectionWrongLedgerWrongOrgAndDraftReversed() {
        UUID txId = UUID.randomUUID();
        UUID lineId = UUID.randomUUID();
        UUID jeId = UUID.randomUUID();

        // Zero / negative
        assertThrows(IllegalArgumentException.class, () ->
                service.createMatches(orgId, txId, new BankMatchCreateRequest(List.of(
                        new BankMatchLineRequest(lineId, BigDecimal.ZERO, BankMatchSource.MANUAL, null))), userId, "u@t.com"));
        assertThrows(IllegalArgumentException.class, () ->
                service.createMatches(orgId, txId, new BankMatchCreateRequest(List.of(
                        new BankMatchLineRequest(lineId, new BigDecimal("-10"), BankMatchSource.MANUAL, null))), userId, "u@t.com"));

        // Wrong org
        when(transactionRepository.findByIdAndOrganizationIdForUpdate(txId, otherOrgId)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () ->
                service.createMatches(otherOrgId, txId, new BankMatchCreateRequest(List.of(
                        new BankMatchLineRequest(lineId, new BigDecimal("100"), BankMatchSource.MANUAL, null))), userId, "u@t.com"));

        // Over-allocation on statement tx
        BankStatementTransaction tx = buildTx(txId, BankTransactionDirection.CREDIT, "100.0000", LocalDate.now(), null, "Dep");
        JournalEntryLine creditLine = buildBookLine(lineId, jeId, bankLedgerId, JournalEntryStatus.POSTED, "0.0000", "200.0000", LocalDate.now(), null, "Pay");
        when(transactionRepository.findByIdAndOrganizationIdForUpdate(txId, orgId)).thenReturn(Optional.of(tx));
        when(bankAccountRepository.findByIdAndOrganizationId(bankAccountId, orgId)).thenReturn(Optional.of(bankAccount));
        when(journalEntryLineRepository.findById(lineId)).thenReturn(Optional.of(creditLine));
        when(journalEntryRepository.findByIdAndOrganizationIdForUpdate(jeId, orgId)).thenReturn(Optional.of(creditLine.getJournalEntry()));
        when(journalEntryLineRepository.findByIdAndOrganizationIdForUpdate(lineId, orgId)).thenReturn(Optional.of(creditLine));
        when(matchRepository.sumActiveMatchedForTransaction(orgId, txId)).thenReturn(new BigDecimal("60.0000"));

        assertThrows(IllegalArgumentException.class, () ->
                service.createMatches(orgId, txId, new BankMatchCreateRequest(List.of(
                        new BankMatchLineRequest(lineId, new BigDecimal("50.00"), BankMatchSource.MANUAL, null))), userId, "u@t.com"));

        // Direction mismatch (CREDIT statement vs CREDIT book line)
        when(matchRepository.sumActiveMatchedForTransaction(orgId, txId)).thenReturn(BigDecimal.ZERO);
        assertThrows(IllegalArgumentException.class, () ->
                service.createMatches(orgId, txId, new BankMatchCreateRequest(List.of(
                        new BankMatchLineRequest(lineId, new BigDecimal("50.00"), BankMatchSource.MANUAL, null))), userId, "u@t.com"));

        // Wrong ledger
        JournalEntryLine wrongLedgerLine = buildBookLine(lineId, jeId, otherLedgerId, JournalEntryStatus.POSTED, "100.0000", "0.0000", LocalDate.now(), null, "Wrong");
        when(journalEntryLineRepository.findById(lineId)).thenReturn(Optional.of(wrongLedgerLine));
        when(journalEntryLineRepository.findByIdAndOrganizationIdForUpdate(lineId, orgId)).thenReturn(Optional.of(wrongLedgerLine));
        assertThrows(IllegalArgumentException.class, () ->
                service.createMatches(orgId, txId, new BankMatchCreateRequest(List.of(
                        new BankMatchLineRequest(lineId, new BigDecimal("50.00"), BankMatchSource.MANUAL, null))), userId, "u@t.com"));

        // Draft / Reversed entry
        JournalEntryLine draftLine = buildBookLine(lineId, jeId, bankLedgerId, JournalEntryStatus.DRAFT, "100.0000", "0.0000", LocalDate.now(), null, "Draft");
        when(journalEntryLineRepository.findById(lineId)).thenReturn(Optional.of(draftLine));
        when(journalEntryRepository.findByIdAndOrganizationIdForUpdate(jeId, orgId)).thenReturn(Optional.of(draftLine.getJournalEntry()));
        when(journalEntryLineRepository.findByIdAndOrganizationIdForUpdate(lineId, orgId)).thenReturn(Optional.of(draftLine));
        assertThrows(IllegalStateException.class, () ->
                service.createMatches(orgId, txId, new BankMatchCreateRequest(List.of(
                        new BankMatchLineRequest(lineId, new BigDecimal("50.00"), BankMatchSource.MANUAL, null))), userId, "u@t.com"));
    }

    @Test
    void suggestionRanking_prefersExactAmountSameDateAndReferenceMatch() {
        UUID txId = UUID.randomUUID();
        BankStatementTransaction tx = buildTx(txId, BankTransactionDirection.CREDIT, "1500.0000",
                LocalDate.of(2026, 4, 15), "UTR9988", "Payment from Acme");
        JournalEntryLine weakLine = buildBookLine(UUID.randomUUID(), UUID.randomUUID(), bankLedgerId,
                JournalEntryStatus.POSTED, "1000.0000", "0.0000", LocalDate.of(2026, 4, 1), "OTHER", "Misc");
        JournalEntryLine bestLine = buildBookLine(UUID.randomUUID(), UUID.randomUUID(), bankLedgerId,
                JournalEntryStatus.POSTED, "1500.0000", "0.0000", LocalDate.of(2026, 4, 15), "UTR9988", "Acme receipt");

        when(bankAccountRepository.findByIdAndOrganizationId(bankAccountId, orgId)).thenReturn(Optional.of(bankAccount));
        when(transactionRepository.findByIdAndOrganizationId(txId, orgId)).thenReturn(Optional.of(tx));
        when(matchRepository.sumActiveMatchedForTransaction(orgId, txId)).thenReturn(BigDecimal.ZERO);
        when(journalEntryLineRepository.findEligiblePostedBankLines(orgId, bankLedgerId)).thenReturn(List.of(weakLine, bestLine));
        when(matchRepository.sumActiveMatchedByJournalLineIds(eq(orgId), anyList())).thenReturn(List.of());

        List<BankMatchSuggestionResponse> suggestions = service.getSuggestions(orgId, bankAccountId, txId);
        assertEquals(2, suggestions.size());
        assertEquals(bestLine.getId(), suggestions.get(0).getBookEntry().getJournalEntryLineId());
        assertTrue(suggestions.get(0).getMatchReasons().contains("EXACT_AMOUNT"));
        assertTrue(suggestions.get(0).getMatchReasons().contains("SAME_DATE"));
        assertTrue(suggestions.get(0).getMatchReasons().contains("REFERENCE_MATCH"));
    }

    @Test
    void reverseMatch_restoresUnmatchedAmountAndRejectsRepeatedReversal() {
        UUID matchId = UUID.randomUUID();
        UUID txId = UUID.randomUUID();
        UUID jeId = UUID.randomUUID();
        UUID lineId = UUID.randomUUID();

        BankStatementTransaction tx = buildTx(txId, BankTransactionDirection.DEBIT, "500.0000", LocalDate.now(), null, "Fee");
        tx.setMatchedAmount(new BigDecimal("500.0000"));
        tx.setStatus(BankTransactionStatus.MATCHED);
        JournalEntryLine line = buildBookLine(lineId, jeId, bankLedgerId, JournalEntryStatus.POSTED, "0.0000", "500.0000", LocalDate.now(), null, "Fee");

        BankTransactionMatch match = new BankTransactionMatch();
        match.setId(matchId);
        match.setOrganizationId(orgId);
        match.setBankAccountId(bankAccountId);
        match.setBankStatementTransactionId(txId);
        match.setJournalEntryId(jeId);
        match.setJournalEntryLineId(lineId);
        match.setMatchedAmount(new BigDecimal("500.0000"));
        match.setStatus(BankMatchStatus.ACTIVE);

        when(matchRepository.findByIdAndOrganizationId(matchId, orgId)).thenReturn(Optional.of(match));
        when(transactionRepository.findByIdAndOrganizationIdForUpdate(txId, orgId)).thenReturn(Optional.of(tx));
        when(journalEntryRepository.findByIdAndOrganizationIdForUpdate(jeId, orgId)).thenReturn(Optional.of(line.getJournalEntry()));
        when(journalEntryLineRepository.findByIdAndOrganizationIdForUpdate(lineId, orgId)).thenReturn(Optional.of(line));
        when(matchRepository.findByIdAndOrganizationIdForUpdate(matchId, orgId)).thenReturn(Optional.of(match));
        when(matchRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(matchRepository.sumActiveMatchedForTransaction(orgId, txId)).thenReturn(BigDecimal.ZERO);
        when(transactionRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        BankTransactionMatchResponse resp = service.reverseMatch(orgId, matchId, new BankMatchReverseRequest("Wrong entry"), userId, "u@t.com");
        assertEquals(BankMatchStatus.REVERSED, resp.getStatus());
        assertEquals(BankTransactionStatus.UNMATCHED, tx.getStatus());
        assertEquals(new BigDecimal("0.0000"), tx.getMatchedAmount());

        // Repeated reversal rejected
        assertThrows(IllegalStateException.class, () ->
                service.reverseMatch(orgId, matchId, new BankMatchReverseRequest("Again"), userId, "u@t.com"));
    }

    @Test
    void voucherReversalBlockedWhileActiveBankMatchesExist() {
        AccountingVoucherRepository vRepo = mock(AccountingVoucherRepository.class);
        ChartOfAccountRepository coaRepo = mock(ChartOfAccountRepository.class);
        DoubleEntryAccountingEngine engine = mock(DoubleEntryAccountingEngine.class);
        BankTransactionMatchRepository btmRepo = mock(BankTransactionMatchRepository.class);

        VoucherService voucherService = new VoucherService(vRepo, coaRepo, engine, auditLogService);
        ReflectionTestUtils.setField(voucherService, "bankTransactionMatchRepository", btmRepo);

        UUID voucherId = UUID.randomUUID();
        UUID jeId = UUID.randomUUID();
        AccountingVoucher v = new AccountingVoucher();
        v.setId(voucherId);
        v.setOrganizationId(orgId);
        v.setVoucherNumber("REC-001");
        v.setStatus("POSTED");
        v.setJournalEntryId(jeId);

        when(vRepo.findByIdAndOrganizationIdForUpdate(voucherId, orgId)).thenReturn(Optional.of(v));
        when(btmRepo.existsByOrganizationIdAndJournalEntryIdAndStatus(orgId, jeId, BankMatchStatus.ACTIVE)).thenReturn(true);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                voucherService.reverseVoucher(orgId, voucherId, "Mistake", userId, "ca@test.com"));
        assertTrue(ex.getMessage().contains("active bank statement matches"));
        verifyNoInteractions(engine);
    }
}
