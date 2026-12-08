package com.virtualca.service.inventory;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.inventory.StockMovementResponse;
import com.virtualca.dto.inventory.report.*;
import com.virtualca.dto.inventory.report.InventoryDashboardResponse.WarehouseStockSummaryDto;
import com.virtualca.dto.inventory.report.InventoryGlReconciliationDto.AccountBalanceBreakdown;
import com.virtualca.dto.inventory.report.StockLedgerResponse.StockLedgerEntryDto;
import com.virtualca.dto.inventory.report.StockValuationResponse.FifoLayerDetailDto;
import com.virtualca.dto.inventory.report.StockValuationResponse.StockValuationRowDto;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.inventory.*;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.accounting.JournalEntryLineRepository;
import com.virtualca.repository.inventory.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class InventoryReportService {

    private static final BigDecimal RECON_TOLERANCE = new BigDecimal("0.01");

    private final InventoryItemRepository itemRepository;
    private final InventoryCategoryRepository categoryRepository;
    private final InventoryWarehouseRepository warehouseRepository;
    private final InventoryUnitRepository unitRepository;
    private final InventorySettingsRepository settingsRepository;
    private final InventoryStockBalanceRepository balanceRepository;
    private final InventoryCostLayerRepository costLayerRepository;
    private final InventoryStockMovementLineRepository movementLineRepository;
    private final InventoryMovementService movementService;
    private final JournalEntryLineRepository journalEntryLineRepository;
    private final ChartOfAccountRepository accountRepository;

    public InventoryReportService(InventoryItemRepository itemRepository,
                                  InventoryCategoryRepository categoryRepository,
                                  InventoryWarehouseRepository warehouseRepository,
                                  InventoryUnitRepository unitRepository,
                                  InventorySettingsRepository settingsRepository,
                                  InventoryStockBalanceRepository balanceRepository,
                                  InventoryCostLayerRepository costLayerRepository,
                                  InventoryStockMovementLineRepository movementLineRepository,
                                  InventoryMovementService movementService,
                                  JournalEntryLineRepository journalEntryLineRepository,
                                  ChartOfAccountRepository accountRepository) {
        this.itemRepository = itemRepository;
        this.categoryRepository = categoryRepository;
        this.warehouseRepository = warehouseRepository;
        this.unitRepository = unitRepository;
        this.settingsRepository = settingsRepository;
        this.balanceRepository = balanceRepository;
        this.costLayerRepository = costLayerRepository;
        this.movementLineRepository = movementLineRepository;
        this.movementService = movementService;
        this.journalEntryLineRepository = journalEntryLineRepository;
        this.accountRepository = accountRepository;
    }

    @Transactional(readOnly = true)
    public InventoryDashboardResponse getDashboard(UUID organizationId, UUID warehouseId) {
        InventorySettings settings = settingsRepository.findByOrganizationId(organizationId).orElse(null);
        String costingMethod = settings != null ? settings.getCostingMethod().name() : InventoryCostingMethod.WEIGHTED_AVERAGE.name();

        List<Object[]> totalsRows = balanceRepository.sumQuantityAndValue(organizationId, warehouseId);
        BigDecimal totalQty = BigDecimal.ZERO;
        BigDecimal totalVal = BigDecimal.ZERO;
        if (!totalsRows.isEmpty() && totalsRows.get(0) != null) {
            totalQty = toBigDecimal(totalsRows.get(0)[0]);
            totalVal = toBigDecimal(totalsRows.get(0)[1]);
        }

        List<InventoryWarehouse> warehouses = warehouseRepository.findByOrganizationIdOrderByNameAsc(organizationId);
        Map<UUID, InventoryWarehouse> whMap = warehouses.stream()
                .collect(Collectors.toMap(InventoryWarehouse::getId, w -> w, (a, b) -> a));

        List<WarehouseStockSummaryDto> warehouseSummaries = new ArrayList<>();
        for (Object[] row : balanceRepository.sumByWarehouse(organizationId, warehouseId)) {
            UUID whId = (UUID) row[0];
            long itemCount = ((Number) row[1]).longValue();
            BigDecimal q = toBigDecimal(row[2]);
            BigDecimal v = toBigDecimal(row[3]);
            InventoryWarehouse wh = whMap.get(whId);
            warehouseSummaries.add(new WarehouseStockSummaryDto(
                    whId,
                    wh != null ? wh.getCode() : null,
                    wh != null ? wh.getName() : null,
                    itemCount,
                    q,
                    v
            ));
        }

        List<InventoryItem> activeStockItems = itemRepository
                .findByOrganizationIdAndItemTypeAndIsActiveTrueOrderByNameAsc(organizationId, InventoryItemType.STOCK);
        List<InventoryStockBalance> allBalances = balanceRepository.findAllByOrganizationId(organizationId);

        InventoryGlReconciliationDto glRecon = computeGlReconciliation(organizationId, settings, activeStockItems);
        InventoryAlertsResponse alerts = computeAlerts(
                organizationId, warehouseId, settings, warehouses, whMap, activeStockItems, allBalances, glRecon);

        List<StockMovementResponse> recentMovements = movementService
                .searchMovements(organizationId, null, InventoryMovementStatus.POSTED, warehouseId, null, null, null, 0, 10)
                .getContent();

        return new InventoryDashboardResponse(
                totalQty,
                totalVal,
                activeStockItems.size(),
                alerts.lowStockAlerts().size(),
                alerts.outOfStockAlerts().size(),
                alerts.negativeStockAlerts().size(),
                costingMethod,
                warehouseSummaries,
                recentMovements,
                alerts,
                glRecon
        );
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<StockSummaryRowDto> getStockSummary(UUID organizationId,
                                                                 UUID warehouseId,
                                                                 UUID categoryId,
                                                                 String search,
                                                                 boolean lowStockOnly,
                                                                 boolean outOfStockOnly,
                                                                 boolean negativeOnly,
                                                                 int page,
                                                                 int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));

        List<InventoryItem> items = itemRepository.findByOrganizationIdOrderByNameAsc(organizationId);
        Map<UUID, InventoryCategory> catMap = categoryRepository.findByOrganizationIdOrderByNameAsc(organizationId)
                .stream().collect(Collectors.toMap(InventoryCategory::getId, c -> c, (a, b) -> a));
        Map<UUID, InventoryUnit> unitMap = unitRepository.findByOrganizationIdOrderByCodeAsc(organizationId)
                .stream().collect(Collectors.toMap(InventoryUnit::getId, u -> u, (a, b) -> a));
        Map<UUID, InventoryWarehouse> whMap = warehouseRepository.findByOrganizationIdOrderByNameAsc(organizationId)
                .stream().collect(Collectors.toMap(InventoryWarehouse::getId, w -> w, (a, b) -> a));

        List<InventoryStockBalance> balances = balanceRepository.findAllByOrganizationId(organizationId);
        Map<UUID, List<InventoryStockBalance>> balancesByItem = balances.stream()
                .collect(Collectors.groupingBy(InventoryStockBalance::getItemId));

        String q = search != null && !search.isBlank() ? search.trim().toLowerCase(Locale.ROOT) : null;
        InventoryWarehouse selectedWh = warehouseId != null ? whMap.get(warehouseId) : null;

        List<StockSummaryRowDto> filtered = new ArrayList<>();
        for (InventoryItem item : items) {
            if (!item.isActive() || item.getItemType() != InventoryItemType.STOCK) {
                continue;
            }
            if (categoryId != null && !categoryId.equals(item.getCategoryId())) {
                continue;
            }
            if (q != null) {
                String name = item.getName() != null ? item.getName().toLowerCase(Locale.ROOT) : "";
                String sku = item.getSku() != null ? item.getSku().toLowerCase(Locale.ROOT) : "";
                if (!name.contains(q) && !sku.contains(q)) {
                    continue;
                }
            }

            List<InventoryStockBalance> itemBals = balancesByItem.getOrDefault(item.getId(), List.of());
            BigDecimal qty = BigDecimal.ZERO;
            BigDecimal val = BigDecimal.ZERO;
            if (warehouseId != null) {
                for (InventoryStockBalance b : itemBals) {
                    if (warehouseId.equals(b.getWarehouseId())) {
                        qty = qty.add(nz(b.getQuantityOnHand()));
                        val = val.add(nz(b.getTotalValue()));
                    }
                }
            } else {
                for (InventoryStockBalance b : itemBals) {
                    qty = qty.add(nz(b.getQuantityOnHand()));
                    val = val.add(nz(b.getTotalValue()));
                }
            }

            BigDecimal avgCost = qty.compareTo(BigDecimal.ZERO) > 0
                    ? val.divide(qty, 4, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            BigDecimal reorder = nz(item.getReorderLevel());
            String status = classifyStockStatus(qty, reorder);

            if (lowStockOnly && !"LOW".equals(status)) continue;
            if (outOfStockOnly && !"OUT".equals(status)) continue;
            if (negativeOnly && !"NEGATIVE".equals(status)) continue;

            InventoryCategory cat = item.getCategoryId() != null ? catMap.get(item.getCategoryId()) : null;
            InventoryUnit unit = unitMap.get(item.getBaseUnitId());

            filtered.add(new StockSummaryRowDto(
                    item.getId(),
                    item.getSku(),
                    item.getName(),
                    item.getItemType().name(),
                    item.getCategoryId(),
                    cat != null ? cat.getName() : null,
                    unit != null ? unit.getCode() : null,
                    warehouseId,
                    selectedWh != null ? selectedWh.getCode() : null,
                    selectedWh != null ? selectedWh.getName() : null,
                    qty.setScale(4, RoundingMode.HALF_UP),
                    avgCost,
                    val.setScale(4, RoundingMode.HALF_UP),
                    reorder.setScale(4, RoundingMode.HALF_UP),
                    status
            ));
        }

        return paginateList(filtered, safePage, safeSize);
    }

    @Transactional(readOnly = true)
    public StockLedgerResponse getStockLedger(UUID organizationId,
                                              UUID itemId,
                                              UUID warehouseId,
                                              LocalDate fromDate,
                                              LocalDate toDate,
                                              int page,
                                              int size) {
        if (itemId == null) {
            throw new IllegalArgumentException("itemId is required for Stock Ledger");
        }
        InventoryItem item = itemRepository.findByIdAndOrganizationId(itemId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory item not found"));
        InventoryUnit unit = unitRepository.findByIdAndOrganizationId(item.getBaseUnitId(), organizationId).orElse(null);
        Map<UUID, InventoryWarehouse> whMap = warehouseRepository.findByOrganizationIdOrderByNameAsc(organizationId)
                .stream().collect(Collectors.toMap(InventoryWarehouse::getId, w -> w, (a, b) -> a));

        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));

        BigDecimal openingQty = BigDecimal.ZERO;
        BigDecimal openingVal = BigDecimal.ZERO;
        if (fromDate != null) {
            for (Object[] row : movementLineRepository.sumOpeningLedgerForItem(organizationId, itemId, warehouseId, fromDate)) {
                InventoryMovementDirection dir = (InventoryMovementDirection) row[0];
                BigDecimal q = toBigDecimal(row[1]);
                BigDecimal v = toBigDecimal(row[2]);
                if (dir == InventoryMovementDirection.IN) {
                    openingQty = openingQty.add(q);
                    openingVal = openingVal.add(v);
                } else {
                    openingQty = openingQty.subtract(q);
                    openingVal = openingVal.subtract(v);
                }
            }
        }

        BigDecimal runningQty = openingQty;
        BigDecimal runningVal = openingVal;
        if (safePage > 0) {
            Page<Object[]> prior = movementLineRepository.findPostedLedgerLines(
                    organizationId, itemId, warehouseId, fromDate, toDate, PageRequest.of(0, safePage * safeSize));
            for (Object[] pair : prior.getContent()) {
                InventoryStockMovementLine l = (InventoryStockMovementLine) pair[0];
                if (l.getDirection() == InventoryMovementDirection.IN) {
                    runningQty = runningQty.add(nz(l.getQuantity()));
                    runningVal = runningVal.add(nz(l.getTotalValue()));
                } else {
                    runningQty = runningQty.subtract(nz(l.getQuantity()));
                    runningVal = runningVal.subtract(nz(l.getTotalValue()));
                }
            }
        }

        Page<Object[]> resultPage = movementLineRepository.findPostedLedgerLines(
                organizationId, itemId, warehouseId, fromDate, toDate, PageRequest.of(safePage, safeSize));
        List<StockLedgerEntryDto> entries = new ArrayList<>();
        for (Object[] pair : resultPage.getContent()) {
            InventoryStockMovementLine l = (InventoryStockMovementLine) pair[0];
            InventoryStockMovement m = (InventoryStockMovement) pair[1];
            boolean isIn = l.getDirection() == InventoryMovementDirection.IN;
            BigDecimal inQty = isIn ? nz(l.getQuantity()) : BigDecimal.ZERO;
            BigDecimal outQty = isIn ? BigDecimal.ZERO : nz(l.getQuantity());
            if (isIn) {
                runningQty = runningQty.add(nz(l.getQuantity()));
                runningVal = runningVal.add(nz(l.getTotalValue()));
            } else {
                runningQty = runningQty.subtract(nz(l.getQuantity()));
                runningVal = runningVal.subtract(nz(l.getTotalValue()));
            }
            InventoryWarehouse wh = whMap.get(l.getWarehouseId());
            entries.add(new StockLedgerEntryDto(
                    m.getId(),
                    l.getId(),
                    m.getMovementDate(),
                    m.getMovementNumber(),
                    m.getMovementType().name(),
                    m.getStatus().name(),
                    l.getWarehouseId(),
                    wh != null ? wh.getCode() : null,
                    inQty.setScale(4, RoundingMode.HALF_UP),
                    outQty.setScale(4, RoundingMode.HALF_UP),
                    nz(l.getUnitCost()).setScale(4, RoundingMode.HALF_UP),
                    nz(l.getTotalValue()).setScale(4, RoundingMode.HALF_UP),
                    runningQty.setScale(4, RoundingMode.HALF_UP),
                    runningVal.setScale(4, RoundingMode.HALF_UP),
                    m.getNotes()
            ));
        }

        return new StockLedgerResponse(
                item.getId(),
                item.getSku(),
                item.getName(),
                unit != null ? unit.getCode() : null,
                warehouseId,
                openingQty.setScale(4, RoundingMode.HALF_UP),
                openingVal.setScale(4, RoundingMode.HALF_UP),
                new PaginatedResponse<>(
                        entries, resultPage.getNumber(), resultPage.getSize(),
                        resultPage.getTotalElements(), resultPage.getTotalPages(), resultPage.isLast())
        );
    }

    @Transactional(readOnly = true)
    public StockValuationResponse getStockValuation(UUID organizationId,
                                                    UUID warehouseId,
                                                    UUID itemId,
                                                    int page,
                                                    int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));

        InventorySettings settings = settingsRepository.findByOrganizationId(organizationId).orElse(null);
        InventoryCostingMethod method = settings != null ? settings.getCostingMethod() : InventoryCostingMethod.WEIGHTED_AVERAGE;

        List<Object[]> totalsRows = itemId != null
                ? balanceRepository.sumQuantityAndValueFiltered(organizationId, warehouseId, itemId)
                : balanceRepository.sumQuantityAndValue(organizationId, warehouseId);
        BigDecimal totalValuation = (!totalsRows.isEmpty() && totalsRows.get(0) != null)
                ? toBigDecimal(totalsRows.get(0)[1])
                : BigDecimal.ZERO;

        Page<InventoryStockBalance> balancePage = balanceRepository.searchBalances(
                organizationId, warehouseId, itemId, PageRequest.of(safePage, safeSize));

        List<UUID> pageItemIds = balancePage.getContent().stream().map(InventoryStockBalance::getItemId).distinct().toList();
        Map<UUID, InventoryItem> itemMap = new HashMap<>();
        if (!pageItemIds.isEmpty()) {
            for (InventoryItem it : itemRepository.findAllById(pageItemIds)) {
                if (organizationId.equals(it.getOrganizationId())) itemMap.put(it.getId(), it);
            }
        }
        Map<UUID, InventoryWarehouse> whMap = warehouseRepository.findByOrganizationIdOrderByNameAsc(organizationId)
                .stream().collect(Collectors.toMap(InventoryWarehouse::getId, w -> w, (a, b) -> a));
        Map<UUID, InventoryUnit> unitMap = unitRepository.findByOrganizationIdOrderByCodeAsc(organizationId)
                .stream().collect(Collectors.toMap(InventoryUnit::getId, u -> u, (a, b) -> a));

        Map<String, List<InventoryCostLayer>> layersByKey = new HashMap<>();
        if (method == InventoryCostingMethod.FIFO) {
            for (InventoryCostLayer layer : costLayerRepository.findRemainingLayersForValuation(organizationId, warehouseId, itemId)) {
                layersByKey.computeIfAbsent(layer.getItemId() + ":" + layer.getWarehouseId(), k -> new ArrayList<>()).add(layer);
            }
        }

        List<StockValuationRowDto> rows = new ArrayList<>();
        for (InventoryStockBalance bal : balancePage.getContent()) {
            InventoryItem item = itemMap.get(bal.getItemId());
            InventoryWarehouse wh = whMap.get(bal.getWarehouseId());
            InventoryUnit unit = item != null ? unitMap.get(item.getBaseUnitId()) : null;

            List<FifoLayerDetailDto> layerDtos = List.of();
            BigDecimal fifoSum = null;
            BigDecimal discrepancy = null;
            if (method == InventoryCostingMethod.FIFO) {
                List<InventoryCostLayer> layers = layersByKey.getOrDefault(bal.getItemId() + ":" + bal.getWarehouseId(), List.of());
                layerDtos = layers.stream()
                        .map(l -> new FifoLayerDetailDto(
                                l.getId(),
                                l.getReceivedDate(),
                                l.getOriginalQuantity(),
                                l.getRemainingQuantity(),
                                l.getUnitCost(),
                                l.getTotalValue()))
                        .toList();
                fifoSum = layers.stream().map(l -> nz(l.getTotalValue())).reduce(BigDecimal.ZERO, BigDecimal::add);
                discrepancy = nz(bal.getTotalValue()).subtract(fifoSum).setScale(4, RoundingMode.HALF_UP);
            }

            rows.add(new StockValuationRowDto(
                    bal.getItemId(),
                    item != null ? item.getSku() : null,
                    item != null ? item.getName() : null,
                    bal.getWarehouseId(),
                    wh != null ? wh.getCode() : null,
                    wh != null ? wh.getName() : null,
                    unit != null ? unit.getCode() : null,
                    nz(bal.getQuantityOnHand()),
                    nz(bal.getAverageUnitCost()),
                    nz(bal.getTotalValue()),
                    fifoSum,
                    discrepancy,
                    layerDtos
            ));
        }

        List<InventoryItem> activeStockItems = itemRepository
                .findByOrganizationIdAndItemTypeAndIsActiveTrueOrderByNameAsc(organizationId, InventoryItemType.STOCK);
        InventoryGlReconciliationDto glRecon = computeGlReconciliation(organizationId, settings, activeStockItems);

        return new StockValuationResponse(
                "Current live inventory valuation; historical as-of-date valuation is not persisted.",
                method.name(),
                totalValuation.setScale(4, RoundingMode.HALF_UP),
                glRecon,
                new PaginatedResponse<>(
                        rows, balancePage.getNumber(), balancePage.getSize(),
                        balancePage.getTotalElements(), balancePage.getTotalPages(), balancePage.isLast())
        );
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<PurchaseSalesItemSummaryDto> getPurchaseSalesSummary(UUID organizationId,
                                                                                 LocalDate fromDate,
                                                                                 LocalDate toDate,
                                                                                 UUID itemId,
                                                                                 UUID warehouseId,
                                                                                 int page,
                                                                                 int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));

        List<Object[]> raw = movementLineRepository.aggregatePurchaseSalesSummary(
                organizationId, itemId, warehouseId, fromDate, toDate);
        Map<UUID, SummaryAcc> accByItem = new LinkedHashMap<>();
        for (Object[] row : raw) {
            UUID iid = (UUID) row[0];
            InventoryMovementType type = (InventoryMovementType) row[1];
            InventoryMovementDirection dir = (InventoryMovementDirection) row[2];
            BigDecimal q = toBigDecimal(row[3]);
            BigDecimal v = toBigDecimal(row[4]);

            SummaryAcc acc = accByItem.computeIfAbsent(iid, k -> new SummaryAcc());
            boolean isIn = dir == InventoryMovementDirection.IN;
            acc.netQty = isIn ? acc.netQty.add(q) : acc.netQty.subtract(q);
            acc.netVal = isIn ? acc.netVal.add(v) : acc.netVal.subtract(v);

            switch (type) {
                case PURCHASE_RECEIPT -> { acc.prQty = acc.prQty.add(q); acc.prVal = acc.prVal.add(v); }
                case PURCHASE_RETURN -> { acc.prRetQty = acc.prRetQty.add(q); acc.prRetVal = acc.prRetVal.add(v); }
                case SALES_ISSUE -> { acc.siQty = acc.siQty.add(q); acc.siVal = acc.siVal.add(v); }
                case SALES_RETURN -> { acc.srQty = acc.srQty.add(q); acc.srVal = acc.srVal.add(v); }
                case STOCK_ADJUSTMENT -> {
                    acc.adjQty = isIn ? acc.adjQty.add(q) : acc.adjQty.subtract(q);
                    acc.adjVal = isIn ? acc.adjVal.add(v) : acc.adjVal.subtract(v);
                }
                case WAREHOUSE_TRANSFER -> {
                    if (isIn) acc.trInQty = acc.trInQty.add(q);
                    else acc.trOutQty = acc.trOutQty.add(q);
                }
                default -> { /* OPENING_STOCK / REVERSAL already reflected in netQty & netVal */ }
            }
        }

        List<UUID> itemIds = new ArrayList<>(accByItem.keySet());
        Map<UUID, InventoryItem> itemMap = new HashMap<>();
        if (!itemIds.isEmpty()) {
            for (InventoryItem it : itemRepository.findAllById(itemIds)) {
                if (organizationId.equals(it.getOrganizationId())) itemMap.put(it.getId(), it);
            }
        }
        Map<UUID, InventoryUnit> unitMap = unitRepository.findByOrganizationIdOrderByCodeAsc(organizationId)
                .stream().collect(Collectors.toMap(InventoryUnit::getId, u -> u, (a, b) -> a));

        List<PurchaseSalesItemSummaryDto> rows = new ArrayList<>();
        for (Map.Entry<UUID, SummaryAcc> entry : accByItem.entrySet()) {
            InventoryItem it = itemMap.get(entry.getKey());
            InventoryUnit unit = it != null ? unitMap.get(it.getBaseUnitId()) : null;
            SummaryAcc a = entry.getValue();
            rows.add(new PurchaseSalesItemSummaryDto(
                    entry.getKey(),
                    it != null ? it.getSku() : null,
                    it != null ? it.getName() : null,
                    unit != null ? unit.getCode() : null,
                    a.prQty.setScale(4, RoundingMode.HALF_UP),
                    a.prVal.setScale(4, RoundingMode.HALF_UP),
                    a.prRetQty.setScale(4, RoundingMode.HALF_UP),
                    a.prRetVal.setScale(4, RoundingMode.HALF_UP),
                    a.siQty.setScale(4, RoundingMode.HALF_UP),
                    a.siVal.setScale(4, RoundingMode.HALF_UP),
                    a.srQty.setScale(4, RoundingMode.HALF_UP),
                    a.srVal.setScale(4, RoundingMode.HALF_UP),
                    a.adjQty.setScale(4, RoundingMode.HALF_UP),
                    a.adjVal.setScale(4, RoundingMode.HALF_UP),
                    a.trInQty.setScale(4, RoundingMode.HALF_UP),
                    a.trOutQty.setScale(4, RoundingMode.HALF_UP),
                    a.netQty.setScale(4, RoundingMode.HALF_UP),
                    a.netVal.setScale(4, RoundingMode.HALF_UP),
                    "Based on POSTED/REVERSED stock movements & REVERSAL offsets (sales values reflect inventory issue cost/COGS, not invoice selling price)."
            ));
        }

        rows.sort(Comparator.comparing(r -> r.itemName() != null ? r.itemName() : ""));
        return paginateList(rows, safePage, safeSize);
    }

    private InventoryAlertsResponse computeAlerts(UUID organizationId,
                                                  UUID warehouseId,
                                                  InventorySettings settings,
                                                  List<InventoryWarehouse> warehouses,
                                                  Map<UUID, InventoryWarehouse> whMap,
                                                  List<InventoryItem> activeStockItems,
                                                  List<InventoryStockBalance> allBalances,
                                                  InventoryGlReconciliationDto glRecon) {
        Map<UUID, BigDecimal> orgQtyByItem = new HashMap<>();
        Map<UUID, BigDecimal> whQtyByItem = new HashMap<>();
        for (InventoryStockBalance b : allBalances) {
            BigDecimal q = nz(b.getQuantityOnHand());
            orgQtyByItem.merge(b.getItemId(), q, BigDecimal::add);
            if (warehouseId != null && warehouseId.equals(b.getWarehouseId())) {
                whQtyByItem.merge(b.getItemId(), q, BigDecimal::add);
            }
        }

        InventoryWarehouse scopedWh = warehouseId != null ? whMap.get(warehouseId) : null;
        List<InventoryAlertItemDto> lowStock = new ArrayList<>();
        List<InventoryAlertItemDto> outOfStock = new ArrayList<>();
        List<InventoryAlertItemDto> negativeStock = new ArrayList<>();
        List<InventoryAlertItemDto> configWarnings = new ArrayList<>();

        for (InventoryItem item : activeStockItems) {
            BigDecimal orgQty = orgQtyByItem.getOrDefault(item.getId(), BigDecimal.ZERO);
            BigDecimal effectiveQty = warehouseId != null
                    ? whQtyByItem.getOrDefault(item.getId(), BigDecimal.ZERO)
                    : orgQty;
            BigDecimal reorder = nz(item.getReorderLevel());

            if (effectiveQty.compareTo(BigDecimal.ZERO) == 0) {
                outOfStock.add(new InventoryAlertItemDto(
                        "OUT_OF_STOCK", item.getId(), item.getSku(), item.getName(),
                        warehouseId, scopedWh != null ? scopedWh.getCode() : null, scopedWh != null ? scopedWh.getName() : null,
                        effectiveQty, reorder, orgQty,
                        "Item is out of stock" + (scopedWh != null ? " in " + scopedWh.getCode() : "")));
            } else if (reorder.compareTo(BigDecimal.ZERO) > 0
                    && effectiveQty.compareTo(BigDecimal.ZERO) > 0
                    && effectiveQty.compareTo(reorder) <= 0) {
                lowStock.add(new InventoryAlertItemDto(
                        "LOW_STOCK", item.getId(), item.getSku(), item.getName(),
                        warehouseId, scopedWh != null ? scopedWh.getCode() : null, scopedWh != null ? scopedWh.getName() : null,
                        effectiveQty, reorder, orgQty,
                        "Stock quantity (" + effectiveQty + ") is at or below reorder level (" + reorder + ")"));
            }

            boolean missingInvAcct = item.getInventoryAccountId() == null
                    && (settings == null || settings.getDefaultInventoryAccountId() == null);
            boolean missingCogsAcct = item.getCogsAccountId() == null
                    && (settings == null || settings.getDefaultCogsAccountId() == null);
            if (missingInvAcct || missingCogsAcct) {
                configWarnings.add(new InventoryAlertItemDto(
                        "MISSING_ITEM_ACCOUNT", item.getId(), item.getSku(), item.getName(),
                        null, null, null, effectiveQty, reorder, orgQty,
                        "Active STOCK item is missing required "
                                + (missingInvAcct ? "Inventory Asset" : "COGS") + " account mapping"));
            }
        }

        Map<UUID, InventoryItem> itemMap = activeStockItems.stream()
                .collect(Collectors.toMap(InventoryItem::getId, i -> i, (a, b) -> a));
        for (InventoryStockBalance b : allBalances) {
            if (warehouseId != null && !warehouseId.equals(b.getWarehouseId())) continue;
            if (nz(b.getQuantityOnHand()).compareTo(BigDecimal.ZERO) < 0) {
                InventoryItem it = itemMap.get(b.getItemId());
                InventoryWarehouse wh = whMap.get(b.getWarehouseId());
                negativeStock.add(new InventoryAlertItemDto(
                        "NEGATIVE_STOCK", b.getItemId(), it != null ? it.getSku() : null, it != null ? it.getName() : null,
                        b.getWarehouseId(), wh != null ? wh.getCode() : null, wh != null ? wh.getName() : null,
                        b.getQuantityOnHand(), it != null ? it.getReorderLevel() : BigDecimal.ZERO,
                        orgQtyByItem.getOrDefault(b.getItemId(), BigDecimal.ZERO),
                        "Negative stock balance detected"));
            }
        }

        boolean hasActiveDefaultWh = warehouses.stream().anyMatch(w -> w.isActive() && w.isDefault());
        if (!hasActiveDefaultWh) {
            configWarnings.add(new InventoryAlertItemDto(
                    "MISSING_DEFAULT_WAREHOUSE", null, null, null,
                    null, null, null, null, null, null,
                    "No active default warehouse is configured for this organization"));
        }

        if ("DISCREPANCY".equals(glRecon.status())) {
            configWarnings.add(new InventoryAlertItemDto(
                    "GL_VALUATION_DISCREPANCY", null, null, null,
                    null, null, null, glRecon.subledgerValuation(), null, glRecon.glInventoryAssetBalance(),
                    "Inventory subledger valuation (" + glRecon.subledgerValuation()
                            + ") differs from GL Inventory Asset balance (" + glRecon.glInventoryAssetBalance() + ")"));
        }

        return new InventoryAlertsResponse(warehouseId != null, lowStock, outOfStock, negativeStock, configWarnings);
    }

    private InventoryGlReconciliationDto computeGlReconciliation(UUID organizationId,
                                                                 InventorySettings settings,
                                                                 List<InventoryItem> activeStockItems) {
        List<Object[]> orgTotals = balanceRepository.sumQuantityAndValue(organizationId, null);
        BigDecimal subledgerTotal = (!orgTotals.isEmpty() && orgTotals.get(0) != null)
                ? toBigDecimal(orgTotals.get(0)[1]).setScale(4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        Set<UUID> accountIds = new LinkedHashSet<>();
        if (settings != null && settings.getDefaultInventoryAccountId() != null) {
            accountIds.add(settings.getDefaultInventoryAccountId());
        }
        for (InventoryItem item : activeStockItems) {
            if (item.getInventoryAccountId() != null) {
                accountIds.add(item.getInventoryAccountId());
            }
        }

        Map<UUID, BigDecimal> glByAcct = new HashMap<>();
        if (!accountIds.isEmpty()) {
            for (Object[] row : journalEntryLineRepository.sumPostedNetBalancesByAccountIds(organizationId, accountIds)) {
                glByAcct.put((UUID) row[0], toBigDecimal(row[1]));
            }
        }

        Map<UUID, ChartOfAccount> acctMap = new HashMap<>();
        if (!accountIds.isEmpty()) {
            for (ChartOfAccount a : accountRepository.findAllById(accountIds)) {
                if (organizationId.equals(a.getOrganizationId())) acctMap.put(a.getId(), a);
            }
        }

        BigDecimal glTotal = BigDecimal.ZERO;
        List<AccountBalanceBreakdown> breakdowns = new ArrayList<>();
        for (UUID accId : accountIds) {
            BigDecimal bal = glByAcct.getOrDefault(accId, BigDecimal.ZERO).setScale(4, RoundingMode.HALF_UP);
            glTotal = glTotal.add(bal);
            ChartOfAccount acc = acctMap.get(accId);
            breakdowns.add(new AccountBalanceBreakdown(
                    accId,
                    acc != null ? acc.getAccountCode() : null,
                    acc != null ? acc.getAccountName() : null,
                    bal));
        }

        BigDecimal variance = subledgerTotal.subtract(glTotal).setScale(4, RoundingMode.HALF_UP);
        String status = variance.abs().compareTo(RECON_TOLERANCE) <= 0 ? "MATCHED" : "DISCREPANCY";
        return new InventoryGlReconciliationDto(subledgerTotal, glTotal, variance, status, breakdowns);
    }

    private static String classifyStockStatus(BigDecimal qty, BigDecimal reorderLevel) {
        if (qty.compareTo(BigDecimal.ZERO) < 0) return "NEGATIVE";
        if (qty.compareTo(BigDecimal.ZERO) == 0) return "OUT";
        if (reorderLevel.compareTo(BigDecimal.ZERO) > 0 && qty.compareTo(reorderLevel) <= 0) return "LOW";
        return "OK";
    }

    private static <T> PaginatedResponse<T> paginateList(List<T> all, int page, int size) {
        int totalElements = all.size();
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / size);
        int fromIdx = Math.min(page * size, totalElements);
        int toIdx = Math.min(fromIdx + size, totalElements);
        List<T> content = all.subList(fromIdx, toIdx);
        return new PaginatedResponse<>(content, page, size, totalElements, totalPages, page + 1 >= totalPages);
    }

    private static BigDecimal nz(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    private static BigDecimal toBigDecimal(Object o) {
        if (o == null) return BigDecimal.ZERO;
        if (o instanceof BigDecimal bd) return bd;
        if (o instanceof Number n) return BigDecimal.valueOf(n.doubleValue());
        return new BigDecimal(o.toString());
    }

    private static class SummaryAcc {
        BigDecimal prQty = BigDecimal.ZERO, prVal = BigDecimal.ZERO;
        BigDecimal prRetQty = BigDecimal.ZERO, prRetVal = BigDecimal.ZERO;
        BigDecimal siQty = BigDecimal.ZERO, siVal = BigDecimal.ZERO;
        BigDecimal srQty = BigDecimal.ZERO, srVal = BigDecimal.ZERO;
        BigDecimal adjQty = BigDecimal.ZERO, adjVal = BigDecimal.ZERO;
        BigDecimal trInQty = BigDecimal.ZERO, trOutQty = BigDecimal.ZERO;
        BigDecimal netQty = BigDecimal.ZERO, netVal = BigDecimal.ZERO;
    }
}
