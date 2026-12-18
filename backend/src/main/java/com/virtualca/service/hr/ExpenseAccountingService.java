package com.virtualca.service.hr;

import com.virtualca.dto.accounting.JournalEntryLineRequest;
import com.virtualca.dto.accounting.JournalEntryRequest;
import com.virtualca.dto.accounting.JournalEntryResponse;
import com.virtualca.dto.hr.ExpenseAccrualRequest;
import com.virtualca.dto.hr.ExpenseAccountingRecordResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.accounting.JournalEntry;
import com.virtualca.model.hr.*;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.accounting.JournalEntryRepository;
import com.virtualca.repository.hr.*;
import com.virtualca.service.AuditLogService;
import com.virtualca.service.accounting.AccountingPeriodService;
import com.virtualca.service.accounting.DoubleEntryAccountingEngine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;

@Service
public class ExpenseAccountingService {

    private final ExpenseClaimRepository claimRepository;
    private final ExpenseClaimLineRepository lineRepository;
    private final ExpenseAccountingRecordRepository accountingRecordRepository;
    private final ExpenseReimbursementAllocationRepository reimbursementAllocationRepository;
    private final EmployeeRepository employeeRepository;
    private final ChartOfAccountRepository accountRepository;
    private final JournalEntryRepository journalEntryRepository;
    private final DoubleEntryAccountingEngine doubleEntryEngine;
    private final AccountingPeriodService periodService;
    private final AuditLogService auditLogService;

    public ExpenseAccountingService(ExpenseClaimRepository claimRepository,
                                    ExpenseClaimLineRepository lineRepository,
                                    ExpenseAccountingRecordRepository accountingRecordRepository,
                                    ExpenseReimbursementAllocationRepository reimbursementAllocationRepository,
                                    EmployeeRepository employeeRepository,
                                    ChartOfAccountRepository accountRepository,
                                    JournalEntryRepository journalEntryRepository,
                                    DoubleEntryAccountingEngine doubleEntryEngine,
                                    AccountingPeriodService periodService,
                                    AuditLogService auditLogService) {
        this.claimRepository = claimRepository;
        this.lineRepository = lineRepository;
        this.accountingRecordRepository = accountingRecordRepository;
        this.reimbursementAllocationRepository = reimbursementAllocationRepository;
        this.employeeRepository = employeeRepository;
        this.accountRepository = accountRepository;
        this.journalEntryRepository = journalEntryRepository;
        this.doubleEntryEngine = doubleEntryEngine;
        this.periodService = periodService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public ExpenseAccountingRecordResponse accrueClaim(UUID organizationId, UUID claimId,
                                                       ExpenseAccrualRequest request,
                                                       UUID actorUserId, String actorEmail) {
        ExpenseClaim claim = claimRepository.findByIdAndOrganizationIdForUpdate(claimId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense claim not found"));

        if (claim.getStatus() != ExpenseClaimStatus.APPROVED) {
            throw new IllegalStateException(
                    "Only APPROVED expense claims can be accrued (current: " + claim.getStatus() + ")");
        }
        if (accountingRecordRepository.existsByOrganizationIdAndExpenseClaimId(organizationId, claimId)) {
            throw new IllegalStateException("Expense claim already has an accrual accounting record");
        }

        LocalDate postingDate = request.getPostingDate() != null ? request.getPostingDate() : claim.getClaimDate();
        periodService.validatePeriodIsOpenForDate(organizationId, postingDate);
        UUID accountingPeriodId = periodService.findPeriodIdForDate(organizationId, postingDate).orElse(null);

        ChartOfAccount payableAcct = loadAndValidateAccount(
                organizationId, request.getPayableAccountId(), "Employee reimbursement payable", AccountType.LIABILITY);

        List<ExpenseClaimLine> lines = lineRepository.findByOrganizationIdAndExpenseClaimIdOrderByDisplayOrderAsc(
                organizationId, claimId);
        if (lines.isEmpty()) {
            throw new IllegalStateException("Cannot accrue an expense claim with no lines");
        }

        Map<UUID, BigDecimal> debitByExpenseAccount = new LinkedHashMap<>();
        BigDecimal totalDebit = BigDecimal.ZERO;

        for (ExpenseClaimLine line : lines) {
            BigDecimal amt = line.getAmount() != null ? line.getAmount().setScale(4, RoundingMode.HALF_UP) : BigDecimal.ZERO;
            if (amt.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Expense claim line amount must be positive");
            }
            loadAndValidateAccount(organizationId, line.getGlAccountId(), "Expense GL", AccountType.EXPENSE);
            debitByExpenseAccount.merge(line.getGlAccountId(), amt, BigDecimal::add);
            totalDebit = totalDebit.add(amt);
        }

        if (totalDebit.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("Zero-value expense claim cannot be accrued");
        }
        BigDecimal expectedTotal = claim.getTotalAmount().setScale(4, RoundingMode.HALF_UP);
        if (totalDebit.compareTo(expectedTotal) != 0) {
            throw new IllegalStateException("Expense claim line total (" + totalDebit + ") does not match claim total (" + expectedTotal + ")");
        }

        Employee employee = employeeRepository.findByIdAndOrganizationId(claim.getEmployeeId(), organizationId).orElse(null);
        String empLabel = employee != null ? employee.getEmployeeCode() : claim.getEmployeeId().toString();

        List<JournalEntryLineRequest> jeLines = new ArrayList<>();
        for (Map.Entry<UUID, BigDecimal> entry : debitByExpenseAccount.entrySet()) {
            jeLines.add(new JournalEntryLineRequest(
                    entry.getKey(),
                    entry.getValue(),
                    BigDecimal.ZERO,
                    "Expense accrual " + claim.getClaimNumber() + " (" + empLabel + ")"
            ));
        }
        jeLines.add(new JournalEntryLineRequest(
                payableAcct.getId(),
                BigDecimal.ZERO,
                totalDebit,
                "Employee reimbursement payable " + claim.getClaimNumber() + " (" + empLabel + ")"
        ));

        JournalEntryRequest jeRequest = new JournalEntryRequest(
                postingDate,
                claim.getClaimNumber(),
                "Expense claim accrual for " + claim.getClaimNumber() + " (" + empLabel + ")",
                true,
                jeLines
        );

        JournalEntryResponse jeResp = doubleEntryEngine.createJournalEntry(organizationId, jeRequest, actorUserId, actorEmail);

        ExpenseAccountingRecord record = new ExpenseAccountingRecord();
        record.setOrganizationId(organizationId);
        record.setExpenseClaimId(claim.getId());
        record.setJournalEntryId(jeResp.getId());
        record.setAccountingPeriodId(accountingPeriodId);
        record.setPostingDate(postingDate);
        record.setPayableAccountId(payableAcct.getId());
        record.setAccruedAmount(totalDebit);
        record.setAccountingStatus(ExpenseAccountingStatus.POSTED);
        record.setPostedBy(actorUserId);
        record.setPostedAt(OffsetDateTime.now());

        ExpenseAccountingRecord savedRecord = accountingRecordRepository.saveAndFlush(record);

        claim.setStatus(ExpenseClaimStatus.ACCRUED);
        claim.setAccruedAt(OffsetDateTime.now());
        claimRepository.save(claim);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EXPENSE_CLAIM_ACCRUED",
                "Accrued expense claim " + claim.getClaimNumber() + " -> Journal " + jeResp.getEntryNumber()
                        + " (Amount: " + totalDebit + ")");

        return hydrateResponse(organizationId, savedRecord, claim, employee, jeResp.getEntryNumber(), payableAcct);
    }

    @Transactional
    public ExpenseAccountingRecordResponse reverseAccrual(UUID organizationId, UUID claimId, String reason,
                                                          UUID actorUserId, String actorEmail) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Reversal reason is required");
        }
        ExpenseClaim claim = claimRepository.findByIdAndOrganizationIdForUpdate(claimId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense claim not found"));
        ExpenseAccountingRecord record = accountingRecordRepository
                .findByOrganizationIdAndExpenseClaimIdForUpdate(organizationId, claimId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense accrual accounting record not found for claim"));

        if (record.getAccountingStatus() == ExpenseAccountingStatus.REVERSED || record.getReversalJournalEntryId() != null) {
            throw new IllegalStateException("Expense accrual has already been reversed");
        }
        if (reimbursementAllocationRepository.existsByOrganizationIdAndExpenseClaimIdAndStatus(
                organizationId, claimId, ExpenseReimbursementStatus.POSTED)) {
            throw new IllegalStateException(
                    "Cannot reverse expense accrual while active reimbursement payments exist; reverse the payment vouchers first");
        }

        // Transition status before calling engine so direct JE reversal guard allows this controlled workflow
        record.setAccountingStatus(ExpenseAccountingStatus.REVERSED);
        record.setReversedBy(actorUserId);
        record.setReversedAt(OffsetDateTime.now());
        record.setReversalReason(reason.trim());
        accountingRecordRepository.saveAndFlush(record);

        JournalEntryResponse revJe = doubleEntryEngine.reverseJournalEntry(
                organizationId, record.getJournalEntryId(), reason.trim(), actorUserId, actorEmail);

        record.setReversalJournalEntryId(revJe.getId());
        ExpenseAccountingRecord savedRecord = accountingRecordRepository.save(record);

        claim.setStatus(ExpenseClaimStatus.APPROVED);
        claim.setAccruedAt(null);
        claimRepository.save(claim);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EXPENSE_ACCRUAL_REVERSED",
                "Reversed expense accrual for claim " + claim.getClaimNumber()
                        + " -> Reversal Journal " + revJe.getEntryNumber() + " (Reason: " + reason.trim() + ")");

        Employee employee = employeeRepository.findByIdAndOrganizationId(claim.getEmployeeId(), organizationId).orElse(null);
        ChartOfAccount payableAcct = accountRepository.findById(record.getPayableAccountId()).orElse(null);
        String jeNumber = journalEntryRepository.findById(record.getJournalEntryId())
                .filter(j -> organizationId.equals(j.getOrganizationId()))
                .map(JournalEntry::getEntryNumber)
                .orElse(null);
        return hydrateResponse(organizationId, savedRecord, claim, employee, jeNumber, payableAcct);
    }

    @Transactional(readOnly = true)
    public ExpenseAccountingRecordResponse getAccrualByClaim(UUID organizationId, UUID claimId) {
        ExpenseClaim claim = claimRepository.findByIdAndOrganizationId(claimId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense claim not found"));
        ExpenseAccountingRecord record = accountingRecordRepository
                .findByOrganizationIdAndExpenseClaimId(organizationId, claimId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense accrual accounting record not found"));
        Employee employee = employeeRepository.findByIdAndOrganizationId(claim.getEmployeeId(), organizationId).orElse(null);
        ChartOfAccount payableAcct = accountRepository.findById(record.getPayableAccountId()).orElse(null);
        String jeNumber = journalEntryRepository.findById(record.getJournalEntryId())
                .filter(j -> organizationId.equals(j.getOrganizationId()))
                .map(JournalEntry::getEntryNumber)
                .orElse(null);
        return hydrateResponse(organizationId, record, claim, employee, jeNumber, payableAcct);
    }

    @Transactional(readOnly = true)
    public List<ExpenseAccountingRecordResponse> listAccruals(UUID organizationId) {
        List<ExpenseAccountingRecord> records = accountingRecordRepository
                .findByOrganizationIdOrderByPostingDateDescCreatedAtDesc(organizationId);
        List<ExpenseAccountingRecordResponse> out = new ArrayList<>();
        for (ExpenseAccountingRecord r : records) {
            ExpenseClaim claim = claimRepository.findByIdAndOrganizationId(r.getExpenseClaimId(), organizationId).orElse(null);
            Employee emp = claim != null
                    ? employeeRepository.findByIdAndOrganizationId(claim.getEmployeeId(), organizationId).orElse(null)
                    : null;
            ChartOfAccount payableAcct = accountRepository.findById(r.getPayableAccountId()).orElse(null);
            String jeNumber = journalEntryRepository.findById(r.getJournalEntryId())
                    .filter(j -> organizationId.equals(j.getOrganizationId()))
                    .map(JournalEntry::getEntryNumber)
                    .orElse(null);
            out.add(hydrateResponse(organizationId, r, claim, emp, jeNumber, payableAcct));
        }
        return out;
    }

    private ChartOfAccount loadAndValidateAccount(UUID organizationId, UUID accountId, String label, AccountType expectedType) {
        ChartOfAccount acct = accountRepository.findById(accountId)
                .orElseThrow(() -> new IllegalArgumentException(label + " account not found"));
        if (!organizationId.equals(acct.getOrganizationId())) {
            throw new IllegalArgumentException(label + " account does not belong to this organization");
        }
        if (!acct.isActive()) {
            throw new IllegalArgumentException(label + " account " + acct.getAccountCode() + " is inactive");
        }
        if (acct.getAccountType() != expectedType) {
            throw new IllegalArgumentException(label + " account must have type " + expectedType);
        }
        return acct;
    }

    private ExpenseAccountingRecordResponse hydrateResponse(UUID organizationId,
                                                            ExpenseAccountingRecord r,
                                                            ExpenseClaim claim,
                                                            Employee emp,
                                                            String jeNumber,
                                                            ChartOfAccount payableAcct) {
        ExpenseAccountingRecordResponse resp = new ExpenseAccountingRecordResponse();
        resp.setId(r.getId());
        resp.setOrganizationId(r.getOrganizationId());
        resp.setExpenseClaimId(r.getExpenseClaimId());
        resp.setClaimNumber(claim != null ? claim.getClaimNumber() : null);
        resp.setEmployeeId(claim != null ? claim.getEmployeeId() : null);
        resp.setEmployeeCode(emp != null ? emp.getEmployeeCode() : null);
        resp.setEmployeeName(emp != null ? emp.getFirstName() + " " + emp.getLastName() : null);
        resp.setJournalEntryId(r.getJournalEntryId());
        resp.setJournalEntryNumber(jeNumber);
        resp.setAccountingPeriodId(r.getAccountingPeriodId());
        resp.setPostingDate(r.getPostingDate());
        resp.setPayableAccountId(r.getPayableAccountId());
        resp.setPayableAccountCode(payableAcct != null ? payableAcct.getAccountCode() : null);
        resp.setPayableAccountName(payableAcct != null ? payableAcct.getAccountName() : null);
        resp.setAccruedAmount(r.getAccruedAmount());
        resp.setAccountingStatus(r.getAccountingStatus());
        resp.setPostedBy(r.getPostedBy());
        resp.setPostedAt(r.getPostedAt());
        resp.setReversalJournalEntryId(r.getReversalJournalEntryId());
        if (r.getReversalJournalEntryId() != null) {
            journalEntryRepository.findById(r.getReversalJournalEntryId())
                    .filter(j -> organizationId.equals(j.getOrganizationId()))
                    .ifPresent(j -> resp.setReversalJournalEntryNumber(j.getEntryNumber()));
        }
        resp.setReversedBy(r.getReversedBy());
        resp.setReversedAt(r.getReversedAt());
        resp.setReversalReason(r.getReversalReason());

        BigDecimal paid = reimbursementAllocationRepository.sumEffectivePaidByClaim(organizationId, r.getExpenseClaimId());
        if (paid == null) paid = BigDecimal.ZERO;
        BigDecimal accrued = r.getAccountingStatus() == ExpenseAccountingStatus.POSTED ? r.getAccruedAmount() : BigDecimal.ZERO;
        resp.setPaidAmount(paid);
        resp.setOutstandingAmount(accrued.subtract(paid).max(BigDecimal.ZERO));
        resp.setCanReverse(r.getAccountingStatus() == ExpenseAccountingStatus.POSTED && paid.compareTo(BigDecimal.ZERO) == 0);
        resp.setVersion(r.getVersion());
        return resp;
    }
}
