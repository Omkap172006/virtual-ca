package com.virtualca.dto.inventory.report;

import java.math.BigDecimal;
import java.util.UUID;

public record PurchaseSalesItemSummaryDto(
        UUID itemId,
        String itemSku,
        String itemName,
        String baseUnitCode,
        BigDecimal purchaseReceiptQty,
        BigDecimal purchaseReceiptValue,
        BigDecimal purchaseReturnQty,
        BigDecimal purchaseReturnValue,
        BigDecimal salesIssueQty,
        BigDecimal salesIssueValue,
        BigDecimal salesReturnQty,
        BigDecimal salesReturnValue,
        BigDecimal adjustmentNetQty,
        BigDecimal adjustmentNetValue,
        BigDecimal transferInQty,
        BigDecimal transferOutQty,
        BigDecimal netQuantityMovement,
        BigDecimal netValueMovement,
        String valuationBasisNote
) {}
