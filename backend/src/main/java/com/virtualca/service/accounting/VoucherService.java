package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.*;
import com.virtualca.model.hr.ExpenseAccountingStatus;
import com.virtualca.model.hr.ExpenseClaimStatus;
import com.virtualca.model.hr.ExpenseReimbursementStatus;
import com.virtualca.model.hr.PayrollPaymentStatus;
import com.virtualca.repository.accounting.*;
import com.virtualca.repository.hr.ExpenseAccountingRecordRepository;
import com.virtualca.repository.hr.ExpenseClaimRepository;
import com.virtualca.repository.hr.ExpenseReimbursementAllocationRepository;
import com.virtualca.repository.hr.PayrollPaymentAllocationRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class VoucherService {

    private final AccountingVoucherRepository voucherRepository;
    private final AccountingVoucherLineRepository lineRepository;
    private final ChartOfAccountRepository accountRepository;
    private final VoucherSequenceRepository sequenceRepository;
    private final DoubleEntryAccountingEngine doubleEntryEngine;
    private final AccountingPeriodService periodService;
    private final JournalEntryRepository journalRepository;
    private final AuditLogService auditLogService;
    private final CustomerRepository customerRepository;
    private final SupplierRepository supplierRepository;

    @Autowired(required = false)
    private ArApAllocationRepository arApAllocationRepository;

    @Autowired(required = false)
    private CostCentreRepository costCentreRepository;

    @Autowired(required = false)
    private BankTransactionMatchRepository bankTransactionMatchRepository;

    @Autowired(required = false)
    private FixedAssetRepository fixedAssetRepository;

    @Autowired(required = false)
    private BankAdjustmentRepository bankAdjustmentRepository;

    @Autowired(required = false)
    private PayrollPaymentAllocationRepository payrollPaymentAllocationRepository;

    @Autowired(required = false)
    private ExpenseReimbursementAllocationRepository expenseReimbursementAllocationRepository;

    @Autowired(required = false)
    private ExpenseClaimRepository expenseClaimRepository;

    @Autowired(required = false)
    private ExpenseAccountingRecordRepository expenseAccountingRecordRepository;

    public VoucherService(AccountingVoucherRepository voucherRepository,
                          ChartOfAccountRepository accountRepository,
                          DoubleEntryAccountingEngine doubleEntryEngine,
                          AuditLogService auditLogService) {
        this(voucherRepository, null, accountRepository, null, doubleEntryEngine, null, null, auditLogService, null, null);
    }

    public VoucherService(AccountingVoucherRepository voucherRepository,
                          AccountingVoucherLineRepository lineRepository,
                          ChartOfAccountRepository accountRepository,
                          VoucherSequenceRepository sequenceRepository,
                          DoubleEntryAccountingEngine doubleEntryEngine,
                          AccountingPeriodService periodService,
                          JournalEntryRepository journalRepository,
                          AuditLogService auditLogService) {
        this(voucherRepository, lineRepository, accountRepository, sequenceRepository, doubleEntryEngine,
                periodService, journalRepository, auditLogService, null, null);
    }

    @Autowired
    public VoucherService(AccountingVoucherRepository voucherRepository,
                          AccountingVoucherLineRepository lineRepository,
                          ChartOfAccountRepository accountRepository,
                          VoucherSequenceRepository sequenceRepository,
                          DoubleEntryAccountingEngine doubleEntryEngine,
                          AccountingPeriodService periodService,
                          JournalEntryRepository journalRepository,
                          AuditLogService auditLogService,
                          CustomerRepository customerRepository,
                          SupplierRepository supplierRepository) {
        this.voucherRepository = voucherRepository;
        this.lineRepository = lineRepository;
        this.accountRepository = accountRepository;
        this.sequenceRepository = sequenceRepository;
        this.doubleEntryEngine = doubleEntryEngine;
        this.periodService = periodService;
        this.journalRepository = journalRepository;
        this.auditLogService = auditLogService;
        this.customerRepository = customerRepository;
        this.supplierRepository = supplierRepository;
    }

    @Transactional
    public VoucherResponse createVoucher(UUID organizationId, VoucherRequest request,
                                         UUID actorUserId, String actorEmail) {
        if (periodService != null) {
            periodService.validatePeriodIsOpenForDate(organizationId, request.getVoucherDate());
        }

        List<VoucherLineRequest> lines = normalizeLines(request);
        if (lines.size() < 2) {
            throw new IllegalArgumentException("Voucher requires at least two lines for double-entry equilibrium");
        }

        Map<UUID, ChartOfAccount> accountsMap = loadAndValidateAccounts(organizationId, lines);
        validateVoucherTypeRules(request.getVoucherType(), lines, accountsMap);
        validateVoucherPartyOwnership(organizationId, request.getVoucherType(), request.getCustomerId(), request.getSupplierId());

        String voucherNumber = generateNextVoucherNumber(organizationId, request.getVoucherType(), request.getVoucherDate());
        UUID periodId = request.getAccountingPeriodId() != null
                ? request.getAccountingPeriodId()
                : (periodService != null ? periodService.findPeriodIdForDate(organizationId, request.getVoucherDate()).orElse(null) : null);
        UUID fyId = request.getFinancialYearId() != null
                ? request.getFinancialYearId()
                : (periodService != null ? periodService.findFinancialYearIdForDate(organizationId, request.getVoucherDate()).orElse(null) : null);

        AccountingVoucher voucher = new AccountingVoucher();
        voucher.setOrganizationId(organizationId);
        voucher.setVoucherNumber(voucherNumber);
        voucher.setVoucherType(request.getVoucherType());
        voucher.setVoucherDate(request.getVoucherDate());
        voucher.setCustomerId(request.getCustomerId());
        voucher.setSupplierId(request.getSupplierId());
        voucher.setFinancialYearId(fyId);
        voucher.setAccountingPeriodId(periodId);
        voucher.setReferenceNumber(request.getReferenceNumber());
        voucher.setNarration(request.getNarration());
        voucher.setDescription(request.getDescription());
        voucher.setCreatedByUserId(actorUserId);
        voucher.setStatus("DRAFT");

        BigDecimal totalDebit = BigDecimal.ZERO;
        BigDecimal totalCredit = BigDecimal.ZERO;
        int lineNum = 1;

        for (VoucherLineRequest lineReq : lines) {
            BigDecimal dr = sanitizeAmount(lineReq.getDebitAmount());
            BigDecimal cr = sanitizeAmount(lineReq.getCreditAmount());

            if (dr.compareTo(BigDecimal.ZERO) < 0 || cr.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Voucher line amounts cannot be negative. Line " + lineNum);
            }
            if (dr.compareTo(BigDecimal.ZERO) == 0 && cr.compareTo(BigDecimal.ZERO) == 0) {
                throw new IllegalArgumentException("Line " + lineNum + " must specify either a non-zero debit or credit");
            }
            if (dr.compareTo(BigDecimal.ZERO) > 0 && cr.compareTo(BigDecimal.ZERO) > 0) {
                throw new IllegalArgumentException("A single line cannot have both debit and credit amounts. Line " + lineNum);
            }

            totalDebit = totalDebit.add(dr);
            totalCredit = totalCredit.add(cr);

            AccountingVoucherLine line = new AccountingVoucherLine();
            line.setAccountId(lineReq.getAccountId());
            line.setCostCentreId(lineReq.getCostCentreId());
            line.setLineNumber(lineNum++);
            line.setDebitAmount(dr);
            line.setCreditAmount(cr);
            line.setDescription(lineReq.getDescription());
            voucher.addLine(line);
        }

        voucher.setAmount(totalDebit);

        // Immediate posting if requested
        if (request.isAutoPost()) {
            validateDoubleEntryBalance(totalDebit, totalCredit);

            // Post through the double-entry accounting engine atomically
            JournalEntryRequest jeReq = buildJournalEntryRequest(voucher, voucherNumber, lines);
            JournalEntryResponse jeResp = doubleEntryEngine.createJournalEntry(organizationId, jeReq, actorUserId, actorEmail);

            voucher.setStatus("POSTED");
            voucher.setPostingDate(OffsetDateTime.now());
            voucher.setPostedByUserId(actorUserId);
            voucher.setJournalEntryId(jeResp.getId());
        }

        AccountingVoucher saved = voucherRepository.save(voucher);

        if ("POSTED".equals(saved.getStatus())) {
            if (saved.getJournalEntryId() != null) {
                // Bidirectional link on journal entry
                journalRepository.findById(saved.getJournalEntryId()).ifPresent(je -> {
                    je.setSourceVoucherId(saved.getId());
                    journalRepository.save(je);
                });
            }
            auditLogService.logEvent(organizationId, actorUserId, actorEmail, "VOUCHER_POSTED",
                    "Posted " + saved.getVoucherType() + " voucher " + saved.getVoucherNumber() +
                            " (Amount: " + saved.getAmount() + ")");
        } else {
            auditLogService.logEvent(organizationId, actorUserId, actorEmail, "VOUCHER_DRAFT_CREATED",
                    "Created draft " + saved.getVoucherType() + " voucher " + saved.getVoucherNumber());
        }

        return mapToResponse(saved, accountsMap);
    }

    // Keep backwards compatible method for legacy tests
    @Transactional
    public VoucherResponse createAndPostVoucher(UUID organizationId, VoucherRequest request,
                                                UUID actorUserId, String actorEmail) {
        request.setAutoPost(true);
        return createVoucher(organizationId, request, actorUserId, actorEmail);
    }

    @Transactional
    public VoucherResponse updateDraftVoucher(UUID organizationId, UUID voucherId, VoucherRequest request,
                                             UUID actorUserId, String actorEmail) {
        AccountingVoucher voucher = voucherRepository.findById(voucherId)
                .filter(v -> v.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Voucher not found with id: " + voucherId));

        if (!"DRAFT".equals(voucher.getStatus())) {
            throw new IllegalStateException("Posted vouchers are immutable. Use reversal instead of editing.");
        }

        if (periodService != null) {
            periodService.validatePeriodIsOpenForDate(organizationId, request.getVoucherDate());
        }
        List<VoucherLineRequest> lines = normalizeLines(request);
        if (lines.size() < 2) {
            throw new IllegalArgumentException("Voucher requires at least two lines for double-entry equilibrium");
        }

        Map<UUID, ChartOfAccount> accountsMap = loadAndValidateAccounts(organizationId, lines);
        validateVoucherTypeRules(request.getVoucherType(), lines, accountsMap);
        validateVoucherPartyOwnership(organizationId, request.getVoucherType(), request.getCustomerId(), request.getSupplierId());

        UUID periodId = request.getAccountingPeriodId() != null
                ? request.getAccountingPeriodId()
                : (periodService != null ? periodService.findPeriodIdForDate(organizationId, request.getVoucherDate()).orElse(null) : null);
        UUID fyId = request.getFinancialYearId() != null
                ? request.getFinancialYearId()
                : (periodService != null ? periodService.findFinancialYearIdForDate(organizationId, request.getVoucherDate()).orElse(null) : null);

        voucher.setVoucherType(request.getVoucherType());
        voucher.setVoucherDate(request.getVoucherDate());
        voucher.setCustomerId(request.getCustomerId());
        voucher.setSupplierId(request.getSupplierId());
        voucher.setFinancialYearId(fyId);
        voucher.setAccountingPeriodId(periodId);
        voucher.setReferenceNumber(request.getReferenceNumber());
        voucher.setNarration(request.getNarration());
        voucher.setDescription(request.getDescription());
        voucher.clearLines();

        BigDecimal totalDebit = BigDecimal.ZERO;
        BigDecimal totalCredit = BigDecimal.ZERO;
        int lineNum = 1;

        for (VoucherLineRequest lineReq : lines) {
            BigDecimal dr = sanitizeAmount(lineReq.getDebitAmount());
            BigDecimal cr = sanitizeAmount(lineReq.getCreditAmount());

            if (dr.compareTo(BigDecimal.ZERO) < 0 || cr.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Voucher line amounts cannot be negative");
            }
            if (dr.compareTo(BigDecimal.ZERO) == 0 && cr.compareTo(BigDecimal.ZERO) == 0) {
                throw new IllegalArgumentException("Line " + lineNum + " must specify either a debit or credit");
            }
            if (dr.compareTo(BigDecimal.ZERO) > 0 && cr.compareTo(BigDecimal.ZERO) > 0) {
                throw new IllegalArgumentException("A single line cannot have both debit and credit amounts");
            }

            totalDebit = totalDebit.add(dr);
            totalCredit = totalCredit.add(cr);

            AccountingVoucherLine line = new AccountingVoucherLine();
            line.setAccountId(lineReq.getAccountId());
            line.setCostCentreId(lineReq.getCostCentreId());
            line.setLineNumber(lineNum++);
            line.setDebitAmount(dr);
            line.setCreditAmount(cr);
            line.setDescription(lineReq.getDescription());
            voucher.addLine(line);
        }

        voucher.setAmount(totalDebit);

        if (request.isAutoPost()) {
            validateDoubleEntryBalance(totalDebit, totalCredit);

            JournalEntryRequest jeReq = buildJournalEntryRequest(voucher, voucher.getVoucherNumber(), lines);
            JournalEntryResponse jeResp = doubleEntryEngine.createJournalEntry(organizationId, jeReq, actorUserId, actorEmail);

            voucher.setStatus("POSTED");
            voucher.setPostingDate(OffsetDateTime.now());
            voucher.setPostedByUserId(actorUserId);
            voucher.setJournalEntryId(jeResp.getId());
        }

        AccountingVoucher saved = voucherRepository.save(voucher);

        if ("POSTED".equals(saved.getStatus())) {
            if (saved.getJournalEntryId() != null) {
                journalRepository.findById(saved.getJournalEntryId()).ifPresent(je -> {
                    je.setSourceVoucherId(saved.getId());
                    journalRepository.save(je);
                });
            }
            auditLogService.logEvent(organizationId, actorUserId, actorEmail, "VOUCHER_POSTED",
                    "Posted voucher " + saved.getVoucherNumber() + " (Amount: " + saved.getAmount() + ")");
        } else {
            auditLogService.logEvent(organizationId, actorUserId, actorEmail, "VOUCHER_DRAFT_UPDATED",
                    "Updated draft voucher " + saved.getVoucherNumber());
        }

        return mapToResponse(saved, accountsMap);
    }

    @Transactional
    public void deleteDraftVoucher(UUID organizationId, UUID voucherId,
                                  UUID actorUserId, String actorEmail) {
        AccountingVoucher voucher = voucherRepository.findById(voucherId)
                .filter(v -> v.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Voucher not found with id: " + voucherId));

        if (!"DRAFT".equals(voucher.getStatus())) {
            throw new IllegalStateException("Posted vouchers cannot be deleted. Use reversal instead.");
        }

        voucherRepository.delete(voucher);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "VOUCHER_DRAFT_DELETED",
                "Deleted draft voucher " + voucher.getVoucherNumber());
    }

    @Transactional
    public VoucherResponse postVoucher(UUID organizationId, UUID voucherId,
                                      UUID actorUserId, String actorEmail) {
        AccountingVoucher voucher = voucherRepository.findById(voucherId)
                .filter(v -> v.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Voucher not found with id: " + voucherId));

        if ("POSTED".equals(voucher.getStatus())) {
            Map<UUID, ChartOfAccount> accountsMap = loadAccountsForVoucher(voucher);
            return mapToResponse(voucher, accountsMap);
        }
        if ("REVERSED".equals(voucher.getStatus())) {
            throw new IllegalStateException("Cannot post a reversed voucher");
        }

        periodService.validatePeriodIsOpenForDate(organizationId, voucher.getVoucherDate());

        List<AccountingVoucherLine> lines = voucher.getLines();
        if (lines == null || lines.size() < 2) {
            lines = lineRepository.findByVoucherIdOrderByLineNumberAsc(voucherId);
        }
        if (lines == null || lines.size() < 2) {
            throw new IllegalArgumentException("Voucher requires at least two lines for double-entry equilibrium");
        }

        BigDecimal sumDebit = lines.stream().map(AccountingVoucherLine::getDebitAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal sumCredit = lines.stream().map(AccountingVoucherLine::getCreditAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        validateDoubleEntryBalance(sumDebit, sumCredit);

        List<VoucherLineRequest> lineRequests = lines.stream()
                .map(l -> {
                    VoucherLineRequest vlr = new VoucherLineRequest(l.getAccountId(), l.getDebitAmount(), l.getCreditAmount(), l.getDescription());
                    vlr.setCostCentreId(l.getCostCentreId());
                    return vlr;
                })
                .collect(Collectors.toList());

        Map<UUID, ChartOfAccount> accountsMap = loadAndValidateAccounts(organizationId, lineRequests);
        validateVoucherTypeRules(voucher.getVoucherType(), lineRequests, accountsMap);
        validateVoucherPartyOwnership(organizationId, voucher.getVoucherType(), voucher.getCustomerId(), voucher.getSupplierId());

        // Build and post journal entry
        JournalEntryRequest jeReq = buildJournalEntryRequest(voucher, voucher.getVoucherNumber(), lineRequests);
        JournalEntryResponse jeResp = doubleEntryEngine.createJournalEntry(organizationId, jeReq, actorUserId, actorEmail);

        voucher.setStatus("POSTED");
        voucher.setPostingDate(OffsetDateTime.now());
        voucher.setPostedByUserId(actorUserId);
        voucher.setJournalEntryId(jeResp.getId());

        AccountingVoucher saved = voucherRepository.save(voucher);

        journalRepository.findById(jeResp.getId()).ifPresent(je -> {
            je.setSourceVoucherId(saved.getId());
            journalRepository.save(je);
        });

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "VOUCHER_POSTED",
                "Posted draft voucher " + saved.getVoucherNumber() + " (Amount: " + saved.getAmount() + ")");

        return mapToResponse(saved, accountsMap);
    }

    @Transactional
    public VoucherResponse reverseVoucher(UUID organizationId, UUID voucherId, String reason,
                                          UUID actorUserId, String actorEmail) {
        AccountingVoucher original = voucherRepository.findByIdAndOrganizationIdForUpdate(voucherId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Voucher not found with id: " + voucherId));

        if (!"POSTED".equals(original.getStatus())) {
            throw new IllegalStateException("Only posted vouchers can be reversed");
        }
        if (original.getReversedByVoucherId() != null || "REVERSED".equals(original.getStatus())) {
            throw new IllegalStateException("Voucher " + original.getVoucherNumber() + " has already been reversed");
        }
        if (arApAllocationRepository != null
                && arApAllocationRepository.existsByOrganizationIdAndSourceVoucherIdAndStatus(
                        organizationId, original.getId(), ArApAllocationStatus.ACTIVE)) {
            throw new IllegalStateException(
                    "Cannot reverse voucher while active AR/AP allocations depend on it; reverse active allocations first");
        }
        if (bankTransactionMatchRepository != null
                && original.getJournalEntryId() != null
                && bankTransactionMatchRepository.existsByOrganizationIdAndJournalEntryIdAndStatus(
                        organizationId, original.getJournalEntryId(), BankMatchStatus.ACTIVE)) {
            throw new IllegalStateException(
                    "Cannot reverse voucher while active bank statement matches exist; unmatch the bank transactions first");
        }
        if (fixedAssetRepository != null
                && (fixedAssetRepository.existsByOrganizationIdAndCapitalizationVoucherIdAndStatusNot(
                        organizationId, original.getId(), FixedAssetStatus.DRAFT)
                || (original.getJournalEntryId() != null
                        && fixedAssetRepository.existsByOrganizationIdAndCapitalizationJournalEntryIdAndStatusNot(
                                organizationId, original.getJournalEntryId(), FixedAssetStatus.DRAFT)))) {
            throw new IllegalStateException(
                    "Cannot reverse voucher linked to a capitalized fixed asset");
        }
        if (original.getJournalEntryId() == null) {
            throw new IllegalStateException("Original voucher has no linked journal entry to reverse");
        }

        LocalDate reversalDate = LocalDate.now();
        if (periodService != null) {
            periodService.validatePeriodIsOpenForDate(organizationId, reversalDate);
        }

        // Reverse underlying journal entry through doubleEntryEngine
        JournalEntryResponse revJeResp = doubleEntryEngine.reverseJournalEntry(
                organizationId, original.getJournalEntryId(), reason, actorUserId, actorEmail);

        // Create mirrored reversal voucher
        String revVoucherNumber = generateNextVoucherNumber(organizationId, original.getVoucherType(), reversalDate);
        UUID periodId = periodService != null ? periodService.findPeriodIdForDate(organizationId, reversalDate).orElse(null) : null;
        UUID fyId = periodService != null ? periodService.findFinancialYearIdForDate(organizationId, reversalDate).orElse(null) : null;

        AccountingVoucher reversal = new AccountingVoucher();
        reversal.setOrganizationId(organizationId);
        reversal.setVoucherNumber(revVoucherNumber);
        reversal.setVoucherType(original.getVoucherType());
        reversal.setVoucherDate(reversalDate);
        reversal.setFinancialYearId(fyId);
        reversal.setAccountingPeriodId(periodId);
        reversal.setReferenceNumber("REV-" + original.getVoucherNumber());
        reversal.setDescription("Reversal of " + original.getVoucherNumber() +
                (reason != null && !reason.isBlank() ? " (" + reason.trim() + ")" : ""));
        reversal.setNarration(reversal.getDescription());
        reversal.setStatus("POSTED");
        reversal.setPostingDate(OffsetDateTime.now());
        reversal.setPostedByUserId(actorUserId);
        reversal.setCreatedByUserId(actorUserId);
        reversal.setJournalEntryId(revJeResp.getId());
        reversal.setReversalOfVoucherId(original.getId());
        reversal.setAmount(original.getAmount());
        reversal.setCustomerId(original.getCustomerId());
        reversal.setSupplierId(original.getSupplierId());
        reversal.setPrimaryAccountId(original.getPrimaryAccountId());
        reversal.setContraAccountId(original.getContraAccountId());

        List<AccountingVoucherLine> originalLines = (lineRepository != null)
                ? lineRepository.findByVoucherIdOrderByLineNumberAsc(original.getId())
                : original.getLines();
        if (originalLines == null) originalLines = Collections.emptyList();
        int lineNum = 1;
        for (AccountingVoucherLine origLine : originalLines) {
            AccountingVoucherLine revLine = new AccountingVoucherLine();
            revLine.setAccountId(origLine.getAccountId());
            revLine.setCostCentreId(origLine.getCostCentreId());
            revLine.setLineNumber(lineNum++);
            // Swap debit and credit amounts for reversal
            revLine.setDebitAmount(origLine.getCreditAmount());
            revLine.setCreditAmount(origLine.getDebitAmount());
            revLine.setDescription("Reversal: " + (origLine.getDescription() != null ? origLine.getDescription() : ""));
            reversal.addLine(revLine);
        }

        AccountingVoucher savedReversal = voucherRepository.save(reversal);

        if (revJeResp != null && revJeResp.getId() != null) {
            journalRepository.findById(revJeResp.getId()).ifPresent(je -> {
                je.setSourceVoucherId(savedReversal.getId());
                journalRepository.save(je);
            });
        }

        original.setStatus("REVERSED");
        original.setReversedByVoucherId(savedReversal.getId());
        voucherRepository.save(original);

        if (bankAdjustmentRepository != null) {
            bankAdjustmentRepository.findByOrganizationIdAndVoucherIdAndStatus(
                    organizationId, original.getId(), BankAdjustmentStatus.POSTED).ifPresent(adj -> {
                adj.setStatus(BankAdjustmentStatus.REVERSED);
                adj.setReversedBy(actorUserId);
                adj.setReversedAt(OffsetDateTime.now());
                adj.setReversalReason(reason != null && !reason.isBlank() ? reason.trim() : "Voucher reversed");
                bankAdjustmentRepository.save(adj);
            });
        }
        if (payrollPaymentAllocationRepository != null) {
            payrollPaymentAllocationRepository.findByOrganizationIdAndPaymentVoucherIdAndStatusForUpdate(
                    organizationId, original.getId(), PayrollPaymentStatus.POSTED).ifPresent(alloc -> {
                alloc.setStatus(PayrollPaymentStatus.REVERSED);
                alloc.setReversalVoucherId(savedReversal.getId());
                if (revJeResp != null) {
                    alloc.setReversalJournalEntryId(revJeResp.getId());
                }
                alloc.setReversedBy(actorUserId);
                alloc.setReversedAt(OffsetDateTime.now());
                alloc.setReversalReason(reason != null && !reason.isBlank() ? reason.trim() : "Payment voucher reversed");
                payrollPaymentAllocationRepository.save(alloc);
            });
        }
        if (expenseReimbursementAllocationRepository != null) {
            expenseReimbursementAllocationRepository.findByOrganizationIdAndPaymentVoucherIdAndStatusForUpdate(
                    organizationId, original.getId(), ExpenseReimbursementStatus.POSTED).ifPresent(alloc -> {
                alloc.setStatus(ExpenseReimbursementStatus.REVERSED);
                alloc.setReversalVoucherId(savedReversal.getId());
                if (revJeResp != null) {
                    alloc.setReversalJournalEntryId(revJeResp.getId());
                }
                alloc.setReversedBy(actorUserId);
                alloc.setReversedAt(OffsetDateTime.now());
                alloc.setReversalReason(reason != null && !reason.isBlank() ? reason.trim() : "Payment voucher reversed");
                expenseReimbursementAllocationRepository.saveAndFlush(alloc);

                if (expenseClaimRepository != null) {
                    expenseClaimRepository.findByIdAndOrganizationIdForUpdate(alloc.getExpenseClaimId(), organizationId)
                            .ifPresent(claim -> {
                                BigDecimal effectivePaid = expenseReimbursementAllocationRepository
                                        .sumEffectivePaidByClaim(organizationId, claim.getId());
                                if (effectivePaid == null) effectivePaid = BigDecimal.ZERO;
                                boolean accrualPosted = expenseAccountingRecordRepository == null
                                        || expenseAccountingRecordRepository
                                                .findByOrganizationIdAndExpenseClaimId(organizationId, claim.getId())
                                                .map(rec -> rec.getAccountingStatus() == ExpenseAccountingStatus.POSTED)
                                                .orElse(false);
                                if (accrualPosted) {
                                    claim.setStatus(effectivePaid.compareTo(BigDecimal.ZERO) > 0
                                            ? ExpenseClaimStatus.PARTIALLY_PAID
                                            : ExpenseClaimStatus.ACCRUED);
                                    expenseClaimRepository.save(claim);
                                }
                            });
                }
            });
        }

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "VOUCHER_REVERSED",
                "Reversed voucher " + original.getVoucherNumber() + " with reversal voucher " + savedReversal.getVoucherNumber() +
                        (reason != null && !reason.isBlank() ? " (Reason: " + reason.trim() + ")" : ""));

        Map<UUID, ChartOfAccount> accountsMap = loadAccountsForVoucher(savedReversal);
        return mapToResponse(savedReversal, accountsMap);
    }

    @Transactional(readOnly = true)
    public VoucherValidationResult validateDraft(UUID organizationId, UUID voucherId) {
        AccountingVoucher voucher = voucherRepository.findById(voucherId)
                .filter(v -> v.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Voucher not found with id: " + voucherId));

        List<AccountingVoucherLine> lines = voucher.getLines();
        if ((lines == null || lines.isEmpty()) && lineRepository != null) {
            lines = lineRepository.findByVoucherIdOrderByLineNumberAsc(voucherId);
        }

        List<VoucherLineRequest> lineRequests = lines != null
                ? lines.stream().map(l -> new VoucherLineRequest(l.getAccountId(), l.getDebitAmount(), l.getCreditAmount(), l.getDescription())).collect(Collectors.toList())
                : Collections.emptyList();

        VoucherRequest req = new VoucherRequest();
        req.setVoucherType(voucher.getVoucherType());
        req.setVoucherDate(voucher.getVoucherDate());
        req.setLines(lineRequests);

        return validateRequest(organizationId, req);
    }

    @Transactional(readOnly = true)
    public VoucherValidationResult validateRequest(UUID organizationId, VoucherRequest request) {
        VoucherValidationResult result = new VoucherValidationResult();
        result.setValid(true);

        try {
            if (periodService != null) {
            periodService.validatePeriodIsOpenForDate(organizationId, request.getVoucherDate());
        }
        } catch (Exception ex) {
            result.addError(ex.getMessage());
        }

        List<VoucherLineRequest> lines = normalizeLines(request);
        if (lines.size() < 2) {
            result.addError("Double-entry rules require at least two lines for this voucher.");
        }

        BigDecimal totalDebit = BigDecimal.ZERO;
        BigDecimal totalCredit = BigDecimal.ZERO;
        int debitLines = 0;
        int creditLines = 0;

        Set<UUID> accountIds = lines.stream().map(VoucherLineRequest::getAccountId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<UUID, ChartOfAccount> accountsMap = accountRepository.findAllById(accountIds).stream()
                .collect(Collectors.toMap(ChartOfAccount::getId, a -> a));

        int lineNum = 1;
        for (VoucherLineRequest l : lines) {
            BigDecimal dr = sanitizeAmount(l.getDebitAmount());
            BigDecimal cr = sanitizeAmount(l.getCreditAmount());

            if (dr.compareTo(BigDecimal.ZERO) < 0 || cr.compareTo(BigDecimal.ZERO) < 0) {
                result.addError("Line " + lineNum + ": Amounts cannot be negative.");
            }
            if (dr.compareTo(BigDecimal.ZERO) == 0 && cr.compareTo(BigDecimal.ZERO) == 0) {
                result.addError("Line " + lineNum + ": Must specify either a debit or credit amount.");
            }
            if (dr.compareTo(BigDecimal.ZERO) > 0 && cr.compareTo(BigDecimal.ZERO) > 0) {
                result.addError("Line " + lineNum + ": A single line cannot have both debit and credit amounts.");
            }

            if (dr.compareTo(BigDecimal.ZERO) > 0) debitLines++;
            if (cr.compareTo(BigDecimal.ZERO) > 0) creditLines++;

            totalDebit = totalDebit.add(dr);
            totalCredit = totalCredit.add(cr);

            if (l.getAccountId() == null) {
                result.addError("Line " + lineNum + ": Account must be selected.");
            } else {
                ChartOfAccount acc = accountsMap.get(l.getAccountId());
                if (acc == null) {
                    result.addError("Line " + lineNum + ": Account not found with ID " + l.getAccountId());
                } else {
                    if (!acc.getOrganizationId().equals(organizationId)) {
                        result.addError("Line " + lineNum + ": Cross-tenant violation - Account does not belong to this organization.");
                    }
                    if (!acc.isActive()) {
                        result.addError("Line " + lineNum + ": Account " + acc.getAccountCode() + " is inactive.");
                    }
                }
            }
            lineNum++;
        }

        if (debitLines == 0 || creditLines == 0) {
            result.addError("Double-entry rules require at least one debit line and one credit line.");
        }

        result.setTotalDebit(totalDebit);
        result.setTotalCredit(totalCredit);
        BigDecimal diff = totalDebit.subtract(totalCredit).abs();
        result.setDifference(diff);
        boolean balanced = totalDebit.compareTo(BigDecimal.ZERO) > 0 && diff.compareTo(BigDecimal.ZERO) == 0;
        result.setBalanced(balanced);

        if (!balanced) {
            result.addError("Voucher is out of balance: Total Debits (" + totalDebit + ") != Total Credits (" + totalCredit + "). Difference: " + diff);
        }

        // Voucher-specific accounting rules validation
        try {
            validateVoucherTypeRules(request.getVoucherType(), lines, accountsMap);
        } catch (Exception ex) {
            result.addError(ex.getMessage());
        }

        if (!result.getErrors().isEmpty()) {
            result.setValid(false);
        }

        return result;
    }

    @Transactional(readOnly = true)
    public List<VoucherResponse> getVouchers(UUID organizationId, VoucherType type, String status,
                                            LocalDate startDate, LocalDate endDate, String search) {
        List<AccountingVoucher> vouchers;
        if (type != null) {
            vouchers = voucherRepository.findByOrganizationIdAndVoucherTypeOrderByVoucherDateDescCreatedAtDesc(organizationId, type);
        } else if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            vouchers = voucherRepository.findByOrganizationIdAndStatusOrderByVoucherDateDescCreatedAtDesc(organizationId, status.toUpperCase());
        } else if (startDate != null && endDate != null) {
            vouchers = voucherRepository.findByOrganizationIdAndVoucherDateBetweenOrderByVoucherDateDesc(organizationId, startDate, endDate);
        } else {
            vouchers = voucherRepository.findByOrganizationIdOrderByVoucherDateDescCreatedAtDesc(organizationId);
        }

        // Apply in-memory secondary filters
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status) && type != null) {
            vouchers = vouchers.stream().filter(v -> status.equalsIgnoreCase(v.getStatus())).collect(Collectors.toList());
        }
        if (startDate != null && endDate != null && (type != null || status != null)) {
            vouchers = vouchers.stream().filter(v -> !v.getVoucherDate().isBefore(startDate) && !v.getVoucherDate().isAfter(endDate)).collect(Collectors.toList());
        }
        if (search != null && !search.isBlank()) {
            String q = search.toLowerCase().trim();
            vouchers = vouchers.stream().filter(v ->
                    (v.getVoucherNumber() != null && v.getVoucherNumber().toLowerCase().contains(q)) ||
                    (v.getReferenceNumber() != null && v.getReferenceNumber().toLowerCase().contains(q)) ||
                    (v.getDescription() != null && v.getDescription().toLowerCase().contains(q)) ||
                    (v.getNarration() != null && v.getNarration().toLowerCase().contains(q))
            ).collect(Collectors.toList());
        }

        Map<UUID, ChartOfAccount> accountsCache = accountRepository.findByOrganizationIdOrderByAccountCodeAsc(organizationId).stream()
                .collect(Collectors.toMap(ChartOfAccount::getId, a -> a));

        return vouchers.stream()
                .map(v -> mapToResponse(v, accountsCache))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public VoucherResponse getVoucherById(UUID organizationId, UUID voucherId) {
        AccountingVoucher voucher = voucherRepository.findById(voucherId)
                .filter(v -> v.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Voucher not found with id: " + voucherId));

        Map<UUID, ChartOfAccount> accountsCache = accountRepository.findByOrganizationIdOrderByAccountCodeAsc(organizationId).stream()
                .collect(Collectors.toMap(ChartOfAccount::getId, a -> a));

        return mapToResponse(voucher, accountsCache);
    }

    private void validateVoucherTypeRules(VoucherType type, List<VoucherLineRequest> lines, Map<UUID, ChartOfAccount> accountsMap) {
        if (type == null) return;

        switch (type) {
            case PAYMENT:
                // Payment voucher records money paid: at least one credit must be to a Cash or Bank account
                boolean hasCashOrBankCredit = lines.stream().anyMatch(l ->
                        sanitizeAmount(l.getCreditAmount()).compareTo(BigDecimal.ZERO) > 0 &&
                        isCashOrBank(accountsMap.get(l.getAccountId())));
                if (!hasCashOrBankCredit) {
                    throw new IllegalArgumentException("Payment Voucher rule: Money disbursed must be credited from a Cash or Bank account.");
                }
                break;

            case RECEIPT:
                // Receipt voucher records money received: at least one debit must be into a Cash or Bank account
                boolean hasCashOrBankDebit = lines.stream().anyMatch(l ->
                        sanitizeAmount(l.getDebitAmount()).compareTo(BigDecimal.ZERO) > 0 &&
                        isCashOrBank(accountsMap.get(l.getAccountId())));
                if (!hasCashOrBankDebit) {
                    throw new IllegalArgumentException("Receipt Voucher rule: Money received must be debited into a Cash or Bank account.");
                }
                break;

            case CONTRA:
                // Contra voucher: money transfer strictly between Cash and Bank accounts
                for (VoucherLineRequest l : lines) {
                    ChartOfAccount acc = accountsMap.get(l.getAccountId());
                    if (acc != null && !isCashOrBank(acc)) {
                        throw new IllegalArgumentException("Contra Voucher rule: Contra vouchers are strictly for transfers between Cash and Bank accounts. Account '" +
                                acc.getAccountName() + "' is not a Cash or Bank account.");
                    }
                }
                break;

            case JOURNAL:
            case OPENING_BALANCE:
            case ADJUSTMENT:
            default:
                // General double-entry adjustment
                break;
        }
    }

    private boolean isCashOrBank(ChartOfAccount acc) {
        if (acc == null) return false;
        String subtype = acc.getAccountSubtype() != null ? acc.getAccountSubtype().toUpperCase() : "";
        String name = acc.getAccountName() != null ? acc.getAccountName().toLowerCase() : "";
        return acc.getAccountType() == AccountType.ASSET &&
                (subtype.contains("CASH") || subtype.contains("BANK") ||
                 name.contains("cash") || name.contains("bank") ||
                 acc.getAccountCode().startsWith("10"));
    }

    private List<VoucherLineRequest> normalizeLines(VoucherRequest request) {
        if (request.getLines() != null && !request.getLines().isEmpty()) {
            return request.getLines();
        }
        // Legacy fallback support for 2-account requests
        if (request.getPrimaryAccountId() != null && request.getContraAccountId() != null && request.getAmount() != null) {
            UUID debitId;
            UUID creditId;
            if (request.getVoucherType() == VoucherType.RECEIPT) {
                debitId = request.getPrimaryAccountId();
                creditId = request.getContraAccountId();
            } else {
                debitId = request.getPrimaryAccountId();
                creditId = request.getContraAccountId();
            }
            return List.of(
                    new VoucherLineRequest(debitId, request.getAmount(), BigDecimal.ZERO, request.getNarration()),
                    new VoucherLineRequest(creditId, BigDecimal.ZERO, request.getAmount(), request.getNarration())
            );
        }
        return Collections.emptyList();
    }

    private JournalEntryRequest buildJournalEntryRequest(AccountingVoucher voucher, String voucherNumber, List<VoucherLineRequest> lines) {
        List<JournalEntryLineRequest> jeLines = lines.stream()
                .map(l -> {
                    JournalEntryLineRequest jel = new JournalEntryLineRequest(
                            l.getAccountId(),
                            sanitizeAmount(l.getDebitAmount()),
                            sanitizeAmount(l.getCreditAmount()),
                            l.getDescription() != null ? l.getDescription() : (voucher.getVoucherType() + " Voucher " + voucherNumber)
                    );
                    jel.setCostCentreId(l.getCostCentreId());
                    return jel;
                })
                .collect(Collectors.toList());

        String memo = voucher.getDescription() != null && !voucher.getDescription().isBlank()
                ? voucher.getDescription()
                : (voucher.getNarration() != null ? voucher.getNarration() : (voucher.getVoucherType() + " Voucher " + voucherNumber));

        JournalEntryRequest jeReq = new JournalEntryRequest(
                voucher.getVoucherDate(),
                voucherNumber,
                voucher.getVoucherType() + ": " + memo,
                true,
                jeLines
        );
        jeReq.setFinancialYearId(voucher.getFinancialYearId());
        jeReq.setFinancialPeriodId(voucher.getAccountingPeriodId());
        return jeReq;
    }

    private String generateNextVoucherNumber(UUID organizationId, VoucherType type, LocalDate date) {
        int year = date.getYear();
        String prefix = getVoucherPrefix(type);
        long nextSeq;
        try {
            Long seq = sequenceRepository != null ? sequenceRepository.getNextSequenceNumber(organizationId, type.name(), year) : null;
            nextSeq = (seq != null) ? seq : 1L;
        } catch (Exception ex) {
            long count = voucherRepository.findByOrganizationIdAndVoucherTypeOrderByVoucherDateDescCreatedAtDesc(organizationId, type).size() + 1;
            nextSeq = count;
        }
        return String.format("%s-%d-%06d", prefix, year, nextSeq);
    }

    private String getVoucherPrefix(VoucherType type) {
        return switch (type) {
            case PAYMENT -> "PV";
            case RECEIPT -> "RV";
            case CONTRA -> "CV";
            case JOURNAL -> "JV";
            case OPENING_BALANCE -> "OBV";
            case ADJUSTMENT -> "AV";
        };
    }

    private void validateDoubleEntryBalance(BigDecimal totalDebit, BigDecimal totalCredit) {
        if (totalDebit == null || totalCredit == null || totalDebit.compareTo(totalCredit) != 0) {
            throw new IllegalArgumentException("Voucher double-entry equilibrium failed: Total Debits (" +
                    totalDebit + ") must strictly equal Total Credits (" + totalCredit + ")");
        }
        if (totalDebit.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Total voucher amount must be strictly greater than zero");
        }
    }

    private Map<UUID, ChartOfAccount> loadAndValidateAccounts(UUID organizationId, List<VoucherLineRequest> lines) {
        Set<UUID> accountIds = lines.stream().map(VoucherLineRequest::getAccountId).collect(Collectors.toSet());
        List<ChartOfAccount> accounts = accountRepository.findAllById(accountIds);
        Map<UUID, ChartOfAccount> map = new HashMap<>();

        for (ChartOfAccount acc : accounts) {
            if (!acc.getOrganizationId().equals(organizationId)) {
                throw new IllegalArgumentException("Cross-tenant violation: Account " + acc.getAccountCode() +
                        " does not belong to organization " + organizationId);
            }
            if (!acc.isActive()) {
                throw new IllegalArgumentException("Account " + acc.getAccountCode() + " is inactive and cannot be used in transactions");
            }
            map.put(acc.getId(), acc);
        }

        for (UUID requestedId : accountIds) {
            if (!map.containsKey(requestedId)) {
                throw new ResourceNotFoundException("Account not found with id: " + requestedId);
            }
        }

        return map;
    }

    private Map<UUID, ChartOfAccount> loadAccountsForVoucher(AccountingVoucher voucher) {
        List<AccountingVoucherLine> lines = voucher.getLines();
        if (lines == null || lines.isEmpty()) {
            lines = lineRepository.findByVoucherIdOrderByLineNumberAsc(voucher.getId());
        }
        Set<UUID> accountIds = lines.stream().map(AccountingVoucherLine::getAccountId).collect(Collectors.toSet());
        return accountRepository.findAllById(accountIds).stream()
                .collect(Collectors.toMap(ChartOfAccount::getId, a -> a));
    }

    private BigDecimal sanitizeAmount(BigDecimal amount) {
        if (amount == null) return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        return amount.setScale(4, RoundingMode.HALF_UP);
    }

    private VoucherResponse mapToResponse(AccountingVoucher v, Map<UUID, ChartOfAccount> accountsCache) {
        List<AccountingVoucherLine> lines = v.getLines();
        if (lines == null || lines.isEmpty()) {
            lines = lineRepository.findByVoucherIdOrderByLineNumberAsc(v.getId());
        }

        Map<UUID, CostCentre> ccMap = Collections.emptyMap();
        if (costCentreRepository != null) {
            Set<UUID> ccIds = lines.stream()
                    .map(AccountingVoucherLine::getCostCentreId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            if (!ccIds.isEmpty()) {
                ccMap = costCentreRepository.findByOrganizationIdAndIdIn(v.getOrganizationId(), ccIds)
                        .stream()
                        .collect(Collectors.toMap(CostCentre::getId, c -> c));
            }
        }
        Map<UUID, CostCentre> resolvedCcMap = ccMap;

        List<VoucherLineResponse> lineResponses = lines.stream().map(l -> {
            ChartOfAccount acc = accountsCache.get(l.getAccountId());
            String code = acc != null ? acc.getAccountCode() : "";
            String name = acc != null ? acc.getAccountName() : "";
            VoucherLineResponse vr = new VoucherLineResponse(
                    l.getId(), l.getAccountId(), code, name, l.getLineNumber(),
                    l.getDebitAmount(), l.getCreditAmount(), l.getDescription());
            if (l.getCostCentreId() != null) {
                vr.setCostCentreId(l.getCostCentreId());
                CostCentre cc = resolvedCcMap.get(l.getCostCentreId());
                if (cc != null) {
                    vr.setCostCentreCode(cc.getCode());
                    vr.setCostCentreName(cc.getName());
                }
            }
            return vr;
        }).collect(Collectors.toList());

        BigDecimal sumDebit = lines.stream().map(AccountingVoucherLine::getDebitAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal sumCredit = lines.stream().map(AccountingVoucherLine::getCreditAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        // Find primary and contra account names if set
        String primaryName = v.getPrimaryAccountId() != null && accountsCache.containsKey(v.getPrimaryAccountId())
                ? accountsCache.get(v.getPrimaryAccountId()).getAccountName() : "";
        String contraName = v.getContraAccountId() != null && accountsCache.containsKey(v.getContraAccountId())
                ? accountsCache.get(v.getContraAccountId()).getAccountName() : "";

        // Find linked journal entry number if present
        String jeNumber = null;
        if (v.getJournalEntryId() != null) {
            jeNumber = journalRepository.findById(v.getJournalEntryId()).map(JournalEntry::getEntryNumber).orElse(null);
        }

        VoucherResponse resp = new VoucherResponse();
        resp.setId(v.getId());
        resp.setOrganizationId(v.getOrganizationId());
        resp.setVoucherNumber(v.getVoucherNumber());
        resp.setVoucherType(v.getVoucherType());
        resp.setVoucherDate(v.getVoucherDate());
        resp.setAmount(v.getAmount() != null && v.getAmount().compareTo(BigDecimal.ZERO) > 0 ? v.getAmount() : sumDebit);
        resp.setPrimaryAccountId(v.getPrimaryAccountId());
        resp.setPrimaryAccountName(primaryName);
        resp.setContraAccountId(v.getContraAccountId());
        resp.setContraAccountName(contraName);
        resp.setFinancialYearId(v.getFinancialYearId());
        resp.setAccountingPeriodId(v.getAccountingPeriodId());
        resp.setReferenceNumber(v.getReferenceNumber());
        resp.setNarration(v.getNarration());
        resp.setDescription(v.getDescription() != null ? v.getDescription() : v.getNarration());
        resp.setStatus(v.getStatus());
        resp.setJournalEntryId(v.getJournalEntryId());
        resp.setJournalEntryNumber(jeNumber);
        resp.setCustomerId(v.getCustomerId());
        resp.setSupplierId(v.getSupplierId());
        resp.setAllocatedAmount(v.getAllocatedAmount());
        resp.setReversalOfVoucherId(v.getReversalOfVoucherId());
        resp.setReversedByVoucherId(v.getReversedByVoucherId());
        resp.setCreatedByUserId(v.getCreatedByUserId());
        resp.setPostedByUserId(v.getPostedByUserId());
        resp.setPostingDate(v.getPostingDate());
        resp.setCreatedAt(v.getCreatedAt());
        resp.setUpdatedAt(v.getUpdatedAt());
        resp.setTotalDebit(sumDebit);
        resp.setTotalCredit(sumCredit);
        resp.setLines(lineResponses);

        return resp;
    }

    private void validateVoucherPartyOwnership(UUID organizationId, VoucherType voucherType,
                                               UUID customerId, UUID supplierId) {
        if (customerId != null && supplierId != null) {
            throw new IllegalArgumentException("Voucher cannot specify both customer and supplier");
        }
        if (voucherType == VoucherType.RECEIPT) {
            if (supplierId != null) {
                throw new IllegalArgumentException("Receipt voucher cannot specify a supplier");
            }
            if (customerId != null && customerRepository != null) {
                customerRepository.findByIdAndOrganizationId(customerId, organizationId)
                        .orElseThrow(() -> new ResourceNotFoundException("Customer not found in organization: " + customerId));
            }
        } else if (voucherType == VoucherType.PAYMENT) {
            if (customerId != null) {
                throw new IllegalArgumentException("Payment voucher cannot specify a customer");
            }
            if (supplierId != null && supplierRepository != null) {
                supplierRepository.findByIdAndOrganizationId(supplierId, organizationId)
                        .orElseThrow(() -> new ResourceNotFoundException("Supplier not found in organization: " + supplierId));
            }
        } else {
            if (customerId != null && customerRepository != null) {
                customerRepository.findByIdAndOrganizationId(customerId, organizationId)
                        .orElseThrow(() -> new ResourceNotFoundException("Customer not found in organization: " + customerId));
            }
            if (supplierId != null && supplierRepository != null) {
                supplierRepository.findByIdAndOrganizationId(supplierId, organizationId)
                        .orElseThrow(() -> new ResourceNotFoundException("Supplier not found in organization: " + supplierId));
            }
        }
    }
}
