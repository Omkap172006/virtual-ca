package com.virtualca.service.inventory;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.inventory.report.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.inventory.*;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.accounting.JournalEntryLineRepository;
import com.virtualca.repository.inventory.*;
import com.virtualca.service.accounting.AccountingExportService.ExportFormat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class InventoryReportServiceTest {

    private final UUID orgId = UUID.randomUUID();
    private final UUID wh1Id = UUID.randomUUID();
    private final UUID wh2Id = UUID.randomUUID();
    private final UUID pcsId = UUID.randomUUID();
    private final UUID invAccId = UUID.randomUUID();
    private final UUID cogsAccId = UUID.randomUUID();
    private final UUID itemLowId = UUID.randomUUID();
    private final UUID itemOutId = UUID.randomUUID();
    private final UUID itemNegId = UUID.randomUUID();

    private InventoryItemRepository itemRepo;
    private InventoryCategoryRepository catRepo;
    private InventoryWarehouseRepository whRepo;
    private InventoryUnitRepository unitRepo;
    private InventorySettingsRepository settingsRepo;
    private InventoryStockBalanceRepository balRepo;
    private InventoryCostLayerRepository layerRepo;
    private InventoryStockMovementLineRepository movLineRepo;
    private InventoryMovementService movementService;
    private JournalEntryLineRepository jeLineRepo;
    private ChartOfAccountRepository accountRepo;

    private InventoryReportService reportService;
    private InventoryExportService exportService;

    private InventorySettings settings;
    private InventoryWarehouse wh1;
    private InventoryWarehouse wh2;
    private InventoryItem itemLow;
    private InventoryItem itemOut;
    private InventoryItem itemNeg;

    @BeforeEach
    void setUp() {
        itemRepo = Mockito.mock(InventoryItemRepository.class);
        catRepo = Mockito.mock(InventoryCategoryRepository.class);
        whRepo = Mockito.mock(InventoryWarehouseRepository.class);
        unitRepo = Mockito.mock(InventoryUnitRepository.class);
        settingsRepo = Mockito.mock(InventorySettingsRepository.class);
        balRepo = Mockito.mock(InventoryStockBalanceRepository.class);
        layerRepo = Mockito.mock(InventoryCostLayerRepository.class);
        movLineRepo = Mockito.mock(InventoryStockMovementLineRepository.class);
        movementService = Mockito.mock(InventoryMovementService.class);
        jeLineRepo = Mockito.mock(JournalEntryLineRepository.class);
        accountRepo = Mockito.mock(ChartOfAccountRepository.class);

        reportService = new InventoryReportService(
                itemRepo, catRepo, whRepo, unitRepo, settingsRepo, balRepo,
                layerRepo, movLineRepo, movementService, jeLineRepo, accountRepo);
        exportService = new InventoryExportService(reportService);

        settings = new InventorySettings();
        settings.setOrganizationId(orgId);
        settings.setCostingMethod(InventoryCostingMethod.FIFO);
        settings.setDefaultInventoryAccountId(invAccId);
        settings.setDefaultCogsAccountId(cogsAccId);
        when(settingsRepo.findByOrganizationId(orgId)).thenReturn(Optional.of(settings));

        wh1 = new InventoryWarehouse();
        wh1.setId(wh1Id);
        wh1.setOrganizationId(orgId);
        wh1.setCode("WH-1");
        wh1.setName("Main");
        wh1.setDefault(true);
        wh1.setActive(true);

        wh2 = new InventoryWarehouse();
        wh2.setId(wh2Id);
        wh2.setOrganizationId(orgId);
        wh2.setCode("WH-2");
        wh2.setName("Branch");
        wh2.setDefault(false);
        wh2.setActive(true);
        when(whRepo.findByOrganizationIdOrderByNameAsc(orgId)).thenReturn(List.of(wh1, wh2));

        InventoryUnit pcs = new InventoryUnit();
        pcs.setId(pcsId);
        pcs.setOrganizationId(orgId);
        pcs.setCode("PCS");
        pcs.setActive(true);
        when(unitRepo.findByOrganizationIdOrderByCodeAsc(orgId)).thenReturn(List.of(pcs));
        when(unitRepo.findByIdAndOrganizationId(pcsId, orgId)).thenReturn(Optional.of(pcs));

        itemLow = makeItem(itemLowId, "SKU-LOW", "Copper Wire", new BigDecimal("10.0000"), invAccId);
        itemOut = makeItem(itemOutId, "SKU-OUT", "Brass Nut", new BigDecimal("5.0000"), null);
        itemNeg = makeItem(itemNegId, "SKU-NEG", "Steel Bolt", new BigDecimal("2.0000"), invAccId);
        when(itemRepo.findByOrganizationIdOrderByNameAsc(orgId)).thenReturn(List.of(itemOut, itemLow, itemNeg));
        when(itemRepo.findByOrganizationIdAndItemTypeAndIsActiveTrueOrderByNameAsc(orgId, InventoryItemType.STOCK))
                .thenReturn(List.of(itemOut, itemLow, itemNeg));
        when(itemRepo.findAllById(anyIterable())).thenReturn(List.of(itemOut, itemLow, itemNeg));
        when(itemRepo.findByIdAndOrganizationId(itemLowId, orgId)).thenReturn(Optional.of(itemLow));

        ChartOfAccount invAcc = new ChartOfAccount();
        invAcc.setId(invAccId);
        invAcc.setOrganizationId(orgId);
        invAcc.setAccountCode("1070");
        invAcc.setAccountName("Inventory Asset");
        invAcc.setAccountType(AccountType.ASSET);
        when(accountRepo.findAllById(anyIterable())).thenReturn(List.of(invAcc));

        when(movementService.searchMovements(eq(orgId), isNull(), eq(InventoryMovementStatus.POSTED), any(), isNull(), isNull(), isNull(), eq(0), eq(10)))
                .thenReturn(new PaginatedResponse<>(List.of(), 0, 10, 0, 0, true));
    }

    private InventoryItem makeItem(UUID id, String sku, String name, BigDecimal reorder, UUID invAcct) {
        InventoryItem it = new InventoryItem();
        it.setId(id);
        it.setOrganizationId(orgId);
        it.setSku(sku);
        it.setName(name);
        it.setItemType(InventoryItemType.STOCK);
        it.setBaseUnitId(pcsId);
        it.setReorderLevel(reorder);
        it.setInventoryAccountId(invAcct);
        it.setCogsAccountId(cogsAccId);
        it.setActive(true);
        return it;
    }

    private InventoryStockBalance makeBal(UUID itemId, UUID whId, String qty, String val) {
        InventoryStockBalance b = new InventoryStockBalance();
        b.setId(UUID.randomUUID());
        b.setOrganizationId(orgId);
        b.setItemId(itemId);
        b.setWarehouseId(whId);
        b.setQuantityOnHand(new BigDecimal(qty));
        b.setTotalValue(new BigDecimal(val));
        b.setAverageUnitCost(new BigDecimal(qty).compareTo(BigDecimal.ZERO) > 0
                ? new BigDecimal(val).divide(new BigDecimal(qty), 4, java.math.RoundingMode.HALF_UP)
                : BigDecimal.ZERO);
        return b;
    }

    @Test
    void dashboard_aggregatesAlertsGlReconciliationAndDeduplicatesAccounts() {
        InventoryStockBalance bLow = makeBal(itemLowId, wh1Id, "5.0000", "500.0000");
        InventoryStockBalance bNeg = makeBal(itemNegId, wh1Id, "-2.0000", "-100.0000");
        // itemOut has NO balance row -> must appear in OUT_OF_STOCK
        when(balRepo.findAllByOrganizationId(orgId)).thenReturn(List.of(bLow, bNeg));
        when(balRepo.sumQuantityAndValue(orgId, null)).thenReturn(Collections.singletonList(new Object[]{new BigDecimal("3.0000"), new BigDecimal("400.0000")}));
        when(balRepo.sumByWarehouse(orgId, null)).thenReturn(Collections.singletonList(new Object[]{wh1Id, 2L, new BigDecimal("3.0000"), new BigDecimal("400.0000")}));
        // GL matches subledger 400.0000; invAccId appears on both settings and items -> deduplicated to 1 account!
        when(jeLineRepo.sumPostedNetBalancesByAccountIds(eq(orgId), argThat(col -> col.size() == 1 && col.contains(invAccId))))
                .thenReturn(Collections.singletonList(new Object[]{invAccId, new BigDecimal("400.0000")}));

        InventoryDashboardResponse dash = reportService.getDashboard(orgId, null);

        assertEquals(0, new BigDecimal("3.0000").compareTo(dash.totalStockQuantity()));
        assertEquals(0, new BigDecimal("400.0000").compareTo(dash.totalInventoryValuation()));
        assertEquals(3L, dash.activeStockItemCount());
        assertEquals(1L, dash.lowStockCount());
        assertEquals(1L, dash.outOfStockCount());
        assertEquals(1L, dash.negativeStockCount());
        assertEquals("MATCHED", dash.glReconciliation().status());
        assertEquals(1, dash.glReconciliation().accountBreakdowns().size());
        assertEquals("SKU-OUT", dash.alerts().outOfStockAlerts().get(0).itemSku());
        assertEquals("SKU-LOW", dash.alerts().lowStockAlerts().get(0).itemSku());
        assertEquals("SKU-NEG", dash.alerts().negativeStockAlerts().get(0).itemSku());
        verify(balRepo, never()).save(any());
    }

    @Test
    void dashboard_detectsMissingDefaultWarehouseMissingAccountsAndGlDiscrepancy() {
        wh1.setDefault(false);
        itemOut.setCogsAccountId(null);
        settings.setDefaultInventoryAccountId(null);
        settings.setDefaultCogsAccountId(null);
        when(balRepo.findAllByOrganizationId(orgId)).thenReturn(List.of());
        when(balRepo.sumQuantityAndValue(orgId, null)).thenReturn(Collections.singletonList(new Object[]{BigDecimal.ZERO, new BigDecimal("150.0000")}));
        when(balRepo.sumByWarehouse(orgId, null)).thenReturn(List.of());
        when(jeLineRepo.sumPostedNetBalancesByAccountIds(eq(orgId), any())).thenReturn(List.of());

        InventoryDashboardResponse dash = reportService.getDashboard(orgId, null);
        assertEquals("DISCREPANCY", dash.glReconciliation().status());
        List<String> warningTypes = dash.alerts().configurationWarnings().stream().map(InventoryAlertItemDto::alertType).toList();
        assertTrue(warningTypes.contains("MISSING_DEFAULT_WAREHOUSE"));
        assertTrue(warningTypes.contains("MISSING_ITEM_ACCOUNT"));
        assertTrue(warningTypes.contains("GL_VALUATION_DISCREPANCY"));
    }

    @Test
    void stockSummary_filtersByWarehouseAndStatus() {
        InventoryStockBalance bLowWh1 = makeBal(itemLowId, wh1Id, "5.0000", "500.0000");
        InventoryStockBalance bLowWh2 = makeBal(itemLowId, wh2Id, "20.0000", "2000.0000");
        when(balRepo.findAllByOrganizationId(orgId)).thenReturn(List.of(bLowWh1, bLowWh2));

        // Org-wide: 25 > 10 -> OK, so lowStockOnly=true excludes itemLow
        PaginatedResponse<StockSummaryRowDto> orgLow = reportService.getStockSummary(orgId, null, null, null, true, false, false, 0, 20);
        assertEquals(0, orgLow.getTotalElements());

        // Warehouse wh1-scoped: 5 <= 10 -> LOW
        PaginatedResponse<StockSummaryRowDto> wh1Low = reportService.getStockSummary(orgId, wh1Id, null, null, true, false, false, 0, 20);
        assertEquals(1, wh1Low.getTotalElements());
        assertEquals("LOW", wh1Low.getContent().get(0).stockStatus());
    }

    @Test
    void stockLedger_computesOpeningAndRunningBalanceAcrossPages() {
        when(movLineRepo.sumOpeningLedgerForItem(orgId, itemLowId, wh1Id, LocalDate.of(2026, 4, 5)))
                .thenReturn(Collections.singletonList(new Object[]{InventoryMovementDirection.IN, new BigDecimal("10.0000"), new BigDecimal("1000.0000")}));

        InventoryStockMovement m1 = new InventoryStockMovement();
        m1.setId(UUID.randomUUID());
        m1.setMovementDate(LocalDate.of(2026, 4, 6));
        m1.setMovementNumber("MOV-1");
        m1.setMovementType(InventoryMovementType.SALES_ISSUE);
        m1.setStatus(InventoryMovementStatus.POSTED);
        InventoryStockMovementLine l1 = new InventoryStockMovementLine();
        l1.setId(UUID.randomUUID());
        l1.setWarehouseId(wh1Id);
        l1.setDirection(InventoryMovementDirection.OUT);
        l1.setQuantity(new BigDecimal("4.0000"));
        l1.setUnitCost(new BigDecimal("100.0000"));
        l1.setTotalValue(new BigDecimal("400.0000"));

        InventoryStockMovement m2 = new InventoryStockMovement();
        m2.setId(UUID.randomUUID());
        m2.setMovementDate(LocalDate.of(2026, 4, 7));
        m2.setMovementNumber("MOV-2");
        m2.setMovementType(InventoryMovementType.SALES_RETURN);
        m2.setStatus(InventoryMovementStatus.POSTED);
        InventoryStockMovementLine l2 = new InventoryStockMovementLine();
        l2.setId(UUID.randomUUID());
        l2.setWarehouseId(wh1Id);
        l2.setDirection(InventoryMovementDirection.IN);
        l2.setQuantity(new BigDecimal("1.0000"));
        l2.setUnitCost(new BigDecimal("100.0000"));
        l2.setTotalValue(new BigDecimal("100.0000"));

        when(movLineRepo.findPostedLedgerLines(eq(orgId), eq(itemLowId), eq(wh1Id), any(), any(), eq(PageRequest.of(0, 1))))
                .thenReturn(new PageImpl<>(Collections.singletonList(new Object[]{l1, m1}), PageRequest.of(0, 1), 2));
        when(movLineRepo.findPostedLedgerLines(eq(orgId), eq(itemLowId), eq(wh1Id), any(), any(), eq(PageRequest.of(1, 1))))
                .thenReturn(new PageImpl<>(Collections.singletonList(new Object[]{l2, m2}), PageRequest.of(1, 1), 2));

        // Page 1 (second entry) must start after opening 10 - 4 = 6, then + 1 = 7!
        StockLedgerResponse page1 = reportService.getStockLedger(
                orgId, itemLowId, wh1Id, LocalDate.of(2026, 4, 5), LocalDate.of(2026, 4, 10), 1, 1);
        assertEquals(0, new BigDecimal("10.0000").compareTo(page1.openingQuantity()));
        assertEquals(0, new BigDecimal("7.0000").compareTo(page1.entries().getContent().get(0).runningQuantity()));
        assertEquals(0, new BigDecimal("700.0000").compareTo(page1.entries().getContent().get(0).runningValue()));

        // Cross-org item rejected
        assertThrows(ResourceNotFoundException.class,
                () -> reportService.getStockLedger(UUID.randomUUID(), itemLowId, null, null, null, 0, 20));
    }

    @Test
    void stockValuation_reconcilesFifoLayersAndSupportsWac() {
        InventoryStockBalance bal = makeBal(itemLowId, wh1Id, "5.0000", "550.0000");
        when(balRepo.searchBalances(eq(orgId), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(bal)));
        when(balRepo.sumQuantityAndValue(orgId, null))
                .thenReturn(Collections.singletonList(new Object[]{new BigDecimal("5.0000"), new BigDecimal("550.0000")}));

        InventoryCostLayer layer = new InventoryCostLayer();
        layer.setId(UUID.randomUUID());
        layer.setItemId(itemLowId);
        layer.setWarehouseId(wh1Id);
        layer.setReceivedDate(LocalDate.of(2026, 4, 1));
        layer.setOriginalQuantity(new BigDecimal("5.0000"));
        layer.setRemainingQuantity(new BigDecimal("5.0000"));
        layer.setUnitCost(new BigDecimal("100.0000"));
        layer.setTotalValue(new BigDecimal("500.0000")); // 50.0000 discrepancy vs balance 550!
        when(layerRepo.findRemainingLayersForValuation(orgId, null, null)).thenReturn(List.of(layer));
        when(jeLineRepo.sumPostedNetBalancesByAccountIds(eq(orgId), any())).thenReturn(List.of());

        StockValuationResponse fifoRes = reportService.getStockValuation(orgId, null, null, 0, 20);
        assertEquals("FIFO", fifoRes.costingMethod());
        assertEquals(0, new BigDecimal("50.0000").compareTo(fifoRes.items().getContent().get(0).layerDiscrepancy()));

        settings.setCostingMethod(InventoryCostingMethod.WEIGHTED_AVERAGE);
        StockValuationResponse wacRes = reportService.getStockValuation(orgId, null, null, 0, 20);
        assertEquals("WEIGHTED_AVERAGE", wacRes.costingMethod());
        assertTrue(wacRes.items().getContent().get(0).layers().isEmpty());
    }

    @Test
    void stockValuation_filtersTotalValuationByWarehouseAndItemForFifoAndWac() {
        InventoryStockBalance balWh1 = makeBal(itemLowId, wh1Id, "5.0000", "500.0000");
        InventoryStockBalance balWh2 = makeBal(itemLowId, wh2Id, "3.0000", "300.0000");

        when(balRepo.sumQuantityAndValue(orgId, null))
                .thenReturn(Collections.singletonList(new Object[]{new BigDecimal("10.0000"), new BigDecimal("1000.0000")}));
        when(balRepo.sumQuantityAndValue(orgId, wh1Id))
                .thenReturn(Collections.singletonList(new Object[]{new BigDecimal("7.0000"), new BigDecimal("700.0000")}));
        when(balRepo.sumQuantityAndValueFiltered(orgId, null, itemLowId))
                .thenReturn(Collections.singletonList(new Object[]{new BigDecimal("8.0000"), new BigDecimal("800.0000")}));
        when(balRepo.sumQuantityAndValueFiltered(orgId, wh1Id, itemLowId))
                .thenReturn(Collections.singletonList(new Object[]{new BigDecimal("5.0000"), new BigDecimal("500.0000")}));

        when(balRepo.searchBalances(eq(orgId), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(balWh1, balWh2)));
        when(balRepo.searchBalances(eq(orgId), eq(wh1Id), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(balWh1)));
        when(balRepo.searchBalances(eq(orgId), isNull(), eq(itemLowId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(balWh1, balWh2)));
        when(balRepo.searchBalances(eq(orgId), eq(wh1Id), eq(itemLowId), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(balWh1)));
        when(layerRepo.findRemainingLayersForValuation(eq(orgId), any(), any())).thenReturn(List.of());
        when(jeLineRepo.sumPostedNetBalancesByAccountIds(eq(orgId), any())).thenReturn(List.of());

        // FIFO: org-wide, warehouse-filtered, item-filtered, item+warehouse-filtered
        assertEquals(0, new BigDecimal("1000.0000").compareTo(reportService.getStockValuation(orgId, null, null, 0, 20).totalValuation()));
        assertEquals(0, new BigDecimal("700.0000").compareTo(reportService.getStockValuation(orgId, wh1Id, null, 0, 20).totalValuation()));
        assertEquals(0, new BigDecimal("800.0000").compareTo(reportService.getStockValuation(orgId, null, itemLowId, 0, 20).totalValuation()));
        assertEquals(0, new BigDecimal("500.0000").compareTo(reportService.getStockValuation(orgId, wh1Id, itemLowId, 0, 20).totalValuation()));

        // WAC: item-filtered & item+warehouse-filtered
        settings.setCostingMethod(InventoryCostingMethod.WEIGHTED_AVERAGE);
        assertEquals(0, new BigDecimal("800.0000").compareTo(reportService.getStockValuation(orgId, null, itemLowId, 0, 20).totalValuation()));
        assertEquals(0, new BigDecimal("500.0000").compareTo(reportService.getStockValuation(orgId, wh1Id, itemLowId, 0, 20).totalValuation()));
    }

    @Test
    void purchaseSalesSummary_andExportsCsvXlsxPdf_andRowLimitEnforced() {
        when(movLineRepo.aggregatePurchaseSalesSummary(orgId, null, null, null, null))
                .thenReturn(List.of(
                        new Object[]{itemLowId, InventoryMovementType.PURCHASE_RECEIPT, InventoryMovementDirection.IN, new BigDecimal("10"), new BigDecimal("1000")},
                        new Object[]{itemLowId, InventoryMovementType.SALES_ISSUE, InventoryMovementDirection.OUT, new BigDecimal("4"), new BigDecimal("400")}
                ));
        when(balRepo.findAllByOrganizationId(orgId)).thenReturn(List.of(makeBal(itemLowId, wh1Id, "6", "600")));

        PaginatedResponse<PurchaseSalesItemSummaryDto> summary = reportService.getPurchaseSalesSummary(orgId, null, null, null, null, 0, 20);
        assertEquals(1, summary.getTotalElements());
        assertEquals(0, new BigDecimal("6.0000").compareTo(summary.getContent().get(0).netQuantityMovement()));

        byte[] csv = exportService.exportReport(orgId, "stock-summary", ExportFormat.CSV, null, null, null, null, null, null, false, false, false);
        assertTrue(new String(csv, StandardCharsets.UTF_8).contains("SKU-LOW"));
        byte[] xlsx = exportService.exportReport(orgId, "purchase-sales-summary", ExportFormat.XLSX, null, null, null, null, null, null, false, false, false);
        assertTrue(xlsx.length > 0);
        byte[] pdf = exportService.exportReport(orgId, "stock-summary", ExportFormat.PDF, null, null, null, null, null, null, false, false, false);
        assertTrue(new String(pdf, 0, 4, StandardCharsets.US_ASCII).equals("%PDF"));

        // Invalid reportType rejected
        assertThrows(IllegalArgumentException.class,
                () -> exportService.exportReport(orgId, "unknown", ExportFormat.CSV, null, null, null, null, null, null, false, false, false));

        // Export > 10,000 rows rejected
        when(balRepo.searchBalances(eq(orgId), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 100), 10_001));
        assertThrows(IllegalArgumentException.class,
                () -> exportService.exportReport(orgId, "valuation", ExportFormat.CSV, null, null, null, null, null, null, false, false, false));
    }
}
