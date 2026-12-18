package com.virtualca.dto.hr;

import jakarta.validation.constraints.DecimalMin;

import java.math.BigDecimal;

public class EmployeeTaxDeclarationApproveRequest {

    @DecimalMin(value = "0.0", message = "Approved amount cannot be negative")
    private BigDecimal approvedAmount;

    public BigDecimal getApprovedAmount() { return approvedAmount; }
    public void setApprovedAmount(BigDecimal approvedAmount) { this.approvedAmount = approvedAmount; }
}
