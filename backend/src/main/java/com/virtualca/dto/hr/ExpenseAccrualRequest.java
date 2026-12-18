package com.virtualca.dto.hr;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.UUID;

public class ExpenseAccrualRequest {

    @NotNull(message = "Payable GL account is required")
    private UUID payableAccountId;

    private LocalDate postingDate;

    public UUID getPayableAccountId() { return payableAccountId; }
    public void setPayableAccountId(UUID payableAccountId) { this.payableAccountId = payableAccountId; }
    public LocalDate getPostingDate() { return postingDate; }
    public void setPostingDate(LocalDate postingDate) { this.postingDate = postingDate; }
}
