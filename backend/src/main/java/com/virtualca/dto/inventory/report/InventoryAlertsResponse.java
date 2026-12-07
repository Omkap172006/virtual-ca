package com.virtualca.dto.inventory.report;

import java.util.List;

public record InventoryAlertsResponse(
        boolean warehouseScoped,
        List<InventoryAlertItemDto> lowStockAlerts,
        List<InventoryAlertItemDto> outOfStockAlerts,
        List<InventoryAlertItemDto> negativeStockAlerts,
        List<InventoryAlertItemDto> configurationWarnings
) {}
