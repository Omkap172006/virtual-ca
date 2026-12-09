package com.virtualca.service.accounting;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.VoucherLineRequest;
import com.virtualca.dto.accounting.VoucherRequest;
import com.virtualca.dto.accounting.VoucherResponse;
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
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class BankAdjustmentService {

    private static final int SCALE = 4;

    private final BankAccountRepository bankAccountRepository;
    private final BankStatementTransactionRepository transactionRepository;
    private final BankTransactionMatchRepository matchRepository;
    private final BankAdjustmentRepository adjustmentRepository;
    private final ChartOfAccountRepository chartOfAccountRepository;
    private final AccountingVoucherRepository voucherRepository;
    private final VoucherService voucherService;
    private final AuditLogService auditLogService;

    public BankAdjustmentService(
            BankAccountRepository bankAccountRepository,
            BankStatementTransactionRepository transactionRepository,
            BankTransactionMatchRepository matchRepository,
            BankAdjustmentRepository adjustmentRepository,
            ChartOfAccountRepository chartOfAccountRepository,
            AccountingVoucherRepository voucherRepository,
            VoucherService voucherService,
            AuditLogService auditLogService) {
        this.bankAccountRepository = bankAccountRepository;
        this.transactionRepository = transactionRepository;
        this.matchRepository = matchRepository;
        this.adjustmentRepository = adjustmentRepository;
        this.chartOfAccountRepository = chartOfAccountRepository;
        this.voucherRepository = voucherRepository;
        this.voucherService = voucherService;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public BankAdjustmentPreviewResponse previewFromTransaction(
            UUID organizationId,
            UUID bankAccountId,
            UUID transactionId,
            BankAdjustmentCategory category,
            UUID counterpartAccountId,
            BigDecimal amount,
            String narration) {
        BankAccount bankAccount = requireBankAccount(organizationId, bankAccountId);
        BankStatementTransaction tx = transactionRepository.findByIdAndOrganizationId(transactionId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank statement transaction not found: " + transactionId));
        if (!tx.getBankAccountId().equals(bankAccount.getId())) {
            throw new IllegalArgumentException("Statement transaction does not belong to the specified bank account");
        }
        if (tx.getStatus() == BankTransactionStatus.IGNORED) {
            throw new IllegalStateException("Ignored statement transactions cannot be adjusted");
        }

        BigDecimal remaining = computeRemainingEligibleAmount(organizationId, tx);
        BankAdjustmentCategory effectiveCategory = category != null
                ? category
                : (tx.getDirection() == BankTransactionDirection.DEBIT
                        ? BankAdjustmentCategory.BANK_CHARGE
                        : BankAdjustmentCategory.BANK_INTEREST);
        BankTransactionDirection expectedDir = directionForCategory(effectiveCategory);
        if (expectedDir != tx.getDirection()) {
            throw new IllegalArgumentException(
                    "Adjustment category " + effectiveCategory + " requires statement direction " + expectedDir +
                            ", but transaction direction is " + tx.getDirection());
        }

        BigDecimal effectiveAmount = amount != null ? validatePositiveAmount(amount) : remaining;
        if (effectiveAmount.compareTo(BigDecimal.ZERO) <= 0 || effectiveAmount.compareTo(remaining) > 0) {
            throw new IllegalArgumentException(
                    "Adjustment amount (" + effectiveAmount + ") exceeds remaining eligible amount (" + remaining + ")");
        }

        ChartOfAccount bankLedger = requireOrgAccount(organizationId, bankAccount.getLedgerAccountId());
        ChartOfAccount counterpart = counterpartAccountId != null
                ? validateCounterpartAccount(organizationId, bankLedger.getId(), counterpartAccountId, effectiveCategory)
                : null;

        String effectiveNarration = (narration != null && !narration.isBlank())
                ? narration.trim()
                : tx.getDescription();

        List<BankAdjustmentPreviewLineDto> previewLines = buildPreviewLines(
                effectiveCategory, bankLedger, counterpart, effectiveAmount, effectiveNarration);

        BankAdjustmentPreviewResponse resp = new BankAdjustmentPreviewResponse();
        resp.setBankAccountId(bankAccount.getId());
        resp.setBankStatementTransactionId(tx.getId());
        resp.setTransactionDate(tx.getTransactionDate());
        resp.setCategory(effectiveCategory);
        resp.setDirection(tx.getDirection());
        resp.setAmount(effectiveAmount);
        resp.setRemainingEligibleAmount(remaining);
        resp.setNarration(effectiveNarration);
        resp.setLines(previewLines);
        return resp;
    }

    @Transactional
    public BankAdjustmentResponse postAdjustmentFromTransaction(
            UUID organizationId,
            UUID bankAccountId,
            UUID transactionId,
            BankAdjustmentCreateRequest request,
            UUID actorUserId,
            String actorEmail) {
        if (request == null || request.getCategory() == null || request.getCounterpartAccountId() == null) {
            throw new IllegalArgumentException("Category and counterpart account are required");
        }
        String idempotencyKey = trimToNull(request.getIdempotencyKey());
        if (idempotencyKey != null) {
            Optional<BankAdjustment> existing = adjustmentRepository.findByOrganizationIdAndIdempotencyKey(organizationId, idempotencyKey);
            if (existing.isPresent()) {
                BankAdjustment adj = existing.get();
                if (!Objects.equals(adj.getBankStatementTransactionId(), transactionId)) {
                    throw new IllegalArgumentException("Idempotency key already used for a different transaction");
                }
                return enrichSingle(organizationId, adj);
            }
        }

        BankAccount bankAccount = requireBankAccount(organizationId, bankAccountId);
        BankStatementTransaction tx = transactionRepository.findByIdAndOrganizationIdForUpdate(transactionId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank statement transaction not found: " + transactionId));
        if (!tx.getBankAccountId().equals(bankAccount.getId())) {
            throw new IllegalArgumentException("Statement transaction does not belong to the specified bank account");
        }
        if (tx.getStatus() == BankTransactionStatus.IGNORED) {
            throw new IllegalStateException("Ignored statement transactions cannot be adjusted");
        }

        BankTransactionDirection expectedDir = directionForCategory(request.getCategory());
        if (expectedDir != tx.getDirection()) {
            throw new IllegalArgumentException(
                    "Adjustment category " + request.getCategory() + " does not match statement direction " + tx.getDirection());
        }

        BigDecimal remaining = computeRemainingEligibleAmount(organizationId, tx);
        if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("Statement transaction has no remaining unrecorded amount to adjust");
        }

        BigDecimal reqAmount = request.getAmount() != null ? validatePositiveAmount(request.getAmount()) : remaining;
        if (reqAmount.compareTo(remaining) > 0) {
            throw new IllegalArgumentException(
                    "Adjustment amount (" + reqAmount + ") exceeds remaining unrecorded amount (" + remaining + ")");
        }

        LocalDate txDate = request.getTransactionDate() != null ? request.getTransactionDate() : tx.getTransactionDate();
        String narration = trimToNull(request.getNarration());
        if (narration == null) {
            narration = tx.getDescription();
        }
        String ref = trimToNull(request.getReferenceNumber()) != null
                ? trimToNull(request.getReferenceNumber())
                : tx.getReferenceNumber();

        return executeAndPersistAdjustment(
                organizationId,
                bankAccount,
                tx.getId(),
                request.getCategory(),
                expectedDir,
                request.getCounterpartAccountId(),
                txDate,
                reqAmount,
                narration,
                ref,
                idempotencyKey,
                actorUserId,
                actorEmail);
    }

    @Transactional
    public BankAdjustmentResponse postManualAdjustment(
            UUID organizationId,
            UUID bankAccountId,
            BankAdjustmentCreateRequest request,
            UUID actorUserId,
            String actorEmail) {
        if (request == null || request.getCategory() == null || request.getCounterpartAccountId() == null) {
            throw new IllegalArgumentException("Category and counterpart account are required");
        }
        if (request.getTransactionDate() == null) {
            throw new IllegalArgumentException("Transaction date is required");
        }
        String narration = trimToNull(request.getNarration());
        if (narration == null) {
            throw new IllegalArgumentException("Narration is required for manual bank adjustments");
        }
        BigDecimal reqAmount = validatePositiveAmount(request.getAmount());

        String idempotencyKey = trimToNull(request.getIdempotencyKey());
        if (idempotencyKey != null) {
            Optional<BankAdjustment> existing = adjustmentRepository.findByOrganizationIdAndIdempotencyKey(organizationId, idempotencyKey);
            if (existing.isPresent()) {
                return enrichSingle(organizationId, existing.get());
            }
        }

        BankAccount bankAccount = bankAccountRepository.findByIdAndOrganizationIdForUpdate(bankAccountId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank account not found: " + bankAccountId));

        return executeAndPersistAdjustment(
                organizationId,
                bankAccount,
                null,
                request.getCategory(),
                directionForCategory(request.getCategory()),
                request.getCounterpartAccountId(),
                request.getTransactionDate(),
                reqAmount,
                narration,
                trimToNull(request.getReferenceNumber()),
                idempotencyKey,
                actorUserId,
                actorEmail);
    }

    @Transactional
    public BankAdjustmentResponse reverseAdjustment(
            UUID organizationId,
            UUID adjustmentId,
            BankAdjustmentReverseRequest request,
            UUID actorUserId,
            String actorEmail) {
        String reason = request != null ? trimToNull(request.getReason()) : null;
        if (reason == null) {
            throw new IllegalArgumentException("Reversal reason is required");
        }

        BankAdjustment adj = adjustmentRepository.findByIdAndOrganizationIdForUpdate(adjustmentId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank adjustment not found: " + adjustmentId));
        if (adj.getStatus() == BankAdjustmentStatus.REVERSED) {
            throw new IllegalStateException("Bank adjustment is already reversed");
        }

        // VoucherService enforces active bank-match reversal guard, open accounting period, GL reversal, and syncs adj status
        voucherService.reverseVoucher(organizationId, adj.getVoucherId(), reason, actorUserId, actorEmail);

        BankAdjustment updated = adjustmentRepository.findByIdAndOrganizationId(adjustmentId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank adjustment not found: " + adjustmentId));

        auditLogService.logEvent(
                organizationId,
                actorUserId,
                actorEmail,
                "BANK_ADJUSTMENT_REVERSED",
                "Reversed bank adjustment " + updated.getId() + " (" + updated.getCategory() + " " + updated.getAmount() +
                        ", Reason: " + reason + ")");

        return enrichSingle(organizationId, updated);
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<BankAdjustmentResponse> listAdjustments(
            UUID organizationId, UUID bankAccountId, int page, int size) {
        requireBankAccount(organizationId, bankAccountId);
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100));
        Page<BankAdjustment> adjPage = adjustmentRepository
                .findByOrganizationIdAndBankAccountIdOrderByTransactionDateDescCreatedAtDesc(organizationId, bankAccountId, pageable);
        List<BankAdjustmentResponse> content = enrichList(organizationId, adjPage.getContent());
        return new PaginatedResponse<>(
                content,
                adjPage.getNumber(),
                adjPage.getSize(),
                adjPage.getTotalElements(),
                adjPage.getTotalPages(),
                adjPage.isLast());
    }

    @Transactional(readOnly = true)
    public BankAdjustmentResponse getAdjustment(UUID organizationId, UUID adjustmentId) {
        BankAdjustment adj = adjustmentRepository.findByIdAndOrganizationId(adjustmentId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank adjustment not found: " + adjustmentId));
        return enrichSingle(organizationId, adj);
    }

    private BankAdjustmentResponse executeAndPersistAdjustment(
            UUID organizationId,
            BankAccount bankAccount,
            UUID statementTransactionId,
            BankAdjustmentCategory category,
            BankTransactionDirection direction,
            UUID counterpartAccountId,
            LocalDate transactionDate,
            BigDecimal amount,
            String narration,
            String referenceNumber,
            String idempotencyKey,
            UUID actorUserId,
            String actorEmail) {
        ChartOfAccount bankLedger = requireOrgAccount(organizationId, bankAccount.getLedgerAccountId());
        ChartOfAccount counterpart = validateCounterpartAccount(
                organizationId, bankLedger.getId(), counterpartAccountId, category);

        VoucherRequest voucherReq = new VoucherRequest();
        voucherReq.setVoucherType(VoucherType.ADJUSTMENT);
        voucherReq.setVoucherDate(transactionDate);
        voucherReq.setReferenceNumber(referenceNumber != null ? referenceNumber : "BANK-ADJ");
        voucherReq.setNarration(narration);
        voucherReq.setDescription("Bank Adjustment (" + category + "): " + narration);
        voucherReq.setAutoPost(true);

        if (direction == BankTransactionDirection.DEBIT) {
            // Bank Charge / Outflow: Debit Counterpart (Expense), Credit Bank Ledger
            voucherReq.setLines(List.of(
                    new VoucherLineRequest(counterpart.getId(), amount, BigDecimal.ZERO, narration),
                    new VoucherLineRequest(bankLedger.getId(), BigDecimal.ZERO, amount, narration)
            ));
        } else {
            // Bank Interest / Inflow: Debit Bank Ledger, Credit Counterpart (Income)
            voucherReq.setLines(List.of(
                    new VoucherLineRequest(bankLedger.getId(), amount, BigDecimal.ZERO, narration),
                    new VoucherLineRequest(counterpart.getId(), BigDecimal.ZERO, amount, narration)
            ));
        }

        VoucherResponse postedVoucher = voucherService.createVoucher(organizationId, voucherReq, actorUserId, actorEmail);

        BankAdjustment adj = new BankAdjustment();
        adj.setOrganizationId(organizationId);
        adj.setBankAccountId(bankAccount.getId());
        adj.setBankStatementTransactionId(statementTransactionId);
        adj.setVoucherId(postedVoucher.getId());
        adj.setJournalEntryId(postedVoucher.getJournalEntryId());
        adj.setCategory(category);
        adj.setDirection(direction);
        adj.setCounterpartAccountId(counterpart.getId());
        adj.setTransactionDate(transactionDate);
        adj.setAmount(amount);
        adj.setNarration(narration);
        adj.setReferenceNumber(referenceNumber);
        adj.setIdempotencyKey(idempotencyKey);
        adj.setStatus(BankAdjustmentStatus.POSTED);
        adj.setCreatedBy(actorUserId);

        BankAdjustment saved = adjustmentRepository.saveAndFlush(adj);

        auditLogService.logEvent(
                organizationId,
                actorUserId,
                actorEmail,
                "BANK_ADJUSTMENT_POSTED",
                "Posted bank adjustment " + saved.getId() + " (" + category + " " + amount +
                        ", Voucher: " + postedVoucher.getVoucherNumber() + ")");

        return enrichSingle(organizationId, saved);
    }

    private BigDecimal computeRemainingEligibleAmount(UUID organizationId, BankStatementTransaction tx) {
        BigDecimal total = scale(tx.getAmount());
        BigDecimal matched = scale(matchRepository.sumActiveMatchedForTransaction(organizationId, tx.getId()));
        BigDecimal adjusted = scale(adjustmentRepository.sumPostedAdjustmentAmountForTransaction(organizationId, tx.getId()));
        BigDecimal rem = total.subtract(matched).subtract(adjusted);
        return rem.max(BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY));
    }

    private static BankTransactionDirection directionForCategory(BankAdjustmentCategory category) {
        return switch (category) {
            case BANK_CHARGE, OTHER_DEBIT -> BankTransactionDirection.DEBIT;
            case BANK_INTEREST, OTHER_CREDIT -> BankTransactionDirection.CREDIT;
        };
    }

    private ChartOfAccount validateCounterpartAccount(
            UUID organizationId,
            UUID bankLedgerId,
            UUID counterpartAccountId,
            BankAdjustmentCategory category) {
        if (bankLedgerId.equals(counterpartAccountId)) {
            throw new IllegalArgumentException("Counterpart account cannot be the same as the bank ledger account");
        }
        ChartOfAccount acc = requireOrgAccount(organizationId, counterpartAccountId);
        if (!acc.isActive()) {
            throw new IllegalArgumentException("Counterpart account is inactive");
        }
        if (category == BankAdjustmentCategory.BANK_CHARGE && acc.getAccountType() != AccountType.EXPENSE) {
            throw new IllegalArgumentException("Bank charge adjustment requires an EXPENSE counterpart account");
        }
        if (category == BankAdjustmentCategory.BANK_INTEREST && acc.getAccountType() != AccountType.REVENUE) {
            throw new IllegalArgumentException("Bank interest adjustment requires a REVENUE/income counterpart account");
        }
        return acc;
    }

    private List<BankAdjustmentPreviewLineDto> buildPreviewLines(
            BankAdjustmentCategory category,
            ChartOfAccount bankLedger,
            ChartOfAccount counterpart,
            BigDecimal amount,
            String narration) {
        String cpCode = counterpart != null ? counterpart.getAccountCode() : null;
        String cpName = counterpart != null ? counterpart.getAccountName() : "(Select Counterpart Account)";
        UUID cpId = counterpart != null ? counterpart.getId() : null;
        BigDecimal zero = BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY);

        if (directionForCategory(category) == BankTransactionDirection.DEBIT) {
            return List.of(
                    new BankAdjustmentPreviewLineDto(cpId, cpCode, cpName, amount, zero, narration),
                    new BankAdjustmentPreviewLineDto(bankLedger.getId(), bankLedger.getAccountCode(), bankLedger.getAccountName(), zero, amount, narration)
            );
        }
        return List.of(
                new BankAdjustmentPreviewLineDto(bankLedger.getId(), bankLedger.getAccountCode(), bankLedger.getAccountName(), amount, zero, narration),
                new BankAdjustmentPreviewLineDto(cpId, cpCode, cpName, zero, amount, narration)
        );
    }

    private BankAccount requireBankAccount(UUID organizationId, UUID bankAccountId) {
        return bankAccountRepository.findByIdAndOrganizationId(bankAccountId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Bank account not found: " + bankAccountId));
    }

    private ChartOfAccount requireOrgAccount(UUID organizationId, UUID accountId) {
        return chartOfAccountRepository.findById(accountId)
                .filter(a -> organizationId.equals(a.getOrganizationId()))
                .orElseThrow(() -> new ResourceNotFoundException("Chart of Accounts ledger not found: " + accountId));
    }

    private BankAdjustmentResponse enrichSingle(UUID organizationId, BankAdjustment adj) {
        return enrichList(organizationId, List.of(adj)).get(0);
    }

    private List<BankAdjustmentResponse> enrichList(UUID organizationId, List<BankAdjustment> adjs) {
        if (adjs.isEmpty()) return List.of();
        Set<UUID> baIds = adjs.stream().map(BankAdjustment::getBankAccountId).collect(Collectors.toSet());
        Set<UUID> coaIds = adjs.stream().map(BankAdjustment::getCounterpartAccountId).collect(Collectors.toSet());
        Set<UUID> vIds = adjs.stream().map(BankAdjustment::getVoucherId).collect(Collectors.toSet());

        Map<UUID, BankAccount> baMap = bankAccountRepository.findAllById(baIds).stream()
                .filter(b -> organizationId.equals(b.getOrganizationId()))
                .collect(Collectors.toMap(BankAccount::getId, b -> b));
        Map<UUID, ChartOfAccount> coaMap = chartOfAccountRepository.findAllById(coaIds).stream()
                .filter(c -> organizationId.equals(c.getOrganizationId()))
                .collect(Collectors.toMap(ChartOfAccount::getId, c -> c));
        Map<UUID, AccountingVoucher> vMap = voucherRepository.findAllById(vIds).stream()
                .filter(v -> organizationId.equals(v.getOrganizationId()))
                .collect(Collectors.toMap(AccountingVoucher::getId, v -> v));

        List<BankAdjustmentResponse> out = new ArrayList<>();
        for (BankAdjustment a : adjs) {
            BankAdjustmentResponse r = new BankAdjustmentResponse();
            r.setId(a.getId());
            r.setBankAccountId(a.getBankAccountId());
            BankAccount ba = baMap.get(a.getBankAccountId());
            if (ba != null) {
                r.setBankName(ba.getBankName());
                r.setAccountNumberMasked(ba.getAccountNumberMasked());
            }
            r.setBankStatementTransactionId(a.getBankStatementTransactionId());
            r.setVoucherId(a.getVoucherId());
            AccountingVoucher v = vMap.get(a.getVoucherId());
            if (v != null) {
                r.setVoucherNumber(v.getVoucherNumber());
            }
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
            out.add(r);
        }
        return out;
    }

    private static BigDecimal validatePositiveAmount(BigDecimal raw) {
        if (raw == null || raw.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Adjustment amount must be positive");
        }
        if (raw.stripTrailingZeros().scale() > SCALE) {
            throw new IllegalArgumentException("Adjustment amount cannot exceed 4 decimal places");
        }
        return raw.setScale(SCALE, RoundingMode.UNNECESSARY);
    }

    private static BigDecimal scale(BigDecimal val) {
        if (val == null) return BigDecimal.ZERO.setScale(SCALE, RoundingMode.UNNECESSARY);
        return val.setScale(SCALE, RoundingMode.HALF_UP);
    }

    private static String trimToNull(String s) {
        return (s != null && !s.isBlank()) ? s.trim() : null;
    }
}
