package com.virtualca.dto.inventory.report;

import java.math.BigDecimal;
import java.util.UUID;

public record InventoryAlertItemDto(
        String alertType,
        UUID itemId,
        String itemSku,
        String itemName,
        UUID warehouseId,
        String warehouseCode,
        String warehouseName,
        BigDecimal quantityOnHand,
        BigDecimal reorderLevel,
        BigDecimal orgWideQuantityOnHand,
        String message
) {}
