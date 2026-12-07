package com.virtualca.dto.inventory.report;

import com.virtualca.dto.inventory.StockMovementResponse;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record InventoryDashboardResponse(
        BigDecimal totalStockQuantity,
        BigDecimal totalInventoryValuation,
        long activeStockItemCount,
        long lowStockCount,
        long outOfStockCount,
        long negativeStockCount,
        String costingMethod,
        List<WarehouseStockSummaryDto> warehouseSummaries,
        List<StockMovementResponse> recentMovements,
        InventoryAlertsResponse alerts,
        InventoryGlReconciliationDto glReconciliation
) {
    public record WarehouseStockSummaryDto(
            UUID warehouseId,
            String warehouseCode,
            String warehouseName,
            long itemCount,
            BigDecimal totalQuantity,
            BigDecimal totalValuation
    ) {}
}
