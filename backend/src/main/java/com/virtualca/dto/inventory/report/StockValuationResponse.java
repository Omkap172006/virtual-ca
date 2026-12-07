package com.virtualca.dto.inventory.report;

import com.virtualca.dto.PaginatedResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record StockValuationResponse(
        String reportNotice,
        String costingMethod,
        BigDecimal totalValuation,
        InventoryGlReconciliationDto glReconciliation,
        PaginatedResponse<StockValuationRowDto> items
) {
    public record StockValuationRowDto(
            UUID itemId,
            String itemSku,
            String itemName,
            UUID warehouseId,
            String warehouseCode,
            String warehouseName,
            String baseUnitCode,
            BigDecimal quantityOnHand,
            BigDecimal averageUnitCost,
            BigDecimal balanceTotalValue,
            BigDecimal fifoLayerTotalValue,
            BigDecimal layerDiscrepancy,
            List<FifoLayerDetailDto> layers
    ) {}

    public record FifoLayerDetailDto(
            UUID layerId,
            LocalDate receivedDate,
            BigDecimal originalQuantity,
            BigDecimal remainingQuantity,
            BigDecimal unitCost,
            BigDecimal remainingValue
    ) {}
}
