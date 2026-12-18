package com.virtualca.service.hr;

import com.virtualca.dto.hr.PayrollReconciliationEmployeeRow;
import com.virtualca.dto.hr.PayrollReconciliationResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.JournalEntry;
import com.virtualca.model.hr.*;
import com.virtualca.repository.accounting.JournalEntryRepository;
import com.virtualca.repository.hr.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
public class PayrollReconciliationService {

    private final PayrollRunRepository payrollRunRepository;
    private final PayrollPeriodRepository payrollPeriodRepository;
    private final PayrollRunItemRepository payrollRunItemRepository;
    private final PayrollAccountingRecordRepository accountingRecordRepository;
    private final PayrollPaymentAllocationRepository allocationRepository;
    private final JournalEntryRepository journalEntryRepository;

    public PayrollReconciliationService(PayrollRunRepository payrollRunRepository,
                                        PayrollPeriodRepository payrollPeriodRepository,
                                        PayrollRunItemRepository payrollRunItemRepository,
                                        PayrollAccountingRecordRepository accountingRecordRepository,
                                        PayrollPaymentAllocationRepository allocationRepository,
                                        JournalEntryRepository journalEntryRepository) {
        this.payrollRunRepository = payrollRunRepository;
        this.payrollPeriodRepository = payrollPeriodRepository;
        this.payrollRunItemRepository = payrollRunItemRepository;
        this.accountingRecordRepository = accountingRecordRepository;
        this.allocationRepository = allocationRepository;
        this.journalEntryRepository = journalEntryRepository;
    }

    @Transactional(readOnly = true)
    public PayrollReconciliationResponse getReconciliation(UUID organizationId, UUID runId) {
        PayrollRun run = payrollRunRepository.findByIdAndOrganizationId(runId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Payroll run not found"));
        PayrollPeriod period = payrollPeriodRepository.findByIdAndOrganizationId(run.getPayrollPeriodId(), organizationId)
                .orElse(null);
        PayrollAccountingRecord accrual = accountingRecordRepository
                .findByOrganizationIdAndPayrollRunId(organizationId, runId)
                .orElse(null);

        List<PayrollRunItem> items = payrollRunItemRepository
                .findByOrganizationIdAndPayrollRunIdOrderByEmployeeCodeSnapshotAsc(organizationId, runId);
        List<PayrollPaymentAllocation> allocations = allocationRepository
                .findByOrganizationIdAndPayrollRunIdOrderByPaymentDateDescCreatedAtDesc(organizationId, runId);

        Map<UUID, BigDecimal> paidByItem = new HashMap<>();
        Map<UUID, BigDecimal> reversedByItem = new HashMap<>();
        BigDecimal totalPayments = BigDecimal.ZERO;
        BigDecimal reversedPayments = BigDecimal.ZERO;

        for (PayrollPaymentAllocation a : allocations) {
            if (a.getStatus() == PayrollPaymentStatus.POSTED) {
                paidByItem.merge(a.getPayrollRunItemId(), a.getPaymentAmount(), BigDecimal::add);
                totalPayments = totalPayments.add(a.getPaymentAmount());
            } else if (a.getStatus() == PayrollPaymentStatus.REVERSED) {
                reversedByItem.merge(a.getPayrollRunItemId(), a.getPaymentAmount(), BigDecimal::add);
                reversedPayments = reversedPayments.add(a.getPaymentAmount());
            }
        }

        boolean hasPostedAccrual = accrual != null && accrual.getPostingStatus() == PayrollAccountingStatus.POSTED;
        BigDecimal finalizedTotal = run.getTotalNetPayable();
        BigDecimal accruedNet = hasPostedAccrual ? accrual.getTotalNetSalaryPayable() : BigDecimal.ZERO;
        BigDecimal outstandingSalaryPayable = hasPostedAccrual ? accruedNet.subtract(totalPayments) : BigDecimal.ZERO;
        BigDecimal reconciliationDiff = hasPostedAccrual
                ? finalizedTotal.subtract(accruedNet)
                : finalizedTotal;

        PayrollReconciliationResponse resp = new PayrollReconciliationResponse();
        resp.setPayrollRunId(run.getId());
        resp.setPeriodName(period != null ? period.getPeriodName() : null);
        resp.setRunNumber(run.getRunNumber());
        resp.setRunStatus(run.getStatus());
        resp.setFinalizedPayrollTotal(finalizedTotal);
        resp.setTotalPayments(totalPayments);
        resp.setReversedPayments(reversedPayments);
        resp.setOutstandingSalaryPayable(outstandingSalaryPayable);
        resp.setReconciliationDifference(reconciliationDiff);

        if (accrual != null) {
            resp.setAccrualStatus(accrual.getPostingStatus());
            resp.setJournalEntryId(accrual.getJournalEntryId());
            resp.setJournalEntryNumber(
                    journalEntryRepository.findById(accrual.getJournalEntryId())
                            .filter(j -> organizationId.equals(j.getOrganizationId()))
                            .map(JournalEntry::getEntryNumber)
                            .orElse(null)
            );
            resp.setAccruedSalaryExpense(hasPostedAccrual ? accrual.getTotalSalaryExpense() : BigDecimal.ZERO);
            resp.setAccruedEmployerContribExpense(hasPostedAccrual ? accrual.getTotalEmployerContribExpense() : BigDecimal.ZERO);
            resp.setAccruedNetSalaryPayable(accruedNet);
            resp.setAccruedEmployeeDeductionLiability(hasPostedAccrual ? accrual.getTotalEmployeeDeductionLiability() : BigDecimal.ZERO);
            resp.setAccruedEmployerContribPayable(hasPostedAccrual ? accrual.getTotalEmployerContribPayable() : BigDecimal.ZERO);
        } else {
            resp.setAccruedSalaryExpense(BigDecimal.ZERO);
            resp.setAccruedEmployerContribExpense(BigDecimal.ZERO);
            resp.setAccruedNetSalaryPayable(BigDecimal.ZERO);
            resp.setAccruedEmployeeDeductionLiability(BigDecimal.ZERO);
            resp.setAccruedEmployerContribPayable(BigDecimal.ZERO);
        }

        List<PayrollReconciliationEmployeeRow> employeeRows = new ArrayList<>();
        for (PayrollRunItem item : items) {
            if (item.getCalculationStatus() != PayrollItemCalculationStatus.CALCULATED) {
                continue;
            }
            BigDecimal paid = paidByItem.getOrDefault(item.getId(), BigDecimal.ZERO);
            BigDecimal rev = reversedByItem.getOrDefault(item.getId(), BigDecimal.ZERO);
            BigDecimal outstanding = hasPostedAccrual ? item.getNetPayable().subtract(paid) : BigDecimal.ZERO;

            PayrollReconciliationEmployeeRow row = new PayrollReconciliationEmployeeRow();
            row.setPayrollRunItemId(item.getId());
            row.setEmployeeId(item.getEmployeeId());
            row.setEmployeeCode(item.getEmployeeCodeSnapshot());
            row.setEmployeeName(item.getEmployeeNameSnapshot());
            row.setNetPayable(item.getNetPayable());
            row.setEffectivePaid(paid);
            row.setReversedPayments(rev);
            row.setOutstandingPayable(outstanding);
            employeeRows.add(row);
        }
        resp.setEmployees(employeeRows);
        return resp;
    }
}
