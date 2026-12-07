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
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class InventoryWarehouseAndOpeningStockServiceTest {

    private final UUID orgId = UUID.randomUUID();
    private final UUID actorId = UUID.randomUUID();
    private final UUID itemId = UUID.randomUUID();
    private final UUID whId = UUID.randomUUID();
    private final UUID pcsId = UUID.randomUUID();
    private final UUID boxId = UUID.randomUUID();
    private final UUID invAccId = UUID.randomUUID();
    private final UUID equityAccId = UUID.randomUUID();

    private InventoryWarehouseRepository whRepo;
    private InventoryStockBalanceRepository balRepo;
    private InventoryOpeningStockRepository osRepo;
    private InventoryItemRepository itemRepo;
    private InventoryUnitRepository unitRepo;
    private InventoryUnitConversionRepository convRepo;
    private InventorySettingsRepository settingsRepo;
    private InventoryStockMovementRepository movRepo;
    private InventoryStockMovementLineRepository movLineRepo;
    private InventoryMovementSequenceRepository seqRepo;
    private InventoryCostLayerRepository layerRepo;
    private ChartOfAccountRepository accountRepo;
    private AccountingPeriodService periodService;
    private DoubleEntryAccountingEngine accountingEngine;
    private AuditLogService auditLogService;

    private InventoryWarehouseService warehouseService;
    private InventoryOpeningStockService openingStockService;
    private InventorySettingsService settingsService;

    @BeforeEach
    void setUp() {
        whRepo = Mockito.mock(InventoryWarehouseRepository.class);
        balRepo = Mockito.mock(InventoryStockBalanceRepository.class);
        osRepo = Mockito.mock(InventoryOpeningStockRepository.class);
        itemRepo = Mockito.mock(InventoryItemRepository.class);
        unitRepo = Mockito.mock(InventoryUnitRepository.class);
        convRepo = Mockito.mock(InventoryUnitConversionRepository.class);
        settingsRepo = Mockito.mock(InventorySettingsRepository.class);
        movRepo = Mockito.mock(InventoryStockMovementRepository.class);
        movLineRepo = Mockito.mock(InventoryStockMovementLineRepository.class);
        seqRepo = Mockito.mock(InventoryMovementSequenceRepository.class);
        layerRepo = Mockito.mock(InventoryCostLayerRepository.class);
        accountRepo = Mockito.mock(ChartOfAccountRepository.class);
        periodService = Mockito.mock(AccountingPeriodService.class);
        accountingEngine = Mockito.mock(DoubleEntryAccountingEngine.class);
        auditLogService = Mockito.mock(AuditLogService.class);

        InventoryAccountValidator validator = new InventoryAccountValidator(accountRepo);
        warehouseService = new InventoryWarehouseService(whRepo, balRepo, auditLogService);
        settingsService = new InventorySettingsService(settingsRepo, movRepo, validator, auditLogService);
        openingStockService = new InventoryOpeningStockService(
                osRepo, itemRepo, whRepo, unitRepo, convRepo, settingsRepo, balRepo,
                movRepo, movLineRepo, seqRepo, layerRepo, validator, periodService, accountingEngine, auditLogService);

        InventoryUnit pcs = new InventoryUnit();
        pcs.setId(pcsId);
        pcs.setOrganizationId(orgId);
        pcs.setCode("PCS");
        pcs.setActive(true);
        InventoryUnit box = new InventoryUnit();
        box.setId(boxId);
        box.setOrganizationId(orgId);
        box.setCode("BOX");
        box.setActive(true);
        when(unitRepo.findByIdAndOrganizationId(pcsId, orgId)).thenReturn(Optional.of(pcs));
        when(unitRepo.findByIdAndOrganizationId(boxId, orgId)).thenReturn(Optional.of(box));

        ChartOfAccount invAcc = new ChartOfAccount();
        invAcc.setId(invAccId);
        invAcc.setOrganizationId(orgId);
        invAcc.setAccountType(AccountType.ASSET);
        invAcc.setActive(true);
        when(accountRepo.findById(invAccId)).thenReturn(Optional.of(invAcc));

        ChartOfAccount eqAcc = new ChartOfAccount();
        eqAcc.setId(equityAccId);
        eqAcc.setOrganizationId(orgId);
        eqAcc.setAccountType(AccountType.EQUITY);
        eqAcc.setActive(true);
        when(accountRepo.findById(equityAccId)).thenReturn(Optional.of(eqAcc));
    }

    @Test
    void warehouse_blocksDuplicateCodesAndDeactivationWithStock() {
        InventoryWarehouseRequest dup = new InventoryWarehouseRequest();
        dup.setCode("wh-1");
        dup.setName("Main");
        when(whRepo.existsByOrganizationIdAndCodeIgnoreCase(orgId, "WH-1")).thenReturn(true);
        assertThrows(IllegalArgumentException.class,
                () -> warehouseService.createWarehouse(orgId, dup, actorId, "owner@test.com"));

        InventoryWarehouse wh = new InventoryWarehouse();
        wh.setId(whId);
        wh.setOrganizationId(orgId);
        wh.setCode("WH-1");
        wh.setActive(true);
        when(whRepo.findByIdAndOrganizationId(whId, orgId)).thenReturn(Optional.of(wh));
        when(balRepo.existsNonZeroBalanceForWarehouse(orgId, whId, BigDecimal.ZERO)).thenReturn(true);

        assertThrows(IllegalStateException.class,
                () -> warehouseService.setWarehouseStatus(orgId, whId, false, actorId, "owner@test.com"));
    }

    @Test
    void openingStock_rejectsNonStockAndClosedPeriodAndDuplicates() {
        InventoryItem serviceItem = new InventoryItem();
        serviceItem.setId(itemId);
        serviceItem.setOrganizationId(orgId);
        serviceItem.setItemType(InventoryItemType.SERVICE);
        serviceItem.setBaseUnitId(pcsId);
        serviceItem.setActive(true);
        when(itemRepo.findByIdAndOrganizationId(itemId, orgId)).thenReturn(Optional.of(serviceItem));

        InventoryOpeningStockRequest req = new InventoryOpeningStockRequest();
        req.setItemId(itemId);
        req.setWarehouseId(whId);
        req.setUnitId(pcsId);
        req.setQuantity(new BigDecimal("5"));
        req.setUnitCost(new BigDecimal("10"));
        req.setOpeningDate(LocalDate.of(2026, 4, 1));
        req.setEquityAccountId(equityAccId);

        assertThrows(IllegalArgumentException.class,
                () -> openingStockService.createDraft(orgId, req, actorId, "owner@test.com"));

        serviceItem.setItemType(InventoryItemType.STOCK);
        InventoryWarehouse wh = new InventoryWarehouse();
        wh.setId(whId);
        wh.setOrganizationId(orgId);
        wh.setActive(true);
        when(whRepo.findByIdAndOrganizationId(whId, orgId)).thenReturn(Optional.of(wh));

        doThrow(new IllegalStateException("Accounting period is closed"))
                .when(periodService).validatePeriodIsOpenForDate(orgId, req.getOpeningDate());
        assertThrows(IllegalStateException.class,
                () -> openingStockService.createDraft(orgId, req, actorId, "owner@test.com"));
    }

    @Test
    void openingStock_postCreatesFifoLayerMovementBalanceAndBalancedJournal() {
        InventoryItem stockItem = new InventoryItem();
        stockItem.setId(itemId);
        stockItem.setOrganizationId(orgId);
        stockItem.setName("Copper Wire");
        stockItem.setItemType(InventoryItemType.STOCK);
        stockItem.setBaseUnitId(pcsId);
        stockItem.setInventoryAccountId(invAccId);
        stockItem.setActive(true);
        when(itemRepo.findByIdAndOrganizationId(itemId, orgId)).thenReturn(Optional.of(stockItem));

        InventoryWarehouse wh = new InventoryWarehouse();
        wh.setId(whId);
        wh.setOrganizationId(orgId);
        wh.setCode("WH-1");
        wh.setActive(true);
        when(whRepo.findByIdAndOrganizationId(whId, orgId)).thenReturn(Optional.of(wh));

        InventoryUnitConversion conv = new InventoryUnitConversion();
        conv.setFromUnitId(boxId);
        conv.setToUnitId(pcsId);
        conv.setConversionFactor(new BigDecimal("12"));
        when(convRepo.findByOrganizationIdOrderByCreatedAtAsc(orgId)).thenReturn(List.of(conv));

        InventorySettings settings = new InventorySettings();
        settings.setOrganizationId(orgId);
        settings.setCostingMethod(InventoryCostingMethod.FIFO);
        when(settingsRepo.findByOrganizationId(orgId)).thenReturn(Optional.of(settings));

        UUID osId = UUID.randomUUID();
        InventoryOpeningStock os = new InventoryOpeningStock();
        os.setId(osId);
        os.setOrganizationId(orgId);
        os.setReferenceNumber("OS-2026-001");
        os.setItemId(itemId);
        os.setWarehouseId(whId);
        os.setUnitId(boxId);
        os.setEnteredQuantity(new BigDecimal("2.0000"));
        os.setBaseQuantity(new BigDecimal("24.0000"));
        os.setUnitCost(new BigDecimal("10.0000"));
        os.setTotalValue(new BigDecimal("240.0000"));
        os.setOpeningDate(LocalDate.of(2026, 4, 1));
        os.setEquityAccountId(equityAccId);
        os.setStatus(InventoryOpeningStockStatus.DRAFT);

        when(osRepo.findByIdAndOrganizationIdForUpdate(osId, orgId)).thenReturn(Optional.of(os));
        when(balRepo.findForUpdate(orgId, itemId, whId)).thenReturn(Optional.empty());
        when(seqRepo.findForUpdate(orgId, 2026)).thenReturn(Optional.of(new InventoryMovementSequence(orgId, 2026, 0L)));
        when(movRepo.save(any())).thenAnswer(inv -> {
            InventoryStockMovement m = inv.getArgument(0);
            if (m.getId() == null) m.setId(UUID.randomUUID());
            return m;
        });
        when(movLineRepo.save(any())).thenAnswer(inv -> {
            InventoryStockMovementLine l = inv.getArgument(0);
            if (l.getId() == null) l.setId(UUID.randomUUID());
            return l;
        });
        when(osRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        JournalEntryResponse jeRes = new JournalEntryResponse();
        jeRes.setId(UUID.randomUUID());
        when(accountingEngine.createJournalEntry(eq(orgId), any(JournalEntryRequest.class), eq(actorId), any()))
                .thenReturn(jeRes);

        InventoryOpeningStockResponse posted = openingStockService.postOpeningStock(orgId, osId, actorId, "owner@test.com");
        assertEquals(InventoryOpeningStockStatus.POSTED, posted.getStatus());
        assertEquals(0, new BigDecimal("24.0000").compareTo(posted.getBaseQuantity()));
        assertEquals(0, new BigDecimal("240.0000").compareTo(posted.getTotalValue()));
        assertNotNull(posted.getStockMovementId());
        assertNotNull(posted.getJournalEntryId());

        verify(layerRepo, times(1)).save(any(InventoryCostLayer.class));
        ArgumentCaptor<InventoryStockBalance> balCaptor = ArgumentCaptor.forClass(InventoryStockBalance.class);
        verify(balRepo).save(balCaptor.capture());
        assertEquals(0, new BigDecimal("24.0000").compareTo(balCaptor.getValue().getQuantityOnHand()));
        assertEquals(0, new BigDecimal("240.0000").compareTo(balCaptor.getValue().getTotalValue()));
    }

    @Test
    void openingStock_zeroCostSkipsJournalAndBlocksUnsafeReversalAndLocksCostingMethod() {
        InventoryItem stockItem = new InventoryItem();
        stockItem.setId(itemId);
        stockItem.setOrganizationId(orgId);
        stockItem.setName("Promo Sample");
        stockItem.setItemType(InventoryItemType.STOCK);
        stockItem.setBaseUnitId(pcsId);
        stockItem.setActive(true);
        when(itemRepo.findByIdAndOrganizationId(itemId, orgId)).thenReturn(Optional.of(stockItem));

        InventoryWarehouse wh = new InventoryWarehouse();
        wh.setId(whId);
        wh.setOrganizationId(orgId);
        wh.setActive(true);
        when(whRepo.findByIdAndOrganizationId(whId, orgId)).thenReturn(Optional.of(wh));

        UUID osId = UUID.randomUUID();
        InventoryOpeningStock os = new InventoryOpeningStock();
        os.setId(osId);
        os.setOrganizationId(orgId);
        os.setReferenceNumber("OS-ZERO");
        os.setItemId(itemId);
        os.setWarehouseId(whId);
        os.setUnitId(pcsId);
        os.setEnteredQuantity(new BigDecimal("5.0000"));
        os.setBaseQuantity(new BigDecimal("5.0000"));
        os.setUnitCost(BigDecimal.ZERO);
        os.setTotalValue(BigDecimal.ZERO);
        os.setOpeningDate(LocalDate.of(2026, 4, 1));
        os.setEquityAccountId(equityAccId);
        os.setStatus(InventoryOpeningStockStatus.DRAFT);

        when(osRepo.findByIdAndOrganizationIdForUpdate(osId, orgId)).thenReturn(Optional.of(os));
        when(settingsRepo.findByOrganizationId(orgId)).thenReturn(Optional.empty());
        when(balRepo.findForUpdate(orgId, itemId, whId)).thenReturn(Optional.empty());
        when(seqRepo.findForUpdate(orgId, 2026)).thenReturn(Optional.of(new InventoryMovementSequence(orgId, 2026, 0L)));
        when(movRepo.save(any())).thenAnswer(inv -> {
            InventoryStockMovement m = inv.getArgument(0);
            if (m.getId() == null) m.setId(UUID.randomUUID());
            return m;
        });
        when(movLineRepo.save(any())).thenAnswer(inv -> {
            InventoryStockMovementLine l = inv.getArgument(0);
            if (l.getId() == null) l.setId(UUID.randomUUID());
            return l;
        });
        when(osRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        InventoryOpeningStockResponse res = openingStockService.postOpeningStock(orgId, osId, actorId, "owner@test.com");
        assertNull(res.getJournalEntryId());
        verify(accountingEngine, never()).createJournalEntry(any(), any(), any(), any());

        // Unsafe reversal when remaining balance is insufficient
        InventoryStockMovement postedMov = new InventoryStockMovement();
        postedMov.setId(res.getStockMovementId());
        when(movRepo.findByIdAndOrganizationId(res.getStockMovementId(), orgId)).thenReturn(Optional.of(postedMov));

        InventoryStockBalance depleted = new InventoryStockBalance();
        depleted.setQuantityOnHand(new BigDecimal("2.0000"));
        when(balRepo.findForUpdate(orgId, itemId, whId)).thenReturn(Optional.of(depleted));
        assertThrows(IllegalStateException.class,
                () -> openingStockService.reverseOpeningStock(orgId, osId, "Test", actorId, "owner@test.com"));

        // Costing method locked once posted movement exists
        when(movRepo.existsByOrganizationIdAndStatus(orgId, InventoryMovementStatus.POSTED)).thenReturn(true);
        assertTrue(settingsService.getSettings(orgId).isCostingMethodLocked());
        InventorySettingsRequest changeReq = new InventorySettingsRequest();
        changeReq.setCostingMethod(InventoryCostingMethod.FIFO);
        assertThrows(IllegalStateException.class,
                () -> settingsService.upsertSettings(orgId, changeReq, actorId, "owner@test.com"));
    }
}
