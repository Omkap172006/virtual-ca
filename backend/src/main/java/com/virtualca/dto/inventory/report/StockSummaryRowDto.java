package com.virtualca.dto.inventory.report;

import java.math.BigDecimal;
import java.util.UUID;

public record StockSummaryRowDto(
        UUID itemId,
        String itemSku,
        String itemName,
        String itemType,
        UUID categoryId,
        String categoryName,
        String baseUnitCode,
        UUID warehouseId,
        String warehouseCode,
        String warehouseName,
        BigDecimal quantityOnHand,
        BigDecimal averageUnitCost,
        BigDecimal stockValuation,
        BigDecimal reorderLevel,
        String stockStatus
) {}
