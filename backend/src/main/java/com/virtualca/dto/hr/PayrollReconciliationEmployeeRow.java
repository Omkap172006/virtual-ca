package com.virtualca.dto.hr;

import java.math.BigDecimal;
import java.util.UUID;

public class PayrollReconciliationEmployeeRow {

    private UUID payrollRunItemId;
    private UUID employeeId;
    private String employeeCode;
    private String employeeName;
    private BigDecimal netPayable;
    private BigDecimal effectivePaid;
    private BigDecimal reversedPayments;
    private BigDecimal outstandingPayable;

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
    public BigDecimal getEffectivePaid() { return effectivePaid; }
    public void setEffectivePaid(BigDecimal effectivePaid) { this.effectivePaid = effectivePaid; }
    public BigDecimal getReversedPayments() { return reversedPayments; }
    public void setReversedPayments(BigDecimal reversedPayments) { this.reversedPayments = reversedPayments; }
    public BigDecimal getOutstandingPayable() { return outstandingPayable; }
    public void setOutstandingPayable(BigDecimal outstandingPayable) { this.outstandingPayable = outstandingPayable; }
}
