package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.*;
import com.virtualca.model.hr.ExpenseAccountingStatus;
import com.virtualca.model.hr.PayrollAccountingStatus;
import com.virtualca.repository.hr.ExpenseAccountingRecordRepository;
import com.virtualca.repository.hr.PayrollAccountingRecordRepository;
import com.virtualca.repository.accounting.BankTransactionMatchRepository;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.accounting.CostCentreRepository;
import com.virtualca.repository.accounting.FinancialYearClosingRepository;
import com.virtualca.repository.accounting.FixedAssetDepreciationScheduleRepository;
import com.virtualca.repository.accounting.FixedAssetDisposalRepository;
import com.virtualca.repository.accounting.FixedAssetRepository;
import com.virtualca.repository.accounting.JournalEntryLineRepository;
import com.virtualca.repository.accounting.JournalEntryRepository;
import com.virtualca.repository.accounting.JournalSequenceRepository;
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
public class DoubleEntryAccountingEngine {

    private final JournalEntryRepository entryRepository;
    private final JournalEntryLineRepository lineRepository;
    private final ChartOfAccountRepository accountRepository;
    private final JournalSequenceRepository sequenceRepository;
    private final AccountingPeriodService periodService;
    private final AuditLogService auditLogService;

    @Autowired(required = false)
    private BankTransactionMatchRepository bankTransactionMatchRepository;

    @Autowired(required = false)
    private FixedAssetRepository fixedAssetRepository;

    @Autowired(required = false)
    private FixedAssetDepreciationScheduleRepository fixedAssetScheduleRepository;

    @Autowired(required = false)
    private FixedAssetDisposalRepository fixedAssetDisposalRepository;

    @Autowired(required = false)
    private PayrollAccountingRecordRepository payrollAccountingRecordRepository;

    @Autowired(required = false)
    private ExpenseAccountingRecordRepository expenseAccountingRecordRepository;

    @Autowired(required = false)
    private FinancialYearClosingRepository fyClosingRepository;

    @Autowired(required = false)
    private CostCentreRepository costCentreRepository;

    public DoubleEntryAccountingEngine(JournalEntryRepository entryRepository,
                                       JournalEntryLineRepository lineRepository,
                                       ChartOfAccountRepository accountRepository,
                                       JournalSequenceRepository sequenceRepository,
                                       AccountingPeriodService periodService,
                                       AuditLogService auditLogService) {
        this.entryRepository = entryRepository;
        this.lineRepository = lineRepository;
        this.accountRepository = accountRepository;
        this.sequenceRepository = sequenceRepository;
        this.periodService = periodService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public JournalEntryResponse createJournalEntry(UUID organizationId, JournalEntryRequest request,
                                                   UUID actorUserId, String actorEmail) {
        if (request.getLines() == null || request.getLines().size() < 2) {
            throw new IllegalArgumentException("Double-entry rules require at least two lines (at least one debit and one credit)");
        }

        periodService.validatePeriodIsOpenForDate(organizationId, request.getEntryDate());
        String entryNumber = generateNextEntryNumber(organizationId, request.getEntryDate());
        UUID periodId = request.getFinancialPeriodId() != null
                ? request.getFinancialPeriodId()
                : periodService.findPeriodIdForDate(organizationId, request.getEntryDate()).orElse(null);
        UUID fyId = request.getFinancialYearId() != null
                ? request.getFinancialYearId()
                : periodService.findFinancialYearIdForDate(organizationId, request.getEntryDate()).orElse(null);

        JournalEntry entry = new JournalEntry();
        entry.setOrganizationId(organizationId);
        entry.setEntryNumber(entryNumber);
        entry.setEntryDate(request.getEntryDate());
        entry.setFinancialYearId(fyId);
        entry.setFinancialPeriodId(periodId);
        entry.setReferenceNumber(request.getReferenceNumber());
        entry.setDescription(request.getDescription());
        entry.setCreatedByUserId(actorUserId);
        entry.setStatus(JournalEntryStatus.DRAFT);

        BigDecimal sumDebit = BigDecimal.ZERO;
        BigDecimal sumCredit = BigDecimal.ZERO;
        int debitCount = 0;
        int creditCount = 0;

        Map<UUID, ChartOfAccount> accountsMap = loadAndValidateAccounts(organizationId, request.getLines());
        validateAndLoadActiveCostCentresForShare(organizationId,
                request.getLines().stream().map(JournalEntryLineRequest::getCostCentreId).collect(Collectors.toList()));

        int lineNum = 1;
        for (JournalEntryLineRequest lineReq : request.getLines()) {
            BigDecimal debit = sanitizeAmount(lineReq.getDebitAmount());
            BigDecimal credit = sanitizeAmount(lineReq.getCreditAmount());

            if (debit.compareTo(BigDecimal.ZERO) < 0 || credit.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Amounts cannot be negative. Line " + lineNum);
            }
            if (debit.compareTo(BigDecimal.ZERO) == 0 && credit.compareTo(BigDecimal.ZERO) == 0) {
                throw new IllegalArgumentException("Each line must specify either a non-zero debit or a non-zero credit");
            }
            if (debit.compareTo(BigDecimal.ZERO) > 0 && credit.compareTo(BigDecimal.ZERO) > 0) {
                throw new IllegalArgumentException("A single line cannot have both debit and credit amounts");
            }

            if (debit.compareTo(BigDecimal.ZERO) > 0) debitCount++;
            if (credit.compareTo(BigDecimal.ZERO) > 0) creditCount++;

            sumDebit = sumDebit.add(debit);
            sumCredit = sumCredit.add(credit);

            JournalEntryLine line = new JournalEntryLine();
            line.setAccountId(lineReq.getAccountId());
            line.setCostCentreId(lineReq.getCostCentreId());
            line.setLineNumber(lineNum++);
            line.setDebitAmount(debit);
            line.setCreditAmount(credit);
            line.setDescription(lineReq.getDescription());
            entry.addLine(line);
        }

        if (debitCount == 0 || creditCount == 0) {
            throw new IllegalArgumentException("Double-entry rules require at least one debit line and one credit line");
        }

        entry.setTotalDebit(sumDebit);
        entry.setTotalCredit(sumCredit);

        if (request.isAutoPost()) {
            validateDoubleEntryBalance(sumDebit, sumCredit);
            entry.setStatus(JournalEntryStatus.POSTED);
            entry.setPostingDate(OffsetDateTime.now());
            entry.setPostedByUserId(actorUserId);
            updateAccountBalances(entry, accountsMap, false);
        }

        JournalEntry saved = entryRepository.save(entry);

        if (saved.getStatus() == JournalEntryStatus.POSTED) {
            auditLogService.logEvent(organizationId, actorUserId, actorEmail, "JOURNAL_ENTRY_POSTED",
                    "Posted journal entry " + saved.getEntryNumber() + " (Amount: " + saved.getTotalDebit() + ")");
        } else {
            auditLogService.logEvent(organizationId, actorUserId, actorEmail, "JOURNAL_ENTRY_DRAFT_CREATED",
                    "Created draft journal entry " + saved.getEntryNumber());
        }

        return mapToResponse(saved, accountsMap);
    }

    /**
     * Controlled posting path used exclusively by FinancialYearClosingService after all periods in the
     * financial year are verified closed and the FinancialYear row is locked FOR UPDATE.
     */
    @Transactional
    public JournalEntryResponse postSystemYearEndClosingEntry(UUID organizationId,
                                                              UUID financialYearId,
                                                              UUID finalPeriodId,
                                                              LocalDate entryDate,
                                                              String referenceNumber,
                                                              String description,
                                                              List<JournalEntryLineRequest> lines,
                                                              UUID actorUserId,
                                                              String actorEmail) {
        if (lines == null || lines.size() < 2) {
            throw new IllegalArgumentException("Year-end closing journal requires at least two lines");
        }
        String entryNumber = generateNextEntryNumber(organizationId, entryDate);

        JournalEntry entry = new JournalEntry();
        entry.setOrganizationId(organizationId);
        entry.setEntryNumber(entryNumber);
        entry.setEntryDate(entryDate);
        entry.setFinancialYearId(financialYearId);
        entry.setFinancialPeriodId(finalPeriodId);
        entry.setReferenceNumber(referenceNumber);
        entry.setDescription(description);
        entry.setCreatedByUserId(actorUserId);
        entry.setStatus(JournalEntryStatus.POSTED);
        entry.setPostingDate(OffsetDateTime.now());
        entry.setPostedByUserId(actorUserId);

        BigDecimal sumDebit = BigDecimal.ZERO;
        BigDecimal sumCredit = BigDecimal.ZERO;
        int debitCount = 0;
        int creditCount = 0;

        Map<UUID, ChartOfAccount> accountsMap = loadAndValidateAccounts(organizationId, lines);

        int lineNum = 1;
        for (JournalEntryLineRequest lineReq : lines) {
            BigDecimal debit = sanitizeAmount(lineReq.getDebitAmount());
            BigDecimal credit = sanitizeAmount(lineReq.getCreditAmount());

            if (debit.compareTo(BigDecimal.ZERO) < 0 || credit.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Amounts cannot be negative on line " + lineNum);
            }
            if (debit.compareTo(BigDecimal.ZERO) == 0 && credit.compareTo(BigDecimal.ZERO) == 0) {
                throw new IllegalArgumentException("Each line must have a non-zero debit or credit");
            }
            if (debit.compareTo(BigDecimal.ZERO) > 0 && credit.compareTo(BigDecimal.ZERO) > 0) {
                throw new IllegalArgumentException("A single line cannot have both debit and credit amounts");
            }

            if (debit.compareTo(BigDecimal.ZERO) > 0) debitCount++;
            if (credit.compareTo(BigDecimal.ZERO) > 0) creditCount++;

            sumDebit = sumDebit.add(debit);
            sumCredit = sumCredit.add(credit);

            JournalEntryLine line = new JournalEntryLine();
            line.setAccountId(lineReq.getAccountId());
            line.setLineNumber(lineNum++);
            line.setDebitAmount(debit);
            line.setCreditAmount(credit);
            line.setDescription(lineReq.getDescription());
            entry.addLine(line);
        }

        if (debitCount == 0 || creditCount == 0) {
            throw new IllegalArgumentException("Year-end closing journal requires at least one debit line and one credit line");
        }
        validateDoubleEntryBalance(sumDebit, sumCredit);

        entry.setTotalDebit(sumDebit);
        entry.setTotalCredit(sumCredit);
        updateAccountBalances(entry, accountsMap, false);

        JournalEntry saved = entryRepository.save(entry);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "JOURNAL_ENTRY_POSTED",
                "Posted year-end closing journal entry " + saved.getEntryNumber() + " (Amount: " + saved.getTotalDebit() + ")");
        return mapToResponse(saved, accountsMap);
    }

    @Transactional
    public JournalEntryResponse postJournalEntry(UUID organizationId, UUID entryId,
                                                 UUID actorUserId, String actorEmail) {
        JournalEntry entry = entryRepository.findById(entryId)
                .filter(e -> e.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Journal entry not found with id: " + entryId));

        if (entry.getStatus() == JournalEntryStatus.POSTED) {
            // Already posted - idempotent return
            Map<UUID, ChartOfAccount> accountsMap = loadAccountsForEntry(entry.getId());
            return mapToResponse(entry, accountsMap);
        }
        if (entry.getStatus() == JournalEntryStatus.REVERSED) {
            throw new IllegalStateException("Cannot post a reversed journal entry");
        }

        periodService.validatePeriodIsOpenForDate(organizationId, entry.getEntryDate());
        validateDoubleEntryBalance(entry.getTotalDebit(), entry.getTotalCredit());

        List<JournalEntryLine> lines = lineRepository.findByJournalEntryIdOrderByLineNumberAsc(entryId);
        if (lines == null || lines.size() < 2) {
            throw new IllegalArgumentException("Double-entry rules require at least two lines");
        }

        Set<UUID> accountIds = lines.stream().map(JournalEntryLine::getAccountId).collect(Collectors.toSet());
        Map<UUID, ChartOfAccount> accountsMap = accountRepository.findAllById(accountIds).stream()
                .collect(Collectors.toMap(ChartOfAccount::getId, a -> a));

        // Validate account active status and organization ownership
        for (JournalEntryLine line : lines) {
            ChartOfAccount acc = accountsMap.get(line.getAccountId());
            if (acc == null) {
                throw new ResourceNotFoundException("Account not found: " + line.getAccountId());
            }
            if (!acc.getOrganizationId().equals(organizationId)) {
                throw new IllegalArgumentException("Cross-tenant violation: Account " + acc.getAccountCode() + " does not belong to organization " + organizationId);
            }
            if (!acc.isActive()) {
                throw new IllegalArgumentException("Account " + acc.getAccountCode() + " is inactive and cannot be posted to");
            }
        }

        validateAndLoadActiveCostCentresForShare(organizationId,
                lines.stream().map(JournalEntryLine::getCostCentreId).collect(Collectors.toList()));

        // Link financial year and period if not already set
        if (entry.getFinancialPeriodId() == null) {
            entry.setFinancialPeriodId(periodService.findPeriodIdForDate(organizationId, entry.getEntryDate()).orElse(null));
        }
        if (entry.getFinancialYearId() == null) {
            entry.setFinancialYearId(periodService.findFinancialYearIdForDate(organizationId, entry.getEntryDate()).orElse(null));
        }

        entry.setStatus(JournalEntryStatus.POSTED);
        entry.setPostingDate(OffsetDateTime.now());
        entry.setPostedByUserId(actorUserId);
        updateAccountBalances(entry, accountsMap, false);

        JournalEntry saved = entryRepository.save(entry);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "JOURNAL_ENTRY_POSTED",
                "Posted draft journal entry " + saved.getEntryNumber() + " (Amount: " + saved.getTotalDebit() + ")");

        return mapToResponse(saved, accountsMap);
    }

    @Transactional
    public JournalEntryResponse updateDraftJournalEntry(UUID organizationId, UUID entryId,
                                                        JournalEntryRequest request,
                                                        UUID actorUserId, String actorEmail) {
        JournalEntry entry = entryRepository.findById(entryId)
                .filter(e -> e.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Journal entry not found with id: " + entryId));

        if (entry.getStatus() != JournalEntryStatus.DRAFT) {
            throw new IllegalStateException("Posted entries are immutable. Please reverse the transaction and create an adjustment entry.");
        }

        if (request.getLines() == null || request.getLines().size() < 2) {
            throw new IllegalArgumentException("Double-entry rules require at least two lines (at least one debit and one credit)");
        }

        periodService.validatePeriodIsOpenForDate(organizationId, request.getEntryDate());
        UUID periodId = request.getFinancialPeriodId() != null
                ? request.getFinancialPeriodId()
                : periodService.findPeriodIdForDate(organizationId, request.getEntryDate()).orElse(null);
        UUID fyId = request.getFinancialYearId() != null
                ? request.getFinancialYearId()
                : periodService.findFinancialYearIdForDate(organizationId, request.getEntryDate()).orElse(null);

        entry.setEntryDate(request.getEntryDate());
        entry.setFinancialYearId(fyId);
        entry.setFinancialPeriodId(periodId);
        entry.setReferenceNumber(request.getReferenceNumber());
        entry.setDescription(request.getDescription());
        entry.clearLines();

        BigDecimal sumDebit = BigDecimal.ZERO;
        BigDecimal sumCredit = BigDecimal.ZERO;
        int debitCount = 0;
        int creditCount = 0;

        Map<UUID, ChartOfAccount> accountsMap = loadAndValidateAccounts(organizationId, request.getLines());
        validateAndLoadActiveCostCentresForShare(organizationId,
                request.getLines().stream().map(JournalEntryLineRequest::getCostCentreId).collect(Collectors.toList()));

        int lineNum = 1;
        for (JournalEntryLineRequest lineReq : request.getLines()) {
            BigDecimal debit = sanitizeAmount(lineReq.getDebitAmount());
            BigDecimal credit = sanitizeAmount(lineReq.getCreditAmount());

            if (debit.compareTo(BigDecimal.ZERO) < 0 || credit.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Amounts cannot be negative. Line " + lineNum);
            }
            if (debit.compareTo(BigDecimal.ZERO) == 0 && credit.compareTo(BigDecimal.ZERO) == 0) {
                throw new IllegalArgumentException("Each line must specify either a non-zero debit or a non-zero credit");
            }
            if (debit.compareTo(BigDecimal.ZERO) > 0 && credit.compareTo(BigDecimal.ZERO) > 0) {
                throw new IllegalArgumentException("A single line cannot have both debit and credit amounts");
            }

            if (debit.compareTo(BigDecimal.ZERO) > 0) debitCount++;
            if (credit.compareTo(BigDecimal.ZERO) > 0) creditCount++;

            sumDebit = sumDebit.add(debit);
            sumCredit = sumCredit.add(credit);

            JournalEntryLine line = new JournalEntryLine();
            line.setAccountId(lineReq.getAccountId());
            line.setCostCentreId(lineReq.getCostCentreId());
            line.setLineNumber(lineNum++);
            line.setDebitAmount(debit);
            line.setCreditAmount(credit);
            line.setDescription(lineReq.getDescription());
            entry.addLine(line);
        }

        if (debitCount == 0 || creditCount == 0) {
            throw new IllegalArgumentException("Double-entry rules require at least one debit line and one credit line");
        }

        entry.setTotalDebit(sumDebit);
        entry.setTotalCredit(sumCredit);

        if (request.isAutoPost()) {
            validateDoubleEntryBalance(sumDebit, sumCredit);
            entry.setStatus(JournalEntryStatus.POSTED);
            entry.setPostingDate(OffsetDateTime.now());
            entry.setPostedByUserId(actorUserId);
            updateAccountBalances(entry, accountsMap, false);
        }

        JournalEntry saved = entryRepository.save(entry);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "JOURNAL_ENTRY_DRAFT_UPDATED",
                "Updated draft journal entry " + saved.getEntryNumber());

        return mapToResponse(saved, accountsMap);
    }

    @Transactional
    public void deleteDraftJournalEntry(UUID organizationId, UUID entryId,
                                        UUID actorUserId, String actorEmail) {
        JournalEntry entry = entryRepository.findById(entryId)
                .filter(e -> e.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Journal entry not found with id: " + entryId));

        if (entry.getStatus() != JournalEntryStatus.DRAFT) {
            throw new IllegalStateException("Posted journal entries cannot be deleted. Use reversal instead.");
        }

        entryRepository.delete(entry);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "JOURNAL_ENTRY_DRAFT_DELETED",
                "Deleted draft journal entry " + entry.getEntryNumber());
    }

    @Transactional
    public JournalEntryResponse reverseJournalEntry(UUID organizationId, UUID entryId, String reversalReason,
                                                    UUID actorUserId, String actorEmail) {
        return reverseJournalEntry(organizationId, entryId, reversalReason, null, actorUserId, actorEmail);
    }

    @Transactional
    public JournalEntryResponse reverseJournalEntry(UUID organizationId, UUID entryId, String reversalReason,
                                                    LocalDate requestedReversalDate,
                                                    UUID actorUserId, String actorEmail) {
        JournalEntry original = entryRepository.findByIdAndOrganizationIdForUpdate(entryId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Journal entry not found with id: " + entryId));

        if (original.getStatus() != JournalEntryStatus.POSTED) {
            throw new IllegalStateException("Only posted journal entries can be reversed");
        }
        if (original.getReversedByEntryId() != null || original.getStatus() == JournalEntryStatus.REVERSED) {
            throw new IllegalStateException("Journal entry " + original.getEntryNumber() + " has already been reversed");
        }
        if (bankTransactionMatchRepository != null
                && bankTransactionMatchRepository.existsByOrganizationIdAndJournalEntryIdAndStatus(
                        organizationId, original.getId(), BankMatchStatus.ACTIVE)) {
            throw new IllegalStateException(
                    "Cannot reverse journal entry while active bank statement matches exist; unmatch the bank transactions first");
        }
        if (fixedAssetRepository != null
                && fixedAssetRepository.existsByOrganizationIdAndCapitalizationJournalEntryIdAndStatusNot(
                        organizationId, original.getId(), FixedAssetStatus.DRAFT)) {
            throw new IllegalStateException(
                    "Cannot reverse journal entry linked to a capitalized fixed asset");
        }
        if (fixedAssetScheduleRepository != null
                && fixedAssetScheduleRepository.existsByOrganizationIdAndJournalEntryIdAndStatus(
                        organizationId, original.getId(), DepreciationScheduleStatus.POSTED)) {
            throw new IllegalStateException(
                    "Cannot reverse depreciation journal entry directly; use the fixed asset depreciation reversal workflow");
        }
        if (fixedAssetDisposalRepository != null
                && fixedAssetDisposalRepository.existsByOrganizationIdAndJournalEntryIdAndStatus(
                        organizationId, original.getId(), DisposalStatus.POSTED)) {
            throw new IllegalStateException(
                    "Cannot reverse disposal journal entry directly; use the fixed asset disposal reversal workflow");
        }
        if (payrollAccountingRecordRepository != null
                && payrollAccountingRecordRepository.existsByOrganizationIdAndJournalEntryIdAndPostingStatus(
                        organizationId, original.getId(), PayrollAccountingStatus.POSTED)) {
            throw new IllegalStateException(
                    "Cannot reverse payroll accrual journal entry directly; use the payroll accrual reversal workflow");
        }
        if (expenseAccountingRecordRepository != null
                && expenseAccountingRecordRepository.existsByOrganizationIdAndJournalEntryIdAndAccountingStatus(
                        organizationId, original.getId(), ExpenseAccountingStatus.POSTED)) {
            throw new IllegalStateException(
                    "Cannot reverse expense accrual journal entry directly; use the expense accrual reversal workflow");
        }
        if (fyClosingRepository != null
                && fyClosingRepository.existsByOrganizationIdAndClosingJournalEntryId(organizationId, original.getId())) {
            throw new IllegalStateException(
                    "Cannot reverse a year-end closing journal entry directly; closed financial years are locked");
        }

        LocalDate reversalDate = requestedReversalDate != null ? requestedReversalDate : LocalDate.now();
        periodService.validatePeriodIsOpenForDate(organizationId, reversalDate);
        UUID periodId = periodService.findPeriodIdForDate(organizationId, reversalDate).orElse(null);
        UUID fyId = periodService.findFinancialYearIdForDate(organizationId, reversalDate).orElse(null);

        String reversalNumber = generateNextEntryNumber(organizationId, reversalDate);
        JournalEntry reversal = new JournalEntry();
        reversal.setOrganizationId(organizationId);
        reversal.setEntryNumber(reversalNumber);
        reversal.setEntryDate(reversalDate);
        reversal.setPostingDate(OffsetDateTime.now());
        reversal.setFinancialYearId(fyId);
        reversal.setFinancialPeriodId(periodId);
        reversal.setReferenceNumber("REV-" + original.getEntryNumber());
        reversal.setDescription("Reversal of " + original.getEntryNumber() +
                (reversalReason != null && !reversalReason.isBlank() ? " (" + reversalReason.trim() + ")" : ""));
        reversal.setStatus(JournalEntryStatus.POSTED);
        reversal.setTotalDebit(original.getTotalCredit());
        reversal.setTotalCredit(original.getTotalDebit());
        reversal.setReversalOfEntryId(original.getId());
        reversal.setCreatedByUserId(actorUserId);
        reversal.setPostedByUserId(actorUserId);

        List<JournalEntryLine> originalLines = lineRepository.findByJournalEntryIdOrderByLineNumberAsc(original.getId());
        Set<UUID> accountIds = originalLines.stream().map(JournalEntryLine::getAccountId).collect(Collectors.toSet());
        Map<UUID, ChartOfAccount> accountsMap = accountRepository.findAllById(accountIds).stream()
                .collect(Collectors.toMap(ChartOfAccount::getId, a -> a));

        int lineNum = 1;
        for (JournalEntryLine origLine : originalLines) {
            JournalEntryLine revLine = new JournalEntryLine();
            revLine.setAccountId(origLine.getAccountId());
            revLine.setCostCentreId(origLine.getCostCentreId());
            revLine.setLineNumber(lineNum++);
            // Swap debit and credit amounts for reversal
            revLine.setDebitAmount(origLine.getCreditAmount());
            revLine.setCreditAmount(origLine.getDebitAmount());
            revLine.setDescription("Reversal: " + (origLine.getDescription() != null ? origLine.getDescription() : ""));
            reversal.addLine(revLine);
        }

        updateAccountBalances(reversal, accountsMap, false);
        JournalEntry savedReversal = entryRepository.save(reversal);

        original.setStatus(JournalEntryStatus.REVERSED);
        original.setReversedByEntryId(savedReversal.getId());
        entryRepository.save(original);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "JOURNAL_ENTRY_REVERSED",
                "Reversed entry " + original.getEntryNumber() + " with reversal entry " + savedReversal.getEntryNumber() +
                        (reversalReason != null && !reversalReason.isBlank() ? " (Reason: " + reversalReason.trim() + ")" : ""));

        return mapToResponse(savedReversal, accountsMap);
    }

    @Transactional(readOnly = true)
    public JournalValidationResult validateDraft(UUID organizationId, UUID entryId) {
        JournalEntry entry = entryRepository.findById(entryId)
                .filter(e -> e.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Journal entry not found with id: " + entryId));

        List<JournalEntryLine> lines = entry.getLines();
        if (lines == null || lines.isEmpty()) {
            lines = lineRepository.findByJournalEntryIdOrderByLineNumberAsc(entryId);
        }

        JournalValidationResult result = new JournalValidationResult();
        result.setValid(true);

        if (entry.getStatus() == JournalEntryStatus.POSTED) {
            result.addWarning("This journal entry is already POSTED.");
        } else if (entry.getStatus() == JournalEntryStatus.REVERSED) {
            result.addError("This journal entry is REVERSED and cannot be posted.");
        }

        try {
            periodService.validatePeriodIsOpenForDate(organizationId, entry.getEntryDate());
        } catch (Exception ex) {
            result.addError(ex.getMessage());
        }

        if (lines == null || lines.size() < 2) {
            result.addError("Double-entry rules require at least two lines (at least one debit and one credit).");
        }

        BigDecimal totalDebit = BigDecimal.ZERO;
        BigDecimal totalCredit = BigDecimal.ZERO;
        int debitLines = 0;
        int creditLines = 0;

        Set<UUID> accountIds = lines != null ? lines.stream().map(JournalEntryLine::getAccountId).collect(Collectors.toSet()) : Collections.emptySet();
        Map<UUID, ChartOfAccount> accountsMap = accountRepository.findAllById(accountIds).stream()
                .collect(Collectors.toMap(ChartOfAccount::getId, a -> a));

        if (lines != null) {
            for (JournalEntryLine l : lines) {
                BigDecimal debit = sanitizeAmount(l.getDebitAmount());
                BigDecimal credit = sanitizeAmount(l.getCreditAmount());

                if (debit.compareTo(BigDecimal.ZERO) < 0 || credit.compareTo(BigDecimal.ZERO) < 0) {
                    result.addError("Line " + l.getLineNumber() + " cannot have negative amounts.");
                }
                if (debit.compareTo(BigDecimal.ZERO) == 0 && credit.compareTo(BigDecimal.ZERO) == 0) {
                    result.addError("Line " + l.getLineNumber() + " must specify either a non-zero debit or credit.");
                }
                if (debit.compareTo(BigDecimal.ZERO) > 0 && credit.compareTo(BigDecimal.ZERO) > 0) {
                    result.addError("Line " + l.getLineNumber() + " cannot have both debit and credit amounts.");
                }

                if (debit.compareTo(BigDecimal.ZERO) > 0) debitLines++;
                if (credit.compareTo(BigDecimal.ZERO) > 0) creditLines++;

                totalDebit = totalDebit.add(debit);
                totalCredit = totalCredit.add(credit);

                ChartOfAccount acc = accountsMap.get(l.getAccountId());
                if (acc == null) {
                    result.addError("Line " + l.getLineNumber() + ": Account not found with ID " + l.getAccountId());
                } else {
                    if (!acc.getOrganizationId().equals(organizationId)) {
                        result.addError("Line " + l.getLineNumber() + ": Cross-tenant violation - Account does not belong to this organization.");
                    }
                    if (!acc.isActive()) {
                        result.addError("Line " + l.getLineNumber() + ": Account " + acc.getAccountCode() + " is inactive.");
                    }
                }
            }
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
            result.addError("Entry is unbalanced: Total Debits (" + totalDebit + ") != Total Credits (" + totalCredit + "). Difference: " + diff);
        }

        if (!result.getErrors().isEmpty()) {
            result.setValid(false);
        }

        return result;
    }

    @Transactional(readOnly = true)
    public JournalValidationResult validateRequest(UUID organizationId, JournalEntryRequest request) {
        JournalValidationResult result = new JournalValidationResult();
        result.setValid(true);

        try {
            periodService.validatePeriodIsOpenForDate(organizationId, request.getEntryDate());
        } catch (Exception ex) {
            result.addError(ex.getMessage());
        }

        List<JournalEntryLineRequest> lines = request.getLines();
        if (lines == null || lines.size() < 2) {
            result.addError("Double-entry rules require at least two lines (at least one debit and one credit).");
        }

        BigDecimal totalDebit = BigDecimal.ZERO;
        BigDecimal totalCredit = BigDecimal.ZERO;
        int debitLines = 0;
        int creditLines = 0;

        Set<UUID> accountIds = lines != null ? lines.stream().map(JournalEntryLineRequest::getAccountId).filter(Objects::nonNull).collect(Collectors.toSet()) : Collections.emptySet();
        Map<UUID, ChartOfAccount> accountsMap = accountRepository.findAllById(accountIds).stream()
                .collect(Collectors.toMap(ChartOfAccount::getId, a -> a));

        if (lines != null) {
            int lineNum = 1;
            for (JournalEntryLineRequest l : lines) {
                BigDecimal debit = sanitizeAmount(l.getDebitAmount());
                BigDecimal credit = sanitizeAmount(l.getCreditAmount());

                if (debit.compareTo(BigDecimal.ZERO) < 0 || credit.compareTo(BigDecimal.ZERO) < 0) {
                    result.addError("Line " + lineNum + " cannot have negative amounts.");
                }
                if (debit.compareTo(BigDecimal.ZERO) == 0 && credit.compareTo(BigDecimal.ZERO) == 0) {
                    result.addError("Line " + lineNum + " must specify either a non-zero debit or credit.");
                }
                if (debit.compareTo(BigDecimal.ZERO) > 0 && credit.compareTo(BigDecimal.ZERO) > 0) {
                    result.addError("Line " + lineNum + " cannot have both debit and credit amounts.");
                }

                if (debit.compareTo(BigDecimal.ZERO) > 0) debitLines++;
                if (credit.compareTo(BigDecimal.ZERO) > 0) creditLines++;

                totalDebit = totalDebit.add(debit);
                totalCredit = totalCredit.add(credit);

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
            result.addError("Entry is unbalanced: Total Debits (" + totalDebit + ") != Total Credits (" + totalCredit + "). Difference: " + diff);
        }

        if (!result.getErrors().isEmpty()) {
            result.setValid(false);
        }

        return result;
    }

    @Transactional(readOnly = true)
    public List<JournalEntryResponse> getJournalEntries(UUID organizationId, JournalEntryStatus status,
                                                        LocalDate startDate, LocalDate endDate) {
        List<JournalEntry> entries;
        if (status != null && startDate != null && endDate != null) {
            entries = entryRepository.findByOrganizationIdAndStatusOrderByEntryDateDescCreatedAtDesc(organizationId, status)
                    .stream()
                    .filter(e -> !e.getEntryDate().isBefore(startDate) && !e.getEntryDate().isAfter(endDate))
                    .collect(Collectors.toList());
        } else if (status != null) {
            entries = entryRepository.findByOrganizationIdAndStatusOrderByEntryDateDescCreatedAtDesc(organizationId, status);
        } else if (startDate != null && endDate != null) {
            entries = entryRepository.findByOrganizationIdAndEntryDateBetweenOrderByEntryDateAscCreatedAtAsc(organizationId, startDate, endDate);
        } else {
            entries = entryRepository.findByOrganizationIdOrderByEntryDateDescCreatedAtDesc(organizationId);
        }

        Map<UUID, ChartOfAccount> accountsCache = accountRepository.findByOrganizationIdOrderByAccountCodeAsc(organizationId).stream()
                .collect(Collectors.toMap(ChartOfAccount::getId, a -> a));

        return entries.stream()
                .map(e -> mapToResponse(e, accountsCache))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public JournalEntryResponse getJournalEntryById(UUID organizationId, UUID entryId) {
        JournalEntry entry = entryRepository.findById(entryId)
                .filter(e -> e.getOrganizationId().equals(organizationId))
                .orElseThrow(() -> new ResourceNotFoundException("Journal entry not found with id: " + entryId));

        Map<UUID, ChartOfAccount> accountsCache = accountRepository.findByOrganizationIdOrderByAccountCodeAsc(organizationId).stream()
                .collect(Collectors.toMap(ChartOfAccount::getId, a -> a));

        return mapToResponse(entry, accountsCache);
    }

    private void validateDoubleEntryBalance(BigDecimal totalDebit, BigDecimal totalCredit) {
        if (totalDebit == null || totalCredit == null || totalDebit.compareTo(totalCredit) != 0) {
            throw new IllegalArgumentException("Double-entry validation failed: Total Debits (" +
                    totalDebit + ") must strictly equal Total Credits (" + totalCredit + ")");
        }
        if (totalDebit.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Total entry amount must be strictly greater than zero");
        }
    }

    private void updateAccountBalances(JournalEntry entry, Map<UUID, ChartOfAccount> accountsMap, boolean isReverting) {
        for (JournalEntryLine line : entry.getLines()) {
            ChartOfAccount account = accountsMap.get(line.getAccountId());
            if (account == null) {
                account = accountRepository.findById(line.getAccountId())
                        .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + line.getAccountId()));
                accountsMap.put(account.getId(), account);
            }

            BigDecimal delta;
            if (account.getNormalBalance() == NormalBalance.DEBIT) {
                delta = line.getDebitAmount().subtract(line.getCreditAmount());
            } else {
                delta = line.getCreditAmount().subtract(line.getDebitAmount());
            }

            if (isReverting) {
                delta = delta.negate();
            }

            BigDecimal newBalance = (account.getCurrentBalance() != null ? account.getCurrentBalance() : BigDecimal.ZERO).add(delta);
            account.setCurrentBalance(newBalance.setScale(4, RoundingMode.HALF_UP));
            accountRepository.save(account);
        }
    }

    private Map<UUID, ChartOfAccount> loadAndValidateAccounts(UUID organizationId, List<JournalEntryLineRequest> lines) {
        Set<UUID> accountIds = lines.stream().map(JournalEntryLineRequest::getAccountId).collect(Collectors.toSet());
        List<ChartOfAccount> accounts = accountRepository.findAllById(accountIds);
        Map<UUID, ChartOfAccount> map = new HashMap<>();

        for (ChartOfAccount acc : accounts) {
            if (!acc.getOrganizationId().equals(organizationId)) {
                throw new IllegalArgumentException("Cross-tenant violation: Account " + acc.getAccountCode() +
                        " does not belong to organization " + organizationId);
            }
            if (!acc.isActive()) {
                throw new IllegalArgumentException("Account " + acc.getAccountCode() + " is inactive and cannot be used in new transactions");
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

    private Map<UUID, ChartOfAccount> loadAccountsForEntry(UUID entryId) {
        List<JournalEntryLine> lines = lineRepository.findByJournalEntryIdOrderByLineNumberAsc(entryId);
        Set<UUID> accountIds = lines.stream().map(JournalEntryLine::getAccountId).collect(Collectors.toSet());
        return accountRepository.findAllById(accountIds).stream()
                .collect(Collectors.toMap(ChartOfAccount::getId, a -> a));
    }

    private String generateNextEntryNumber(UUID organizationId, LocalDate date) {
        int year = date.getYear();
        long nextSeq;
        try {
            Long seq = sequenceRepository.getNextSequenceNumber(organizationId, year);
            nextSeq = (seq != null) ? seq : 1L;
        } catch (Exception ex) {
            // Fallback if running on mock or in-memory dialect
            long count = entryRepository.findByOrganizationIdOrderByEntryDateDescCreatedAtDesc(organizationId).size() + 1;
            nextSeq = count;
        }
        return String.format("JE-%d-%06d", year, nextSeq);
    }

    private BigDecimal sanitizeAmount(BigDecimal amount) {
        if (amount == null) return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        return amount.setScale(4, RoundingMode.HALF_UP);
    }

    private void validateAndLoadActiveCostCentresForShare(UUID organizationId, Collection<UUID> costCentreIds) {
        if (costCentreIds == null || costCentreRepository == null) {
            return;
        }
        List<UUID> distinctSortedIds = costCentreIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .collect(Collectors.toList());
        if (distinctSortedIds.isEmpty()) {
            return;
        }

        List<CostCentre> locked = costCentreRepository.findByOrganizationIdAndIdInForShare(organizationId, distinctSortedIds);
        Map<UUID, CostCentre> found = locked.stream()
                .collect(Collectors.toMap(CostCentre::getId, c -> c));

        for (UUID requestedId : distinctSortedIds) {
            CostCentre cc = found.get(requestedId);
            if (cc == null) {
                throw new IllegalArgumentException("Cost centre not found in this organization: " + requestedId);
            }
            if (!cc.isActive()) {
                throw new IllegalArgumentException("Cost centre '" + cc.getCode() + "' is inactive and cannot be assigned to new transactions");
            }
        }
    }

    private JournalEntryResponse mapToResponse(JournalEntry e, Map<UUID, ChartOfAccount> accountsCache) {
        List<JournalEntryLine> lines = e.getLines();
        if (lines == null || lines.isEmpty()) {
            lines = lineRepository.findByJournalEntryIdOrderByLineNumberAsc(e.getId());
        }

        Map<UUID, CostCentre> costCentreMap = Collections.emptyMap();
        if (costCentreRepository != null) {
            Set<UUID> ccIds = lines.stream()
                    .map(JournalEntryLine::getCostCentreId)
                    .filter(Objects::nonNull)
                    .collect(Collectors.toSet());
            if (!ccIds.isEmpty()) {
                costCentreMap = costCentreRepository.findByOrganizationIdAndIdIn(e.getOrganizationId(), ccIds)
                        .stream()
                        .collect(Collectors.toMap(CostCentre::getId, c -> c));
            }
        }
        Map<UUID, CostCentre> resolvedCostCentres = costCentreMap;

        List<JournalEntryLineResponse> lineResponses = lines.stream().map(l -> {
            ChartOfAccount acc = accountsCache.get(l.getAccountId());
            String code = acc != null ? acc.getAccountCode() : "";
            String name = acc != null ? acc.getAccountName() : "";
            JournalEntryLineResponse lr = new JournalEntryLineResponse(
                    l.getId(), l.getAccountId(), code, name, l.getLineNumber(),
                    l.getDebitAmount(), l.getCreditAmount(), l.getDescription());
            if (l.getCostCentreId() != null) {
                lr.setCostCentreId(l.getCostCentreId());
                CostCentre cc = resolvedCostCentres.get(l.getCostCentreId());
                if (cc != null) {
                    lr.setCostCentreCode(cc.getCode());
                    lr.setCostCentreName(cc.getName());
                    lr.setCostCentreActive(cc.isActive());
                }
            }
            return lr;
        }).collect(Collectors.toList());

        return new JournalEntryResponse(
                e.getId(),
                e.getOrganizationId(),
                e.getEntryNumber(),
                e.getEntryDate(),
                e.getPostingDate(),
                e.getFinancialYearId(),
                e.getFinancialPeriodId(),
                e.getReferenceNumber(),
                e.getDescription(),
                e.getStatus(),
                e.getTotalDebit(),
                e.getTotalCredit(),
                e.getSourceVoucherId(),
                e.getReversalOfEntryId(),
                e.getReversedByEntryId(),
                e.getCreatedByUserId(),
                e.getPostedByUserId(),
                e.getCreatedAt(),
                e.getUpdatedAt(),
                lineResponses
        );
    }
}
