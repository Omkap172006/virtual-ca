package com.virtualca.dto.hr;

import com.virtualca.model.hr.PayrollAccountingStatus;
import com.virtualca.model.hr.PayrollRunStatus;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class PayrollReconciliationResponse {

    private UUID payrollRunId;
    private String periodName;
    private int runNumber;
    private PayrollRunStatus runStatus;
    private PayrollAccountingStatus accrualStatus;
    private UUID journalEntryId;
    private String journalEntryNumber;
    private BigDecimal finalizedPayrollTotal;
    private BigDecimal accruedSalaryExpense;
    private BigDecimal accruedEmployerContribExpense;
    private BigDecimal accruedNetSalaryPayable;
    private BigDecimal accruedEmployeeDeductionLiability;
    private BigDecimal accruedEmployerContribPayable;
    private BigDecimal totalPayments;
    private BigDecimal reversedPayments;
    private BigDecimal outstandingSalaryPayable;
    private BigDecimal reconciliationDifference;
    private List<PayrollReconciliationEmployeeRow> employees = new ArrayList<>();

    public UUID getPayrollRunId() { return payrollRunId; }
    public void setPayrollRunId(UUID payrollRunId) { this.payrollRunId = payrollRunId; }
    public String getPeriodName() { return periodName; }
    public void setPeriodName(String periodName) { this.periodName = periodName; }
    public int getRunNumber() { return runNumber; }
    public void setRunNumber(int runNumber) { this.runNumber = runNumber; }
    public PayrollRunStatus getRunStatus() { return runStatus; }
    public void setRunStatus(PayrollRunStatus runStatus) { this.runStatus = runStatus; }
    public PayrollAccountingStatus getAccrualStatus() { return accrualStatus; }
    public void setAccrualStatus(PayrollAccountingStatus accrualStatus) { this.accrualStatus = accrualStatus; }
    public UUID getJournalEntryId() { return journalEntryId; }
    public void setJournalEntryId(UUID journalEntryId) { this.journalEntryId = journalEntryId; }
    public String getJournalEntryNumber() { return journalEntryNumber; }
    public void setJournalEntryNumber(String journalEntryNumber) { this.journalEntryNumber = journalEntryNumber; }
    public BigDecimal getFinalizedPayrollTotal() { return finalizedPayrollTotal; }
    public void setFinalizedPayrollTotal(BigDecimal finalizedPayrollTotal) { this.finalizedPayrollTotal = finalizedPayrollTotal; }
    public BigDecimal getAccruedSalaryExpense() { return accruedSalaryExpense; }
    public void setAccruedSalaryExpense(BigDecimal accruedSalaryExpense) { this.accruedSalaryExpense = accruedSalaryExpense; }
    public BigDecimal getAccruedEmployerContribExpense() { return accruedEmployerContribExpense; }
    public void setAccruedEmployerContribExpense(BigDecimal accruedEmployerContribExpense) { this.accruedEmployerContribExpense = accruedEmployerContribExpense; }
    public BigDecimal getAccruedNetSalaryPayable() { return accruedNetSalaryPayable; }
    public void setAccruedNetSalaryPayable(BigDecimal accruedNetSalaryPayable) { this.accruedNetSalaryPayable = accruedNetSalaryPayable; }
    public BigDecimal getAccruedEmployeeDeductionLiability() { return accruedEmployeeDeductionLiability; }
    public void setAccruedEmployeeDeductionLiability(BigDecimal accruedEmployeeDeductionLiability) { this.accruedEmployeeDeductionLiability = accruedEmployeeDeductionLiability; }
    public BigDecimal getAccruedEmployerContribPayable() { return accruedEmployerContribPayable; }
    public void setAccruedEmployerContribPayable(BigDecimal accruedEmployerContribPayable) { this.accruedEmployerContribPayable = accruedEmployerContribPayable; }
    public BigDecimal getTotalPayments() { return totalPayments; }
    public void setTotalPayments(BigDecimal totalPayments) { this.totalPayments = totalPayments; }
    public BigDecimal getReversedPayments() { return reversedPayments; }
    public void setReversedPayments(BigDecimal reversedPayments) { this.reversedPayments = reversedPayments; }
    public BigDecimal getOutstandingSalaryPayable() { return outstandingSalaryPayable; }
    public void setOutstandingSalaryPayable(BigDecimal outstandingSalaryPayable) { this.outstandingSalaryPayable = outstandingSalaryPayable; }
    public BigDecimal getReconciliationDifference() { return reconciliationDifference; }
    public void setReconciliationDifference(BigDecimal reconciliationDifference) { this.reconciliationDifference = reconciliationDifference; }
    public List<PayrollReconciliationEmployeeRow> getEmployees() { return employees; }
    public void setEmployees(List<PayrollReconciliationEmployeeRow> employees) { this.employees = employees; }
}
