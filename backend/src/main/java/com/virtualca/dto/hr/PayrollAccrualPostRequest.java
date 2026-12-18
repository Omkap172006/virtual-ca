package com.virtualca.dto.hr;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public class PayrollAccrualPostRequest {

    private LocalDate postingDate;

    @NotNull(message = "Net salary payable account is required")
    private UUID netSalaryPayableAccountId;

    private UUID employerContributionExpenseAccountId;

    private UUID employerContributionPayableAccountId;

    @Size(max = 500)
    private String narration;

    public LocalDate getPostingDate() { return postingDate; }
    public void setPostingDate(LocalDate postingDate) { this.postingDate = postingDate; }
    public UUID getNetSalaryPayableAccountId() { return netSalaryPayableAccountId; }
    public void setNetSalaryPayableAccountId(UUID netSalaryPayableAccountId) { this.netSalaryPayableAccountId = netSalaryPayableAccountId; }
    public UUID getEmployerContributionExpenseAccountId() { return employerContributionExpenseAccountId; }
    public void setEmployerContributionExpenseAccountId(UUID employerContributionExpenseAccountId) { this.employerContributionExpenseAccountId = employerContributionExpenseAccountId; }
    public UUID getEmployerContributionPayableAccountId() { return employerContributionPayableAccountId; }
    public void setEmployerContributionPayableAccountId(UUID employerContributionPayableAccountId) { this.employerContributionPayableAccountId = employerContributionPayableAccountId; }
    public String getNarration() { return narration; }
    public void setNarration(String narration) { this.narration = narration; }
}
