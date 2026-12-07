package com.virtualca.dto.inventory.report;

import com.virtualca.dto.PaginatedResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record StockLedgerResponse(
        UUID itemId,
        String itemSku,
        String itemName,
        String baseUnitCode,
        UUID warehouseId,
        BigDecimal openingQuantity,
        BigDecimal openingValue,
        PaginatedResponse<StockLedgerEntryDto> entries
) {
    public record StockLedgerEntryDto(
            UUID movementId,
            UUID movementLineId,
            LocalDate movementDate,
            String movementNumber,
            String movementType,
            String status,
            UUID warehouseId,
            String warehouseCode,
            BigDecimal inwardQuantity,
            BigDecimal outwardQuantity,
            BigDecimal unitCost,
            BigDecimal movementValue,
            BigDecimal runningQuantity,
            BigDecimal runningValue,
            String notes
    ) {}
}
