package com.virtualca.service.hr;

import com.virtualca.dto.accounting.JournalEntryLineRequest;
import com.virtualca.dto.accounting.JournalEntryRequest;
import com.virtualca.dto.accounting.JournalEntryResponse;
import com.virtualca.dto.hr.PayrollAccountingRecordResponse;
import com.virtualca.dto.hr.PayrollAccrualPostRequest;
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
public class PayrollAccountingService {

    private final PayrollRunRepository payrollRunRepository;
    private final PayrollPeriodRepository payrollPeriodRepository;
    private final PayrollRunItemRepository payrollRunItemRepository;
    private final PayrollRunItemLineRepository payrollRunItemLineRepository;
    private final PayrollAccountingRecordRepository accountingRecordRepository;
    private final PayrollPaymentAllocationRepository paymentAllocationRepository;
    private final ChartOfAccountRepository accountRepository;
    private final JournalEntryRepository journalEntryRepository;
    private final DoubleEntryAccountingEngine doubleEntryEngine;
    private final AccountingPeriodService periodService;
    private final AuditLogService auditLogService;

    public PayrollAccountingService(PayrollRunRepository payrollRunRepository,
                                    PayrollPeriodRepository payrollPeriodRepository,
                                    PayrollRunItemRepository payrollRunItemRepository,
                                    PayrollRunItemLineRepository payrollRunItemLineRepository,
                                    PayrollAccountingRecordRepository accountingRecordRepository,
                                    PayrollPaymentAllocationRepository paymentAllocationRepository,
                                    ChartOfAccountRepository accountRepository,
                                    JournalEntryRepository journalEntryRepository,
                                    DoubleEntryAccountingEngine doubleEntryEngine,
                                    AccountingPeriodService periodService,
                                    AuditLogService auditLogService) {
        this.payrollRunRepository = payrollRunRepository;
        this.payrollPeriodRepository = payrollPeriodRepository;
        this.payrollRunItemRepository = payrollRunItemRepository;
        this.payrollRunItemLineRepository = payrollRunItemLineRepository;
        this.accountingRecordRepository = accountingRecordRepository;
        this.paymentAllocationRepository = paymentAllocationRepository;
        this.accountRepository = accountRepository;
        this.journalEntryRepository = journalEntryRepository;
        this.doubleEntryEngine = doubleEntryEngine;
        this.periodService = periodService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public PayrollAccountingRecordResponse postAccrual(UUID organizationId, UUID runId,
                                                       PayrollAccrualPostRequest request,
                                                       UUID actorUserId, String actorEmail) {
        PayrollRun run = payrollRunRepository.findByIdAndOrganizationIdForUpdate(runId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found"));

        if (run.getStatus() != PayrollRunStatus.FINALIZED) {
            throw new IllegalStateException("Only FINALIZED payroll runs can be accrued to accounting (current: " + run.getStatus() + ")");
        }

        if (accountingRecordRepository.findByOrganizationIdAndPayrollRunIdForUpdate(organizationId, runId).isPresent()) {
            throw new IllegalStateException("Payroll accrual has already been posted for this payroll run");
        }

        LocalDate postingDate = request.getPostingDate() != null ? request.getPostingDate() : LocalDate.now();
        periodService.validatePeriodIsOpenForDate(organizationId, postingDate);
        UUID accountingPeriodId = periodService.findPeriodIdForDate(organizationId, postingDate).orElse(null);

        ChartOfAccount netPayableAcct = validateAccount(
                organizationId, request.getNetSalaryPayableAccountId(), "Net salary payable", AccountType.LIABILITY);

        List<PayrollRunItem> items = payrollRunItemRepository
                .findByOrganizationIdAndPayrollRunIdOrderByEmployeeCodeSnapshotAsc(organizationId, runId);
        List<PayrollRunItem> calculatedItems = items.stream()
                .filter(i -> i.getCalculationStatus() == PayrollItemCalculationStatus.CALCULATED)
                .toList();

        if (calculatedItems.isEmpty()) {
            throw new IllegalArgumentException("Payroll run has no calculated employee items to accrue");
        }

        Map<UUID, BigDecimal> debitByAccount = new LinkedHashMap<>();
        Map<UUID, BigDecimal> creditByAccount = new LinkedHashMap<>();
        Map<UUID, ChartOfAccount> validatedAccounts = new HashMap<>();
        validatedAccounts.put(netPayableAcct.getId(), netPayableAcct);

        BigDecimal totalSalaryExpense = BigDecimal.ZERO;
        BigDecimal totalEmployeeDeductionLiability = BigDecimal.ZERO;
        BigDecimal totalEmployerContribExpense = BigDecimal.ZERO;
        BigDecimal totalEmployerContribPayable = BigDecimal.ZERO;

        ChartOfAccount empContribExpenseAcct = null;
        ChartOfAccount empContribPayableAcct = null;

        for (PayrollRunItem item : calculatedItems) {
            List<PayrollRunItemLine> lines = payrollRunItemLineRepository
                    .findByOrganizationIdAndPayrollRunItemIdOrderBySegmentStartAscDisplayOrderAsc(organizationId, item.getId());
            List<UUID> earningAccountOrder = new ArrayList<>();
            Map<UUID, BigDecimal> itemEarningByAccount = new LinkedHashMap<>();
            for (PayrollRunItemLine line : lines) {
                BigDecimal amt = line.getCalculatedAmount() != null
                        ? line.getCalculatedAmount().setScale(4, RoundingMode.HALF_UP)
                        : BigDecimal.ZERO;
                if (amt.compareTo(BigDecimal.ZERO) == 0) {
                    continue;
                }
                if (line.getGlAccountId() == null) {
                    throw new IllegalArgumentException("Missing GL account mapping on salary component " + line.getComponentCode());
                }

                ChartOfAccount compAcct = validatedAccounts.computeIfAbsent(
                        line.getGlAccountId(),
                        id -> loadActiveOrgAccount(organizationId, id, "Component " + line.getComponentCode())
                );

                switch (line.getCategory()) {
                    case EARNING -> {
                        if (compAcct.getAccountType() != AccountType.EXPENSE) {
                            throw new IllegalArgumentException("Earning component " + line.getComponentCode()
                                    + " must map to an EXPENSE account");
                        }
                        debitByAccount.merge(compAcct.getId(), amt, BigDecimal::add);
                        itemEarningByAccount.merge(compAcct.getId(), amt, BigDecimal::add);
                        if (!earningAccountOrder.contains(compAcct.getId())) {
                            earningAccountOrder.add(compAcct.getId());
                        }
                        totalSalaryExpense = totalSalaryExpense.add(amt);
                    }
                    case DEDUCTION -> {
                        if (compAcct.getAccountType() != AccountType.LIABILITY) {
                            throw new IllegalArgumentException("Deduction component " + line.getComponentCode()
                                    + " must map to a LIABILITY account");
                        }
                        creditByAccount.merge(compAcct.getId(), amt, BigDecimal::add);
                        totalEmployeeDeductionLiability = totalEmployeeDeductionLiability.add(amt);
                    }
                    case EMPLOYER_CONTRIBUTION -> {
                        if (compAcct.getAccountType() == AccountType.EXPENSE) {
                            if (empContribPayableAcct == null) {
                                if (request.getEmployerContributionPayableAccountId() == null) {
                                    throw new IllegalArgumentException("Employer contribution payable account is required for EXPENSE-mapped employer contribution " + line.getComponentCode());
                                }
                                empContribPayableAcct = validateAccount(
                                        organizationId, request.getEmployerContributionPayableAccountId(),
                                        "Employer contribution payable", AccountType.LIABILITY);
                            }
                            debitByAccount.merge(compAcct.getId(), amt, BigDecimal::add);
                            creditByAccount.merge(empContribPayableAcct.getId(), amt, BigDecimal::add);
                            totalEmployerContribExpense = totalEmployerContribExpense.add(amt);
                            totalEmployerContribPayable = totalEmployerContribPayable.add(amt);
                        } else if (compAcct.getAccountType() == AccountType.LIABILITY) {
                            if (empContribExpenseAcct == null) {
                                if (request.getEmployerContributionExpenseAccountId() == null) {
                                    throw new IllegalArgumentException("Employer contribution expense account is required for LIABILITY-mapped employer contribution " + line.getComponentCode());
                                }
                                empContribExpenseAcct = validateAccount(
                                        organizationId, request.getEmployerContributionExpenseAccountId(),
                                        "Employer contribution expense", AccountType.EXPENSE);
                            }
                            debitByAccount.merge(empContribExpenseAcct.getId(), amt, BigDecimal::add);
                            creditByAccount.merge(compAcct.getId(), amt, BigDecimal::add);
                            totalEmployerContribExpense = totalEmployerContribExpense.add(amt);
                            totalEmployerContribPayable = totalEmployerContribPayable.add(amt);
                        } else {
                            throw new IllegalArgumentException("Employer contribution component " + line.getComponentCode()
                                    + " must map to an EXPENSE or LIABILITY account");
                        }
                    }
                }
            }

            // Stage 15F.1: Apply actual attendance LOP deduction as a contra-expense reduction
            // so Dr Salary Expense = Gross - LOP and Cr Net Salary Payable = Gross - Deductions - LOP.
            BigDecimal itemLop = item.getLopAmount() != null
                    ? item.getLopAmount().setScale(4, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            if (itemLop.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal remaining = itemLop;
                for (UUID acctId : earningAccountOrder) {
                    if (remaining.compareTo(BigDecimal.ZERO) <= 0) break;
                    BigDecimal avail = itemEarningByAccount.getOrDefault(acctId, BigDecimal.ZERO);
                    BigDecimal deduct = avail.min(remaining);
                    if (deduct.compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal updated = debitByAccount.getOrDefault(acctId, BigDecimal.ZERO).subtract(deduct);
                        if (updated.compareTo(BigDecimal.ZERO) <= 0) {
                            debitByAccount.remove(acctId);
                        } else {
                            debitByAccount.put(acctId, updated);
                        }
                        totalSalaryExpense = totalSalaryExpense.subtract(deduct);
                        remaining = remaining.subtract(deduct);
                    }
                }
                if (remaining.compareTo(BigDecimal.ZERO) > 0) {
                    throw new IllegalStateException("LOP amount (" + itemLop + ") exceeds employee salary expense for " + item.getEmployeeCodeSnapshot());
                }
            }
        }

        BigDecimal totalNetSalaryPayable = totalSalaryExpense.subtract(totalEmployeeDeductionLiability);
        if (totalNetSalaryPayable.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Net salary payable cannot be negative for accrual posting");
        }
        if (totalNetSalaryPayable.compareTo(BigDecimal.ZERO) > 0) {
            creditByAccount.merge(netPayableAcct.getId(), totalNetSalaryPayable, BigDecimal::add);
        }

        BigDecimal totalDebit = debitByAccount.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalCredit = creditByAccount.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalDebit.compareTo(BigDecimal.ZERO) <= 0 || totalCredit.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Zero-value payroll accrual cannot be posted");
        }
        if (totalDebit.compareTo(totalCredit) != 0) {
            throw new IllegalStateException("Payroll accrual debits (" + totalDebit + ") do not equal credits (" + totalCredit + ")");
        }

        PayrollPeriod period = payrollPeriodRepository.findByIdAndOrganizationId(run.getPayrollPeriodId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll period not found"));

        List<JournalEntryLineRequest> jeLines = new ArrayList<>();
        for (Map.Entry<UUID, BigDecimal> entry : debitByAccount.entrySet()) {
            jeLines.add(new JournalEntryLineRequest(
                    entry.getKey(),
                    entry.getValue(),
                    BigDecimal.ZERO,
                    "Payroll accrual debit - " + period.getPeriodName() + " Run #" + run.getRunNumber()
            ));
        }
        for (Map.Entry<UUID, BigDecimal> entry : creditByAccount.entrySet()) {
            jeLines.add(new JournalEntryLineRequest(
                    entry.getKey(),
                    BigDecimal.ZERO,
                    entry.getValue(),
                    "Payroll accrual credit - " + period.getPeriodName() + " Run #" + run.getRunNumber()
            ));
        }

        String description = (request.getNarration() != null && !request.getNarration().isBlank())
                ? request.getNarration().trim()
                : "Payroll accrual for " + period.getPeriodName() + " (Run #" + run.getRunNumber() + ")";

        JournalEntryRequest jeRequest = new JournalEntryRequest(
                postingDate,
                "PAY-" + period.getPayrollYear() + String.format("%02d", period.getPayrollMonth()) + "-R" + run.getRunNumber(),
                description,
                true,
                jeLines
        );

        JournalEntryResponse jeResp = doubleEntryEngine.createJournalEntry(organizationId, jeRequest, actorUserId, actorEmail);

        PayrollAccountingRecord record = new PayrollAccountingRecord();
        record.setOrganizationId(organizationId);
        record.setPayrollRunId(run.getId());
        record.setJournalEntryId(jeResp.getId());
        record.setAccountingPeriodId(accountingPeriodId);
        record.setPostingDate(postingDate);
        record.setPostingStatus(PayrollAccountingStatus.POSTED);
        record.setNetSalaryPayableAccountId(netPayableAcct.getId());
        record.setEmployerContribExpenseAccountId(empContribExpenseAcct != null ? empContribExpenseAcct.getId() : null);
        record.setEmployerContribPayableAccountId(empContribPayableAcct != null ? empContribPayableAcct.getId() : null);
        record.setTotalSalaryExpense(totalSalaryExpense);
        record.setTotalEmployerContribExpense(totalEmployerContribExpense);
        record.setTotalNetSalaryPayable(totalNetSalaryPayable);
        record.setTotalEmployeeDeductionLiability(totalEmployeeDeductionLiability);
        record.setTotalEmployerContribPayable(totalEmployerContribPayable);
        record.setTotalDebit(totalDebit);
        record.setTotalCredit(totalCredit);
        record.setPostedBy(actorUserId);
        record.setPostedAt(OffsetDateTime.now());

        PayrollAccountingRecord saved = accountingRecordRepository.save(record);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_PAYROLL_ACCRUAL_POSTED",
                "Posted payroll accrual for run " + run.getId() + " -> Journal " + jeResp.getEntryNumber()
                        + " (Debit/Credit: " + totalDebit + ")");

        return toResponse(saved, run, period, jeResp.getEntryNumber(), netPayableAcct);
    }

    @Transactional(readOnly = true)
    public PayrollAccountingRecordResponse getAccrualByRun(UUID organizationId, UUID runId) {
        PayrollRun run = payrollRunRepository.findByIdAndOrganizationId(runId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found"));
        PayrollAccountingRecord record = accountingRecordRepository.findByOrganizationIdAndPayrollRunId(organizationId, runId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll accrual record not found for run"));
        return hydrateResponse(organizationId, record, run);
    }

    @Transactional(readOnly = true)
    public List<PayrollAccountingRecordResponse> listAccrualHistory(UUID organizationId) {
        List<PayrollAccountingRecord> records = accountingRecordRepository.findByOrganizationIdOrderByPostedAtDesc(organizationId);
        List<PayrollAccountingRecordResponse> out = new ArrayList<>();
        for (PayrollAccountingRecord r : records) {
            PayrollRun run = payrollRunRepository.findByIdAndOrganizationId(r.getPayrollRunId(), organizationId).orElse(null);
            out.add(hydrateResponse(organizationId, r, run));
        }
        return out;
    }

    @Transactional
    public PayrollAccountingRecordResponse reverseAccrual(UUID organizationId, UUID runId, String reason,
                                                          UUID actorUserId, String actorEmail) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Reversal reason is required");
        }
        PayrollRun run = payrollRunRepository.findByIdAndOrganizationIdForUpdate(runId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found"));
        PayrollAccountingRecord record = accountingRecordRepository
                .findByOrganizationIdAndPayrollRunIdForUpdate(organizationId, runId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll accrual record not found for run"));

        if (record.getPostingStatus() == PayrollAccountingStatus.REVERSED || record.getReversalJournalEntryId() != null) {
            throw new IllegalStateException("Payroll accrual has already been reversed");
        }
        if (paymentAllocationRepository.existsByOrganizationIdAndPayrollRunIdAndStatus(
                organizationId, runId, PayrollPaymentStatus.POSTED)) {
            throw new IllegalStateException(
                    "Cannot reverse payroll accrual while active salary payments exist; reverse the payment vouchers first");
        }

        // Transition status before invoking engine so direct JE reversal guard allows this controlled workflow
        record.setPostingStatus(PayrollAccountingStatus.REVERSED);
        record.setReversedBy(actorUserId);
        record.setReversedAt(OffsetDateTime.now());
        record.setReversalReason(reason.trim());
        accountingRecordRepository.saveAndFlush(record);

        JournalEntryResponse revJe = doubleEntryEngine.reverseJournalEntry(
                organizationId, record.getJournalEntryId(), reason.trim(), actorUserId, actorEmail);

        record.setReversalJournalEntryId(revJe.getId());
        PayrollAccountingRecord saved = accountingRecordRepository.save(record);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_PAYROLL_ACCRUAL_REVERSED",
                "Reversed payroll accrual for run " + runId + " -> Reversal Journal " + revJe.getEntryNumber()
                        + " (Reason: " + reason.trim() + ")");

        return hydrateResponse(organizationId, saved, run);
    }

    private ChartOfAccount loadActiveOrgAccount(UUID organizationId, UUID accountId, String label) {
        ChartOfAccount acct = accountRepository.findById(accountId)
                .orElseThrow(() -> new IllegalArgumentException(label + " GL account not found"));
        if (!organizationId.equals(acct.getOrganizationId())) {
            throw new IllegalArgumentException(label + " GL account does not belong to this organization");
        }
        if (!acct.isActive()) {
            throw new IllegalArgumentException(label + " GL account " + acct.getAccountCode() + " is inactive");
        }
        return acct;
    }

    private ChartOfAccount validateAccount(UUID organizationId, UUID accountId, String label, AccountType expectedType) {
        ChartOfAccount acct = loadActiveOrgAccount(organizationId, accountId, label);
        if (acct.getAccountType() != expectedType) {
            throw new IllegalArgumentException(label + " account must have type " + expectedType);
        }
        return acct;
    }

    private PayrollAccountingRecordResponse hydrateResponse(UUID organizationId, PayrollAccountingRecord record, PayrollRun run) {
        PayrollPeriod period = run != null
                ? payrollPeriodRepository.findByIdAndOrganizationId(run.getPayrollPeriodId(), organizationId).orElse(null)
                : null;
        String jeNumber = journalEntryRepository.findById(record.getJournalEntryId())
                .filter(j -> organizationId.equals(j.getOrganizationId()))
                .map(JournalEntry::getEntryNumber)
                .orElse(null);
        ChartOfAccount netAcct = accountRepository.findById(record.getNetSalaryPayableAccountId()).orElse(null);
        return toResponse(record, run, period, jeNumber, netAcct);
    }

    private PayrollAccountingRecordResponse toResponse(PayrollAccountingRecord r, PayrollRun run,
                                                       PayrollPeriod period, String jeNumber, ChartOfAccount netAcct) {
        PayrollAccountingRecordResponse resp = new PayrollAccountingRecordResponse();
        resp.setId(r.getId());
        resp.setOrganizationId(r.getOrganizationId());
        resp.setPayrollRunId(r.getPayrollRunId());
        resp.setPeriodName(period != null ? period.getPeriodName() : null);
        resp.setRunNumber(run != null ? run.getRunNumber() : 0);
        resp.setJournalEntryId(r.getJournalEntryId());
        resp.setJournalEntryNumber(jeNumber);
        resp.setAccountingPeriodId(r.getAccountingPeriodId());
        resp.setPostingDate(r.getPostingDate());
        resp.setPostingStatus(r.getPostingStatus());
        resp.setNetSalaryPayableAccountId(r.getNetSalaryPayableAccountId());
        resp.setNetSalaryPayableAccountCode(netAcct != null ? netAcct.getAccountCode() : null);
        resp.setNetSalaryPayableAccountName(netAcct != null ? netAcct.getAccountName() : null);
        resp.setEmployerContribExpenseAccountId(r.getEmployerContribExpenseAccountId());
        resp.setEmployerContribPayableAccountId(r.getEmployerContribPayableAccountId());
        resp.setTotalSalaryExpense(r.getTotalSalaryExpense());
        resp.setTotalEmployerContribExpense(r.getTotalEmployerContribExpense());
        resp.setTotalNetSalaryPayable(r.getTotalNetSalaryPayable());
        resp.setTotalEmployeeDeductionLiability(r.getTotalEmployeeDeductionLiability());
        resp.setTotalEmployerContribPayable(r.getTotalEmployerContribPayable());
        resp.setTotalDebit(r.getTotalDebit());
        resp.setTotalCredit(r.getTotalCredit());
        resp.setPostedBy(r.getPostedBy());
        resp.setPostedAt(r.getPostedAt());
        resp.setReversalJournalEntryId(r.getReversalJournalEntryId());
        resp.setReversedBy(r.getReversedBy());
        resp.setReversedAt(r.getReversedAt());
        resp.setReversalReason(r.getReversalReason());
        resp.setCreatedAt(r.getCreatedAt());
        resp.setUpdatedAt(r.getUpdatedAt());
        return resp;
    }
}
