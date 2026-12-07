package com.virtualca.dto.inventory.report;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record InventoryGlReconciliationDto(
        BigDecimal subledgerValuation,
        BigDecimal glInventoryAssetBalance,
        BigDecimal variance,
        String status,
        List<AccountBalanceBreakdown> accountBreakdowns
) {
    public record AccountBalanceBreakdown(
            UUID accountId,
            String accountCode,
            String accountName,
            BigDecimal glBalance
    ) {}
}
