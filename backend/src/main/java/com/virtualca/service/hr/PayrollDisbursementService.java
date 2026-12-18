package com.virtualca.service.hr;

import com.virtualca.dto.accounting.VoucherLineRequest;
import com.virtualca.dto.accounting.VoucherRequest;
import com.virtualca.dto.accounting.VoucherResponse;
import com.virtualca.dto.hr.PayrollDisbursementRequest;
import com.virtualca.dto.hr.PayrollEmployeePayableResponse;
import com.virtualca.dto.hr.PayrollPaymentAllocationResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.AccountingVoucher;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.accounting.VoucherType;
import com.virtualca.model.hr.*;
import com.virtualca.repository.accounting.AccountingVoucherRepository;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.hr.*;
import com.virtualca.service.AuditLogService;
import com.virtualca.service.accounting.VoucherService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
public class PayrollDisbursementService {

    private final PayrollRunRepository payrollRunRepository;
    private final PayrollRunItemRepository payrollRunItemRepository;
    private final PayrollAccountingRecordRepository accountingRecordRepository;
    private final PayrollPaymentAllocationRepository allocationRepository;
    private final EmployeeRepository employeeRepository;
    private final ChartOfAccountRepository accountRepository;
    private final AccountingVoucherRepository voucherRepository;
    private final VoucherService voucherService;
    private final AuditLogService auditLogService;

    public PayrollDisbursementService(PayrollRunRepository payrollRunRepository,
                                      PayrollRunItemRepository payrollRunItemRepository,
                                      PayrollAccountingRecordRepository accountingRecordRepository,
                                      PayrollPaymentAllocationRepository allocationRepository,
                                      EmployeeRepository employeeRepository,
                                      ChartOfAccountRepository accountRepository,
                                      AccountingVoucherRepository voucherRepository,
                                      VoucherService voucherService,
                                      AuditLogService auditLogService) {
        this.payrollRunRepository = payrollRunRepository;
        this.payrollRunItemRepository = payrollRunItemRepository;
        this.accountingRecordRepository = accountingRecordRepository;
        this.allocationRepository = allocationRepository;
        this.employeeRepository = employeeRepository;
        this.accountRepository = accountRepository;
        this.voucherRepository = voucherRepository;
        this.voucherService = voucherService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public PayrollPaymentAllocationResponse disburseSalary(UUID organizationId, PayrollDisbursementRequest request,
                                                           UUID actorUserId, String actorEmail) {
        // Consistent lock ordering: PayrollRun -> PayrollAccountingRecord -> PayrollRunItem
        PayrollRun run = payrollRunRepository.findByIdAndOrganizationIdForUpdate(request.getPayrollRunId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found"));
        if (run.getStatus() != PayrollRunStatus.FINALIZED) {
            throw new IllegalStateException("Salary disbursements are allowed only on FINALIZED payroll runs");
        }

        PayrollAccountingRecord accrual = accountingRecordRepository
                .findByOrganizationIdAndPayrollRunIdForUpdate(organizationId, run.getId())
                .orElseThrow(() -> new IllegalStateException("Payroll accrual must be posted before salary disbursement"));
        if (accrual.getPostingStatus() != PayrollAccountingStatus.POSTED) {
            throw new IllegalStateException("Cannot disburse salary against a reversed payroll accrual");
        }

        PayrollRunItem item = payrollRunItemRepository
                .findByIdAndOrganizationIdAndPayrollRunIdForUpdate(request.getPayrollRunItemId(), organizationId, run.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run item not found"));
        if (item.getCalculationStatus() != PayrollItemCalculationStatus.CALCULATED) {
            throw new IllegalStateException("Cannot disburse salary for a failed payroll calculation item");
        }

        Employee employee = employeeRepository.findByIdAndOrganizationId(item.getEmployeeId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));

        ChartOfAccount paymentAccount = accountRepository.findById(request.getPaymentAccountId())
                .orElseThrow(() -> new IllegalArgumentException("Payment bank/cash account not found"));
        if (!organizationId.equals(paymentAccount.getOrganizationId())) {
            throw new IllegalArgumentException("Payment account does not belong to this organization");
        }
        if (!paymentAccount.isActive()) {
            throw new IllegalArgumentException("Payment account is inactive");
        }

        BigDecimal paymentAmount = request.getPaymentAmount().setScale(4, RoundingMode.HALF_UP);
        if (paymentAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be positive");
        }

        BigDecimal alreadyPaid = allocationRepository.sumEffectivePaidByItem(organizationId, item.getId());
        BigDecimal remaining = item.getNetPayable().subtract(alreadyPaid);
        if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("Employee salary item is already fully paid");
        }
        if (paymentAmount.compareTo(remaining) > 0) {
            throw new IllegalArgumentException(
                    "Payment amount (" + paymentAmount + ") exceeds remaining payable balance (" + remaining + ")");
        }

        String narration = (request.getNarration() != null && !request.getNarration().isBlank())
                ? request.getNarration().trim()
                : "Salary disbursement for " + employee.getEmployeeCode() + " - " + item.getEmployeeNameSnapshot();

        VoucherRequest voucherReq = new VoucherRequest();
        voucherReq.setVoucherType(VoucherType.PAYMENT);
        voucherReq.setVoucherDate(request.getPaymentDate());
        voucherReq.setAmount(paymentAmount);
        voucherReq.setPrimaryAccountId(accrual.getNetSalaryPayableAccountId());
        voucherReq.setContraAccountId(paymentAccount.getId());
        voucherReq.setReferenceNumber(request.getPaymentReference());
        voucherReq.setNarration(narration);
        voucherReq.setDescription(narration);
        voucherReq.setAutoPost(true);
        voucherReq.setLines(List.of(
                new VoucherLineRequest(accrual.getNetSalaryPayableAccountId(), paymentAmount, BigDecimal.ZERO, narration),
                new VoucherLineRequest(paymentAccount.getId(), BigDecimal.ZERO, paymentAmount, narration)
        ));

        VoucherResponse voucherResp = voucherService.createAndPostVoucher(organizationId, voucherReq, actorUserId, actorEmail);

        PayrollPaymentAllocation alloc = new PayrollPaymentAllocation();
        alloc.setOrganizationId(organizationId);
        alloc.setPayrollRunId(run.getId());
        alloc.setPayrollRunItemId(item.getId());
        alloc.setEmployeeId(employee.getId());
        alloc.setPayrollAccountingRecordId(accrual.getId());
        alloc.setPaymentVoucherId(voucherResp.getId());
        alloc.setPaymentAccountId(paymentAccount.getId());
        alloc.setPaymentAmount(paymentAmount);
        alloc.setPaymentDate(request.getPaymentDate());
        alloc.setPaymentReference(request.getPaymentReference() != null ? request.getPaymentReference().trim() : null);
        alloc.setStatus(PayrollPaymentStatus.POSTED);
        alloc.setCreatedBy(actorUserId);

        PayrollPaymentAllocation saved = allocationRepository.save(alloc);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_PAYROLL_PAYMENT_POSTED",
                "Disbursed salary " + paymentAmount + " to " + employee.getEmployeeCode()
                        + " via voucher " + voucherResp.getVoucherNumber());

        return toResponse(saved, item, voucherResp.getVoucherNumber(), paymentAccount);
    }

    @Transactional
    public PayrollPaymentAllocationResponse reverseDisbursement(UUID organizationId, UUID allocationId, String reason,
                                                                UUID actorUserId, String actorEmail) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Reversal reason is required");
        }
        PayrollPaymentAllocation alloc = allocationRepository.findByIdAndOrganizationIdForUpdate(allocationId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll payment allocation not found"));

        if (alloc.getStatus() == PayrollPaymentStatus.REVERSED) {
            throw new IllegalStateException("Payroll payment allocation has already been reversed");
        }

        // VoucherService.reverseVoucher also updates the PayrollPaymentAllocation status & links atomically
        voucherService.reverseVoucher(organizationId, alloc.getPaymentVoucherId(), reason.trim(), actorUserId, actorEmail);

        PayrollPaymentAllocation updated = allocationRepository.findByIdAndOrganizationIdForUpdate(allocationId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll payment allocation not found"));

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "HR_PAYROLL_PAYMENT_REVERSED",
                "Reversed payroll disbursement " + allocationId + " (Reason: " + reason.trim() + ")");

        return hydrateResponse(organizationId, updated);
    }

    @Transactional(readOnly = true)
    public List<PayrollEmployeePayableResponse> getRunEmployeePayables(UUID organizationId, UUID runId) {
        payrollRunRepository.findByIdAndOrganizationId(runId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found"));

        List<PayrollRunItem> items = payrollRunItemRepository
                .findByOrganizationIdAndPayrollRunIdOrderByEmployeeCodeSnapshotAsc(organizationId, runId);
        List<PayrollPaymentAllocation> allocations = allocationRepository
                .findByOrganizationIdAndPayrollRunIdOrderByPaymentDateDescCreatedAtDesc(organizationId, runId);

        Map<UUID, BigDecimal> paidByItem = new HashMap<>();
        Map<UUID, BigDecimal> reversedByItem = new HashMap<>();
        for (PayrollPaymentAllocation a : allocations) {
            if (a.getStatus() == PayrollPaymentStatus.POSTED) {
                paidByItem.merge(a.getPayrollRunItemId(), a.getPaymentAmount(), BigDecimal::add);
            } else if (a.getStatus() == PayrollPaymentStatus.REVERSED) {
                reversedByItem.merge(a.getPayrollRunItemId(), a.getPaymentAmount(), BigDecimal::add);
            }
        }

        List<PayrollEmployeePayableResponse> out = new ArrayList<>();
        for (PayrollRunItem item : items) {
            if (item.getCalculationStatus() != PayrollItemCalculationStatus.CALCULATED) {
                continue;
            }
            BigDecimal paid = paidByItem.getOrDefault(item.getId(), BigDecimal.ZERO);
            BigDecimal reversed = reversedByItem.getOrDefault(item.getId(), BigDecimal.ZERO);
            BigDecimal outstanding = item.getNetPayable().subtract(paid);

            PayrollEmployeePayableResponse row = new PayrollEmployeePayableResponse();
            row.setPayrollRunId(runId);
            row.setPayrollRunItemId(item.getId());
            row.setEmployeeId(item.getEmployeeId());
            row.setEmployeeCode(item.getEmployeeCodeSnapshot());
            row.setEmployeeName(item.getEmployeeNameSnapshot());
            row.setNetPayable(item.getNetPayable());
            row.setPaidAmount(paid);
            row.setReversedAmount(reversed);
            row.setOutstandingPayable(outstanding);
            row.setFullyPaid(outstanding.compareTo(BigDecimal.ZERO) <= 0);
            out.add(row);
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<PayrollPaymentAllocationResponse> listRunAllocations(UUID organizationId, UUID runId) {
        payrollRunRepository.findByIdAndOrganizationId(runId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found"));
        return allocationRepository.findByOrganizationIdAndPayrollRunIdOrderByPaymentDateDescCreatedAtDesc(organizationId, runId)
                .stream()
                .map(a -> hydrateResponse(organizationId, a))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PayrollPaymentAllocationResponse> listEmployeeAllocations(UUID organizationId, UUID employeeId) {
        employeeRepository.findByIdAndOrganizationId(employeeId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
        return allocationRepository.findByOrganizationIdAndEmployeeIdOrderByPaymentDateDescCreatedAtDesc(organizationId, employeeId)
                .stream()
                .map(a -> hydrateResponse(organizationId, a))
                .toList();
    }

    private PayrollPaymentAllocationResponse hydrateResponse(UUID organizationId, PayrollPaymentAllocation a) {
        PayrollRunItem item = payrollRunItemRepository
                .findByIdAndOrganizationIdAndPayrollRunId(a.getPayrollRunItemId(), organizationId, a.getPayrollRunId())
                .orElse(null);
        String voucherNum = voucherRepository.findById(a.getPaymentVoucherId())
                .filter(v -> organizationId.equals(v.getOrganizationId()))
                .map(AccountingVoucher::getVoucherNumber)
                .orElse(null);
        ChartOfAccount acct = accountRepository.findById(a.getPaymentAccountId()).orElse(null);
        return toResponse(a, item, voucherNum, acct);
    }

    private PayrollPaymentAllocationResponse toResponse(PayrollPaymentAllocation a, PayrollRunItem item,
                                                        String voucherNum, ChartOfAccount acct) {
        PayrollPaymentAllocationResponse r = new PayrollPaymentAllocationResponse();
        r.setId(a.getId());
        r.setOrganizationId(a.getOrganizationId());
        r.setPayrollRunId(a.getPayrollRunId());
        r.setPayrollRunItemId(a.getPayrollRunItemId());
        r.setEmployeeId(a.getEmployeeId());
        r.setEmployeeCode(item != null ? item.getEmployeeCodeSnapshot() : null);
        r.setEmployeeName(item != null ? item.getEmployeeNameSnapshot() : null);
        r.setPayrollAccountingRecordId(a.getPayrollAccountingRecordId());
        r.setPaymentVoucherId(a.getPaymentVoucherId());
        r.setPaymentVoucherNumber(voucherNum);
        r.setPaymentAccountId(a.getPaymentAccountId());
        r.setPaymentAccountCode(acct != null ? acct.getAccountCode() : null);
        r.setPaymentAccountName(acct != null ? acct.getAccountName() : null);
        r.setPaymentAmount(a.getPaymentAmount());
        r.setPaymentDate(a.getPaymentDate());
        r.setPaymentReference(a.getPaymentReference());
        r.setStatus(a.getStatus());
        r.setReversalVoucherId(a.getReversalVoucherId());
        r.setReversalJournalEntryId(a.getReversalJournalEntryId());
        r.setReversedBy(a.getReversedBy());
        r.setReversedAt(a.getReversedAt());
        r.setReversalReason(a.getReversalReason());
        r.setCreatedBy(a.getCreatedBy());
        r.setCreatedAt(a.getCreatedAt());
        r.setUpdatedAt(a.getUpdatedAt());
        return r;
    }
}
