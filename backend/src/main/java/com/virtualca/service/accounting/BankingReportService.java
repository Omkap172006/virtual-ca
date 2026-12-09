package com.virtualca.service.accounting;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.banking.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.*;
import com.virtualca.repository.accounting.*;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class BankingReportService {

    private static final int SCALE = 4;

    private final BankAccountRepository bankAccountRepository;
    private final ChartOfAccountRepository chartOfAccountRepository;
    private final JournalEntryLineRepository journalEntryLineRepository;
    private final BankStatementTransactionRepository transactionRepository;
    private final BankReconciliationRepository reconciliationRepository;
    private final BankReconciliationService reconciliationService;
    private final BankAdjustmentRepository adjustmentRepository;
    private final AccountingVoucherRepository voucherRepository;
    private final BankStatementService statementService;

    public BankingReportService(
            BankAccountRepository bankAccountRepository,
            ChartOfAccountRepository chartOfAccountRepository,
            JournalEntryLineRepository journalEntryLineRepository,
            BankStatementTransactionRepository transactionRepository,
            BankReconciliationRepository reconciliationRepository,
            BankReconciliationService reconciliationService,
            BankAdjustmentRepository adjustmentRepository,
            AccountingVoucherRepository voucherRepository,
            BankStatementService statementService) {
        this.bankAccountRepository = bankAccountRepository;
        this.chartOfAccountRepository = chartOfAccountRepository;
        this.journalEntryLineRepository = journalEntryLineRepository;
        this.transactionRepository = transactionRepository;
        this.reconciliationRepository = reconciliationRepository;
        this.reconciliationService = reconciliationService;
        this.adjustmentRepository = adjustmentRepository;
        this.voucherRepository = voucherRepository;
        this.statementService = statementService;
    }

    @Transactional(readOnly = true)
    public BankAccountActivityReportResponse getBankAccountActivity(
            UUID organizationId, UUID bankAccountId, LocalDate fromDate, LocalDate toDate) {
        LocalDate effectiveTo = toDate != null ? toDate : LocalDate.now();
        LocalDate effectiveFrom = fromDate != null ? fromDate : effectiveTo.withDayOfMonth(1);
        if (effectiveFrom.isAfter(effectiveTo)) {
            throw new IllegalArgumentException("fromDate cannot be after toDate");
        }

        BankAccount account = bankAccountRepository.findByIdAndOrganizationId(bankAccountId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank account not found: " + bankAccountId));
        ChartOfAccount coa = chartOfAccountRepository.findById(account.getLedgerAccountId())
                .filter(a -> organizationId.equals(a.getOrganizationId()))
                .orElseThrow(() -> new ResourceNotFoundException("Linked Chart of Accounts ledger not found"));

        BigDecimal coaOpen = scale(coa.getOpeningBalance());
        BigDecimal netBeforeFrom = scale(journalEntryLineRepository.sumPostedNetBalanceForAccountUpTo(
                organizationId, coa.getId(), effectiveFrom.minusDays(1)));
        BigDecimal openingBookBalance = coaOpen.add(netBeforeFrom);

        BigDecimal bookDebits = zero();
        BigDecimal bookCredits = zero();
        List<Object[]> jeSummary = journalEntryLineRepository.summarizePostedDebitsAndCreditsBetween(
                organizationId, coa.getId(), effectiveFrom, effectiveTo);
        if (!jeSummary.isEmpty() && jeSummary.get(0) != null) {
            bookDebits = scale((BigDecimal) jeSummary.get(0)[0]);
            bookCredits = scale((BigDecimal) jeSummary.get(0)[1]);
        }
        BigDecimal closingBookBalance = openingBookBalance.add(bookDebits).subtract(bookCredits);

        long txCount = 0;
        BigDecimal stmtCredits = zero();
        BigDecimal stmtDebits = zero();
        BigDecimal matchedStmt = zero();
        List<Object[]> stmtSummary = transactionRepository.summarizeActivityBetween(
                organizationId, account.getId(), effectiveFrom, effectiveTo);
        if (!stmtSummary.isEmpty() && stmtSummary.get(0) != null) {
            Object[] row = stmtSummary.get(0);
            txCount = ((Number) row[0]).longValue();
            stmtCredits = scale((BigDecimal) row[1]);
            stmtDebits = scale((BigDecimal) row[2]);
            matchedStmt = scale((BigDecimal) row[3]);
        }
        BigDecimal unmatchedStmt = stmtCredits.add(stmtDebits).subtract(matchedStmt).max(zero());

        BankAccountActivityReportResponse resp = new BankAccountActivityReportResponse();
        resp.setBankAccountId(account.getId());
        resp.setBankName(account.getBankName());
        resp.setAccountNumberMasked(account.getAccountNumberMasked());
        resp.setLedgerAccountId(coa.getId());
        resp.setLedgerAccountCode(coa.getAccountCode());
        resp.setLedgerAccountName(coa.getAccountName());
        resp.setFromDate(effectiveFrom);
        resp.setToDate(effectiveTo);
        resp.setOpeningBookBalance(openingBookBalance);
        resp.setBookDebits(bookDebits);
        resp.setBookCredits(bookCredits);
        resp.setClosingBookBalance(closingBookBalance);
        resp.setStatementTransactionCount(txCount);
        resp.setStatementCredits(stmtCredits);
        resp.setStatementDebits(stmtDebits);
        resp.setMatchedStatementAmount(matchedStmt);
        resp.setUnmatchedStatementAmount(unmatchedStmt);
        return resp;
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<BankStatementTransactionResponse> getTransactionRegisterReport(
            UUID organizationId,
            UUID bankAccountId,
            UUID importBatchId,
            BankTransactionDirection direction,
            BankTransactionStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            String search,
            int page,
            int size) {
        return statementService.listTransactions(
                organizationId, bankAccountId, importBatchId, direction, status, fromDate, toDate, search, page, size);
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<BankReconciliationResponse> getReconciliationHistoryReport(
            UUID organizationId, UUID bankAccountId, int page, int size) {
        if (bankAccountId != null) {
            return reconciliationService.listReconciliations(organizationId, bankAccountId, page, size);
        }
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100));
        Page<BankReconciliation> recPage = reconciliationRepository
                .findByOrganizationIdOrderByAsOfDateDescCreatedAtDesc(organizationId, pageable);
        Set<UUID> baIds = recPage.getContent().stream().map(BankReconciliation::getBankAccountId).collect(Collectors.toSet());
        Map<UUID, BankAccount> baMap = baIds.isEmpty()
                ? Map.of()
                : bankAccountRepository.findAllById(baIds).stream()
                        .filter(b -> organizationId.equals(b.getOrganizationId()))
                        .collect(Collectors.toMap(BankAccount::getId, b -> b));

        List<BankReconciliationResponse> content = recPage.getContent().stream().map(r -> {
            BankReconciliationResponse dto = new BankReconciliationResponse();
            dto.setId(r.getId());
            dto.setBankAccountId(r.getBankAccountId());
            BankAccount ba = baMap.get(r.getBankAccountId());
            if (ba != null) {
                dto.setBankName(ba.getBankName());
                dto.setAccountNumberMasked(ba.getAccountNumberMasked());
            }
            dto.setAsOfDate(r.getAsOfDate());
            dto.setStatementOpeningBalance(r.getStatementOpeningBalance());
            dto.setStatementClosingBalance(scale(r.getStatementClosingBalance()));
            dto.setBookBalance(scale(r.getBookBalance()));
            dto.setDepositsInTransit(scale(r.getDepositsInTransit()));
            dto.setOutstandingPayments(scale(r.getOutstandingPayments()));
            dto.setUnrecordedStatementCredits(scale(r.getUnrecordedStatementCredits()));
            dto.setUnrecordedStatementDebits(scale(r.getUnrecordedStatementDebits()));
            dto.setAdjustedStatementBalance(scale(r.getAdjustedStatementBalance()));
            dto.setAdjustedBookBalance(scale(r.getAdjustedBookBalance()));
            dto.setDifferenceAmount(scale(r.getDifferenceAmount()));
            dto.setMatchedAmountTotal(scale(r.getMatchedAmountTotal()));
            dto.setStatus(r.getStatus());
            dto.setNotes(r.getNotes());
            dto.setDiscrepancyReason(r.getDiscrepancyReason());
            dto.setCreatedBy(r.getCreatedBy());
            dto.setCreatedAt(r.getCreatedAt());
            dto.setFinalizedBy(r.getFinalizedBy());
            dto.setFinalizedAt(r.getFinalizedAt());
            return dto;
        }).toList();

        return new PaginatedResponse<>(
                content, recPage.getNumber(), recPage.getSize(), recPage.getTotalElements(), recPage.getTotalPages(), recPage.isLast());
    }

    @Transactional(readOnly = true)
    public BankReconciliationResponse getReconciliationDetailReport(UUID organizationId, UUID reconciliationId) {
        return reconciliationService.getReconciliation(organizationId, reconciliationId);
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<BankAdjustmentResponse> getAdjustmentHistoryReport(
            UUID organizationId,
            UUID bankAccountId,
            BankAdjustmentStatus status,
            BankAdjustmentCategory category,
            LocalDate fromDate,
            LocalDate toDate,
            int page,
            int size) {
        BankAccount account = bankAccountRepository.findByIdAndOrganizationId(bankAccountId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank account not found: " + bankAccountId));

        Specification<BankAdjustment> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("organizationId"), organizationId));
            predicates.add(cb.equal(root.get("bankAccountId"), account.getId()));
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            if (category != null) predicates.add(cb.equal(root.get("category"), category));
            if (fromDate != null) predicates.add(cb.greaterThanOrEqualTo(root.get("transactionDate"), fromDate));
            if (toDate != null) predicates.add(cb.lessThanOrEqualTo(root.get("transactionDate"), toDate));
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        PageRequest pageable = PageRequest.of(
                Math.max(0, page),
                Math.min(Math.max(1, size), 100),
                Sort.by(Sort.Order.desc("transactionDate"), Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Page<BankAdjustment> adjPage = adjustmentRepository.findAll(spec, pageable);

        Set<UUID> coaIds = adjPage.getContent().stream().map(BankAdjustment::getCounterpartAccountId).collect(Collectors.toSet());
        Set<UUID> vIds = adjPage.getContent().stream().map(BankAdjustment::getVoucherId).collect(Collectors.toSet());
        Map<UUID, ChartOfAccount> coaMap = coaIds.isEmpty()
                ? Map.of()
                : chartOfAccountRepository.findAllById(coaIds).stream()
                        .filter(c -> organizationId.equals(c.getOrganizationId()))
                        .collect(Collectors.toMap(ChartOfAccount::getId, c -> c));
        Map<UUID, AccountingVoucher> vMap = vIds.isEmpty()
                ? Map.of()
                : voucherRepository.findAllById(vIds).stream()
                        .filter(v -> organizationId.equals(v.getOrganizationId()))
                        .collect(Collectors.toMap(AccountingVoucher::getId, v -> v));

        List<BankAdjustmentResponse> content = adjPage.getContent().stream().map(a -> {
            BankAdjustmentResponse r = new BankAdjustmentResponse();
            r.setId(a.getId());
            r.setBankAccountId(a.getBankAccountId());
            r.setBankName(account.getBankName());
            r.setAccountNumberMasked(account.getAccountNumberMasked());
            r.setBankStatementTransactionId(a.getBankStatementTransactionId());
            r.setVoucherId(a.getVoucherId());
            AccountingVoucher v = vMap.get(a.getVoucherId());
            if (v != null) r.setVoucherNumber(v.getVoucherNumber());
            r.setJournalEntryId(a.getJournalEntryId());
            r.setCategory(a.getCategory());
            r.setDirection(a.getDirection());
            r.setCounterpartAccountId(a.getCounterpartAccountId());
            ChartOfAccount cp = coaMap.get(a.getCounterpartAccountId());
            if (cp != null) {
                r.setCounterpartAccountCode(cp.getAccountCode());
                r.setCounterpartAccountName(cp.getAccountName());
            }
            r.setTransactionDate(a.getTransactionDate());
            r.setAmount(scale(a.getAmount()));
            r.setNarration(a.getNarration());
            r.setReferenceNumber(a.getReferenceNumber());
            r.setStatus(a.getStatus());
            r.setCreatedBy(a.getCreatedBy());
            r.setCreatedAt(a.getCreatedAt());
            r.setReversedBy(a.getReversedBy());
            r.setReversedAt(a.getReversedAt());
            r.setReversalReason(a.getReversalReason());
            return r;
        }).toList();

        return new PaginatedResponse<>(
                content, adjPage.getNumber(), adjPage.getSize(), adjPage.getTotalElements(), adjPage.getTotalPages(), adjPage.isLast());
    }

    private static BigDecimal zero() {
        return BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY);
    }

    private static BigDecimal scale(BigDecimal val) {
        if (val == null) return zero();
        return val.setScale(SCALE, RoundingMode.HALF_UP);
    }
}
