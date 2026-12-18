package com.virtualca.dto.hr;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public class PayrollRunCreateRequest {

    @NotNull(message = "Payroll period ID is required")
    private UUID payrollPeriodId;

    public UUID getPayrollPeriodId() { return payrollPeriodId; }
    public void setPayrollPeriodId(UUID payrollPeriodId) { this.payrollPeriodId = payrollPeriodId; }
}
