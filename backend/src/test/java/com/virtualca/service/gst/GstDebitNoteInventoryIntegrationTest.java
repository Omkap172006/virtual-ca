package com.virtualca.service.gst;

import com.virtualca.dto.accounting.JournalEntryRequest;
import com.virtualca.dto.accounting.JournalEntryResponse;
import com.virtualca.dto.gst.GstDocumentLineRequest;
import com.virtualca.dto.gst.GstDocumentRequest;
import com.virtualca.dto.gst.GstDocumentResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.accounting.Customer;
import com.virtualca.model.accounting.Supplier;
import com.virtualca.model.gst.*;
import com.virtualca.model.inventory.*;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.accounting.CustomerRepository;
import com.virtualca.repository.accounting.SupplierRepository;
import com.virtualca.repository.gst.*;
import com.virtualca.repository.inventory.*;
import com.virtualca.service.AuditLogService;
import com.virtualca.service.accounting.AccountingPeriodService;
import com.virtualca.service.accounting.DoubleEntryAccountingEngine;
import com.virtualca.service.inventory.GstInventoryIntegrationService;
import com.virtualca.service.inventory.InventoryAccountValidator;
import com.virtualca.service.inventory.InventoryMovementService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class GstDebitNoteInventoryIntegrationTest {

    private final UUID orgId = UUID.randomUUID();
    private final UUID actorId = UUID.randomUUID();
    private final UUID customerId = UUID.randomUUID();
    private final UUID supplierId = UUID.randomUUID();
    private final UUID arAccId = UUID.randomUUID();
    private final UUID apAccId = UUID.randomUUID();
    private final UUID invAccId = UUID.randomUUID();
    private final UUID salesAccId = UUID.randomUUID();
    private final UUID cogsAccId = UUID.randomUUID();
    private final UUID expAccId = UUID.randomUUID();
    private final UUID cgstInId = UUID.randomUUID();
    private final UUID sgstInId = UUID.randomUUID();
    private final UUID cgstOutId = UUID.randomUUID();
    private final UUID sgstOutId = UUID.randomUUID();

    private final UUID pcsId = UUID.randomUUID();
    private final UUID whDefaultId = UUID.randomUUID();
    private final UUID stockItemId = UUID.randomUUID();
    private final UUID otherItemId = UUID.randomUUID();
    private final UUID nonStockItemId = UUID.randomUUID();
    private final UUID serviceItemId = UUID.randomUUID();

    private GstDocumentRepository docRepo;
    private GstDocumentLineRepository lineRepo;
    private GstDocumentSequenceRepository docSeqRepo;
    private GstHsnSacCodeRepository hsnRepo;
    private GstSettingsRepository gstSettingsRepo;
    private GstTaxRateRepository taxRateRepo;
    private CustomerRepository customerRepo;
    private SupplierRepository supplierRepo;
    private ChartOfAccountRepository accountRepo;

    private InventoryStockMovementRepository movRepo;
    private InventoryStockMovementLineRepository movLineRepo;
    private InventoryStockBalanceRepository balRepo;
    private InventoryCostLayerRepository layerRepo;
    private InventoryMovementSequenceRepository movSeqRepo;
    private InventorySettingsRepository invSettingsRepo;
    private InventoryItemRepository itemRepo;
    private InventoryWarehouseRepository whRepo;
    private InventoryUnitRepository unitRepo;
    private InventoryUnitConversionRepository convRepo;

    private DoubleEntryAccountingEngine accountingEngine;
    private AccountingPeriodService periodService;
    private GstReturnPeriodService returnPeriodService;
    private AuditLogService auditLogService;

    private GstDocumentService gstDocumentService;
    private InventorySettings invSettings;

    private final Map<UUID, GstDocument> docs = new LinkedHashMap<>();
    private final Map<UUID, InventoryStockMovement> movements = new LinkedHashMap<>();
    private final Map<UUID, List<InventoryStockMovementLine>> movLines = new LinkedHashMap<>();
    private final Map<String, InventoryStockBalance> balances = new LinkedHashMap<>();
    private final List<InventoryCostLayer> costLayers = new ArrayList<>();
    private final List<JournalEntryRequest> postedJournals = new ArrayList<>();
    private final List<UUID> reversedJournalIds = new ArrayList<>();
    private long docSeqCounter = 1L;

    @BeforeEach
    void setUp() {
        docRepo = Mockito.mock(GstDocumentRepository.class);
        lineRepo = Mockito.mock(GstDocumentLineRepository.class);
        docSeqRepo = Mockito.mock(GstDocumentSequenceRepository.class);
        hsnRepo = Mockito.mock(GstHsnSacCodeRepository.class);
        gstSettingsRepo = Mockito.mock(GstSettingsRepository.class);
        taxRateRepo = Mockito.mock(GstTaxRateRepository.class);
        customerRepo = Mockito.mock(CustomerRepository.class);
        supplierRepo = Mockito.mock(SupplierRepository.class);
        accountRepo = Mockito.mock(ChartOfAccountRepository.class);

        movRepo = Mockito.mock(InventoryStockMovementRepository.class);
        movLineRepo = Mockito.mock(InventoryStockMovementLineRepository.class);
        balRepo = Mockito.mock(InventoryStockBalanceRepository.class);
        layerRepo = Mockito.mock(InventoryCostLayerRepository.class);
        movSeqRepo = Mockito.mock(InventoryMovementSequenceRepository.class);
        invSettingsRepo = Mockito.mock(InventorySettingsRepository.class);
        itemRepo = Mockito.mock(InventoryItemRepository.class);
        whRepo = Mockito.mock(InventoryWarehouseRepository.class);
        unitRepo = Mockito.mock(InventoryUnitRepository.class);
        convRepo = Mockito.mock(InventoryUnitConversionRepository.class);

        accountingEngine = Mockito.mock(DoubleEntryAccountingEngine.class);
        periodService = Mockito.mock(AccountingPeriodService.class);
        returnPeriodService = Mockito.mock(GstReturnPeriodService.class);
        auditLogService = Mockito.mock(AuditLogService.class);

        InventoryMovementService movementService = new InventoryMovementService(
                movRepo, movLineRepo, balRepo, layerRepo, movSeqRepo, invSettingsRepo,
                itemRepo, whRepo, unitRepo, convRepo,
                new InventoryAccountValidator(accountRepo),
                periodService, accountingEngine, auditLogService);

        GstInventoryIntegrationService integrationService = new GstInventoryIntegrationService(
                itemRepo, whRepo, unitRepo, convRepo, movRepo, movLineRepo, docRepo, lineRepo,
                accountRepo, movementService, accountingEngine);

        GstCalculationService calcService = new GstCalculationService(taxRateRepo);

        gstDocumentService = new GstDocumentService(
                docRepo, lineRepo, docSeqRepo, hsnRepo, gstSettingsRepo,
                customerRepo, supplierRepo, accountRepo, calcService, accountingEngine,
                periodService, returnPeriodService, auditLogService, integrationService);

        setupAccountsAndParties();
        setupGstConfig();
        setupInventoryMaster();
        setupStatefulMocks();
    }

    private void setupAccountsAndParties() {
        registerAccount(arAccId, "1050", AccountType.ASSET, "ACCOUNTS_RECEIVABLE");
        registerAccount(apAccId, "2010", AccountType.LIABILITY, "ACCOUNTS_PAYABLE");
        registerAccount(invAccId, "1070", AccountType.ASSET, "INVENTORY");
        registerAccount(salesAccId, "4010", AccountType.REVENUE, "SALES");
        registerAccount(cogsAccId, "5010", AccountType.EXPENSE, "COGS");
        registerAccount(expAccId, "5020", AccountType.EXPENSE, "OPERATING_EXPENSE");
        registerAccount(cgstInId, "1110", AccountType.ASSET, "GST_INPUT");
        registerAccount(sgstInId, "1120", AccountType.ASSET, "GST_INPUT");
        registerAccount(cgstOutId, "2110", AccountType.LIABILITY, "GST_OUTPUT");
        registerAccount(sgstOutId, "2120", AccountType.LIABILITY, "GST_OUTPUT");

        Customer customer = new Customer();
        customer.setId(customerId);
        customer.setOrganizationId(orgId);
        customer.setName("Acme Buyer");
        customer.setGstin("27AABCU9603R1ZM");
        customer.setReceivableAccountId(arAccId);
        when(customerRepo.findById(customerId)).thenReturn(Optional.of(customer));

        Supplier supplier = new Supplier();
        supplier.setId(supplierId);
        supplier.setOrganizationId(orgId);
        supplier.setName("Bharat Metals");
        supplier.setGstin("27AABCB1234R1Z5");
        supplier.setPayableAccountId(apAccId);
        when(supplierRepo.findById(supplierId)).thenReturn(Optional.of(supplier));
    }

    private void registerAccount(UUID id, String code, AccountType type, String subtype) {
        ChartOfAccount a = new ChartOfAccount();
        a.setId(id);
        a.setOrganizationId(orgId);
        a.setAccountCode(code);
        a.setAccountName("Account " + code);
        a.setAccountType(type);
        a.setAccountSubtype(subtype);
        a.setActive(true);
        when(accountRepo.findById(id)).thenReturn(Optional.of(a));
    }

    private void setupGstConfig() {
        GstSettings gstSettings = new GstSettings();
        gstSettings.setOrganizationId(orgId);
        gstSettings.setStateCode("27");
        gstSettings.setRegistrationType(GstRegistrationType.REGULAR);
        gstSettings.setInputCgstAccountId(cgstInId);
        gstSettings.setInputSgstAccountId(sgstInId);
        gstSettings.setOutputCgstAccountId(cgstOutId);
        gstSettings.setOutputSgstAccountId(sgstOutId);
        when(gstSettingsRepo.findByOrganizationId(orgId)).thenReturn(Optional.of(gstSettings));
    }

    private void setupInventoryMaster() {
        invSettings = new InventorySettings();
        invSettings.setOrganizationId(orgId);
        invSettings.setCostingMethod(InventoryCostingMethod.FIFO);
        invSettings.setAllowNegativeStock(false);
        invSettings.setDefaultInventoryAccountId(invAccId);
        invSettings.setDefaultCogsAccountId(cogsAccId);
        when(invSettingsRepo.findByOrganizationId(orgId)).thenReturn(Optional.of(invSettings));

        InventoryUnit pcs = new InventoryUnit();
        pcs.setId(pcsId);
        pcs.setOrganizationId(orgId);
        pcs.setCode("PCS");
        pcs.setActive(true);
        when(unitRepo.findByIdAndOrganizationId(pcsId, orgId)).thenReturn(Optional.of(pcs));

        InventoryWarehouse defaultWh = new InventoryWarehouse();
        defaultWh.setId(whDefaultId);
        defaultWh.setOrganizationId(orgId);
        defaultWh.setCode("WH-MAIN");
        defaultWh.setDefault(true);
        defaultWh.setActive(true);
        when(whRepo.findByIdAndOrganizationId(whDefaultId, orgId)).thenReturn(Optional.of(defaultWh));
        when(whRepo.findByOrganizationIdAndIsDefaultTrue(orgId)).thenReturn(Optional.of(defaultWh));

        registerItem(stockItemId, "SKU-STEEL", "Steel Plate", InventoryItemType.STOCK);
        registerItem(otherItemId, "SKU-BRASS", "Brass Rod", InventoryItemType.STOCK);
        registerItem(nonStockItemId, "NS-BOX", "Packing Box", InventoryItemType.NON_STOCK);
        registerItem(serviceItemId, "SRV-INST", "Installation", InventoryItemType.SERVICE);
    }

    private void registerItem(UUID id, String sku, String name, InventoryItemType type) {
        InventoryItem item = new InventoryItem();
        item.setId(id);
        item.setOrganizationId(orgId);
        item.setSku(sku);
        item.setName(name);
        item.setItemType(type);
        item.setBaseUnitId(pcsId);
        item.setInventoryAccountId(invAccId);
        item.setCogsAccountId(cogsAccId);
        item.setActive(true);
        when(itemRepo.findByIdAndOrganizationId(id, orgId)).thenReturn(Optional.of(item));
    }

    private void setupStatefulMocks() {
        when(docSeqRepo.getNextSequenceNumber(eq(orgId), anyString(), anyInt())).thenAnswer(inv -> docSeqCounter++);
        when(movSeqRepo.findForUpdate(eq(orgId), anyInt()))
                .thenReturn(Optional.of(new InventoryMovementSequence(orgId, 2026, 0L)));
        when(movSeqRepo.save(any(InventoryMovementSequence.class))).thenAnswer(inv -> inv.getArgument(0));

        when(docRepo.save(any(GstDocument.class))).thenAnswer(inv -> {
            GstDocument d = inv.getArgument(0);
            if (d.getId() == null) d.setId(UUID.randomUUID());
            if (d.getLines() != null) {
                for (GstDocumentLine l : d.getLines()) {
                    if (l.getId() == null) l.setId(UUID.randomUUID());
                    l.setDocument(d);
                }
            }
            docs.put(d.getId(), d);
            return d;
        });
        when(docRepo.findByIdAndOrganizationId(any(), eq(orgId)))
                .thenAnswer(inv -> Optional.ofNullable(docs.get(inv.getArgument(0))));
        when(docRepo.findByIdAndOrganizationIdForUpdate(any(), eq(orgId)))
                .thenAnswer(inv -> Optional.ofNullable(docs.get(inv.getArgument(0))));
        when(lineRepo.findByDocumentIdOrderByLineNumberAsc(any()))
                .thenAnswer(inv -> {
                    GstDocument d = docs.get(inv.getArgument(0));
                    return d != null ? d.getLines() : List.of();
                });
        when(lineRepo.findByIdAndDocumentId(any(), any()))
                .thenAnswer(inv -> {
                    UUID lid = inv.getArgument(0);
                    UUID did = inv.getArgument(1);
                    GstDocument d = docs.get(did);
                    if (d == null || d.getLines() == null) return Optional.empty();
                    return d.getLines().stream().filter(l -> lid.equals(l.getId())).findFirst();
                });

        when(movRepo.save(any(InventoryStockMovement.class))).thenAnswer(inv -> {
            InventoryStockMovement m = inv.getArgument(0);
            if (m.getId() == null) m.setId(UUID.randomUUID());
            movements.put(m.getId(), m);
            return m;
        });
        when(movRepo.findByIdAndOrganizationId(any(), eq(orgId)))
                .thenAnswer(inv -> Optional.ofNullable(movements.get(inv.getArgument(0))));
        when(movRepo.findByIdAndOrganizationIdForUpdate(any(), eq(orgId)))
                .thenAnswer(inv -> Optional.ofNullable(movements.get(inv.getArgument(0))));
        when(movRepo.existsByOrganizationIdAndSourceTypeAndSourceIdAndStatusAndMovementTypeNot(
                eq(orgId), anyString(), any(), any(), any()))
                .thenAnswer(inv -> movements.values().stream().anyMatch(m ->
                        orgId.equals(m.getOrganizationId())
                                && Objects.equals(inv.getArgument(1), m.getSourceType())
                                && Objects.equals(inv.getArgument(2), m.getSourceId())
                                && m.getStatus() == inv.getArgument(3)
                                && m.getMovementType() != inv.getArgument(4)));
        when(movRepo.findByOrganizationIdAndSourceTypeAndSourceIdAndMovementTypeNot(
                eq(orgId), anyString(), any(), any()))
                .thenAnswer(inv -> movements.values().stream().filter(m ->
                                orgId.equals(m.getOrganizationId())
                                        && Objects.equals(inv.getArgument(1), m.getSourceType())
                                        && Objects.equals(inv.getArgument(2), m.getSourceId())
                                        && m.getMovementType() != inv.getArgument(3))
                        .findFirst());

        when(movLineRepo.save(any(InventoryStockMovementLine.class))).thenAnswer(inv -> {
            InventoryStockMovementLine l = inv.getArgument(0);
            if (l.getId() == null) l.setId(UUID.randomUUID());
            movLines.computeIfAbsent(l.getMovementId(), k -> new ArrayList<>()).removeIf(x -> x.getId().equals(l.getId()));
            movLines.get(l.getMovementId()).add(l);
            return l;
        });
        when(movLineRepo.findByOrganizationIdAndMovementIdOrderByLineNumberAsc(eq(orgId), any()))
                .thenAnswer(inv -> new ArrayList<>(movLines.getOrDefault(inv.getArgument(1), List.of())));

        when(balRepo.findForUpdate(eq(orgId), any(), any()))
                .thenAnswer(inv -> Optional.ofNullable(balances.get(inv.getArgument(1) + ":" + inv.getArgument(2))));
        when(balRepo.save(any(InventoryStockBalance.class))).thenAnswer(inv -> {
            InventoryStockBalance b = inv.getArgument(0);
            if (b.getId() == null) b.setId(UUID.randomUUID());
            balances.put(b.getItemId() + ":" + b.getWarehouseId(), b);
            return b;
        });

        when(layerRepo.save(any(InventoryCostLayer.class))).thenAnswer(inv -> {
            InventoryCostLayer l = inv.getArgument(0);
            if (l.getId() == null) {
                l.setId(UUID.randomUUID());
                costLayers.add(l);
            }
            return l;
        });
        when(layerRepo.findAvailableLayersForFifoUpdate(eq(orgId), any(), any()))
                .thenAnswer(inv -> costLayers.stream()
                        .filter(l -> inv.getArgument(1).equals(l.getItemId()) && inv.getArgument(2).equals(l.getWarehouseId())
                                && l.getRemainingQuantity().compareTo(BigDecimal.ZERO) > 0)
                        .sorted(Comparator.comparing(InventoryCostLayer::getReceivedDate))
                        .toList());
        when(layerRepo.findAllByOrganizationIdAndSourceMovementId(eq(orgId), any()))
                .thenAnswer(inv -> costLayers.stream()
                        .filter(l -> inv.getArgument(1).equals(l.getSourceMovementId())).toList());

        when(accountingEngine.createJournalEntry(eq(orgId), any(JournalEntryRequest.class), eq(actorId), anyString()))
                .thenAnswer(inv -> {
                    JournalEntryRequest req = inv.getArgument(1);
                    postedJournals.add(req);
                    JournalEntryResponse res = new JournalEntryResponse();
                    res.setId(UUID.randomUUID());
                    res.setEntryNumber("JE-" + postedJournals.size());
                    return res;
                });
        when(accountingEngine.reverseJournalEntry(eq(orgId), any(), anyString(), eq(actorId), anyString()))
                .thenAnswer(inv -> {
                    reversedJournalIds.add(inv.getArgument(1));
                    JournalEntryResponse res = new JournalEntryResponse();
                    res.setId(UUID.randomUUID());
                    return res;
                });
    }

    @Test
    void valueOnly_nullAndExplicitMode_createNoMovementsOrCogsJournals() {
        // Purchase Debit Note VALUE_ONLY (omitted mode -> defaults to VALUE_ONLY)
        GstDocumentRequest pdnReq = buildDebitNoteRequest(
                GstDocumentType.PURCHASE_DEBIT_NOTE, LocalDate.of(2026, 4, 5), supplierId,
                null, null, stockItemId, null, new BigDecimal("1"), new BigDecimal("250"), expAccId, null);
        GstDocumentResponse pdnDraft = gstDocumentService.createDocument(orgId, pdnReq, actorId, "ca@test.com");
        assertEquals(GstDebitAdjustmentMode.VALUE_ONLY, pdnDraft.getLines().get(0).getDebitAdjustmentMode());
        GstDocumentResponse pdnPosted = gstDocumentService.postDocument(orgId, pdnDraft.getId(), actorId, "ca@test.com");
        assertNull(pdnPosted.getStockMovementId());

        // Purchase Debit Note VALUE_ONLY with ASSET account rejected (must use EXPENSE/variance)
        GstDocumentRequest badAcctReq = buildDebitNoteRequest(
                GstDocumentType.PURCHASE_DEBIT_NOTE, LocalDate.of(2026, 4, 5), supplierId,
                null, null, stockItemId, null, new BigDecimal("1"), new BigDecimal("250"), invAccId, GstDebitAdjustmentMode.VALUE_ONLY);
        assertThrows(IllegalArgumentException.class,
                () -> gstDocumentService.createDocument(orgId, badAcctReq, actorId, "ca@test.com"));

        // Sales Debit Note VALUE_ONLY
        GstDocumentRequest sdnReq = buildDebitNoteRequest(
                GstDocumentType.SALES_DEBIT_NOTE, LocalDate.of(2026, 4, 6), customerId,
                null, null, stockItemId, null, new BigDecimal("1"), new BigDecimal("300"), salesAccId, GstDebitAdjustmentMode.VALUE_ONLY);
        GstDocumentResponse sdnPosted = gstDocumentService.postDocument(
                orgId, gstDocumentService.createDocument(orgId, sdnReq, actorId, "ca@test.com").getId(), actorId, "ca@test.com");
        assertNull(sdnPosted.getStockMovementId());
        assertNull(sdnPosted.getCogsJournalEntryId());
        assertEquals(0, movements.size());
        assertEquals(2, postedJournals.size());

        // Reverse VALUE_ONLY debit note -> reverses only accounting journal
        gstDocumentService.reverseDocument(orgId, sdnPosted.getId(), "Price error", actorId, "ca@test.com");
        assertTrue(reversedJournalIds.contains(sdnPosted.getJournalEntryId()));
    }

    @Test
    void purchaseDebitNote_quantityAddition_fifoAndWac_andUnsafeReversalRejected() {
        GstDocumentResponse bill = postPurchase(LocalDate.of(2026, 4, 1), new BigDecimal("5"), new BigDecimal("100"));
        UUID origLineId = bill.getLines().get(0).getId();

        // FIFO additional 4 @ 120 (even exceeds nothing—no credit-note cap!)
        GstDocumentResponse pdn = gstDocumentService.postDocument(orgId,
                gstDocumentService.createDocument(orgId,
                        buildDebitNoteRequest(GstDocumentType.PURCHASE_DEBIT_NOTE, LocalDate.of(2026, 4, 2), supplierId,
                                bill.getId(), origLineId, stockItemId, whDefaultId, new BigDecimal("4"), new BigDecimal("120"),
                                invAccId, GstDebitAdjustmentMode.QUANTITY_ADDITION),
                        actorId, "ca@test.com").getId(),
                actorId, "ca@test.com");

        assertNotNull(pdn.getStockMovementId());
        assertEquals(InventoryMovementType.PURCHASE_RECEIPT, movements.get(pdn.getStockMovementId()).getMovementType());
        assertEquals(2, costLayers.size());
        assertEquals(0, new BigDecimal("9.0000").compareTo(balances.get(stockItemId + ":" + whDefaultId).getQuantityOnHand()));

        // Idempotent re-post does not duplicate movement
        int movCount = movements.size();
        gstDocumentService.postDocument(orgId, pdn.getId(), actorId, "ca@test.com");
        assertEquals(movCount, movements.size());

        // Consume all 9 pcs via sale, then try reversing pdn -> rejected & rolled back
        postSale(LocalDate.of(2026, 4, 3), new BigDecimal("9"), new BigDecimal("200"));
        assertThrows(IllegalStateException.class,
                () -> gstDocumentService.reverseDocument(orgId, pdn.getId(), "Cannot reverse", actorId, "ca@test.com"));
        assertEquals(GstDocumentStatus.POSTED, docs.get(pdn.getId()).getStatus());

        // WAC test
        invSettings.setCostingMethod(InventoryCostingMethod.WEIGHTED_AVERAGE);
        GstDocumentResponse billWac = postPurchase(LocalDate.of(2026, 4, 4), new BigDecimal("5"), new BigDecimal("100"));
        gstDocumentService.postDocument(orgId,
                gstDocumentService.createDocument(orgId,
                        buildDebitNoteRequest(GstDocumentType.PURCHASE_DEBIT_NOTE, LocalDate.of(2026, 4, 5), supplierId,
                                billWac.getId(), billWac.getLines().get(0).getId(), stockItemId, whDefaultId,
                                new BigDecimal("5"), new BigDecimal("140"), invAccId, GstDebitAdjustmentMode.QUANTITY_ADDITION),
                        actorId, "ca@test.com").getId(),
                actorId, "ca@test.com");
        InventoryStockBalance bal = balances.get(stockItemId + ":" + whDefaultId);
        assertEquals(0, new BigDecimal("10.0000").compareTo(bal.getQuantityOnHand()));
        assertEquals(0, new BigDecimal("120.0000").compareTo(bal.getAverageUnitCost()));
    }

    @Test
    void salesDebitNote_quantityAddition_fifoWacCogsInsufficientStockAndReversal() {
        postPurchase(LocalDate.of(2026, 4, 1), new BigDecimal("10"), new BigDecimal("100"));
        GstDocumentResponse sale = postSale(LocalDate.of(2026, 4, 2), new BigDecimal("4"), new BigDecimal("200"));
        UUID origSaleLineId = sale.getLines().get(0).getId();

        // Additional 3 pcs supplied -> 3 * 100 = 300 COGS journal
        GstDocumentResponse sdn = gstDocumentService.postDocument(orgId,
                gstDocumentService.createDocument(orgId,
                        buildDebitNoteRequest(GstDocumentType.SALES_DEBIT_NOTE, LocalDate.of(2026, 4, 3), customerId,
                                sale.getId(), origSaleLineId, stockItemId, whDefaultId, new BigDecimal("3"), new BigDecimal("200"),
                                salesAccId, GstDebitAdjustmentMode.QUANTITY_ADDITION),
                        actorId, "ca@test.com").getId(),
                actorId, "ca@test.com");

        assertNotNull(sdn.getStockMovementId());
        assertNotNull(sdn.getCogsJournalEntryId());
        assertEquals(InventoryMovementType.SALES_ISSUE, movements.get(sdn.getStockMovementId()).getMovementType());
        assertEquals(0, new BigDecimal("3.0000").compareTo(balances.get(stockItemId + ":" + whDefaultId).getQuantityOnHand()));

        // Insufficient stock rejected even if allowNegativeStock = true
        invSettings.setAllowNegativeStock(true);
        GstDocumentResponse overDraft = gstDocumentService.createDocument(orgId,
                buildDebitNoteRequest(GstDocumentType.SALES_DEBIT_NOTE, LocalDate.of(2026, 4, 4), customerId,
                        sale.getId(), origSaleLineId, stockItemId, whDefaultId, new BigDecimal("5"), new BigDecimal("200"),
                        salesAccId, GstDebitAdjustmentMode.QUANTITY_ADDITION),
                actorId, "ca@test.com");
        assertThrows(IllegalStateException.class,
                () -> gstDocumentService.postDocument(orgId, overDraft.getId(), actorId, "ca@test.com"));

        // Reversal restores stock & reverses COGS journal
        gstDocumentService.reverseDocument(orgId, sdn.getId(), "Wrong qty", actorId, "ca@test.com");
        assertEquals(InventoryMovementStatus.REVERSED, movements.get(sdn.getStockMovementId()).getStatus());
        assertEquals(0, new BigDecimal("6.0000").compareTo(balances.get(stockItemId + ":" + whDefaultId).getQuantityOnHand()));
        assertTrue(reversedJournalIds.contains(sdn.getCogsJournalEntryId()));

        // WAC additional sales quantity
        invSettings.setCostingMethod(InventoryCostingMethod.WEIGHTED_AVERAGE);
        GstDocumentResponse sdnWac = gstDocumentService.postDocument(orgId,
                gstDocumentService.createDocument(orgId,
                        buildDebitNoteRequest(GstDocumentType.SALES_DEBIT_NOTE, LocalDate.of(2026, 4, 5), customerId,
                                sale.getId(), origSaleLineId, stockItemId, whDefaultId, new BigDecimal("2"), new BigDecimal("200"),
                                salesAccId, GstDebitAdjustmentMode.QUANTITY_ADDITION),
                        actorId, "ca@test.com").getId(),
                actorId, "ca@test.com");
        assertNotNull(sdnWac.getCogsJournalEntryId());
    }

    @Test
    void quantityAddition_validationRejectsNonStockServiceManualMissingOrigAndCrossOrg() {
        GstDocumentResponse bill = postPurchase(LocalDate.of(2026, 4, 1), new BigDecimal("5"), new BigDecimal("100"));
        UUID origLineId = bill.getLines().get(0).getId();

        // Manual line cannot use QUANTITY_ADDITION
        assertThrows(IllegalArgumentException.class, () -> gstDocumentService.createDocument(orgId,
                buildDebitNoteRequest(GstDocumentType.PURCHASE_DEBIT_NOTE, LocalDate.of(2026, 4, 2), supplierId,
                        bill.getId(), origLineId, null, null, BigDecimal.ONE, new BigDecimal("100"),
                        expAccId, GstDebitAdjustmentMode.QUANTITY_ADDITION),
                actorId, "ca@test.com"));

        // NON_STOCK cannot use QUANTITY_ADDITION
        assertThrows(IllegalArgumentException.class, () -> gstDocumentService.createDocument(orgId,
                buildDebitNoteRequest(GstDocumentType.PURCHASE_DEBIT_NOTE, LocalDate.of(2026, 4, 2), supplierId,
                        bill.getId(), origLineId, nonStockItemId, null, BigDecimal.ONE, new BigDecimal("100"),
                        expAccId, GstDebitAdjustmentMode.QUANTITY_ADDITION),
                actorId, "ca@test.com"));

        // SERVICE cannot use QUANTITY_ADDITION
        assertThrows(IllegalArgumentException.class, () -> gstDocumentService.createDocument(orgId,
                buildDebitNoteRequest(GstDocumentType.PURCHASE_DEBIT_NOTE, LocalDate.of(2026, 4, 2), supplierId,
                        bill.getId(), origLineId, serviceItemId, null, BigDecimal.ONE, new BigDecimal("100"),
                        expAccId, GstDebitAdjustmentMode.QUANTITY_ADDITION),
                actorId, "ca@test.com"));

        // Missing originalDocumentId / originalDocumentLineId rejected
        assertThrows(IllegalArgumentException.class, () -> gstDocumentService.createDocument(orgId,
                buildDebitNoteRequest(GstDocumentType.PURCHASE_DEBIT_NOTE, LocalDate.of(2026, 4, 2), supplierId,
                        null, null, stockItemId, whDefaultId, BigDecimal.ONE, new BigDecimal("100"),
                        invAccId, GstDebitAdjustmentMode.QUANTITY_ADDITION),
                actorId, "ca@test.com"));

        // Original item mismatch rejected
        assertThrows(IllegalArgumentException.class, () -> gstDocumentService.createDocument(orgId,
                buildDebitNoteRequest(GstDocumentType.PURCHASE_DEBIT_NOTE, LocalDate.of(2026, 4, 2), supplierId,
                        bill.getId(), origLineId, otherItemId, whDefaultId, BigDecimal.ONE, new BigDecimal("100"),
                        invAccId, GstDebitAdjustmentMode.QUANTITY_ADDITION),
                actorId, "ca@test.com"));

        // Cross-org item rejected
        assertThrows(ResourceNotFoundException.class, () -> gstDocumentService.createDocument(orgId,
                buildDebitNoteRequest(GstDocumentType.PURCHASE_DEBIT_NOTE, LocalDate.of(2026, 4, 2), supplierId,
                        bill.getId(), origLineId, UUID.randomUUID(), whDefaultId, BigDecimal.ONE, new BigDecimal("100"),
                        invAccId, GstDebitAdjustmentMode.QUANTITY_ADDITION),
                actorId, "ca@test.com"));
    }

    private GstDocumentResponse postPurchase(LocalDate date, BigDecimal qty, BigDecimal price) {
        GstDocumentRequest req = new GstDocumentRequest();
        req.setDocumentType(GstDocumentType.PURCHASE_BILL);
        req.setDocumentDate(date);
        req.setPartyId(supplierId);
        GstDocumentLineRequest line = new GstDocumentLineRequest();
        line.setItemId(stockItemId);
        line.setDescription("Steel Plate");
        line.setHsnSacCode("7208");
        line.setQuantity(qty);
        line.setUnitPrice(price);
        line.setTaxRatePercent(new BigDecimal("18.00"));
        line.setAccountId(invAccId);
        req.setLines(List.of(line));
        return gstDocumentService.postDocument(
                orgId, gstDocumentService.createDocument(orgId, req, actorId, "ca@test.com").getId(), actorId, "ca@test.com");
    }

    private GstDocumentResponse postSale(LocalDate date, BigDecimal qty, BigDecimal price) {
        GstDocumentRequest req = new GstDocumentRequest();
        req.setDocumentType(GstDocumentType.SALES_INVOICE);
        req.setDocumentDate(date);
        req.setPartyId(customerId);
        GstDocumentLineRequest line = new GstDocumentLineRequest();
        line.setItemId(stockItemId);
        line.setDescription("Steel Plate");
        line.setHsnSacCode("7208");
        line.setQuantity(qty);
        line.setUnitPrice(price);
        line.setTaxRatePercent(new BigDecimal("18.00"));
        line.setAccountId(salesAccId);
        req.setLines(List.of(line));
        return gstDocumentService.postDocument(
                orgId, gstDocumentService.createDocument(orgId, req, actorId, "ca@test.com").getId(), actorId, "ca@test.com");
    }

    private GstDocumentRequest buildDebitNoteRequest(GstDocumentType type, LocalDate date, UUID partyId,
                                                     UUID origDocId, UUID origLineId, UUID itemId, UUID whId,
                                                     BigDecimal qty, BigDecimal price, UUID accountId,
                                                     GstDebitAdjustmentMode mode) {
        GstDocumentRequest req = new GstDocumentRequest();
        req.setDocumentType(type);
        req.setDocumentDate(date);
        req.setPartyId(partyId);
        req.setOriginalDocumentId(origDocId);
        GstDocumentLineRequest line = new GstDocumentLineRequest();
        line.setItemId(itemId);
        line.setWarehouseId(whId);
        line.setOriginalDocumentLineId(origLineId);
        line.setDebitAdjustmentMode(mode);
        line.setDescription("Debit Adjustment");
        line.setHsnSacCode("7208");
        line.setQuantity(qty);
        line.setUnitPrice(price);
        line.setTaxRatePercent(new BigDecimal("18.00"));
        line.setAccountId(accountId);
        req.setLines(List.of(line));
        return req;
    }
}
