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

class GstInventoryIntegrationTest {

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
    private final UUID taxRateId = UUID.randomUUID();

    private final UUID pcsId = UUID.randomUUID();
    private final UUID boxId = UUID.randomUUID();
    private final UUID whDefaultId = UUID.randomUUID();
    private final UUID stockItemId = UUID.randomUUID();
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
    private InventoryItem stockItem;
    private InventoryItem serviceItem;
    private InventoryWarehouse defaultWh;

    private final Map<UUID, GstDocument> docs = new LinkedHashMap<>();
    private final Map<UUID, InventoryStockMovement> movements = new LinkedHashMap<>();
    private final Map<UUID, List<InventoryStockMovementLine>> movLines = new LinkedHashMap<>();
    private final Map<String, InventoryStockBalance> balances = new LinkedHashMap<>();
    private final List<InventoryCostLayer> costLayers = new ArrayList<>();
    private final List<JournalEntryRequest> postedJournals = new ArrayList<>();
    private final List<UUID> reversedJournalIds = new ArrayList<>();
    private long docSeqCounter = 1L;
    private long movSeqCounter = 1L;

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

        GstTaxRate rate18 = new GstTaxRate();
        rate18.setId(taxRateId);
        rate18.setOrganizationId(orgId);
        rate18.setName("GST 18%");
        rate18.setRatePercent(new BigDecimal("18.00"));
        rate18.setCessPercent(BigDecimal.ZERO);
        rate18.setActive(true);
        when(taxRateRepo.findById(taxRateId)).thenReturn(Optional.of(rate18));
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
        pcs.setName("Pieces");
        pcs.setActive(true);
        when(unitRepo.findByIdAndOrganizationId(pcsId, orgId)).thenReturn(Optional.of(pcs));

        InventoryUnit box = new InventoryUnit();
        box.setId(boxId);
        box.setOrganizationId(orgId);
        box.setCode("BOX");
        box.setName("Box");
        box.setActive(true);
        when(unitRepo.findByIdAndOrganizationId(boxId, orgId)).thenReturn(Optional.of(box));

        defaultWh = new InventoryWarehouse();
        defaultWh.setId(whDefaultId);
        defaultWh.setOrganizationId(orgId);
        defaultWh.setCode("WH-MAIN");
        defaultWh.setName("Main Warehouse");
        defaultWh.setDefault(true);
        defaultWh.setActive(true);
        when(whRepo.findByIdAndOrganizationId(whDefaultId, orgId)).thenReturn(Optional.of(defaultWh));
        when(whRepo.findByOrganizationIdAndIsDefaultTrue(orgId)).thenReturn(Optional.of(defaultWh));

        stockItem = new InventoryItem();
        stockItem.setId(stockItemId);
        stockItem.setOrganizationId(orgId);
        stockItem.setSku("SKU-STEEL");
        stockItem.setName("Steel Plate");
        stockItem.setItemType(InventoryItemType.STOCK);
        stockItem.setBaseUnitId(pcsId);
        stockItem.setInventoryAccountId(invAccId);
        stockItem.setCogsAccountId(cogsAccId);
        stockItem.setActive(true);
        when(itemRepo.findByIdAndOrganizationId(stockItemId, orgId)).thenReturn(Optional.of(stockItem));

        serviceItem = new InventoryItem();
        serviceItem.setId(serviceItemId);
        serviceItem.setOrganizationId(orgId);
        serviceItem.setSku("SRV-INST");
        serviceItem.setName("Installation Service");
        serviceItem.setItemType(InventoryItemType.SERVICE);
        serviceItem.setBaseUnitId(pcsId);
        serviceItem.setActive(true);
        when(itemRepo.findByIdAndOrganizationId(serviceItemId, orgId)).thenReturn(Optional.of(serviceItem));
    }

    private void setupStatefulMocks() {
        when(docSeqRepo.getNextSequenceNumber(eq(orgId), anyString(), anyInt()))
                .thenAnswer(inv -> docSeqCounter++);
        when(movSeqRepo.findForUpdate(eq(orgId), anyInt()))
                .thenReturn(Optional.of(new InventoryMovementSequence(orgId, 2026, 0L)));
        when(movSeqRepo.save(any(InventoryMovementSequence.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        when(docRepo.save(any(GstDocument.class))).thenAnswer(inv -> {
            GstDocument d = inv.getArgument(0);
            if (d.getId() == null) d.setId(UUID.randomUUID());
            if (d.getLines() != null) {
                for (GstDocumentLine l : d.getLines()) {
                    if (l.getId() == null) l.setId(UUID.randomUUID());
                }
            }
            docs.put(d.getId(), d);
            return d;
        });
        when(docRepo.findByIdAndOrganizationId(any(), eq(orgId)))
                .thenAnswer(inv -> Optional.ofNullable(docs.get(inv.getArgument(0))));
        lenient().when(docRepo.findByIdAndOrganizationIdForUpdate(any(), eq(orgId)))
                .thenAnswer(inv -> Optional.ofNullable(docs.get(inv.getArgument(0))));
        when(lineRepo.findByDocumentIdOrderByLineNumberAsc(any()))
                .thenAnswer(inv -> {
                    GstDocument d = docs.get(inv.getArgument(0));
                    return d != null ? d.getLines() : List.of();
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
                .thenAnswer(inv -> {
                    String st = inv.getArgument(1);
                    UUID sid = inv.getArgument(2);
                    InventoryMovementStatus status = inv.getArgument(3);
                    InventoryMovementType excl = inv.getArgument(4);
                    return movements.values().stream().anyMatch(m ->
                            orgId.equals(m.getOrganizationId())
                                    && Objects.equals(st, m.getSourceType())
                                    && Objects.equals(sid, m.getSourceId())
                                    && m.getStatus() == status
                                    && m.getMovementType() != excl);
                });
        when(movRepo.findByOrganizationIdAndSourceTypeAndSourceIdAndMovementTypeNot(
                eq(orgId), anyString(), any(), any()))
                .thenAnswer(inv -> {
                    String st = inv.getArgument(1);
                    UUID sid = inv.getArgument(2);
                    InventoryMovementType excl = inv.getArgument(3);
                    return movements.values().stream().filter(m ->
                                    orgId.equals(m.getOrganizationId())
                                            && Objects.equals(st, m.getSourceType())
                                            && Objects.equals(sid, m.getSourceId())
                                            && m.getMovementType() != excl)
                            .findFirst();
                });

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
                .thenAnswer(inv -> {
                    String key = inv.getArgument(1) + ":" + inv.getArgument(2);
                    return Optional.ofNullable(balances.get(key));
                });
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
                .thenAnswer(inv -> {
                    UUID iid = inv.getArgument(1);
                    UUID wid = inv.getArgument(2);
                    return costLayers.stream()
                            .filter(l -> iid.equals(l.getItemId()) && wid.equals(l.getWarehouseId())
                                    && l.getRemainingQuantity().compareTo(BigDecimal.ZERO) > 0)
                            .sorted(Comparator.comparing(InventoryCostLayer::getReceivedDate))
                            .toList();
                });
        when(layerRepo.findAllByOrganizationIdAndSourceMovementId(eq(orgId), any()))
                .thenAnswer(inv -> {
                    UUID mid = inv.getArgument(1);
                    return costLayers.stream().filter(l -> mid.equals(l.getSourceMovementId())).toList();
                });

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
                    UUID origJeId = inv.getArgument(1);
                    reversedJournalIds.add(origJeId);
                    JournalEntryResponse res = new JournalEntryResponse();
                    res.setId(UUID.randomUUID());
                    return res;
                });
    }

    @Test
    void purchaseBill_stockItem_createsReceiptAndFifoLayer_noDuplicateAssetJournal() {
        GstDocumentRequest req = buildPurchaseBillRequest(stockItemId, null, null, new BigDecimal("10"), new BigDecimal("100"), true, invAccId);
        GstDocumentResponse draft = gstDocumentService.createDocument(orgId, req, actorId, "ca@test.com");

        assertEquals(whDefaultId, draft.getLines().get(0).getWarehouseId());
        assertEquals("WH-MAIN", draft.getLines().get(0).getWarehouseCode());
        assertEquals("SKU-STEEL", draft.getLines().get(0).getItemSku());
        assertEquals("PCS", draft.getLines().get(0).getUnitCode());
        assertNull(draft.getStockMovementId());

        GstDocumentResponse posted = gstDocumentService.postDocument(orgId, draft.getId(), actorId, "ca@test.com");
        assertNotNull(posted.getStockMovementId());
        assertNull(posted.getCogsJournalEntryId());

        // Only 1 journal entry (the GST Purchase Bill journal), NO duplicate inventory asset journal
        assertEquals(1, postedJournals.size());
        assertEquals(1, movements.size());

        InventoryStockMovement mov = movements.get(posted.getStockMovementId());
        assertEquals(InventoryMovementType.PURCHASE_RECEIPT, mov.getMovementType());
        assertEquals("GST_DOCUMENT", mov.getSourceType());
        assertEquals(posted.getId(), mov.getSourceId());
        assertNull(mov.getJournalEntryId());

        InventoryStockBalance bal = balances.get(stockItemId + ":" + whDefaultId);
        assertEquals(0, new BigDecimal("10.0000").compareTo(bal.getQuantityOnHand()));
        assertEquals(0, new BigDecimal("1000.0000").compareTo(bal.getTotalValue()));
        assertEquals(1, costLayers.size());
        assertEquals(0, new BigDecimal("100.0000").compareTo(costLayers.get(0).getUnitCost()));
    }

    @Test
    void purchaseBill_nonRecoverableGst_includesGstInInventoryValuation() {
        GstDocumentRequest req = buildPurchaseBillRequest(stockItemId, whDefaultId, pcsId, new BigDecimal("10"), new BigDecimal("100"), false, invAccId);
        GstDocumentResponse draft = gstDocumentService.createDocument(orgId, req, actorId, "ca@test.com");
        GstDocumentResponse posted = gstDocumentService.postDocument(orgId, draft.getId(), actorId, "ca@test.com");

        // Taxable 1000 + CGST 90 + SGST 90 = 1180 => unit cost 118.0000
        InventoryStockBalance bal = balances.get(stockItemId + ":" + whDefaultId);
        assertEquals(0, new BigDecimal("1180.0000").compareTo(bal.getTotalValue()));
        assertEquals(0, new BigDecimal("118.0000").compareTo(costLayers.get(0).getUnitCost()));
        assertNotNull(posted.getStockMovementId());
    }

    @Test
    void purchaseBill_serviceAndManualLines_skipInventoryMovement() {
        GstDocumentRequest req = new GstDocumentRequest();
        req.setDocumentType(GstDocumentType.PURCHASE_BILL);
        req.setDocumentDate(LocalDate.of(2026, 4, 10));
        req.setPartyId(supplierId);

        GstDocumentLineRequest srvLine = new GstDocumentLineRequest();
        srvLine.setItemId(serviceItemId);
        srvLine.setDescription("Installation");
        srvLine.setHsnSacCode("9954");
        srvLine.setQuantity(BigDecimal.ONE);
        srvLine.setUnitPrice(new BigDecimal("500"));
        srvLine.setTaxRatePercent(new BigDecimal("18.00"));
        srvLine.setAccountId(expAccId);

        GstDocumentLineRequest manualLine = new GstDocumentLineRequest();
        manualLine.setDescription("Misc Expense");
        manualLine.setHsnSacCode("9988");
        manualLine.setQuantity(BigDecimal.ONE);
        manualLine.setUnitPrice(new BigDecimal("200"));
        manualLine.setTaxRatePercent(new BigDecimal("18.00"));
        manualLine.setAccountId(expAccId);

        req.setLines(List.of(srvLine, manualLine));
        GstDocumentResponse posted = gstDocumentService.postDocument(
                orgId, gstDocumentService.createDocument(orgId, req, actorId, "ca@test.com").getId(), actorId, "ca@test.com");

        assertNull(posted.getStockMovementId());
        assertEquals(0, movements.size());
    }

    @Test
    void nonStock_purchaseBillAndSalesInvoice_skipWarehouseAndInventoryMovements() {
        UUID nonStockId = UUID.randomUUID();
        InventoryItem nonStock = new InventoryItem();
        nonStock.setId(nonStockId);
        nonStock.setOrganizationId(orgId);
        nonStock.setSku("NS-BOX");
        nonStock.setName("Packaging Box");
        nonStock.setItemType(InventoryItemType.NON_STOCK);
        nonStock.setBaseUnitId(pcsId);
        nonStock.setActive(true);
        when(itemRepo.findByIdAndOrganizationId(nonStockId, orgId)).thenReturn(Optional.of(nonStock));

        // Purchase Bill with NON_STOCK item (expense account, no warehouse)
        GstDocumentRequest billReq = buildPurchaseBillRequest(
                nonStockId, null, pcsId, new BigDecimal("5"), new BigDecimal("50"), true, expAccId);
        GstDocumentResponse billPosted = gstDocumentService.postDocument(
                orgId, gstDocumentService.createDocument(orgId, billReq, actorId, "ca@test.com").getId(), actorId, "ca@test.com");
        assertNull(billPosted.getStockMovementId());
        assertNull(billPosted.getLines().get(0).getWarehouseId());
        assertEquals(nonStockId, billPosted.getLines().get(0).getItemId());

        // Sales Invoice with NON_STOCK item (no stock balance needed, no COGS journal)
        GstDocumentRequest saleReq = new GstDocumentRequest();
        saleReq.setDocumentType(GstDocumentType.SALES_INVOICE);
        saleReq.setDocumentDate(LocalDate.of(2026, 4, 10));
        saleReq.setPartyId(customerId);
        GstDocumentLineRequest saleLine = new GstDocumentLineRequest();
        saleLine.setItemId(nonStockId);
        saleLine.setDescription("Packaging Box");
        saleLine.setHsnSacCode("4819");
        saleLine.setQuantity(new BigDecimal("5"));
        saleLine.setUnitPrice(new BigDecimal("80"));
        saleLine.setTaxRatePercent(new BigDecimal("18.00"));
        saleLine.setAccountId(salesAccId);
        saleReq.setLines(List.of(saleLine));
        GstDocumentResponse salePosted = gstDocumentService.postDocument(
                orgId, gstDocumentService.createDocument(orgId, saleReq, actorId, "ca@test.com").getId(), actorId, "ca@test.com");
        assertNull(salePosted.getStockMovementId());
        assertNull(salePosted.getCogsJournalEntryId());
        assertEquals(0, movements.size());
        assertEquals(2, postedJournals.size());

        // Specifying warehouse for NON_STOCK item is rejected
        GstDocumentRequest withWh = buildPurchaseBillRequest(
                nonStockId, whDefaultId, pcsId, new BigDecimal("1"), new BigDecimal("50"), true, expAccId);
        assertThrows(IllegalArgumentException.class,
                () -> gstDocumentService.createDocument(orgId, withWh, actorId, "ca@test.com"));
    }

    @Test
    void salesInvoice_fifo_issuesStockAndPostsSingleCogsJournal() {
        // Receive 5 @ 100 on Apr 1 and 5 @ 120 on Apr 5
        postPurchase(LocalDate.of(2026, 4, 1), new BigDecimal("5"), new BigDecimal("100"));
        postPurchase(LocalDate.of(2026, 4, 5), new BigDecimal("5"), new BigDecimal("120"));

        GstDocumentRequest saleReq = buildSalesInvoiceRequest(LocalDate.of(2026, 4, 10), new BigDecimal("7"), new BigDecimal("200"));
        GstDocumentResponse saleDraft = gstDocumentService.createDocument(orgId, saleReq, actorId, "ca@test.com");
        GstDocumentResponse salePosted = gstDocumentService.postDocument(orgId, saleDraft.getId(), actorId, "ca@test.com");

        assertNotNull(salePosted.getStockMovementId());
        assertNotNull(salePosted.getCogsJournalEntryId());

        // 2 purchase journals + 1 sales AR/Revenue journal + 1 COGS journal = 4
        assertEquals(4, postedJournals.size());
        JournalEntryRequest cogsJe = postedJournals.get(3);
        assertEquals(salePosted.getDocumentNumber() + "-COGS", cogsJe.getReferenceNumber());
        // FIFO cost = 5*100 + 2*120 = 740
        assertEquals(0, new BigDecimal("740.0000").compareTo(cogsJe.getLines().get(0).getDebitAmount()));
        assertEquals(cogsAccId, cogsJe.getLines().get(0).getAccountId());
        assertEquals(0, new BigDecimal("740.0000").compareTo(cogsJe.getLines().get(1).getCreditAmount()));
        assertEquals(invAccId, cogsJe.getLines().get(1).getAccountId());

        InventoryStockBalance bal = balances.get(stockItemId + ":" + whDefaultId);
        assertEquals(0, new BigDecimal("3.0000").compareTo(bal.getQuantityOnHand()));
        assertEquals(0, new BigDecimal("360.0000").compareTo(bal.getTotalValue()));
    }

    @Test
    void salesInvoice_wac_usesWeightedAverageCost() {
        invSettings.setCostingMethod(InventoryCostingMethod.WEIGHTED_AVERAGE);
        postPurchase(LocalDate.of(2026, 4, 1), new BigDecimal("5"), new BigDecimal("100"));
        postPurchase(LocalDate.of(2026, 4, 5), new BigDecimal("5"), new BigDecimal("120"));

        GstDocumentRequest saleReq = buildSalesInvoiceRequest(LocalDate.of(2026, 4, 10), new BigDecimal("4"), new BigDecimal("200"));
        GstDocumentResponse salePosted = gstDocumentService.postDocument(
                orgId, gstDocumentService.createDocument(orgId, saleReq, actorId, "ca@test.com").getId(), actorId, "ca@test.com");

        assertNotNull(salePosted.getCogsJournalEntryId());
        JournalEntryRequest cogsJe = postedJournals.get(postedJournals.size() - 1);
        // WAC = 110.0000 -> 4 * 110 = 440.0000
        assertEquals(0, new BigDecimal("440.0000").compareTo(cogsJe.getLines().get(0).getDebitAmount()));
    }

    @Test
    void salesInvoice_insufficientStock_rejectedEvenWhenAllowNegativeStockTrue() {
        invSettings.setAllowNegativeStock(true);
        postPurchase(LocalDate.of(2026, 4, 1), new BigDecimal("2"), new BigDecimal("100"));

        GstDocumentRequest saleReq = buildSalesInvoiceRequest(LocalDate.of(2026, 4, 10), new BigDecimal("5"), new BigDecimal("200"));
        GstDocumentResponse draft = gstDocumentService.createDocument(orgId, saleReq, actorId, "ca@test.com");

        assertThrows(IllegalStateException.class,
                () -> gstDocumentService.postDocument(orgId, draft.getId(), actorId, "ca@test.com"));
    }

    @Test
    void reversePurchaseBill_untouchedStockReverses_consumedStockRejected() {
        GstDocumentResponse bill = postPurchase(LocalDate.of(2026, 4, 1), new BigDecimal("5"), new BigDecimal("100"));
        // Reverse untouched bill -> succeeds
        gstDocumentService.reverseDocument(orgId, bill.getId(), "Wrong vendor", actorId, "ca@test.com");
        assertEquals(InventoryMovementStatus.REVERSED, movements.get(bill.getStockMovementId()).getStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(balances.get(stockItemId + ":" + whDefaultId).getQuantityOnHand()));

        // Post new bill, sell 2 pcs, then try to reverse the bill -> rejected
        GstDocumentResponse bill2 = postPurchase(LocalDate.of(2026, 4, 2), new BigDecimal("5"), new BigDecimal("100"));
        gstDocumentService.postDocument(
                orgId,
                gstDocumentService.createDocument(orgId, buildSalesInvoiceRequest(LocalDate.of(2026, 4, 3), new BigDecimal("2"), new BigDecimal("150")), actorId, "ca@test.com").getId(),
                actorId, "ca@test.com");

        assertThrows(IllegalStateException.class,
                () -> gstDocumentService.reverseDocument(orgId, bill2.getId(), "Cannot reverse", actorId, "ca@test.com"));
    }

    @Test
    void reverseSalesInvoice_restoresStockAndReversesCogsJournal() {
        postPurchase(LocalDate.of(2026, 4, 1), new BigDecimal("5"), new BigDecimal("100"));
        GstDocumentResponse sale = gstDocumentService.postDocument(
                orgId,
                gstDocumentService.createDocument(orgId, buildSalesInvoiceRequest(LocalDate.of(2026, 4, 2), new BigDecimal("3"), new BigDecimal("150")), actorId, "ca@test.com").getId(),
                actorId, "ca@test.com");

        gstDocumentService.reverseDocument(orgId, sale.getId(), "Customer cancelled", actorId, "ca@test.com");

        assertEquals(InventoryMovementStatus.REVERSED, movements.get(sale.getStockMovementId()).getStatus());
        assertEquals(0, new BigDecimal("5.0000").compareTo(balances.get(stockItemId + ":" + whDefaultId).getQuantityOnHand()));
        assertTrue(reversedJournalIds.contains(sale.getCogsJournalEntryId()));
    }

    @Test
    void validation_rejectsInactiveItemMissingConversionWrongAccountAndCrossOrg() {
        // Missing conversion (BOX -> PCS not defined)
        GstDocumentRequest missingConv = buildPurchaseBillRequest(stockItemId, whDefaultId, boxId, new BigDecimal("1"), new BigDecimal("100"), true, invAccId);
        assertThrows(IllegalArgumentException.class,
                () -> gstDocumentService.createDocument(orgId, missingConv, actorId, "ca@test.com"));

        // Wrong account type (EXPENSE on Purchase Bill STOCK line)
        GstDocumentRequest wrongAcct = buildPurchaseBillRequest(stockItemId, whDefaultId, pcsId, new BigDecimal("1"), new BigDecimal("100"), true, expAccId);
        assertThrows(IllegalArgumentException.class,
                () -> gstDocumentService.createDocument(orgId, wrongAcct, actorId, "ca@test.com"));

        // SERVICE item with warehouseId
        GstDocumentRequest srvWithWh = buildPurchaseBillRequest(serviceItemId, whDefaultId, pcsId, new BigDecimal("1"), new BigDecimal("100"), true, expAccId);
        assertThrows(IllegalArgumentException.class,
                () -> gstDocumentService.createDocument(orgId, srvWithWh, actorId, "ca@test.com"));

        // Inactive item
        stockItem.setActive(false);
        GstDocumentRequest inactiveItem = buildPurchaseBillRequest(stockItemId, whDefaultId, pcsId, new BigDecimal("1"), new BigDecimal("100"), true, invAccId);
        assertThrows(IllegalStateException.class,
                () -> gstDocumentService.createDocument(orgId, inactiveItem, actorId, "ca@test.com"));
        stockItem.setActive(true);

        // Cross-org item
        GstDocumentRequest foreignItem = buildPurchaseBillRequest(UUID.randomUUID(), whDefaultId, pcsId, new BigDecimal("1"), new BigDecimal("100"), true, invAccId);
        assertThrows(ResourceNotFoundException.class,
                () -> gstDocumentService.createDocument(orgId, foreignItem, actorId, "ca@test.com"));
    }

    private GstDocumentResponse postPurchase(LocalDate date, BigDecimal qty, BigDecimal price) {
        GstDocumentRequest req = buildPurchaseBillRequest(stockItemId, whDefaultId, pcsId, qty, price, true, invAccId);
        req.setDocumentDate(date);
        GstDocumentResponse draft = gstDocumentService.createDocument(orgId, req, actorId, "ca@test.com");
        return gstDocumentService.postDocument(orgId, draft.getId(), actorId, "ca@test.com");
    }

    private GstDocumentRequest buildPurchaseBillRequest(UUID itemId, UUID warehouseId, UUID unitId,
                                                      BigDecimal qty, BigDecimal price,
                                                      boolean itcEligible, UUID accountId) {
        GstDocumentRequest req = new GstDocumentRequest();
        req.setDocumentType(GstDocumentType.PURCHASE_BILL);
        req.setDocumentDate(LocalDate.of(2026, 4, 1));
        req.setPartyId(supplierId);

        GstDocumentLineRequest line = new GstDocumentLineRequest();
        line.setItemId(itemId);
        line.setWarehouseId(warehouseId);
        line.setUnitId(unitId);
        line.setDescription("Steel Plate");
        line.setHsnSacCode("7208");
        line.setQuantity(qty);
        line.setUnitPrice(price);
        line.setTaxRatePercent(new BigDecimal("18.00"));
        line.setAccountId(accountId);
        line.setItcEligible(itcEligible);
        req.setLines(List.of(line));
        return req;
    }

    private GstDocumentRequest buildSalesInvoiceRequest(LocalDate date, BigDecimal qty, BigDecimal price) {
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
        return req;
    }
}
