package com.virtualca.dto.hr;

import java.math.BigDecimal;
import java.util.UUID;

public class PayrollEmployeePayableResponse {

    private UUID payrollRunId;
    private UUID payrollRunItemId;
    private UUID employeeId;
    private String employeeCode;
    private String employeeName;
    private BigDecimal netPayable;
    private BigDecimal paidAmount;
    private BigDecimal reversedAmount;
    private BigDecimal outstandingPayable;
    private boolean fullyPaid;

    public UUID getPayrollRunId() { return payrollRunId; }
    public void setPayrollRunId(UUID payrollRunId) { this.payrollRunId = payrollRunId; }
    public UUID getPayrollRunItemId() { return payrollRunItemId; }
    public void setPayrollRunItemId(UUID payrollRunItemId) { this.payrollRunItemId = payrollRunItemId; }
    public UUID getEmployeeId() { return employeeId; }
    public void setEmployeeId(UUID employeeId) { this.employeeId = employeeId; }
    public String getEmployeeCode() { return employeeCode; }
    public void setEmployeeCode(String employeeCode) { this.employeeCode = employeeCode; }
    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }
    public BigDecimal getNetPayable() { return netPayable; }
    public void setNetPayable(BigDecimal netPayable) { this.netPayable = netPayable; }
    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }
    public BigDecimal getReversedAmount() { return reversedAmount; }
    public void setReversedAmount(BigDecimal reversedAmount) { this.reversedAmount = reversedAmount; }
    public BigDecimal getOutstandingPayable() { return outstandingPayable; }
    public void setOutstandingPayable(BigDecimal outstandingPayable) { this.outstandingPayable = outstandingPayable; }
    public boolean isFullyPaid() { return fullyPaid; }
    public void setFullyPaid(boolean fullyPaid) { this.fullyPaid = fullyPaid; }
}
