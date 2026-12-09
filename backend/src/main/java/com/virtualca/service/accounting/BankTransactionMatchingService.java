package com.virtualca.service.accounting;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.banking.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.accounting.*;
import com.virtualca.service.AuditLogService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class BankTransactionMatchingService {

    private static final int SCALE = 4;

    private final BankAccountRepository bankAccountRepository;
    private final BankStatementTransactionRepository transactionRepository;
    private final BankTransactionMatchRepository matchRepository;
    private final JournalEntryRepository journalEntryRepository;
    private final JournalEntryLineRepository journalEntryLineRepository;
    private final AccountingVoucherRepository voucherRepository;
    private final AuditLogService auditLogService;

    public BankTransactionMatchingService(
            BankAccountRepository bankAccountRepository,
            BankStatementTransactionRepository transactionRepository,
            BankTransactionMatchRepository matchRepository,
            JournalEntryRepository journalEntryRepository,
            JournalEntryLineRepository journalEntryLineRepository,
            AccountingVoucherRepository voucherRepository,
            AuditLogService auditLogService) {
        this.bankAccountRepository = bankAccountRepository;
        this.transactionRepository = transactionRepository;
        this.matchRepository = matchRepository;
        this.journalEntryRepository = journalEntryRepository;
        this.journalEntryLineRepository = journalEntryLineRepository;
        this.voucherRepository = voucherRepository;
        this.auditLogService = auditLogService;
    }

    /**
     * Authoritative accounting sign mapping:
     * - Statement CREDIT (bank deposit / inflow) matches Bank-ledger DEBIT (debitAmount > 0, creditAmount == 0).
     * - Statement DEBIT (bank withdrawal / outflow) matches Bank-ledger CREDIT (creditAmount > 0, debitAmount == 0).
     */
    public static BankTransactionDirection expectedStatementDirectionForLine(JournalEntryLine line) {
        BigDecimal dr = line.getDebitAmount() != null ? line.getDebitAmount() : BigDecimal.ZERO;
        BigDecimal cr = line.getCreditAmount() != null ? line.getCreditAmount() : BigDecimal.ZERO;
        if (dr.compareTo(BigDecimal.ZERO) > 0 && cr.compareTo(BigDecimal.ZERO) == 0) {
            return BankTransactionDirection.CREDIT;
        }
        if (cr.compareTo(BigDecimal.ZERO) > 0 && dr.compareTo(BigDecimal.ZERO) == 0) {
            return BankTransactionDirection.DEBIT;
        }
        return null;
    }

    public static BigDecimal eligibleLineAmount(JournalEntryLine line) {
        BankTransactionDirection dir = expectedStatementDirectionForLine(line);
        if (dir == BankTransactionDirection.CREDIT) {
            return scaleExact(line.getDebitAmount());
        }
        if (dir == BankTransactionDirection.DEBIT) {
            return scaleExact(line.getCreditAmount());
        }
        return BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY);
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<BookEntryCandidateResponse> listEligibleBookEntries(
            UUID organizationId,
            UUID bankAccountId,
            BankTransactionDirection statementDirection,
            LocalDate fromDate,
            LocalDate toDate,
            BigDecimal minAmount,
            BigDecimal maxAmount,
            String search,
            boolean unmatchedOnly,
            int page,
            int size) {
        BankAccount account = requireBankAccount(organizationId, bankAccountId);
        List<BookEntryCandidateResponse> allCandidates = loadEligibleBookCandidates(organizationId, account.getLedgerAccountId());

        String normalizedSearch = search != null && !search.isBlank() ? search.trim().toLowerCase() : null;
        List<BookEntryCandidateResponse> filtered = allCandidates.stream()
                .filter(c -> statementDirection == null || c.getExpectedStatementDirection() == statementDirection)
                .filter(c -> fromDate == null || !c.getEntryDate().isBefore(fromDate))
                .filter(c -> toDate == null || !c.getEntryDate().isAfter(toDate))
                .filter(c -> minAmount == null || c.getLineAmount().compareTo(minAmount) >= 0)
                .filter(c -> maxAmount == null || c.getLineAmount().compareTo(maxAmount) <= 0)
                .filter(c -> !unmatchedOnly || c.getUnmatchedAmount().compareTo(BigDecimal.ZERO) > 0)
                .filter(c -> normalizedSearch == null || matchesSearch(c, normalizedSearch))
                .toList();

        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        int start = Math.min(safePage * safeSize, filtered.size());
        int end = Math.min(start + safeSize, filtered.size());
        Page<BookEntryCandidateResponse> pageObj = new PageImpl<>(
                filtered.subList(start, end),
                PageRequest.of(safePage, safeSize),
                filtered.size());

        return new PaginatedResponse<>(
                pageObj.getContent(),
                pageObj.getNumber(),
                pageObj.getSize(),
                pageObj.getTotalElements(),
                pageObj.getTotalPages(),
                pageObj.isLast());
    }

    @Transactional(readOnly = true)
    public List<BankMatchSuggestionResponse> getSuggestions(UUID organizationId, UUID bankAccountId, UUID transactionId) {
        BankAccount account = requireBankAccount(organizationId, bankAccountId);
        BankStatementTransaction tx = transactionRepository.findByIdAndOrganizationId(transactionId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank statement transaction not found: " + transactionId));
        if (!tx.getBankAccountId().equals(account.getId())) {
            throw new IllegalArgumentException("Transaction does not belong to the specified bank account");
        }
        if (tx.getStatus() == BankTransactionStatus.IGNORED) {
            return List.of();
        }
        BigDecimal activeTxMatched = scaleExact(matchRepository.sumActiveMatchedForTransaction(organizationId, tx.getId()));
        BigDecimal txRemaining = scaleExact(tx.getAmount()).subtract(activeTxMatched);
        if (txRemaining.compareTo(BigDecimal.ZERO) <= 0) {
            return List.of();
        }

        List<BookEntryCandidateResponse> candidates = loadEligibleBookCandidates(organizationId, account.getLedgerAccountId())
                .stream()
                .filter(c -> c.getExpectedStatementDirection() == tx.getDirection())
                .filter(c -> c.getUnmatchedAmount().compareTo(BigDecimal.ZERO) > 0)
                .toList();

        List<BankMatchSuggestionResponse> suggestions = new ArrayList<>();
        for (BookEntryCandidateResponse c : candidates) {
            List<String> reasons = new ArrayList<>();
            int score = 0;

            if (c.getUnmatchedAmount().compareTo(txRemaining) == 0) {
                score += 50;
                reasons.add("EXACT_AMOUNT");
            } else if (c.getUnmatchedAmount().compareTo(txRemaining) > 0) {
                score += 15;
                reasons.add("SUFFICIENT_AMOUNT");
            } else {
                score += 10;
                reasons.add("PARTIAL_AMOUNT");
            }

            long daysDiff = Math.abs(ChronoUnit.DAYS.between(tx.getTransactionDate(), c.getEntryDate()));
            if (daysDiff == 0) {
                score += 30;
                reasons.add("SAME_DATE");
            } else if (daysDiff <= 3) {
                score += 20;
                reasons.add("WITHIN_3_DAYS");
            } else if (daysDiff <= 7) {
                score += 10;
                reasons.add("WITHIN_7_DAYS");
            }

            if (hasReferenceSimilarity(tx.getReferenceNumber(), c)) {
                score += 25;
                reasons.add("REFERENCE_MATCH");
            }

            if (hasDescriptionSimilarity(tx.getDescription(), c.getDescription())) {
                score += 10;
                reasons.add("DESCRIPTION_MATCH");
            }

            BankMatchSuggestionResponse sug = new BankMatchSuggestionResponse();
            sug.setBookEntry(c);
            sug.setSuggestedMatchAmount(txRemaining.min(c.getUnmatchedAmount()));
            sug.setScore(score);
            sug.setMatchReasons(reasons);
            suggestions.add(sug);
        }

        suggestions.sort(Comparator
                .comparingInt(BankMatchSuggestionResponse::getScore).reversed()
                .thenComparingLong(s -> Math.abs(ChronoUnit.DAYS.between(
                        tx.getTransactionDate(), s.getBookEntry().getEntryDate())))
                .thenComparing(s -> s.getBookEntry().getEntryDate(), Comparator.reverseOrder()));

        return suggestions.size() > 10 ? suggestions.subList(0, 10) : suggestions;
    }

    @Transactional
    public List<BankTransactionMatchResponse> createMatches(
            UUID organizationId,
            UUID transactionId,
            BankMatchCreateRequest request,
            UUID actorUserId,
            String actorEmail) {
        if (request == null || request.getLines() == null || request.getLines().isEmpty()) {
            throw new IllegalArgumentException("At least one book line match is required");
        }

        Set<UUID> seenLineIds = new HashSet<>();
        BigDecimal totalRequested = BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY);
        for (BankMatchLineRequest lineReq : request.getLines()) {
            if (lineReq.getJournalEntryLineId() == null) {
                throw new IllegalArgumentException("Journal entry line ID is required");
            }
            if (!seenLineIds.add(lineReq.getJournalEntryLineId())) {
                throw new IllegalArgumentException("Duplicate journal entry line ID in match request: " + lineReq.getJournalEntryLineId());
            }
            BigDecimal amt = validatePositiveExactAmount(lineReq.getMatchedAmount());
            totalRequested = totalRequested.add(amt);
        }

        // Lock 1: Statement transaction
        BankStatementTransaction tx = transactionRepository.findByIdAndOrganizationIdForUpdate(transactionId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank statement transaction not found: " + transactionId));
        if (tx.getStatus() == BankTransactionStatus.IGNORED) {
            throw new IllegalStateException("Ignored bank statement transactions cannot be matched");
        }

        BankAccount bankAccount = requireBankAccount(organizationId, tx.getBankAccountId());

        // Resolve journal entry IDs so we lock JournalEntry -> JournalEntryLine in deterministic ascending UUID order
        Map<UUID, UUID> lineToEntryId = new HashMap<>();
        for (UUID lineId : seenLineIds) {
            JournalEntryLine line = journalEntryLineRepository.findById(lineId)
                    .filter(l -> l.getJournalEntry() != null && organizationId.equals(l.getJournalEntry().getOrganizationId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Journal entry line not found: " + lineId));
            lineToEntryId.put(lineId, line.getJournalEntry().getId());
        }

        // Lock 2: Distinct JournalEntries in ascending UUID order
        List<UUID> sortedEntryIds = lineToEntryId.values().stream().distinct().sorted().toList();
        Map<UUID, JournalEntry> lockedEntries = new HashMap<>();
        for (UUID entryId : sortedEntryIds) {
            JournalEntry je = journalEntryRepository.findByIdAndOrganizationIdForUpdate(entryId, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Journal entry not found: " + entryId));
            lockedEntries.put(entryId, je);
        }

        // Lock 3: Distinct JournalEntryLines in ascending UUID order
        List<UUID> sortedLineIds = seenLineIds.stream().sorted().toList();
        Map<UUID, JournalEntryLine> lockedLines = new HashMap<>();
        for (UUID lineId : sortedLineIds) {
            JournalEntryLine line = journalEntryLineRepository.findByIdAndOrganizationIdForUpdate(lineId, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Journal entry line not found: " + lineId));
            lockedLines.put(lineId, line);
        }

        // Recompute active statement matched total under lock
        BigDecimal activeTxMatched = scaleExact(matchRepository.sumActiveMatchedForTransaction(organizationId, tx.getId()));
        BigDecimal txAmount = scaleExact(tx.getAmount());
        BigDecimal txRemaining = txAmount.subtract(activeTxMatched);
        if (totalRequested.compareTo(txRemaining) > 0) {
            throw new IllegalArgumentException(
                    "Requested match total (" + totalRequested + ") exceeds remaining unmatched statement amount (" + txRemaining + ")");
        }

        List<BankTransactionMatch> savedMatches = new ArrayList<>();
        for (BankMatchLineRequest lineReq : request.getLines()) {
            JournalEntryLine line = lockedLines.get(lineReq.getJournalEntryLineId());
            JournalEntry je = lockedEntries.get(line.getJournalEntry().getId());
            BigDecimal reqAmt = validatePositiveExactAmount(lineReq.getMatchedAmount());

            validateBookLineEligibility(je, line, bankAccount, tx.getDirection());

            BigDecimal eligibleLineAmt = eligibleLineAmount(line);
            BigDecimal activeLineMatched = scaleExact(matchRepository.sumActiveMatchedForJournalLine(organizationId, line.getId()));
            BigDecimal lineRemaining = eligibleLineAmt.subtract(activeLineMatched);
            if (reqAmt.compareTo(lineRemaining) > 0) {
                throw new IllegalArgumentException(
                        "Requested match amount (" + reqAmt + ") exceeds remaining unmatched book amount (" + lineRemaining + ") for entry " + je.getEntryNumber());
            }

            BankTransactionMatch match = new BankTransactionMatch();
            match.setOrganizationId(organizationId);
            match.setBankAccountId(bankAccount.getId());
            match.setBankStatementTransactionId(tx.getId());
            match.setJournalEntryId(je.getId());
            match.setJournalEntryLineId(line.getId());
            match.setMatchedAmount(reqAmt);
            match.setStatus(BankMatchStatus.ACTIVE);
            match.setMatchSource(lineReq.getMatchSource() != null ? lineReq.getMatchSource() : BankMatchSource.MANUAL);
            match.setNotes(lineReq.getNotes() != null && !lineReq.getNotes().isBlank() ? lineReq.getNotes().trim() : null);
            match.setCreatedBy(actorUserId);
            savedMatches.add(matchRepository.save(match));
        }

        BigDecimal newTxMatched = activeTxMatched.add(totalRequested);
        tx.setMatchedAmount(newTxMatched);
        tx.setStatus(resolveTransactionStatus(txAmount, newTxMatched));
        transactionRepository.save(tx);

        auditLogService.logEvent(
                organizationId,
                actorUserId,
                actorEmail,
                "BANK_TRANSACTION_MATCHED",
                "Matched statement transaction " + tx.getId() + " (" + tx.getDirection() + " " + totalRequested +
                        ") against " + savedMatches.size() + " book line(s)");

        return enrichMatchResponses(organizationId, savedMatches, Map.of(tx.getId(), tx), lockedEntries, lockedLines);
    }

    @Transactional
    public BankTransactionMatchResponse reverseMatch(
            UUID organizationId,
            UUID matchId,
            BankMatchReverseRequest request,
            UUID actorUserId,
            String actorEmail) {
        String reason = request != null && request.getReason() != null ? request.getReason().trim() : "";
        if (reason.isBlank()) {
            throw new IllegalArgumentException("Reversal reason is required");
        }

        BankTransactionMatch lookup = matchRepository.findByIdAndOrganizationId(matchId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank transaction match not found: " + matchId));

        // Deterministic lock order: StatementTransaction -> JournalEntry -> JournalEntryLine -> Match
        BankStatementTransaction tx = transactionRepository.findByIdAndOrganizationIdForUpdate(
                        lookup.getBankStatementTransactionId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank statement transaction not found"));
        JournalEntry je = journalEntryRepository.findByIdAndOrganizationIdForUpdate(lookup.getJournalEntryId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Journal entry not found"));
        JournalEntryLine line = journalEntryLineRepository.findByIdAndOrganizationIdForUpdate(lookup.getJournalEntryLineId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Journal entry line not found"));
        BankTransactionMatch match = matchRepository.findByIdAndOrganizationIdForUpdate(matchId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank transaction match not found: " + matchId));

        if (match.getStatus() == BankMatchStatus.REVERSED) {
            throw new IllegalStateException("Bank transaction match is already reversed");
        }

        match.setStatus(BankMatchStatus.REVERSED);
        match.setReversedBy(actorUserId);
        match.setReversedAt(OffsetDateTime.now());
        match.setReversalReason(reason);
        BankTransactionMatch saved = matchRepository.saveAndFlush(match);

        BigDecimal remainingMatched = scaleExact(matchRepository.sumActiveMatchedForTransaction(organizationId, tx.getId()));
        tx.setMatchedAmount(remainingMatched);
        if (tx.getStatus() != BankTransactionStatus.IGNORED) {
            tx.setStatus(resolveTransactionStatus(scaleExact(tx.getAmount()), remainingMatched));
        }
        transactionRepository.save(tx);

        auditLogService.logEvent(
                organizationId,
                actorUserId,
                actorEmail,
                "BANK_TRANSACTION_UNMATCHED",
                "Reversed bank match " + saved.getId() + " (Amount: " + saved.getMatchedAmount() + ", Reason: " + reason + ")");

        return enrichMatchResponses(
                organizationId,
                List.of(saved),
                Map.of(tx.getId(), tx),
                Map.of(je.getId(), je),
                Map.of(line.getId(), line)).get(0);
    }

    @Transactional(readOnly = true)
    public List<BankTransactionMatchResponse> listMatchesForTransaction(UUID organizationId, UUID transactionId) {
        BankStatementTransaction tx = transactionRepository.findByIdAndOrganizationId(transactionId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank statement transaction not found: " + transactionId));
        List<BankTransactionMatch> matches = matchRepository
                .findByOrganizationIdAndBankStatementTransactionIdOrderByCreatedAtDesc(organizationId, tx.getId());
        return enrichMatchesFromRepositories(organizationId, matches);
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<BankTransactionMatchResponse> listMatchesForAccount(
            UUID organizationId,
            UUID bankAccountId,
            BankMatchStatus status,
            int page,
            int size) {
        requireBankAccount(organizationId, bankAccountId);
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100));
        Page<BankTransactionMatch> matchPage = status != null
                ? matchRepository.findByOrganizationIdAndBankAccountIdAndStatusOrderByCreatedAtDesc(
                        organizationId, bankAccountId, status, pageable)
                : matchRepository.findByOrganizationIdAndBankAccountIdOrderByCreatedAtDesc(
                        organizationId, bankAccountId, pageable);
        List<BankTransactionMatchResponse> content = enrichMatchesFromRepositories(organizationId, matchPage.getContent());
        return new PaginatedResponse<>(
                content,
                matchPage.getNumber(),
                matchPage.getSize(),
                matchPage.getTotalElements(),
                matchPage.getTotalPages(),
                matchPage.isLast());
    }

    @Transactional(readOnly = true)
    public BankMatchingSummaryResponse getMatchingSummary(UUID organizationId, UUID bankAccountId) {
        BankAccount account = requireBankAccount(organizationId, bankAccountId);
        BankMatchingSummaryResponse summary = new BankMatchingSummaryResponse();
        summary.setBankAccountId(account.getId());

        List<Object[]> txRows = transactionRepository.summarizeByStatusForAccount(organizationId, account.getId());
        long totalTx = 0;
        BigDecimal totalStmtAmt = BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY);
        BigDecimal matchedStmtAmt = BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY);
        for (Object[] row : txRows) {
            BankTransactionStatus st = (BankTransactionStatus) row[0];
            long count = ((Number) row[1]).longValue();
            BigDecimal amt = scaleExact((BigDecimal) row[2]);
            BigDecimal matched = scaleExact((BigDecimal) row[3]);
            totalTx += count;
            if (st == BankTransactionStatus.UNMATCHED) summary.setUnmatchedCount(count);
            else if (st == BankTransactionStatus.PARTIAL) summary.setPartialCount(count);
            else if (st == BankTransactionStatus.MATCHED) summary.setMatchedCount(count);
            else if (st == BankTransactionStatus.IGNORED) summary.setIgnoredCount(count);
            if (st != BankTransactionStatus.IGNORED) {
                totalStmtAmt = totalStmtAmt.add(amt);
                matchedStmtAmt = matchedStmtAmt.add(matched);
            }
        }
        summary.setTotalTransactions(totalTx);
        summary.setTotalStatementAmount(totalStmtAmt);
        summary.setMatchedStatementAmount(matchedStmtAmt);
        summary.setUnmatchedStatementAmount(totalStmtAmt.subtract(matchedStmtAmt));

        List<BookEntryCandidateResponse> bookCandidates = loadEligibleBookCandidates(organizationId, account.getLedgerAccountId());
        BigDecimal totalBook = BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY);
        BigDecimal matchedBook = BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY);
        for (BookEntryCandidateResponse c : bookCandidates) {
            totalBook = totalBook.add(c.getLineAmount());
            matchedBook = matchedBook.add(c.getMatchedAmount());
        }
        summary.setEligibleBookEntriesCount(bookCandidates.size());
        summary.setTotalBookAmount(totalBook);
        summary.setMatchedBookAmount(matchedBook);
        summary.setUnmatchedBookAmount(totalBook.subtract(matchedBook));
        return summary;
    }

    private BankAccount requireBankAccount(UUID organizationId, UUID bankAccountId) {
        return bankAccountRepository.findByIdAndOrganizationId(bankAccountId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank account not found: " + bankAccountId));
    }

    private void validateBookLineEligibility(
            JournalEntry je,
            JournalEntryLine line,
            BankAccount bankAccount,
            BankTransactionDirection txDirection) {
        if (je.getStatus() != JournalEntryStatus.POSTED
                || je.getReversalOfEntryId() != null
                || je.getReversedByEntryId() != null) {
            throw new IllegalStateException(
                    "Journal entry " + je.getEntryNumber() + " is not an eligible posted unreversed entry");
        }
        if (!bankAccount.getLedgerAccountId().equals(line.getAccountId())) {
            throw new IllegalArgumentException(
                    "Journal entry line does not belong to the bank account's linked ledger account");
        }
        BankTransactionDirection expected = expectedStatementDirectionForLine(line);
        if (expected == null) {
            throw new IllegalArgumentException("Journal entry line does not have a valid one-sided debit or credit amount");
        }
        if (expected != txDirection) {
            throw new IllegalArgumentException(
                    "Direction mismatch: statement " + txDirection + " requires a bank-ledger " +
                            (txDirection == BankTransactionDirection.CREDIT ? "DEBIT" : "CREDIT") + " line");
        }
    }

    private List<BookEntryCandidateResponse> loadEligibleBookCandidates(UUID organizationId, UUID ledgerAccountId) {
        List<JournalEntryLine> lines = journalEntryLineRepository.findEligiblePostedBankLines(organizationId, ledgerAccountId);
        if (lines.isEmpty()) {
            return List.of();
        }
        List<UUID> lineIds = lines.stream().map(JournalEntryLine::getId).toList();
        Map<UUID, BigDecimal> matchedByLine = new HashMap<>();
        for (Object[] row : matchRepository.sumActiveMatchedByJournalLineIds(organizationId, lineIds)) {
            matchedByLine.put((UUID) row[0], scaleExact((BigDecimal) row[1]));
        }

        Set<UUID> voucherIds = lines.stream()
                .map(l -> l.getJournalEntry().getSourceVoucherId())
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, AccountingVoucher> vouchersById = voucherIds.isEmpty()
                ? Map.of()
                : voucherRepository.findAllById(voucherIds).stream()
                        .filter(v -> organizationId.equals(v.getOrganizationId()))
                        .collect(Collectors.toMap(AccountingVoucher::getId, v -> v));

        List<BookEntryCandidateResponse> result = new ArrayList<>();
        for (JournalEntryLine line : lines) {
            BankTransactionDirection expectedDir = expectedStatementDirectionForLine(line);
            if (expectedDir == null) {
                continue;
            }
            JournalEntry je = line.getJournalEntry();
            BigDecimal lineAmt = eligibleLineAmount(line);
            BigDecimal matchedAmt = matchedByLine.getOrDefault(line.getId(), BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY));
            BigDecimal unmatchedAmt = lineAmt.subtract(matchedAmt);

            BookEntryCandidateResponse dto = new BookEntryCandidateResponse();
            dto.setJournalEntryId(je.getId());
            dto.setJournalEntryLineId(line.getId());
            dto.setEntryNumber(je.getEntryNumber());
            dto.setEntryDate(je.getEntryDate());
            dto.setReferenceNumber(je.getReferenceNumber());
            dto.setDescription(line.getDescription() != null && !line.getDescription().isBlank()
                    ? line.getDescription()
                    : je.getDescription());
            if (je.getSourceVoucherId() != null) {
                AccountingVoucher v = vouchersById.get(je.getSourceVoucherId());
                if (v != null) {
                    dto.setVoucherId(v.getId());
                    dto.setVoucherNumber(v.getVoucherNumber());
                    dto.setVoucherType(v.getVoucherType() != null ? v.getVoucherType().name() : null);
                }
            }
            dto.setBookSide(expectedDir == BankTransactionDirection.CREDIT ? "DEBIT" : "CREDIT");
            dto.setExpectedStatementDirection(expectedDir);
            dto.setLineAmount(lineAmt);
            dto.setMatchedAmount(matchedAmt);
            dto.setUnmatchedAmount(unmatchedAmt.max(BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY)));
            result.add(dto);
        }
        return result;
    }

    private List<BankTransactionMatchResponse> enrichMatchesFromRepositories(
            UUID organizationId, List<BankTransactionMatch> matches) {
        if (matches.isEmpty()) {
            return List.of();
        }
        Set<UUID> txIds = matches.stream().map(BankTransactionMatch::getBankStatementTransactionId).collect(Collectors.toSet());
        Set<UUID> jeIds = matches.stream().map(BankTransactionMatch::getJournalEntryId).collect(Collectors.toSet());
        Set<UUID> lineIds = matches.stream().map(BankTransactionMatch::getJournalEntryLineId).collect(Collectors.toSet());

        Map<UUID, BankStatementTransaction> txMap = transactionRepository.findAllById(txIds).stream()
                .filter(t -> organizationId.equals(t.getOrganizationId()))
                .collect(Collectors.toMap(BankStatementTransaction::getId, t -> t));
        Map<UUID, JournalEntry> jeMap = journalEntryRepository.findAllById(jeIds).stream()
                .filter(j -> organizationId.equals(j.getOrganizationId()))
                .collect(Collectors.toMap(JournalEntry::getId, j -> j));
        Map<UUID, JournalEntryLine> lineMap = journalEntryLineRepository.findAllById(lineIds).stream()
                .collect(Collectors.toMap(JournalEntryLine::getId, l -> l));

        return enrichMatchResponses(organizationId, matches, txMap, jeMap, lineMap);
    }

    private List<BankTransactionMatchResponse> enrichMatchResponses(
            UUID organizationId,
            List<BankTransactionMatch> matches,
            Map<UUID, BankStatementTransaction> txMap,
            Map<UUID, JournalEntry> jeMap,
            Map<UUID, JournalEntryLine> lineMap) {
        Set<UUID> voucherIds = jeMap.values().stream()
                .map(JournalEntry::getSourceVoucherId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, AccountingVoucher> voucherMap = voucherIds.isEmpty()
                ? Map.of()
                : voucherRepository.findAllById(voucherIds).stream()
                        .filter(v -> organizationId.equals(v.getOrganizationId()))
                        .collect(Collectors.toMap(AccountingVoucher::getId, v -> v));

        List<BankTransactionMatchResponse> out = new ArrayList<>();
        for (BankTransactionMatch m : matches) {
            BankTransactionMatchResponse r = new BankTransactionMatchResponse();
            r.setId(m.getId());
            r.setBankAccountId(m.getBankAccountId());
            r.setBankStatementTransactionId(m.getBankStatementTransactionId());
            r.setJournalEntryId(m.getJournalEntryId());
            r.setJournalEntryLineId(m.getJournalEntryLineId());
            r.setMatchedAmount(scaleExact(m.getMatchedAmount()));
            r.setStatus(m.getStatus());
            r.setMatchSource(m.getMatchSource());
            r.setNotes(m.getNotes());
            r.setCreatedBy(m.getCreatedBy());
            r.setCreatedAt(m.getCreatedAt());
            r.setReversedBy(m.getReversedBy());
            r.setReversedAt(m.getReversedAt());
            r.setReversalReason(m.getReversalReason());

            BankStatementTransaction tx = txMap.get(m.getBankStatementTransactionId());
            if (tx != null) {
                r.setTransactionDate(tx.getTransactionDate());
                r.setTransactionDescription(tx.getDescription());
                r.setTransactionReference(tx.getReferenceNumber());
                r.setTransactionDirection(tx.getDirection());
                r.setTransactionAmount(scaleExact(tx.getAmount()));
            }
            JournalEntry je = jeMap.get(m.getJournalEntryId());
            if (je != null) {
                r.setEntryNumber(je.getEntryNumber());
                r.setEntryDate(je.getEntryDate());
                r.setEntryReference(je.getReferenceNumber());
                if (je.getSourceVoucherId() != null) {
                    AccountingVoucher v = voucherMap.get(je.getSourceVoucherId());
                    if (v != null) {
                        r.setVoucherId(v.getId());
                        r.setVoucherNumber(v.getVoucherNumber());
                        r.setVoucherType(v.getVoucherType() != null ? v.getVoucherType().name() : null);
                    }
                }
            }
            JournalEntryLine line = lineMap.get(m.getJournalEntryLineId());
            if (line != null) {
                r.setBookLineDescription(line.getDescription());
                BankTransactionDirection dir = expectedStatementDirectionForLine(line);
                r.setBookSide(dir == BankTransactionDirection.CREDIT ? "DEBIT" : "CREDIT");
                r.setBookLineAmount(eligibleLineAmount(line));
            }
            out.add(r);
        }
        return out;
    }

    private static BankTransactionStatus resolveTransactionStatus(BigDecimal txAmount, BigDecimal matchedAmount) {
        if (matchedAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return BankTransactionStatus.UNMATCHED;
        }
        if (matchedAmount.compareTo(txAmount) >= 0) {
            return BankTransactionStatus.MATCHED;
        }
        return BankTransactionStatus.PARTIAL;
    }

    private static BigDecimal validatePositiveExactAmount(BigDecimal raw) {
        if (raw == null || raw.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Matched amount must be positive");
        }
        if (raw.stripTrailingZeros().scale() > SCALE) {
            throw new IllegalArgumentException("Matched amount cannot exceed 4 decimal places");
        }
        return raw.setScale(SCALE, RoundingMode.UNNECESSARY);
    }

    private static BigDecimal scaleExact(BigDecimal raw) {
        if (raw == null) {
            return BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY);
        }
        return raw.setScale(SCALE, RoundingMode.UNNECESSARY);
    }

    private static boolean matchesSearch(BookEntryCandidateResponse c, String searchLower) {
        return (c.getEntryNumber() != null && c.getEntryNumber().toLowerCase().contains(searchLower))
                || (c.getVoucherNumber() != null && c.getVoucherNumber().toLowerCase().contains(searchLower))
                || (c.getReferenceNumber() != null && c.getReferenceNumber().toLowerCase().contains(searchLower))
                || (c.getDescription() != null && c.getDescription().toLowerCase().contains(searchLower));
    }

    private static boolean hasReferenceSimilarity(String txRef, BookEntryCandidateResponse c) {
        if (txRef == null || txRef.isBlank()) return false;
        String normTx = txRef.trim().toLowerCase();
        if (normTx.length() < 3) return false;
        return containsNormalized(c.getReferenceNumber(), normTx)
                || containsNormalized(c.getVoucherNumber(), normTx)
                || containsNormalized(c.getEntryNumber(), normTx);
    }

    private static boolean containsNormalized(String candidate, String normTx) {
        if (candidate == null || candidate.isBlank()) return false;
        String normCand = candidate.trim().toLowerCase();
        return normCand.contains(normTx) || normTx.contains(normCand);
    }

    private static boolean hasDescriptionSimilarity(String txDesc, String bookDesc) {
        if (txDesc == null || txDesc.isBlank() || bookDesc == null || bookDesc.isBlank()) return false;
        Set<String> txTokens = Arrays.stream(txDesc.toLowerCase().split("[^a-z0-9]+"))
                .filter(s -> s.length() >= 4)
                .collect(Collectors.toSet());
        if (txTokens.isEmpty()) return false;
        for (String token : bookDesc.toLowerCase().split("[^a-z0-9]+")) {
            if (token.length() >= 4 && txTokens.contains(token)) {
                return true;
            }
        }
        return false;
    }
}
