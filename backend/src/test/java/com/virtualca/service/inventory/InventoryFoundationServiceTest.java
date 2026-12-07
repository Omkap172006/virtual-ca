package com.virtualca.service.inventory;

import com.virtualca.dto.inventory.*;
import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.gst.GstTaxRate;
import com.virtualca.model.inventory.*;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.gst.GstTaxRateRepository;
import com.virtualca.repository.inventory.*;
import com.virtualca.service.AuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

class InventoryFoundationServiceTest {

    private final UUID orgId = UUID.randomUUID();
    private final UUID otherOrgId = UUID.randomUUID();
    private final UUID actorId = UUID.randomUUID();

    private InventorySettingsRepository settingsRepo;
    private InventoryCategoryRepository categoryRepo;
    private InventoryUnitRepository unitRepo;
    private InventoryUnitConversionRepository conversionRepo;
    private InventoryItemRepository itemRepo;
    private ChartOfAccountRepository accountRepo;
    private GstTaxRateRepository taxRateRepo;
    private AuditLogService auditLogService;

    private InventorySettingsService settingsService;
    private InventoryCategoryService categoryService;
    private InventoryUnitService unitService;
    private InventoryItemService itemService;

    @BeforeEach
    void setUp() {
        settingsRepo = Mockito.mock(InventorySettingsRepository.class);
        categoryRepo = Mockito.mock(InventoryCategoryRepository.class);
        unitRepo = Mockito.mock(InventoryUnitRepository.class);
        conversionRepo = Mockito.mock(InventoryUnitConversionRepository.class);
        itemRepo = Mockito.mock(InventoryItemRepository.class);
        accountRepo = Mockito.mock(ChartOfAccountRepository.class);
        taxRateRepo = Mockito.mock(GstTaxRateRepository.class);
        auditLogService = Mockito.mock(AuditLogService.class);

        InventoryAccountValidator validator = new InventoryAccountValidator(accountRepo);
        settingsService = new InventorySettingsService(settingsRepo, validator, auditLogService);
        categoryService = new InventoryCategoryService(categoryRepo, auditLogService);
        unitService = new InventoryUnitService(unitRepo, conversionRepo, auditLogService);
        itemService = new InventoryItemService(itemRepo, categoryRepo, unitRepo, taxRateRepo, validator, auditLogService);
    }

    @Test
    void settings_defaultsToWeightedAverageAndRejectsCostingChangeWhenMovementsExist() {
        when(settingsRepo.findByOrganizationId(orgId)).thenReturn(Optional.empty());
        InventorySettingsResponse defaults = settingsService.getSettings(orgId);
        assertEquals(InventoryCostingMethod.WEIGHTED_AVERAGE, defaults.getCostingMethod());
        assertFalse(defaults.isAllowNegativeStock());

        InventorySettingsService lockedService = new InventorySettingsService(
                settingsRepo, new InventoryAccountValidator(accountRepo), auditLogService) {
            @Override
            protected boolean hasPostedStockMovements(UUID organizationId) {
                return true;
            }
        };
        InventorySettings existing = new InventorySettings();
        existing.setOrganizationId(orgId);
        existing.setCostingMethod(InventoryCostingMethod.WEIGHTED_AVERAGE);
        when(settingsRepo.findByOrganizationId(orgId)).thenReturn(Optional.of(existing));

        InventorySettingsRequest req = new InventorySettingsRequest();
        req.setCostingMethod(InventoryCostingMethod.FIFO);
        assertThrows(IllegalStateException.class,
                () -> lockedService.upsertSettings(orgId, req, actorId, "owner@test.com"));
    }

    @Test
    void category_preventsDuplicatesAndCircularHierarchy() {
        InventoryCategoryRequest dupReq = new InventoryCategoryRequest();
        dupReq.setName("Electronics");
        when(categoryRepo.existsByOrganizationIdAndNameIgnoreCase(orgId, "Electronics")).thenReturn(true);
        assertThrows(IllegalArgumentException.class,
                () -> categoryService.createCategory(orgId, dupReq, actorId, "owner@test.com"));

        UUID catAId = UUID.randomUUID();
        UUID catBId = UUID.randomUUID();
        InventoryCategory catA = new InventoryCategory();
        catA.setId(catAId);
        catA.setOrganizationId(orgId);
        catA.setName("A");
        InventoryCategory catB = new InventoryCategory();
        catB.setId(catBId);
        catB.setOrganizationId(orgId);
        catB.setName("B");
        catB.setParentCategoryId(catAId);

        when(categoryRepo.findByIdAndOrganizationId(catAId, orgId)).thenReturn(Optional.of(catA));
        when(categoryRepo.findByIdAndOrganizationId(catBId, orgId)).thenReturn(Optional.of(catB));

        InventoryCategoryRequest cycleReq = new InventoryCategoryRequest();
        cycleReq.setName("A");
        cycleReq.setParentCategoryId(catBId);
        assertThrows(IllegalArgumentException.class,
                () -> categoryService.updateCategory(orgId, catAId, cycleReq, actorId, "owner@test.com"));
    }

    @Test
    void unitAndConversion_preventsDuplicatesInvalidFactorsAndContradictoryCycles() {
        UUID boxId = UUID.randomUUID();
        UUID pcsId = UUID.randomUUID();
        InventoryUnit box = new InventoryUnit();
        box.setId(boxId);
        box.setOrganizationId(orgId);
        box.setCode("BOX");
        InventoryUnit pcs = new InventoryUnit();
        pcs.setId(pcsId);
        pcs.setOrganizationId(orgId);
        pcs.setCode("PCS");

        when(unitRepo.findByIdAndOrganizationId(boxId, orgId)).thenReturn(Optional.of(box));
        when(unitRepo.findByIdAndOrganizationId(pcsId, orgId)).thenReturn(Optional.of(pcs));

        InventoryUnitConversionRequest selfReq = new InventoryUnitConversionRequest();
        selfReq.setFromUnitId(pcsId);
        selfReq.setToUnitId(pcsId);
        selfReq.setConversionFactor(BigDecimal.ONE);
        assertThrows(IllegalArgumentException.class,
                () -> unitService.createConversion(orgId, selfReq, actorId, "owner@test.com"));

        InventoryUnitConversion existing = new InventoryUnitConversion();
        existing.setId(UUID.randomUUID());
        existing.setOrganizationId(orgId);
        existing.setFromUnitId(boxId);
        existing.setToUnitId(pcsId);
        existing.setConversionFactor(new BigDecimal("12"));
        when(conversionRepo.findByOrganizationIdOrderByCreatedAtAsc(orgId)).thenReturn(List.of(existing));

        InventoryUnitConversionRequest reverseReq = new InventoryUnitConversionRequest();
        reverseReq.setFromUnitId(pcsId);
        reverseReq.setToUnitId(boxId);
        reverseReq.setConversionFactor(new BigDecimal("0.083333"));
        assertThrows(IllegalArgumentException.class,
                () -> unitService.createConversion(orgId, reverseReq, actorId, "owner@test.com"));
    }

    @Test
    void item_validatesSkuAccountsTaxRateAndPreservesInactiveItem() {
        UUID unitId = UUID.randomUUID();
        InventoryUnit unit = new InventoryUnit();
        unit.setId(unitId);
        unit.setOrganizationId(orgId);
        unit.setCode("PCS");
        unit.setActive(true);
        when(unitRepo.findByIdAndOrganizationId(unitId, orgId)).thenReturn(Optional.of(unit));

        InventoryItemRequest dupSkuReq = new InventoryItemRequest();
        dupSkuReq.setSku("sku-1");
        dupSkuReq.setName("Widget");
        dupSkuReq.setItemType(InventoryItemType.STOCK);
        dupSkuReq.setBaseUnitId(unitId);
        when(itemRepo.existsByOrganizationIdAndSkuIgnoreCase(orgId, "SKU-1")).thenReturn(true);
        assertThrows(IllegalArgumentException.class,
                () -> itemService.createItem(orgId, dupSkuReq, actorId, "owner@test.com"));

        UUID invAccId = UUID.randomUUID();
        ChartOfAccount expenseAcc = new ChartOfAccount();
        expenseAcc.setId(invAccId);
        expenseAcc.setOrganizationId(orgId);
        expenseAcc.setAccountType(AccountType.EXPENSE);
        expenseAcc.setActive(true);
        when(accountRepo.findById(invAccId)).thenReturn(Optional.of(expenseAcc));

        InventoryItemRequest badAccReq = new InventoryItemRequest();
        badAccReq.setName("Widget");
        badAccReq.setItemType(InventoryItemType.STOCK);
        badAccReq.setBaseUnitId(unitId);
        badAccReq.setInventoryAccountId(invAccId);
        assertThrows(IllegalArgumentException.class,
                () -> itemService.createItem(orgId, badAccReq, actorId, "owner@test.com"));

        UUID otherTaxId = UUID.randomUUID();
        when(taxRateRepo.findByIdAndOrganizationId(otherTaxId, orgId)).thenReturn(Optional.empty());
        InventoryItemRequest badTaxReq = new InventoryItemRequest();
        badTaxReq.setName("Widget");
        badTaxReq.setItemType(InventoryItemType.STOCK);
        badTaxReq.setBaseUnitId(unitId);
        badTaxReq.setDefaultTaxRateId(otherTaxId);
        assertThrows(IllegalArgumentException.class,
                () -> itemService.createItem(orgId, badTaxReq, actorId, "owner@test.com"));

        UUID itemId = UUID.randomUUID();
        InventoryItem saved = new InventoryItem();
        saved.setId(itemId);
        saved.setOrganizationId(orgId);
        saved.setName("Consulting");
        saved.setItemType(InventoryItemType.SERVICE);
        saved.setBaseUnitId(unitId);
        saved.setActive(true);
        when(itemRepo.findByIdAndOrganizationId(itemId, orgId)).thenReturn(Optional.of(saved));
        when(itemRepo.save(any(InventoryItem.class))).thenAnswer(inv -> inv.getArgument(0));

        InventoryItemResponse deactivated = itemService.setItemStatus(orgId, itemId, false, actorId, "owner@test.com");
        assertFalse(deactivated.isActive());
        assertEquals(itemId, itemService.getItem(orgId, itemId).getId());
        assertTrue(taxRateRepo.findByOrganizationIdAndIsActiveTrueOrderByRatePercentAsc(otherOrgId).isEmpty());
    }
}
