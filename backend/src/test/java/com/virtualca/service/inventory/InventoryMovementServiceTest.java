package com.virtualca.service.inventory;

import com.virtualca.dto.accounting.JournalEntryRequest;
import com.virtualca.dto.accounting.JournalEntryResponse;
import com.virtualca.dto.inventory.*;
import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.inventory.*;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.inventory.*;
import com.virtualca.service.AuditLogService;
import com.virtualca.service.accounting.AccountingPeriodService;
import com.virtualca.service.accounting.DoubleEntryAccountingEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class InventoryMovementServiceTest {

    private final UUID orgId = UUID.randomUUID();
    private final UUID actorId = UUID.randomUUID();
    private final UUID itemId = UUID.randomUUID();
    private final UUID wh1Id = UUID.randomUUID();
    private final UUID wh2Id = UUID.randomUUID();
    private final UUID pcsId = UUID.randomUUID();
    private final UUID invAccId = UUID.randomUUID();
    private final UUID adjAccId = UUID.randomUUID();

    private InventoryStockMovementRepository movRepo;
    private InventoryStockMovementLineRepository lineRepo;
    private InventoryStockBalanceRepository balRepo;
    private InventoryCostLayerRepository layerRepo;
    private InventoryMovementSequenceRepository seqRepo;
    private InventorySettingsRepository settingsRepo;
    private InventoryItemRepository itemRepo;
    private InventoryWarehouseRepository whRepo;
    private InventoryUnitRepository unitRepo;
    private InventoryUnitConversionRepository convRepo;
    private ChartOfAccountRepository accountRepo;
    private AccountingPeriodService periodService;
    private DoubleEntryAccountingEngine accountingEngine;
    private AuditLogService auditLogService;

    private InventoryMovementService movementService;

    @BeforeEach
    void setUp() {
        movRepo = Mockito.mock(InventoryStockMovementRepository.class);
        lineRepo = Mockito.mock(InventoryStockMovementLineRepository.class);
        balRepo = Mockito.mock(InventoryStockBalanceRepository.class);
        layerRepo = Mockito.mock(InventoryCostLayerRepository.class);
        seqRepo = Mockito.mock(InventoryMovementSequenceRepository.class);
        settingsRepo = Mockito.mock(InventorySettingsRepository.class);
        itemRepo = Mockito.mock(InventoryItemRepository.class);
        whRepo = Mockito.mock(InventoryWarehouseRepository.class);
        unitRepo = Mockito.mock(InventoryUnitRepository.class);
        convRepo = Mockito.mock(InventoryUnitConversionRepository.class);
        accountRepo = Mockito.mock(ChartOfAccountRepository.class);
        periodService = Mockito.mock(AccountingPeriodService.class);
        accountingEngine = Mockito.mock(DoubleEntryAccountingEngine.class);
        auditLogService = Mockito.mock(AuditLogService.class);

        movementService = new InventoryMovementService(
                movRepo, lineRepo, balRepo, layerRepo, seqRepo, settingsRepo,
                itemRepo, whRepo, unitRepo, convRepo,
                new InventoryAccountValidator(accountRepo),
                periodService, accountingEngine, auditLogService);

        InventoryItem item = new InventoryItem();
        item.setId(itemId);
        item.setOrganizationId(orgId);
        item.setSku("SKU-1");
        item.setName("Copper Rod");
        item.setItemType(InventoryItemType.STOCK);
        item.setBaseUnitId(pcsId);
        item.setInventoryAccountId(invAccId);
        item.setActive(true);
        when(itemRepo.findByIdAndOrganizationId(itemId, orgId)).thenReturn(Optional.of(item));

        InventoryWarehouse wh1 = new InventoryWarehouse();
        wh1.setId(wh1Id);
        wh1.setOrganizationId(orgId);
        wh1.setCode("WH-1");
        wh1.setName("Main");
        wh1.setActive(true);
        InventoryWarehouse wh2 = new InventoryWarehouse();
        wh2.setId(wh2Id);
        wh2.setOrganizationId(orgId);
        wh2.setCode("WH-2");
        wh2.setName("Branch");
        wh2.setActive(true);
        when(whRepo.findByIdAndOrganizationId(wh1Id, orgId)).thenReturn(Optional.of(wh1));
        when(whRepo.findByIdAndOrganizationId(wh2Id, orgId)).thenReturn(Optional.of(wh2));

        InventoryUnit pcs = new InventoryUnit();
        pcs.setId(pcsId);
        pcs.setOrganizationId(orgId);
        pcs.setCode("PCS");
        pcs.setActive(true);
        when(unitRepo.findByIdAndOrganizationId(pcsId, orgId)).thenReturn(Optional.of(pcs));

        ChartOfAccount invAcc = new ChartOfAccount();
        invAcc.setId(invAccId);
        invAcc.setOrganizationId(orgId);
        invAcc.setAccountType(AccountType.ASSET);
        invAcc.setActive(true);
        when(accountRepo.findById(invAccId)).thenReturn(Optional.of(invAcc));

        ChartOfAccount adjAcc = new ChartOfAccount();
        adjAcc.setId(adjAccId);
        adjAcc.setOrganizationId(orgId);
        adjAcc.setAccountType(AccountType.EXPENSE);
        adjAcc.setActive(true);
        when(accountRepo.findById(adjAccId)).thenReturn(Optional.of(adjAcc));

        when(seqRepo.findForUpdate(eq(orgId), anyInt()))
                .thenReturn(Optional.of(new InventoryMovementSequence(orgId, 2026, 0L)));
        when(movRepo.save(any())).thenAnswer(inv -> {
            InventoryStockMovement m = inv.getArgument(0);
            if (m.getId() == null) m.setId(UUID.randomUUID());
            return m;
        });
        when(lineRepo.save(any())).thenAnswer(inv -> {
            InventoryStockMovementLine l = inv.getArgument(0);
            if (l.getId() == null) l.setId(UUID.randomUUID());
            return l;
        });
    }

    @Test
    void receipt_recalculatesWeightedAverageWithoutPostingJournal() {
        InventorySettings wac = new InventorySettings();
        wac.setOrganizationId(orgId);
        wac.setCostingMethod(InventoryCostingMethod.WEIGHTED_AVERAGE);
        when(settingsRepo.findByOrganizationId(orgId)).thenReturn(Optional.of(wac));

        InventoryStockBalance bal = new InventoryStockBalance();
        bal.setOrganizationId(orgId);
        bal.setItemId(itemId);
        bal.setWarehouseId(wh1Id);
        bal.setQuantityOnHand(new BigDecimal("10.0000"));
        bal.setTotalValue(new BigDecimal("100.0000"));
        bal.setAverageUnitCost(new BigDecimal("10.0000"));
        when(balRepo.findForUpdate(orgId, itemId, wh1Id)).thenReturn(Optional.of(bal));

        StockReceiptRequest req = new StockReceiptRequest();
        req.setMovementDate(LocalDate.of(2026, 4, 10));
        req.setAutoPost(true);
        StockReceiptRequest.Line line = new StockReceiptRequest.Line();
        line.setItemId(itemId);
        line.setWarehouseId(wh1Id);
        line.setUnitId(pcsId);
        line.setQuantity(new BigDecimal("10"));
        line.setUnitCost(new BigDecimal("20"));
        req.setLines(List.of(line));

        StockMovementResponse res = movementService.createReceipt(orgId, req, actorId, "owner@test.com");
        assertEquals(InventoryMovementStatus.POSTED, res.getStatus());
        assertNull(res.getJournalEntryId());
        assertEquals(0, new BigDecimal("20.0000").compareTo(bal.getQuantityOnHand()));
        assertEquals(0, new BigDecimal("300.0000").compareTo(bal.getTotalValue()));
        assertEquals(0, new BigDecimal("15.0000").compareTo(bal.getAverageUnitCost()));
        verify(balRepo).insertBalanceIfAbsent(any(), eq(orgId), eq(itemId), eq(wh1Id));
        verify(accountingEngine, never()).createJournalEntry(any(), any(), any(), any());
    }

    @Test
    void issueAndTransfer_fifoConsumesMultipleLayersPartiallyAndPreservesTransferLayers() {
        InventorySettings fifo = new InventorySettings();
        fifo.setOrganizationId(orgId);
        fifo.setCostingMethod(InventoryCostingMethod.FIFO);
        when(settingsRepo.findByOrganizationId(orgId)).thenReturn(Optional.of(fifo));

        InventoryStockBalance bal1 = new InventoryStockBalance();
        bal1.setOrganizationId(orgId);
        bal1.setItemId(itemId);
        bal1.setWarehouseId(wh1Id);
        bal1.setQuantityOnHand(new BigDecimal("20.0000"));
        bal1.setTotalValue(new BigDecimal("250.0000"));
        bal1.setAverageUnitCost(new BigDecimal("12.5000"));

        InventoryStockBalance bal2 = new InventoryStockBalance();
        bal2.setOrganizationId(orgId);
        bal2.setItemId(itemId);
        bal2.setWarehouseId(wh2Id);

        when(balRepo.findForUpdate(orgId, itemId, wh1Id)).thenReturn(Optional.of(bal1));
        when(balRepo.findForUpdate(orgId, itemId, wh2Id)).thenReturn(Optional.of(bal2));

        InventoryCostLayer layer1 = new InventoryCostLayer();
        layer1.setId(UUID.randomUUID());
        layer1.setReceivedDate(LocalDate.of(2026, 4, 1));
        layer1.setOriginalQuantity(new BigDecimal("10.0000"));
        layer1.setRemainingQuantity(new BigDecimal("10.0000"));
        layer1.setUnitCost(new BigDecimal("10.0000"));

        InventoryCostLayer layer2 = new InventoryCostLayer();
        layer2.setId(UUID.randomUUID());
        layer2.setReceivedDate(LocalDate.of(2026, 4, 2));
        layer2.setOriginalQuantity(new BigDecimal("10.0000"));
        layer2.setRemainingQuantity(new BigDecimal("10.0000"));
        layer2.setUnitCost(new BigDecimal("15.0000"));

        when(layerRepo.findAvailableLayersForFifoUpdate(orgId, itemId, wh1Id)).thenReturn(List.of(layer1, layer2));

        WarehouseTransferRequest transferReq = new WarehouseTransferRequest();
        transferReq.setSourceWarehouseId(wh1Id);
        transferReq.setTargetWarehouseId(wh2Id);
        transferReq.setMovementDate(LocalDate.of(2026, 4, 5));
        transferReq.setAutoPost(true);
        WarehouseTransferRequest.Line tLine = new WarehouseTransferRequest.Line();
        tLine.setItemId(itemId);
        tLine.setUnitId(pcsId);
        tLine.setQuantity(new BigDecimal("12"));
        transferReq.setLines(List.of(tLine));

        StockMovementResponse res = movementService.createTransfer(orgId, transferReq, actorId, "owner@test.com");
        assertEquals(InventoryMovementStatus.POSTED, res.getStatus());
        assertNull(res.getJournalEntryId());

        // Org-wide total stock = 8 + 12 = 20; org-wide value = 120 + 130 = 250
        assertEquals(0, new BigDecimal("8.0000").compareTo(bal1.getQuantityOnHand()));
        assertEquals(0, new BigDecimal("120.0000").compareTo(bal1.getTotalValue()));
        assertEquals(0, new BigDecimal("12.0000").compareTo(bal2.getQuantityOnHand()));
        assertEquals(0, new BigDecimal("130.0000").compareTo(bal2.getTotalValue()));

        // Verify 2 destination FIFO layers created preserving original unit costs & received dates
        ArgumentCaptor<InventoryCostLayer> layerCaptor = ArgumentCaptor.forClass(InventoryCostLayer.class);
        verify(layerRepo, times(4)).save(layerCaptor.capture());
        List<InventoryCostLayer> destLayers = layerCaptor.getAllValues().stream()
                .filter(l -> wh2Id.equals(l.getWarehouseId()))
                .toList();
        assertEquals(2, destLayers.size());
        assertEquals(0, new BigDecimal("10.0000").compareTo(destLayers.get(0).getUnitCost()));
        assertEquals(LocalDate.of(2026, 4, 1), destLayers.get(0).getReceivedDate());
        assertEquals(0, new BigDecimal("15.0000").compareTo(destLayers.get(1).getUnitCost()));
        assertEquals(LocalDate.of(2026, 4, 2), destLayers.get(1).getReceivedDate());
    }

    @Test
    void negativeStockPolicy_allowsWacWhenEnabledAndRejectsFifoOrDisabled() {
        InventoryStockBalance bal = new InventoryStockBalance();
        bal.setOrganizationId(orgId);
        bal.setItemId(itemId);
        bal.setWarehouseId(wh1Id);
        bal.setQuantityOnHand(new BigDecimal("2.0000"));
        bal.setTotalValue(new BigDecimal("20.0000"));
        bal.setAverageUnitCost(new BigDecimal("10.0000"));
        when(balRepo.findForUpdate(orgId, itemId, wh1Id)).thenReturn(Optional.of(bal));

        StockIssueRequest issueReq = new StockIssueRequest();
        issueReq.setMovementDate(LocalDate.of(2026, 4, 10));
        issueReq.setAutoPost(true);
        StockIssueRequest.Line iLine = new StockIssueRequest.Line();
        iLine.setItemId(itemId);
        iLine.setWarehouseId(wh1Id);
        iLine.setUnitId(pcsId);
        iLine.setQuantity(new BigDecimal("5"));
        issueReq.setLines(List.of(iLine));

        // Disabled -> rejected
        InventorySettings disabled = new InventorySettings();
        disabled.setOrganizationId(orgId);
        disabled.setCostingMethod(InventoryCostingMethod.WEIGHTED_AVERAGE);
        disabled.setAllowNegativeStock(false);
        when(settingsRepo.findByOrganizationId(orgId)).thenReturn(Optional.of(disabled));
        assertThrows(IllegalStateException.class,
                () -> movementService.createIssue(orgId, issueReq, actorId, "owner@test.com"));

        // Enabled + FIFO without layers -> rejected (never fabricate FIFO layers)
        disabled.setAllowNegativeStock(true);
        disabled.setCostingMethod(InventoryCostingMethod.FIFO);
        when(layerRepo.findAvailableLayersForFifoUpdate(orgId, itemId, wh1Id)).thenReturn(Collections.emptyList());
        assertThrows(IllegalStateException.class,
                () -> movementService.createIssue(orgId, issueReq, actorId, "owner@test.com"));

        // Enabled + WEIGHTED_AVERAGE -> permitted at stored averageUnitCost
        disabled.setCostingMethod(InventoryCostingMethod.WEIGHTED_AVERAGE);
        StockMovementResponse res = movementService.createIssue(orgId, issueReq, actorId, "owner@test.com");
        assertEquals(InventoryMovementStatus.POSTED, res.getStatus());
        assertEquals(0, new BigDecimal("-3.0000").compareTo(bal.getQuantityOnHand()));
        assertEquals(0, new BigDecimal("-30.0000").compareTo(bal.getTotalValue()));
    }

    @Test
    void adjustmentGainAndReversal_createAndReverseBalancedJournalsAndRejectBackdatedOrDuplicateSource() {
        InventorySettings wac = new InventorySettings();
        wac.setOrganizationId(orgId);
        wac.setCostingMethod(InventoryCostingMethod.WEIGHTED_AVERAGE);
        when(settingsRepo.findByOrganizationId(orgId)).thenReturn(Optional.of(wac));

        // Duplicate source idempotency check
        when(movRepo.existsByOrganizationIdAndSourceTypeAndSourceIdAndStatusAndMovementTypeNot(
                orgId, "EXT_PO", itemId, InventoryMovementStatus.POSTED, InventoryMovementType.REVERSAL)).thenReturn(true);
        StockReceiptRequest dupSrc = new StockReceiptRequest();
        dupSrc.setMovementDate(LocalDate.of(2026, 4, 10));
        dupSrc.setSourceType("EXT_PO");
        dupSrc.setSourceId(itemId);
        StockReceiptRequest.Line rLine = new StockReceiptRequest.Line();
        rLine.setItemId(itemId);
        rLine.setWarehouseId(wh1Id);
        rLine.setUnitId(pcsId);
        rLine.setQuantity(BigDecimal.ONE);
        rLine.setUnitCost(BigDecimal.TEN);
        dupSrc.setLines(List.of(rLine));
        assertThrows(IllegalStateException.class,
                () -> movementService.createReceipt(orgId, dupSrc, actorId, "owner@test.com"));

        // Backdated movement check
        InventoryStockBalance bal = new InventoryStockBalance();
        bal.setOrganizationId(orgId);
        bal.setItemId(itemId);
        bal.setWarehouseId(wh1Id);
        when(balRepo.findForUpdate(orgId, itemId, wh1Id)).thenReturn(Optional.of(bal));
        when(movRepo.existsLaterPostedMovement(orgId, itemId, wh1Id, LocalDate.of(2026, 4, 1))).thenReturn(true);

        StockAdjustmentRequest adjReq = new StockAdjustmentRequest();
        adjReq.setAdjustmentType(StockAdjustmentRequest.AdjustmentDirection.GAIN);
        adjReq.setItemId(itemId);
        adjReq.setWarehouseId(wh1Id);
        adjReq.setUnitId(pcsId);
        adjReq.setQuantity(new BigDecimal("4"));
        adjReq.setUnitCost(new BigDecimal("25"));
        adjReq.setAdjustmentAccountId(adjAccId);
        adjReq.setMovementDate(LocalDate.of(2026, 4, 1));
        adjReq.setNotes("Physical count surplus");
        adjReq.setAutoPost(true);
        assertThrows(IllegalStateException.class,
                () -> movementService.createAdjustment(orgId, adjReq, actorId, "owner@test.com"));

        // Valid adjustment gain + reversal
        when(movRepo.existsLaterPostedMovement(orgId, itemId, wh1Id, LocalDate.of(2026, 4, 1))).thenReturn(false);
        UUID jeId = UUID.randomUUID();
        JournalEntryResponse jeRes = new JournalEntryResponse();
        jeRes.setId(jeId);
        when(accountingEngine.createJournalEntry(eq(orgId), any(JournalEntryRequest.class), eq(actorId), any()))
                .thenReturn(jeRes);

        StockMovementResponse posted = movementService.createAdjustment(orgId, adjReq, actorId, "owner@test.com");
        assertEquals(InventoryMovementStatus.POSTED, posted.getStatus());
        assertEquals(jeId, posted.getJournalEntryId());

        InventoryStockMovement postedMov = new InventoryStockMovement();
        postedMov.setId(posted.getId());
        postedMov.setOrganizationId(orgId);
        postedMov.setMovementNumber("MOV-2026-00001");
        postedMov.setMovementType(InventoryMovementType.STOCK_ADJUSTMENT);
        postedMov.setStatus(InventoryMovementStatus.POSTED);
        postedMov.setJournalEntryId(jeId);

        InventoryStockMovementLine postedLine = new InventoryStockMovementLine();
        postedLine.setId(UUID.randomUUID());
        postedLine.setItemId(itemId);
        postedLine.setWarehouseId(wh1Id);
        postedLine.setDirection(InventoryMovementDirection.IN);
        postedLine.setQuantity(new BigDecimal("4.0000"));
        postedLine.setUnitCost(new BigDecimal("25.0000"));
        postedLine.setTotalValue(new BigDecimal("100.0000"));

        when(movRepo.findByIdAndOrganizationIdForUpdate(posted.getId(), orgId)).thenReturn(Optional.of(postedMov));
        when(lineRepo.findByOrganizationIdAndMovementIdOrderByLineNumberAsc(orgId, posted.getId())).thenReturn(List.of(postedLine));

        JournalEntryResponse revJe = new JournalEntryResponse();
        revJe.setId(UUID.randomUUID());
        when(accountingEngine.reverseJournalEntry(eq(orgId), eq(jeId), any(), eq(actorId), any())).thenReturn(revJe);

        StockMovementResponse revRes = movementService.reverseMovement(orgId, posted.getId(), "Recounted", actorId, "owner@test.com");
        assertEquals(InventoryMovementType.REVERSAL, revRes.getMovementType());
        assertEquals(revJe.getId(), revRes.getJournalEntryId());
        assertEquals(0, BigDecimal.ZERO.compareTo(bal.getQuantityOnHand()));
    }
}
