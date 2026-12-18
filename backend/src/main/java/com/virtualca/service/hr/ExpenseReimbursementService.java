package com.virtualca.service.hr;

import com.virtualca.dto.accounting.VoucherLineRequest;
import com.virtualca.dto.accounting.VoucherRequest;
import com.virtualca.dto.accounting.VoucherResponse;
import com.virtualca.dto.hr.ExpenseReconciliationSummaryResponse;
import com.virtualca.dto.hr.ExpenseReimbursementAllocationResponse;
import com.virtualca.dto.hr.ExpenseReimbursementRequest;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.AccountingVoucher;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.accounting.VoucherType;
import com.virtualca.model.hr.*;
import com.virtualca.repository.accounting.AccountingVoucherRepository;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.hr.*;
import com.virtualca.service.AuditLogService;
import com.virtualca.service.accounting.AccountingPeriodService;
import com.virtualca.service.accounting.VoucherService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
public class ExpenseReimbursementService {

    private final ExpenseClaimRepository claimRepository;
    private final ExpenseAccountingRecordRepository accountingRecordRepository;
    private final ExpenseReimbursementAllocationRepository allocationRepository;
    private final EmployeeRepository employeeRepository;
    private final ChartOfAccountRepository accountRepository;
    private final AccountingVoucherRepository voucherRepository;
    private final VoucherService voucherService;
    private final AccountingPeriodService periodService;
    private final AuditLogService auditLogService;

    public ExpenseReimbursementService(ExpenseClaimRepository claimRepository,
                                       ExpenseAccountingRecordRepository accountingRecordRepository,
                                       ExpenseReimbursementAllocationRepository allocationRepository,
                                       EmployeeRepository employeeRepository,
                                       ChartOfAccountRepository accountRepository,
                                       AccountingVoucherRepository voucherRepository,
                                       VoucherService voucherService,
                                       AccountingPeriodService periodService,
                                       AuditLogService auditLogService) {
        this.claimRepository = claimRepository;
        this.accountingRecordRepository = accountingRecordRepository;
        this.allocationRepository = allocationRepository;
        this.employeeRepository = employeeRepository;
        this.accountRepository = accountRepository;
        this.voucherRepository = voucherRepository;
        this.voucherService = voucherService;
        this.periodService = periodService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public ExpenseReimbursementAllocationResponse createReimbursement(UUID organizationId,
                                                                      ExpenseReimbursementRequest request,
                                                                      UUID actorUserId, String actorEmail) {
        // Consistent lock order: claim -> accounting record -> voucher/allocation
        ExpenseClaim claim = claimRepository.findByIdAndOrganizationIdForUpdate(request.getExpenseClaimId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense claim not found"));

        if (claim.getStatus() != ExpenseClaimStatus.ACCRUED && claim.getStatus() != ExpenseClaimStatus.PARTIALLY_PAID) {
            throw new IllegalStateException(
                    "Only ACCRUED or PARTIALLY_PAID expense claims can be reimbursed (current: " + claim.getStatus() + ")");
        }

        ExpenseAccountingRecord accrual = accountingRecordRepository
                .findByOrganizationIdAndExpenseClaimIdForUpdate(organizationId, claim.getId())
                .orElseThrow(() -> new IllegalStateException("Expense claim must be accrued before reimbursement"));
        if (accrual.getAccountingStatus() != ExpenseAccountingStatus.POSTED) {
            throw new IllegalStateException("Cannot reimburse an expense claim whose accrual is reversed");
        }

        ChartOfAccount paymentAccount = accountRepository.findById(request.getPaymentAccountId())
                .orElseThrow(() -> new IllegalArgumentException("Payment bank/cash account not found"));
        if (!organizationId.equals(paymentAccount.getOrganizationId())) {
            throw new IllegalArgumentException("Payment account does not belong to this organization");
        }
        if (!paymentAccount.isActive()) {
            throw new IllegalArgumentException("Payment account is inactive");
        }
        if (paymentAccount.getAccountType() != AccountType.ASSET) {
            throw new IllegalArgumentException("Payment account must be an ASSET (Bank or Cash) account");
        }

        BigDecimal paymentAmount = request.getPaymentAmount().setScale(4, RoundingMode.HALF_UP);
        if (paymentAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be positive");
        }

        periodService.validatePeriodIsOpenForDate(organizationId, request.getPaymentDate());

        BigDecimal alreadyPaid = allocationRepository.sumEffectivePaidByClaim(organizationId, claim.getId());
        if (alreadyPaid == null) alreadyPaid = BigDecimal.ZERO;
        BigDecimal outstanding = accrual.getAccruedAmount().subtract(alreadyPaid);
        if (outstanding.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("Expense claim is already fully reimbursed");
        }
        if (paymentAmount.compareTo(outstanding) > 0) {
            throw new IllegalArgumentException(
                    "Payment amount (" + paymentAmount + ") exceeds outstanding payable (" + outstanding + ")");
        }

        Employee employee = employeeRepository.findByIdAndOrganizationId(claim.getEmployeeId(), organizationId).orElse(null);
        String empLabel = employee != null ? employee.getEmployeeCode() : claim.getEmployeeId().toString();
        String narration = (request.getNarration() != null && !request.getNarration().isBlank())
                ? request.getNarration().trim()
                : "Expense reimbursement for " + claim.getClaimNumber() + " (" + empLabel + ")";

        VoucherRequest voucherReq = new VoucherRequest();
        voucherReq.setVoucherType(VoucherType.PAYMENT);
        voucherReq.setVoucherDate(request.getPaymentDate());
        voucherReq.setAmount(paymentAmount);
        voucherReq.setPrimaryAccountId(accrual.getPayableAccountId());
        voucherReq.setContraAccountId(paymentAccount.getId());
        voucherReq.setReferenceNumber(request.getPaymentReference());
        voucherReq.setNarration(narration);
        voucherReq.setDescription(narration);
        voucherReq.setAutoPost(true);
        voucherReq.setLines(List.of(
                new VoucherLineRequest(accrual.getPayableAccountId(), paymentAmount, BigDecimal.ZERO, narration),
                new VoucherLineRequest(paymentAccount.getId(), BigDecimal.ZERO, paymentAmount, narration)
        ));

        VoucherResponse voucherResp = voucherService.createAndPostVoucher(organizationId, voucherReq, actorUserId, actorEmail);

        ExpenseReimbursementAllocation alloc = new ExpenseReimbursementAllocation();
        alloc.setOrganizationId(organizationId);
        alloc.setExpenseClaimId(claim.getId());
        alloc.setExpenseAccountingRecordId(accrual.getId());
        alloc.setPaymentVoucherId(voucherResp.getId());
        alloc.setPaymentAccountId(paymentAccount.getId());
        alloc.setPaymentAmount(paymentAmount);
        alloc.setPaymentDate(request.getPaymentDate());
        alloc.setPaymentReference(request.getPaymentReference() != null ? request.getPaymentReference().trim() : null);
        alloc.setStatus(ExpenseReimbursementStatus.POSTED);
        alloc.setCreatedBy(actorUserId);

        ExpenseReimbursementAllocation saved = allocationRepository.save(alloc);

        BigDecimal remaining = outstanding.subtract(paymentAmount);
        claim.setStatus(remaining.compareTo(BigDecimal.ZERO) == 0
                ? ExpenseClaimStatus.PAID
                : ExpenseClaimStatus.PARTIALLY_PAID);
        claimRepository.save(claim);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "EXPENSE_REIMBURSEMENT_POSTED",
                "Reimbursed " + paymentAmount + " for claim " + claim.getClaimNumber()
                        + " via voucher " + voucherResp.getVoucherNumber());

        return toResponse(organizationId, saved, claim, employee, voucherResp.getVoucherNumber(), paymentAccount);
    }

    @Transactional(readOnly = true)
    public List<ExpenseReimbursementAllocationResponse> listPaymentsForClaim(UUID organizationId, UUID claimId) {
        ExpenseClaim claim = claimRepository.findByIdAndOrganizationId(claimId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense claim not found"));
        Employee emp = employeeRepository.findByIdAndOrganizationId(claim.getEmployeeId(), organizationId).orElse(null);
        List<ExpenseReimbursementAllocation> list = allocationRepository
                .findByOrganizationIdAndExpenseClaimIdOrderByPaymentDateDescCreatedAtDesc(organizationId, claimId);
        return list.stream().map(a -> hydrate(organizationId, a, claim, emp)).toList();
    }

    @Transactional(readOnly = true)
    public List<ExpenseReimbursementAllocationResponse> listPayments(UUID organizationId) {
        List<ExpenseReimbursementAllocation> list = allocationRepository
                .findByOrganizationIdOrderByPaymentDateDescCreatedAtDesc(organizationId);
        List<ExpenseReimbursementAllocationResponse> out = new ArrayList<>();
        for (ExpenseReimbursementAllocation a : list) {
            ExpenseClaim claim = claimRepository.findByIdAndOrganizationId(a.getExpenseClaimId(), organizationId).orElse(null);
            Employee emp = claim != null
                    ? employeeRepository.findByIdAndOrganizationId(claim.getEmployeeId(), organizationId).orElse(null)
                    : null;
            out.add(hydrate(organizationId, a, claim, emp));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public ExpenseReconciliationSummaryResponse getReconciliationSummary(UUID organizationId, UUID claimId) {
        ExpenseClaim claim = claimRepository.findByIdAndOrganizationId(claimId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense claim not found"));
        Optional<ExpenseAccountingRecord> recOpt = accountingRecordRepository
                .findByOrganizationIdAndExpenseClaimId(organizationId, claimId);

        BigDecimal accruedAmount = BigDecimal.ZERO;
        ExpenseAccountingStatus accStatus = null;
        if (recOpt.isPresent()) {
            accStatus = recOpt.get().getAccountingStatus();
            if (accStatus == ExpenseAccountingStatus.POSTED) {
                accruedAmount = recOpt.get().getAccruedAmount();
            }
        }
        BigDecimal totalPaid = allocationRepository.sumEffectivePaidByClaim(organizationId, claimId);
        if (totalPaid == null) totalPaid = BigDecimal.ZERO;
        BigDecimal outstanding = accruedAmount.subtract(totalPaid).max(BigDecimal.ZERO);

        ExpenseReconciliationSummaryResponse summary = new ExpenseReconciliationSummaryResponse();
        summary.setExpenseClaimId(claim.getId());
        summary.setClaimNumber(claim.getClaimNumber());
        summary.setClaimStatus(claim.getStatus());
        summary.setAccountingStatus(accStatus);
        summary.setAccruedAmount(accruedAmount);
        summary.setTotalPaidAmount(totalPaid);
        summary.setOutstandingPayable(outstanding);
        return summary;
    }

    private ExpenseReimbursementAllocationResponse hydrate(UUID organizationId,
                                                           ExpenseReimbursementAllocation a,
                                                           ExpenseClaim claim,
                                                           Employee emp) {
        String voucherNumber = voucherRepository.findById(a.getPaymentVoucherId())
                .filter(v -> organizationId.equals(v.getOrganizationId()))
                .map(AccountingVoucher::getVoucherNumber)
                .orElse(null);
        ChartOfAccount payAcct = accountRepository.findById(a.getPaymentAccountId()).orElse(null);
        return toResponse(organizationId, a, claim, emp, voucherNumber, payAcct);
    }

    private ExpenseReimbursementAllocationResponse toResponse(UUID organizationId,
                                                              ExpenseReimbursementAllocation a,
                                                              ExpenseClaim claim,
                                                              Employee emp,
                                                              String voucherNumber,
                                                              ChartOfAccount payAcct) {
        ExpenseReimbursementAllocationResponse r = new ExpenseReimbursementAllocationResponse();
        r.setId(a.getId());
        r.setOrganizationId(a.getOrganizationId());
        r.setExpenseClaimId(a.getExpenseClaimId());
        r.setClaimNumber(claim != null ? claim.getClaimNumber() : null);
        r.setEmployeeId(claim != null ? claim.getEmployeeId() : null);
        r.setEmployeeCode(emp != null ? emp.getEmployeeCode() : null);
        r.setEmployeeName(emp != null ? emp.getFirstName() + " " + emp.getLastName() : null);
        r.setExpenseAccountingRecordId(a.getExpenseAccountingRecordId());
        r.setPaymentVoucherId(a.getPaymentVoucherId());
        r.setPaymentVoucherNumber(voucherNumber);
        r.setPaymentAccountId(a.getPaymentAccountId());
        r.setPaymentAccountCode(payAcct != null ? payAcct.getAccountCode() : null);
        r.setPaymentAccountName(payAcct != null ? payAcct.getAccountName() : null);
        r.setPaymentAmount(a.getPaymentAmount());
        r.setPaymentDate(a.getPaymentDate());
        r.setPaymentReference(a.getPaymentReference());
        r.setStatus(a.getStatus());
        r.setReversalVoucherId(a.getReversalVoucherId());
        r.setReversalJournalEntryId(a.getReversalJournalEntryId());
        r.setReversedBy(a.getReversedBy());
        r.setReversedAt(a.getReversedAt());
        r.setReversalReason(a.getReversalReason());
        r.setCreatedAt(a.getCreatedAt());
        return r;
    }
}
