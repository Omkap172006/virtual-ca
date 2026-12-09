package com.virtualca.service.accounting;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.banking.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.accounting.*;
import com.virtualca.service.AuditLogService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class BankReconciliationService {

    private static final int SCALE = 4;

    private final BankAccountRepository bankAccountRepository;
    private final ChartOfAccountRepository chartOfAccountRepository;
    private final BankStatementTransactionRepository transactionRepository;
    private final BankTransactionMatchRepository matchRepository;
    private final JournalEntryLineRepository journalEntryLineRepository;
    private final BankReconciliationRepository reconciliationRepository;
    private final BankReconciliationItemRepository reconciliationItemRepository;
    private final AuditLogService auditLogService;

    public BankReconciliationService(
            BankAccountRepository bankAccountRepository,
            ChartOfAccountRepository chartOfAccountRepository,
            BankStatementTransactionRepository transactionRepository,
            BankTransactionMatchRepository matchRepository,
            JournalEntryLineRepository journalEntryLineRepository,
            BankReconciliationRepository reconciliationRepository,
            BankReconciliationItemRepository reconciliationItemRepository,
            AuditLogService auditLogService) {
        this.bankAccountRepository = bankAccountRepository;
        this.chartOfAccountRepository = chartOfAccountRepository;
        this.transactionRepository = transactionRepository;
        this.matchRepository = matchRepository;
        this.journalEntryLineRepository = journalEntryLineRepository;
        this.reconciliationRepository = reconciliationRepository;
        this.reconciliationItemRepository = reconciliationItemRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public BankReconciliationResponse previewReconciliation(
            UUID organizationId,
            UUID bankAccountId,
            LocalDate asOfDate,
            BigDecimal statementOpeningBalance,
            BigDecimal statementClosingBalance) {
        LocalDate effectiveDate = asOfDate != null ? asOfDate : LocalDate.now();
        BankAccount account = requireBankAccount(organizationId, bankAccountId);
        ComputedSnapshot snap = computeSnapshot(
                organizationId, account, effectiveDate, statementOpeningBalance, statementClosingBalance);
        return snap.toPreviewResponse(account);
    }

    @Transactional
    public BankReconciliationResponse createDraft(
            UUID organizationId,
            UUID bankAccountId,
            BankReconciliationCreateRequest request,
            UUID actorUserId,
            String actorEmail) {
        if (request == null || request.getStatementClosingBalance() == null) {
            throw new IllegalArgumentException("Statement closing balance is required to create a reconciliation draft");
        }
        LocalDate effectiveDate = request.getAsOfDate() != null ? request.getAsOfDate() : LocalDate.now();
        BankAccount account = bankAccountRepository.findByIdAndOrganizationIdForUpdate(bankAccountId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank account not found: " + bankAccountId));

        ComputedSnapshot snap = computeSnapshot(
                organizationId,
                account,
                effectiveDate,
                request.getStatementOpeningBalance(),
                request.getStatementClosingBalance());

        BankReconciliation rec = new BankReconciliation();
        rec.setOrganizationId(organizationId);
        rec.setBankAccountId(account.getId());
        rec.setAsOfDate(effectiveDate);
        rec.setStatementOpeningBalance(snap.statementOpeningBalance);
        rec.setStatementClosingBalance(snap.statementClosingBalance);
        rec.setBookBalance(snap.bookBalance);
        rec.setDepositsInTransit(snap.depositsInTransit);
        rec.setOutstandingPayments(snap.outstandingPayments);
        rec.setUnrecordedStatementCredits(snap.unrecordedStatementCredits);
        rec.setUnrecordedStatementDebits(snap.unrecordedStatementDebits);
        rec.setAdjustedStatementBalance(snap.adjustedStatementBalance);
        rec.setAdjustedBookBalance(snap.adjustedBookBalance);
        rec.setDifferenceAmount(snap.differenceAmount);
        rec.setMatchedAmountTotal(snap.matchedAmountTotal);
        rec.setStatus(BankReconciliationStatus.DRAFT);
        rec.setNotes(request.getNotes() != null && !request.getNotes().isBlank() ? request.getNotes().trim() : null);
        rec.setSnapshotFingerprint(snap.fingerprint);
        rec.setCreatedBy(actorUserId);
        BankReconciliation savedRec = reconciliationRepository.save(rec);

        List<BankReconciliationItem> itemsToSave = new ArrayList<>();
        for (BankReconciliationItemResponse itemDto : snap.items) {
            BankReconciliationItem item = new BankReconciliationItem();
            item.setOrganizationId(organizationId);
            item.setReconciliationId(savedRec.getId());
            item.setClassification(itemDto.getClassification());
            item.setBankStatementTransactionId(itemDto.getBankStatementTransactionId());
            item.setJournalEntryId(itemDto.getJournalEntryId());
            item.setJournalEntryLineId(itemDto.getJournalEntryLineId());
            item.setItemDate(itemDto.getItemDate());
            item.setDirection(itemDto.getDirection());
            item.setOriginalAmount(itemDto.getOriginalAmount());
            item.setReconciledAmount(itemDto.getReconciledAmount());
            item.setReferenceNumber(itemDto.getReferenceNumber());
            item.setDescription(itemDto.getDescription());
            itemsToSave.add(item);
        }
        List<BankReconciliationItem> savedItems = reconciliationItemRepository.saveAll(itemsToSave);

        auditLogService.logEvent(
                organizationId,
                actorUserId,
                actorEmail,
                "BANK_RECONCILIATION_DRAFT_CREATED",
                "Created BRS draft " + savedRec.getId() + " for bank account " + account.getId() +
                        " as of " + effectiveDate + " (Difference: " + savedRec.getDifferenceAmount() + ")");

        return toDetailResponse(savedRec, account, savedItems);
    }

    @Transactional
    public BankReconciliationResponse finalizeReconciliation(
            UUID organizationId,
            UUID reconciliationId,
            BankReconciliationFinalizeRequest request,
            UUID actorUserId,
            String actorEmail) {
        BankReconciliation rec = reconciliationRepository.findByIdAndOrganizationIdForUpdate(reconciliationId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank reconciliation not found: " + reconciliationId));
        BankAccount account = bankAccountRepository.findByIdAndOrganizationIdForUpdate(rec.getBankAccountId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank account not found: " + rec.getBankAccountId()));

        if (rec.getStatus() == BankReconciliationStatus.FINALIZED) {
            throw new IllegalStateException("Bank reconciliation is already finalized");
        }

        // Detect stale draft by recomputing live snapshot fingerprint as of rec.getAsOfDate()
        ComputedSnapshot liveSnap = computeSnapshot(
                organizationId, account, rec.getAsOfDate(), rec.getStatementOpeningBalance(), rec.getStatementClosingBalance());
        if (!liveSnap.fingerprint.equals(rec.getSnapshotFingerprint())) {
            throw new IllegalStateException(
                    "Reconciliation draft is stale because underlying statement transactions, book entries, or matches changed; create a new reconciliation.");
        }

        if (scale(rec.getDifferenceAmount()).compareTo(BigDecimal.ZERO) != 0) {
            boolean confirmed = request != null && request.isConfirmDifference();
            String reason = request != null && request.getDiscrepancyReason() != null
                    ? request.getDiscrepancyReason().trim()
                    : "";
            if (!confirmed || reason.isBlank()) {
                throw new IllegalArgumentException(
                        "Cannot finalize reconciliation with an unexplained difference (" + rec.getDifferenceAmount() +
                                "); provide a discrepancy reason and confirm.");
            }
            rec.setDiscrepancyReason(reason);
        }

        rec.setStatus(BankReconciliationStatus.FINALIZED);
        rec.setFinalizedBy(actorUserId);
        rec.setFinalizedAt(OffsetDateTime.now());
        BankReconciliation saved = reconciliationRepository.saveAndFlush(rec);

        List<BankReconciliationItem> items = reconciliationItemRepository
                .findByOrganizationIdAndReconciliationIdOrderByItemDateAscIdAsc(organizationId, saved.getId());

        auditLogService.logEvent(
                organizationId,
                actorUserId,
                actorEmail,
                "BANK_RECONCILIATION_FINALIZED",
                "Finalized BRS " + saved.getId() + " for bank account " + account.getId() +
                        " as of " + saved.getAsOfDate() + " (Difference: " + saved.getDifferenceAmount() + ")");

        return toDetailResponse(saved, account, items);
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<BankReconciliationResponse> listReconciliations(
            UUID organizationId, UUID bankAccountId, int page, int size) {
        BankAccount account = requireBankAccount(organizationId, bankAccountId);
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100));
        Page<BankReconciliation> recPage = reconciliationRepository
                .findByOrganizationIdAndBankAccountIdOrderByAsOfDateDescCreatedAtDesc(organizationId, bankAccountId, pageable);
        List<BankReconciliationResponse> content = recPage.getContent().stream()
                .map(r -> toDetailResponse(r, account, List.of()))
                .toList();
        return new PaginatedResponse<>(
                content,
                recPage.getNumber(),
                recPage.getSize(),
                recPage.getTotalElements(),
                recPage.getTotalPages(),
                recPage.isLast());
    }

    @Transactional(readOnly = true)
    public BankReconciliationResponse getReconciliation(UUID organizationId, UUID reconciliationId) {
        BankReconciliation rec = reconciliationRepository.findByIdAndOrganizationId(reconciliationId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank reconciliation not found: " + reconciliationId));
        BankAccount account = requireBankAccount(organizationId, rec.getBankAccountId());
        List<BankReconciliationItem> items = reconciliationItemRepository
                .findByOrganizationIdAndReconciliationIdOrderByItemDateAscIdAsc(organizationId, rec.getId());
        return toDetailResponse(rec, account, items);
    }

    @Transactional(readOnly = true)
    public byte[] exportReconciliationCsv(UUID organizationId, UUID reconciliationId) {
        BankReconciliationResponse detail = getReconciliation(organizationId, reconciliationId);
        StringBuilder sb = new StringBuilder();
        sb.append("Bank Reconciliation Statement\n");
        sb.append("Bank Account,").append(csvCell(detail.getBankName() + " (" + detail.getAccountNumberMasked() + ")")).append("\n");
        sb.append("As Of Date,").append(detail.getAsOfDate()).append("\n");
        sb.append("Status,").append(detail.getStatus()).append("\n");
        sb.append("Statement Closing Balance,").append(detail.getStatementClosingBalance()).append("\n");
        sb.append("Book Balance,").append(detail.getBookBalance()).append("\n");
        sb.append("Deposits In Transit,").append(detail.getDepositsInTransit()).append("\n");
        sb.append("Outstanding Payments,").append(detail.getOutstandingPayments()).append("\n");
        sb.append("Unrecorded Statement Credits,").append(detail.getUnrecordedStatementCredits()).append("\n");
        sb.append("Unrecorded Statement Debits,").append(detail.getUnrecordedStatementDebits()).append("\n");
        sb.append("Adjusted Statement Balance,").append(detail.getAdjustedStatementBalance()).append("\n");
        sb.append("Adjusted Book Balance,").append(detail.getAdjustedBookBalance()).append("\n");
        sb.append("Difference Amount,").append(detail.getDifferenceAmount()).append("\n\n");
        sb.append("Classification,Date,Direction,Original Amount,Reconciled/Unmatched Amount,Reference,Description\n");
        for (BankReconciliationItemResponse item : detail.getItems()) {
            sb.append(item.getClassification()).append(",")
              .append(item.getItemDate()).append(",")
              .append(item.getDirection()).append(",")
              .append(item.getOriginalAmount()).append(",")
              .append(item.getReconciledAmount()).append(",")
              .append(csvCell(item.getReferenceNumber())).append(",")
              .append(csvCell(item.getDescription())).append("\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private ComputedSnapshot computeSnapshot(
            UUID organizationId,
            BankAccount account,
            LocalDate asOfDate,
            BigDecimal userOpeningBalance,
            BigDecimal userClosingBalance) {
        ChartOfAccount coa = chartOfAccountRepository.findById(account.getLedgerAccountId())
                .filter(a -> organizationId.equals(a.getOrganizationId()))
                .orElseThrow(() -> new ResourceNotFoundException("Linked Chart of Accounts ledger not found"));

        BigDecimal coaOpen = scale(coa.getOpeningBalance());
        BigDecimal postedNet = scale(journalEntryLineRepository.sumPostedNetBalanceForAccountUpTo(
                organizationId, account.getLedgerAccountId(), asOfDate));
        BigDecimal bookBalance = coaOpen.add(postedNet);

        List<BankStatementTransaction> stmtTxs = transactionRepository
                .findByOrganizationIdAndBankAccountIdAndTransactionDateLessThanEqualOrderByTransactionDateAscRowNumberAsc(
                        organizationId, account.getId(), asOfDate)
                .stream()
                .filter(t -> t.getStatus() != BankTransactionStatus.IGNORED)
                .toList();

        List<JournalEntryLine> bookLines = journalEntryLineRepository
                .findEligiblePostedBankLinesUpTo(organizationId, account.getLedgerAccountId(), asOfDate);

        Map<UUID, BankStatementTransaction> txMap = stmtTxs.stream()
                .collect(Collectors.toMap(BankStatementTransaction::getId, t -> t));
        Map<UUID, JournalEntryLine> lineMap = bookLines.stream()
                .collect(Collectors.toMap(JournalEntryLine::getId, l -> l));

        List<BankTransactionMatch> activeMatches = matchRepository
                .findByOrganizationIdAndBankAccountIdAndStatus(organizationId, account.getId(), BankMatchStatus.ACTIVE)
                .stream()
                .filter(m -> txMap.containsKey(m.getBankStatementTransactionId()) && lineMap.containsKey(m.getJournalEntryLineId()))
                .sorted(Comparator.comparing(BankTransactionMatch::getId))
                .toList();

        Map<UUID, BigDecimal> matchedByTx = new HashMap<>();
        Map<UUID, BigDecimal> matchedByLine = new HashMap<>();
        BigDecimal matchedTotal = zero();
        List<BankReconciliationItemResponse> items = new ArrayList<>();

        for (BankTransactionMatch m : activeMatches) {
            BigDecimal amt = scale(m.getMatchedAmount());
            matchedTotal = matchedTotal.add(amt);
            matchedByTx.merge(m.getBankStatementTransactionId(), amt, BigDecimal::add);
            matchedByLine.merge(m.getJournalEntryLineId(), amt, BigDecimal::add);

            BankStatementTransaction tx = txMap.get(m.getBankStatementTransactionId());
            BankReconciliationItemResponse item = new BankReconciliationItemResponse();
            item.setClassification(BankReconciliationItemClassification.MATCHED);
            item.setBankStatementTransactionId(tx.getId());
            item.setJournalEntryId(m.getJournalEntryId());
            item.setJournalEntryLineId(m.getJournalEntryLineId());
            item.setItemDate(tx.getTransactionDate());
            item.setDirection(tx.getDirection());
            item.setOriginalAmount(scale(tx.getAmount()));
            item.setReconciledAmount(amt);
            item.setReferenceNumber(tx.getReferenceNumber());
            item.setDescription(tx.getDescription());
            items.add(item);
        }

        BigDecimal depositsInTransit = zero();
        BigDecimal outstandingPayments = zero();
        for (JournalEntryLine line : bookLines) {
            BankTransactionDirection expectedDir = BankTransactionMatchingService.expectedStatementDirectionForLine(line);
            if (expectedDir == null) continue;
            BigDecimal origAmt = scale(BankTransactionMatchingService.eligibleLineAmount(line));
            BigDecimal unmatched = origAmt.subtract(matchedByLine.getOrDefault(line.getId(), zero()));
            if (unmatched.compareTo(BigDecimal.ZERO) > 0) {
                JournalEntry je = line.getJournalEntry();
                BankReconciliationItemResponse item = new BankReconciliationItemResponse();
                item.setJournalEntryId(je.getId());
                item.setJournalEntryLineId(line.getId());
                item.setItemDate(je.getEntryDate());
                item.setDirection(expectedDir);
                item.setOriginalAmount(origAmt);
                item.setReconciledAmount(unmatched);
                item.setReferenceNumber(je.getReferenceNumber());
                item.setDescription(line.getDescription() != null && !line.getDescription().isBlank()
                        ? line.getDescription()
                        : je.getDescription());
                if (expectedDir == BankTransactionDirection.CREDIT) {
                    // Book-side bank debit (receipt) not yet reflected in bank statement
                    item.setClassification(BankReconciliationItemClassification.DEPOSIT_IN_TRANSIT);
                    depositsInTransit = depositsInTransit.add(unmatched);
                } else {
                    // Book-side bank credit (payment) not yet reflected in bank statement
                    item.setClassification(BankReconciliationItemClassification.OUTSTANDING_PAYMENT);
                    outstandingPayments = outstandingPayments.add(unmatched);
                }
                items.add(item);
            }
        }

        BigDecimal unrecordedCredits = zero();
        BigDecimal unrecordedDebits = zero();
        for (BankStatementTransaction tx : stmtTxs) {
            BigDecimal origAmt = scale(tx.getAmount());
            BigDecimal unmatched = origAmt.subtract(matchedByTx.getOrDefault(tx.getId(), zero()));
            if (unmatched.compareTo(BigDecimal.ZERO) > 0) {
                BankReconciliationItemResponse item = new BankReconciliationItemResponse();
                item.setBankStatementTransactionId(tx.getId());
                item.setItemDate(tx.getTransactionDate());
                item.setDirection(tx.getDirection());
                item.setOriginalAmount(origAmt);
                item.setReconciledAmount(unmatched);
                item.setReferenceNumber(tx.getReferenceNumber());
                item.setDescription(tx.getDescription());
                if (tx.getDirection() == BankTransactionDirection.CREDIT) {
                    item.setClassification(BankReconciliationItemClassification.UNRECORDED_STATEMENT_CREDIT);
                    unrecordedCredits = unrecordedCredits.add(unmatched);
                } else {
                    item.setClassification(BankReconciliationItemClassification.UNRECORDED_STATEMENT_DEBIT);
                    unrecordedDebits = unrecordedDebits.add(unmatched);
                }
                items.add(item);
            }
        }

        BigDecimal stmtClosing;
        String balanceSource;
        if (userClosingBalance != null) {
            stmtClosing = scale(userClosingBalance);
            balanceSource = "USER_ENTERED";
        } else {
            Optional<BigDecimal> inferred = findLastRunningBalance(stmtTxs);
            if (inferred.isPresent()) {
                stmtClosing = scale(inferred.get());
                balanceSource = "INFERRED_FROM_RUNNING_BALANCE";
            } else {
                stmtClosing = zero();
                balanceSource = "MISSING";
            }
        }

        // Canonical BRS Equation:
        // Adjusted Statement Balance = Statement Closing Balance + Deposits in Transit - Outstanding Payments
        // Adjusted Book Balance      = Book Balance + Unrecorded Statement Credits - Unrecorded Statement Debits
        // Difference                 = Adjusted Statement Balance - Adjusted Book Balance
        BigDecimal adjustedStatementBalance = stmtClosing.add(depositsInTransit).subtract(outstandingPayments);
        BigDecimal adjustedBookBalance = bookBalance.add(unrecordedCredits).subtract(unrecordedDebits);
        BigDecimal difference = adjustedStatementBalance.subtract(adjustedBookBalance);

        String fingerprint = computeFingerprint(asOfDate, bookBalance, stmtTxs, bookLines, activeMatches);

        return new ComputedSnapshot(
                asOfDate,
                userOpeningBalance != null ? scale(userOpeningBalance) : null,
                stmtClosing,
                balanceSource,
                bookBalance,
                depositsInTransit,
                outstandingPayments,
                unrecordedCredits,
                unrecordedDebits,
                adjustedStatementBalance,
                adjustedBookBalance,
                difference,
                matchedTotal,
                fingerprint,
                items
        );
    }

    private Optional<BigDecimal> findLastRunningBalance(List<BankStatementTransaction> stmtTxs) {
        for (int i = stmtTxs.size() - 1; i >= 0; i--) {
            if (stmtTxs.get(i).getRunningBalance() != null) {
                return Optional.of(stmtTxs.get(i).getRunningBalance());
            }
        }
        return Optional.empty();
    }

    private String computeFingerprint(
            LocalDate asOfDate,
            BigDecimal bookBalance,
            List<BankStatementTransaction> txs,
            List<JournalEntryLine> lines,
            List<BankTransactionMatch> matches) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            StringBuilder raw = new StringBuilder();
            raw.append(asOfDate).append("|").append(bookBalance).append("|");
            for (BankStatementTransaction t : txs) {
                raw.append("T:").append(t.getId()).append(":").append(t.getDirection()).append(":").append(scale(t.getAmount())).append(";");
            }
            for (JournalEntryLine l : lines) {
                raw.append("L:").append(l.getId()).append(":").append(scale(BankTransactionMatchingService.eligibleLineAmount(l))).append(";");
            }
            for (BankTransactionMatch m : matches) {
                raw.append("M:").append(m.getId()).append(":").append(scale(m.getMatchedAmount())).append(";");
            }
            byte[] hash = md.digest(raw.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to compute BRS snapshot fingerprint", ex);
        }
    }

    private BankReconciliationResponse toDetailResponse(
            BankReconciliation rec, BankAccount account, List<BankReconciliationItem> items) {
        BankReconciliationResponse r = new BankReconciliationResponse();
        r.setId(rec.getId());
        r.setBankAccountId(rec.getBankAccountId());
        r.setBankName(account.getBankName());
        r.setAccountNumberMasked(account.getAccountNumberMasked());
        r.setAsOfDate(rec.getAsOfDate());
        r.setStatementOpeningBalance(rec.getStatementOpeningBalance());
        r.setStatementClosingBalance(scale(rec.getStatementClosingBalance()));
        r.setStatementBalanceSource("USER_ENTERED");
        r.setBookBalance(scale(rec.getBookBalance()));
        r.setDepositsInTransit(scale(rec.getDepositsInTransit()));
        r.setOutstandingPayments(scale(rec.getOutstandingPayments()));
        r.setUnrecordedStatementCredits(scale(rec.getUnrecordedStatementCredits()));
        r.setUnrecordedStatementDebits(scale(rec.getUnrecordedStatementDebits()));
        r.setAdjustedStatementBalance(scale(rec.getAdjustedStatementBalance()));
        r.setAdjustedBookBalance(scale(rec.getAdjustedBookBalance()));
        r.setDifferenceAmount(scale(rec.getDifferenceAmount()));
        r.setMatchedAmountTotal(scale(rec.getMatchedAmountTotal()));
        r.setStatus(rec.getStatus());
        r.setNotes(rec.getNotes());
        r.setDiscrepancyReason(rec.getDiscrepancyReason());
        r.setCreatedBy(rec.getCreatedBy());
        r.setCreatedAt(rec.getCreatedAt());
        r.setFinalizedBy(rec.getFinalizedBy());
        r.setFinalizedAt(rec.getFinalizedAt());
        r.setItems(items.stream().map(i -> {
            BankReconciliationItemResponse dto = new BankReconciliationItemResponse();
            dto.setId(i.getId());
            dto.setClassification(i.getClassification());
            dto.setBankStatementTransactionId(i.getBankStatementTransactionId());
            dto.setJournalEntryId(i.getJournalEntryId());
            dto.setJournalEntryLineId(i.getJournalEntryLineId());
            dto.setItemDate(i.getItemDate());
            dto.setDirection(i.getDirection());
            dto.setOriginalAmount(scale(i.getOriginalAmount()));
            dto.setReconciledAmount(scale(i.getReconciledAmount()));
            dto.setReferenceNumber(i.getReferenceNumber());
            dto.setDescription(i.getDescription());
            return dto;
        }).toList());
        return r;
    }

    private BankAccount requireBankAccount(UUID organizationId, UUID bankAccountId) {
        return bankAccountRepository.findByIdAndOrganizationId(bankAccountId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank account not found: " + bankAccountId));
    }

    private static BigDecimal zero() {
        return BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY);
    }

    private static BigDecimal scale(BigDecimal val) {
        if (val == null) return zero();
        return val.setScale(SCALE, RoundingMode.HALF_UP);
    }

    private static String csvCell(String val) {
        if (val == null) return "";
        String sanitized = val;
        if (!sanitized.isEmpty()) {
            char first = sanitized.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                sanitized = "'" + sanitized;
            }
        }
        return "\"" + sanitized.replace("\"", "\"\"") + "\"";
    }

    private record ComputedSnapshot(
            LocalDate asOfDate,
            BigDecimal statementOpeningBalance,
            BigDecimal statementClosingBalance,
            String statementBalanceSource,
            BigDecimal bookBalance,
            BigDecimal depositsInTransit,
            BigDecimal outstandingPayments,
            BigDecimal unrecordedStatementCredits,
            BigDecimal unrecordedStatementDebits,
            BigDecimal adjustedStatementBalance,
            BigDecimal adjustedBookBalance,
            BigDecimal differenceAmount,
            BigDecimal matchedAmountTotal,
            String fingerprint,
            List<BankReconciliationItemResponse> items) {

        BankReconciliationResponse toPreviewResponse(BankAccount account) {
            BankReconciliationResponse r = new BankReconciliationResponse();
            r.setBankAccountId(account.getId());
            r.setBankName(account.getBankName());
            r.setAccountNumberMasked(account.getAccountNumberMasked());
            r.setAsOfDate(asOfDate);
            r.setStatementOpeningBalance(statementOpeningBalance);
            r.setStatementClosingBalance(statementClosingBalance);
            r.setStatementBalanceSource(statementBalanceSource);
            r.setBookBalance(bookBalance);
            r.setDepositsInTransit(depositsInTransit);
            r.setOutstandingPayments(outstandingPayments);
            r.setUnrecordedStatementCredits(unrecordedStatementCredits);
            r.setUnrecordedStatementDebits(unrecordedStatementDebits);
            r.setAdjustedStatementBalance(adjustedStatementBalance);
            r.setAdjustedBookBalance(adjustedBookBalance);
            r.setDifferenceAmount(differenceAmount);
            r.setMatchedAmountTotal(matchedAmountTotal);
            r.setStatus(BankReconciliationStatus.DRAFT);
            r.setItems(items);
            return r;
        }
    }
}
