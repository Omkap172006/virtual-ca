package com.virtualca.service.gst;

import com.virtualca.dto.accounting.JournalEntryRequest;
import com.virtualca.dto.accounting.JournalEntryResponse;
import com.virtualca.dto.gst.GstDocumentLineRequest;
import com.virtualca.dto.gst.GstDocumentRequest;
import com.virtualca.dto.gst.GstDocumentResponse;
import com.virtualca.dto.gst.GstReturnableLineResponse;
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

class GstCreditNoteInventoryIntegrationTest {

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
    private final UUID boxId = UUID.randomUUID();
    private final UUID whDefaultId = UUID.randomUUID();
    private final UUID whBranchId = UUID.randomUUID();
    private final UUID stockItemId = UUID.randomUUID();
    private final UUID otherItemId = UUID.randomUUID();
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

    private final Map<UUID, GstDocument> docs = new LinkedHashMap<>();
    private final Map<UUID, InventoryStockMovement> movements = new LinkedHashMap<>();
    private final Map<UUID, List<InventoryStockMovementLine>> movLines = new LinkedHashMap<>();
    private final Map<UUID, InventoryStockMovementLine> movLinesById = new LinkedHashMap<>();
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

        InventoryUnit box = new InventoryUnit();
        box.setId(boxId);
        box.setOrganizationId(orgId);
        box.setCode("BOX");
        box.setActive(true);
        when(unitRepo.findByIdAndOrganizationId(boxId, orgId)).thenReturn(Optional.of(box));

        InventoryUnitConversion boxToPcs = new InventoryUnitConversion();
        boxToPcs.setId(UUID.randomUUID());
        boxToPcs.setOrganizationId(orgId);
        boxToPcs.setFromUnitId(boxId);
        boxToPcs.setToUnitId(pcsId);
        boxToPcs.setConversionFactor(new BigDecimal("10.0000"));
        when(convRepo.findByOrganizationIdOrderByCreatedAtAsc(orgId)).thenReturn(List.of(boxToPcs));
        when(convRepo.existsByOrganizationIdAndFromUnitIdAndToUnitId(orgId, boxId, pcsId)).thenReturn(true);

        InventoryWarehouse defaultWh = new InventoryWarehouse();
        defaultWh.setId(whDefaultId);
        defaultWh.setOrganizationId(orgId);
        defaultWh.setCode("WH-MAIN");
        defaultWh.setDefault(true);
        defaultWh.setActive(true);
        when(whRepo.findByIdAndOrganizationId(whDefaultId, orgId)).thenReturn(Optional.of(defaultWh));
        when(whRepo.findByOrganizationIdAndIsDefaultTrue(orgId)).thenReturn(Optional.of(defaultWh));

        InventoryWarehouse branchWh = new InventoryWarehouse();
        branchWh.setId(whBranchId);
        branchWh.setOrganizationId(orgId);
        branchWh.setCode("WH-BR");
        branchWh.setDefault(false);
        branchWh.setActive(true);
        when(whRepo.findByIdAndOrganizationId(whBranchId, orgId)).thenReturn(Optional.of(branchWh));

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

        InventoryItem otherItem = new InventoryItem();
        otherItem.setId(otherItemId);
        otherItem.setOrganizationId(orgId);
        otherItem.setSku("SKU-BRASS");
        otherItem.setName("Brass Rod");
        otherItem.setItemType(InventoryItemType.STOCK);
        otherItem.setBaseUnitId(pcsId);
        otherItem.setInventoryAccountId(invAccId);
        otherItem.setCogsAccountId(cogsAccId);
        otherItem.setActive(true);
        when(itemRepo.findByIdAndOrganizationId(otherItemId, orgId)).thenReturn(Optional.of(otherItem));

        InventoryItem srv = new InventoryItem();
        srv.setId(serviceItemId);
        srv.setOrganizationId(orgId);
        srv.setSku("SRV-INST");
        srv.setName("Installation");
        srv.setItemType(InventoryItemType.SERVICE);
        srv.setBaseUnitId(pcsId);
        srv.setActive(true);
        when(itemRepo.findByIdAndOrganizationId(serviceItemId, orgId)).thenReturn(Optional.of(srv));
    }

    private void setupStatefulMocks() {
        when(docSeqRepo.getNextSequenceNumber(eq(orgId), anyString(), anyInt()))
                .thenAnswer(inv -> docSeqCounter++);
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
        when(docRepo.sumActiveCreditNotesForOriginalDocument(eq(orgId), any(), anyList(), anyList(), any()))
                .thenAnswer(inv -> {
                    UUID origId = inv.getArgument(1);
                    List<GstDocumentType> types = inv.getArgument(2);
                    List<GstDocumentStatus> excl = inv.getArgument(3);
                    UUID exclDocId = inv.getArgument(4);
                    return docs.values().stream()
                            .filter(d -> origId.equals(d.getOriginalDocumentId()))
                            .filter(d -> types.contains(d.getDocumentType()))
                            .filter(d -> !excl.contains(d.getStatus()))
                            .filter(d -> exclDocId == null || !exclDocId.equals(d.getId()))
                            .map(GstDocument::getGrandTotal)
                            .reduce(BigDecimal.ZERO, BigDecimal::add);
                });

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
        when(lineRepo.findActiveCreditNoteLinesByOriginalLineId(eq(orgId), any(), anyList(), anyList(), any()))
                .thenAnswer(inv -> {
                    UUID origLineId = inv.getArgument(1);
                    List<GstDocumentType> types = inv.getArgument(2);
                    List<GstDocumentStatus> excl = inv.getArgument(3);
                    UUID exclDocId = inv.getArgument(4);
                    List<GstDocumentLine> out = new ArrayList<>();
                    for (GstDocument d : docs.values()) {
                        if (!types.contains(d.getDocumentType()) || excl.contains(d.getStatus())) continue;
                        if (d.getReversalOfDocumentId() != null) continue;
                        if (exclDocId != null && exclDocId.equals(d.getId())) continue;
                        if (d.getLines() == null) continue;
                        for (GstDocumentLine l : d.getLines()) {
                            if (origLineId.equals(l.getOriginalDocumentLineId())) out.add(l);
                        }
                    }
                    return out;
                });
        when(lineRepo.findActiveCreditNoteLinesByOriginalLineIds(eq(orgId), anyList(), anyList(), anyList(), any()))
                .thenAnswer(inv -> {
                    List<UUID> origLineIds = inv.getArgument(1);
                    List<GstDocumentType> types = inv.getArgument(2);
                    List<GstDocumentStatus> excl = inv.getArgument(3);
                    UUID exclDocId = inv.getArgument(4);
                    List<GstDocumentLine> out = new ArrayList<>();
                    for (GstDocument d : docs.values()) {
                        if (!types.contains(d.getDocumentType()) || excl.contains(d.getStatus())) continue;
                        if (d.getReversalOfDocumentId() != null) continue;
                        if (exclDocId != null && exclDocId.equals(d.getId())) continue;
                        if (d.getLines() == null) continue;
                        for (GstDocumentLine l : d.getLines()) {
                            if (l.getOriginalDocumentLineId() != null && origLineIds.contains(l.getOriginalDocumentLineId())) {
                                out.add(l);
                            }
                        }
                    }
                    return out;
                });
        when(itemRepo.findAllById(anyIterable())).thenReturn(List.of(stockItem));
        when(whRepo.findAllById(anyIterable())).thenAnswer(inv ->
                whRepo.findByIdAndOrganizationId(whDefaultId, orgId).map(List::of).orElse(List.of()));
        when(unitRepo.findByOrganizationIdOrderByCodeAsc(orgId)).thenAnswer(inv ->
                unitRepo.findByIdAndOrganizationId(pcsId, orgId).map(List::of).orElse(List.of()));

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
            movLinesById.put(l.getId(), l);
            movLines.computeIfAbsent(l.getMovementId(), k -> new ArrayList<>()).removeIf(x -> x.getId().equals(l.getId()));
            movLines.get(l.getMovementId()).add(l);
            return l;
        });
        when(movLineRepo.findById(any()))
                .thenAnswer(inv -> Optional.ofNullable(movLinesById.get(inv.getArgument(0))));
        when(movLineRepo.findByOrganizationIdAndMovementIdOrderByLineNumberAsc(eq(orgId), any()))
                .thenAnswer(inv -> new ArrayList<>(movLines.getOrDefault(inv.getArgument(1), List.of())));
        when(movLineRepo.findByOrganizationIdAndMovementIdAndSourceLineId(eq(orgId), any(), any()))
                .thenAnswer(inv -> movLines.getOrDefault(inv.getArgument(1), List.of()).stream()
                        .filter(l -> inv.getArgument(2).equals(l.getSourceLineId())).findFirst());
        when(movLineRepo.findAllByOrganizationIdAndSourceLineIdIn(eq(orgId), anyList()))
                .thenAnswer(inv -> {
                    List<UUID> ids = inv.getArgument(1);
                    return movLinesById.values().stream()
                            .filter(l -> l.getSourceLineId() != null && ids.contains(l.getSourceLineId()))
                            .toList();
                });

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
        when(layerRepo.findByOrganizationIdAndSourceMovementLineId(eq(orgId), any()))
                .thenAnswer(inv -> costLayers.stream()
                        .filter(l -> inv.getArgument(1).equals(l.getSourceMovementLineId())).findFirst());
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
    void purchaseReturn_fifo_partialAndFull_noDuplicateAssetJournal() {
        GstDocumentResponse bill = postPurchase(LocalDate.of(2026, 4, 1), new BigDecimal("10"), new BigDecimal("100"), true);
        UUID origLineId = bill.getLines().get(0).getId();

        // Partial return 4 @ 100
        GstDocumentResponse pcn1 = postPurchaseCreditNote(LocalDate.of(2026, 4, 2), bill.getId(), origLineId,
                new BigDecimal("4"), new BigDecimal("100"), pcsId, true);
        assertNotNull(pcn1.getStockMovementId());
        assertNull(pcn1.getCogsJournalEntryId());
        assertEquals(InventoryMovementType.PURCHASE_RETURN, movements.get(pcn1.getStockMovementId()).getMovementType());
        assertEquals(2, postedJournals.size()); // 1 bill + 1 pcn (no duplicate inventory asset JE)

        InventoryStockBalance bal = balances.get(stockItemId + ":" + whDefaultId);
        assertEquals(0, new BigDecimal("6.0000").compareTo(bal.getQuantityOnHand()));
        assertEquals(0, new BigDecimal("600.0000").compareTo(bal.getTotalValue()));

        // Full remaining return 6 @ 100
        postPurchaseCreditNote(LocalDate.of(2026, 4, 3), bill.getId(), origLineId,
                new BigDecimal("6"), new BigDecimal("100"), pcsId, true);
        assertEquals(0, BigDecimal.ZERO.compareTo(bal.getQuantityOnHand()));
        assertEquals(0, BigDecimal.ZERO.compareTo(costLayers.get(0).getRemainingQuantity()));
    }

    @Test
    void purchaseReturn_wac_andInsufficientStockRejected() {
        invSettings.setCostingMethod(InventoryCostingMethod.WEIGHTED_AVERAGE);
        GstDocumentResponse bill = postPurchase(LocalDate.of(2026, 4, 1), new BigDecimal("5"), new BigDecimal("100"), true);
        UUID origLineId = bill.getLines().get(0).getId();

        // Partial return 2 @ 100
        postPurchaseCreditNote(LocalDate.of(2026, 4, 2), bill.getId(), origLineId,
                new BigDecimal("2"), new BigDecimal("100"), pcsId, true);
        InventoryStockBalance bal = balances.get(stockItemId + ":" + whDefaultId);
        assertEquals(0, new BigDecimal("3.0000").compareTo(bal.getQuantityOnHand()));
        assertEquals(0, new BigDecimal("300.0000").compareTo(bal.getTotalValue()));

        // Sell all 3, then try to return remaining 3 -> rejected because WAC stock is 0
        postSale(LocalDate.of(2026, 4, 3), new BigDecimal("3"), new BigDecimal("150"));
        GstDocumentRequest overStockReq = buildPurchaseCreditNoteRequest(
                LocalDate.of(2026, 4, 4), bill.getId(), origLineId, new BigDecimal("3"), new BigDecimal("100"), pcsId, true);
        GstDocumentResponse draft = gstDocumentService.createDocument(orgId, overStockReq, actorId, "ca@test.com");
        assertThrows(IllegalStateException.class,
                () -> gstDocumentService.postDocument(orgId, draft.getId(), actorId, "ca@test.com"));
    }

    @Test
    void purchaseReturn_afterFifoLayerPartiallyConsumed_allowsAvailableAndRejectsExcess() {
        GstDocumentResponse bill = postPurchase(LocalDate.of(2026, 4, 1), new BigDecimal("10"), new BigDecimal("100"), true);
        UUID origLineId = bill.getLines().get(0).getId();

        // Sell 7 pcs -> 3 remain in bill's FIFO layer
        postSale(LocalDate.of(2026, 4, 2), new BigDecimal("7"), new BigDecimal("150"));

        // Return 2 pcs -> succeeds (3 >= 2)
        postPurchaseCreditNote(LocalDate.of(2026, 4, 3), bill.getId(), origLineId,
                new BigDecimal("2"), new BigDecimal("100"), pcsId, true);
        assertEquals(0, new BigDecimal("1.0000").compareTo(costLayers.get(0).getRemainingQuantity()));

        // Return 2 more pcs (even with second bill stock available) -> rejected because bill 1's layer only has 1 left
        postPurchase(LocalDate.of(2026, 4, 4), new BigDecimal("5"), new BigDecimal("120"), true);
        GstDocumentResponse draft = gstDocumentService.createDocument(orgId,
                buildPurchaseCreditNoteRequest(LocalDate.of(2026, 4, 5), bill.getId(), origLineId,
                        new BigDecimal("2"), new BigDecimal("100"), pcsId, true),
                actorId, "ca@test.com");
        assertThrows(IllegalStateException.class,
                () -> gstDocumentService.postDocument(orgId, draft.getId(), actorId, "ca@test.com"));
    }

    @Test
    void purchaseReturn_nonRecoverableGst_reconcilesAssetValue() {
        GstDocumentResponse bill = postPurchase(LocalDate.of(2026, 4, 1), new BigDecimal("5"), new BigDecimal("100"), false);
        UUID origLineId = bill.getLines().get(0).getId();
        // Taxable 500 + 18% GST 90 = 590 -> unit cost 118.0000
        GstDocumentResponse pcn = postPurchaseCreditNote(LocalDate.of(2026, 4, 2), bill.getId(), origLineId,
                new BigDecimal("2"), new BigDecimal("100"), pcsId, false);
        assertNotNull(pcn.getStockMovementId());
        InventoryStockBalance bal = balances.get(stockItemId + ":" + whDefaultId);
        assertEquals(0, new BigDecimal("3.0000").compareTo(bal.getQuantityOnHand()));
        assertEquals(0, new BigDecimal("354.0000").compareTo(bal.getTotalValue()));
    }

    @Test
    void salesReturn_fifoAndWac_restoresOriginalIssueCostAndPostsSingleCogsReversalJournal() {
        postPurchase(LocalDate.of(2026, 4, 1), new BigDecimal("5"), new BigDecimal("100"), true);
        postPurchase(LocalDate.of(2026, 4, 2), new BigDecimal("5"), new BigDecimal("120"), true);
        // Sell 6 pcs under FIFO -> 5*100 + 1*120 = 620, avg issue cost = 103.3333
        GstDocumentResponse sale = postSale(LocalDate.of(2026, 4, 3), new BigDecimal("6"), new BigDecimal("200"));
        UUID origSaleLineId = sale.getLines().get(0).getId();

        // Partial sales return 2 pcs -> 2 * 103.3333 = 206.6666; then final return 4 pcs -> remaining 413.3334 (exact 620.0000 total!)
        GstDocumentResponse scn1 = postSalesCreditNote(LocalDate.of(2026, 4, 4), sale.getId(), origSaleLineId,
                new BigDecimal("2"), new BigDecimal("200"));
        assertNotNull(scn1.getStockMovementId());
        assertNotNull(scn1.getCogsJournalEntryId());
        assertEquals(InventoryMovementType.SALES_RETURN, movements.get(scn1.getStockMovementId()).getMovementType());

        JournalEntryRequest cogsRev1 = postedJournals.get(postedJournals.size() - 1);
        assertEquals(scn1.getDocumentNumber() + "-COGS-REV", cogsRev1.getReferenceNumber());
        assertEquals(invAccId, cogsRev1.getLines().get(0).getAccountId());
        assertEquals(0, new BigDecimal("206.6666").compareTo(cogsRev1.getLines().get(0).getDebitAmount()));
        assertEquals(cogsAccId, cogsRev1.getLines().get(1).getAccountId());

        GstDocumentResponse scn2 = postSalesCreditNote(LocalDate.of(2026, 4, 5), sale.getId(), origSaleLineId,
                new BigDecimal("4"), new BigDecimal("200"));
        JournalEntryRequest cogsRev2 = postedJournals.get(postedJournals.size() - 1);
        assertEquals(0, new BigDecimal("413.3334").compareTo(cogsRev2.getLines().get(0).getDebitAmount()));

        // WAC test
        invSettings.setCostingMethod(InventoryCostingMethod.WEIGHTED_AVERAGE);
        GstDocumentResponse saleWac = postSale(LocalDate.of(2026, 4, 6), new BigDecimal("2"), new BigDecimal("200"));
        GstDocumentResponse scnWac = postSalesCreditNote(LocalDate.of(2026, 4, 7), saleWac.getId(),
                saleWac.getLines().get(0).getId(), new BigDecimal("2"), new BigDecimal("200"));
        assertNotNull(scnWac.getCogsJournalEntryId());
    }

    @Test
    void cumulativeQuantityValidation_draftUpdatesCancelledAndReversedExcluded() {
        GstDocumentResponse bill = postPurchase(LocalDate.of(2026, 4, 1), new BigDecimal("10"), new BigDecimal("100"), true);
        UUID origLineId = bill.getLines().get(0).getId();

        // Draft 1 for 6 pcs (active)
        GstDocumentResponse draft1 = gstDocumentService.createDocument(orgId,
                buildPurchaseCreditNoteRequest(LocalDate.of(2026, 4, 2), bill.getId(), origLineId,
                        new BigDecimal("6"), new BigDecimal("100"), pcsId, true),
                actorId, "ca@test.com");

        // Update Draft 1 to 7 pcs (excludes self, 7 <= 10 succeeds)
        draft1 = gstDocumentService.updateDraftDocument(orgId, draft1.getId(),
                buildPurchaseCreditNoteRequest(LocalDate.of(2026, 4, 2), bill.getId(), origLineId,
                        new BigDecimal("7"), new BigDecimal("100"), pcsId, true),
                actorId, "ca@test.com");

        // Draft 2 for 4 pcs (price 50 so monetary total stays under grandTotal) -> 7 + 4 = 11 > 10 -> rejected by quantity cap
        assertThrows(IllegalStateException.class, () -> gstDocumentService.createDocument(orgId,
                buildPurchaseCreditNoteRequest(LocalDate.of(2026, 4, 3), bill.getId(), origLineId,
                        new BigDecimal("4"), new BigDecimal("50"), pcsId, true),
                actorId, "ca@test.com"));

        // Cancel Draft 1 -> now 0 active, so 10 pcs succeeds!
        gstDocumentService.cancelDocument(orgId, draft1.getId(), actorId, "ca@test.com");
        GstDocumentResponse pcnFull = postPurchaseCreditNote(LocalDate.of(2026, 4, 3), bill.getId(), origLineId,
                new BigDecimal("10"), new BigDecimal("100"), pcsId, true);

        // Reverse pcnFull -> excluded from cumulative active, so another return can be created
        gstDocumentService.reverseDocument(orgId, pcnFull.getId(), "Reversed", actorId, "ca@test.com");
        GstDocumentResponse pcnAfterRev = gstDocumentService.createDocument(orgId,
                buildPurchaseCreditNoteRequest(LocalDate.of(2026, 4, 4), bill.getId(), origLineId,
                        new BigDecimal("5"), new BigDecimal("100"), pcsId, true),
                actorId, "ca@test.com");
        assertNotNull(pcnAfterRev.getId());
    }

    @Test
    void validation_rejectsMissingOriginalWrongTypeWrongItemWrongWarehouseAndPreservesServiceManual() {
        GstDocumentResponse bill = postPurchase(LocalDate.of(2026, 4, 1), new BigDecimal("10"), new BigDecimal("100"), true);
        UUID origBillLineId = bill.getLines().get(0).getId();

        // Missing originalDocumentId for STOCK line
        assertThrows(IllegalArgumentException.class, () -> gstDocumentService.createDocument(orgId,
                buildPurchaseCreditNoteRequest(LocalDate.of(2026, 4, 2), null, null,
                        new BigDecimal("1"), new BigDecimal("100"), pcsId, true),
                actorId, "ca@test.com"));

        // Wrong original document type (SALES_CREDIT_NOTE pointing to PURCHASE_BILL)
        assertThrows(IllegalArgumentException.class, () -> gstDocumentService.createDocument(orgId,
                buildSalesCreditNoteRequest(LocalDate.of(2026, 4, 2), bill.getId(), origBillLineId,
                        new BigDecimal("1"), new BigDecimal("100")),
                actorId, "ca@test.com"));

        // Wrong item on credit note line
        GstDocumentRequest wrongItemReq = buildPurchaseCreditNoteRequest(
                LocalDate.of(2026, 4, 2), bill.getId(), origBillLineId, new BigDecimal("1"), new BigDecimal("100"), pcsId, true);
        wrongItemReq.getLines().get(0).setItemId(otherItemId);
        assertThrows(IllegalArgumentException.class, () -> gstDocumentService.createDocument(orgId, wrongItemReq, actorId, "ca@test.com"));

        // Wrong warehouse on credit note line
        GstDocumentRequest wrongWhReq = buildPurchaseCreditNoteRequest(
                LocalDate.of(2026, 4, 2), bill.getId(), origBillLineId, new BigDecimal("1"), new BigDecimal("100"), pcsId, true);
        wrongWhReq.getLines().get(0).setWarehouseId(whBranchId);
        assertThrows(IllegalArgumentException.class, () -> gstDocumentService.createDocument(orgId, wrongWhReq, actorId, "ca@test.com"));

        // SERVICE & manual credit-note lines work without originalDocumentId
        GstDocumentRequest srvReq = new GstDocumentRequest();
        srvReq.setDocumentType(GstDocumentType.PURCHASE_CREDIT_NOTE);
        srvReq.setDocumentDate(LocalDate.of(2026, 4, 2));
        srvReq.setPartyId(supplierId);
        GstDocumentLineRequest srvLine = new GstDocumentLineRequest();
        srvLine.setItemId(serviceItemId);
        srvLine.setDescription("Service refund");
        srvLine.setHsnSacCode("9954");
        srvLine.setQuantity(BigDecimal.ONE);
        srvLine.setUnitPrice(new BigDecimal("200"));
        srvLine.setTaxRatePercent(new BigDecimal("18.00"));
        srvLine.setAccountId(expAccId);
        srvReq.setLines(List.of(srvLine));
        GstDocumentResponse srvPosted = gstDocumentService.postDocument(
                orgId, gstDocumentService.createDocument(orgId, srvReq, actorId, "ca@test.com").getId(), actorId, "ca@test.com");
        assertNull(srvPosted.getStockMovementId());
    }

    @Test
    void reversal_purchaseAndSalesCreditNotes_andRollbackWhenReturnedStockConsumed() {
        GstDocumentResponse bill = postPurchase(LocalDate.of(2026, 4, 1), new BigDecimal("10"), new BigDecimal("100"), true);
        UUID origBillLineId = bill.getLines().get(0).getId();

        // Reverse Purchase Credit Note -> restores stock
        GstDocumentResponse pcn = postPurchaseCreditNote(LocalDate.of(2026, 4, 2), bill.getId(), origBillLineId,
                new BigDecimal("4"), new BigDecimal("100"), pcsId, true);
        gstDocumentService.reverseDocument(orgId, pcn.getId(), "Supplier rejected return", actorId, "ca@test.com");
        assertEquals(InventoryMovementStatus.REVERSED, movements.get(pcn.getStockMovementId()).getStatus());
        assertEquals(0, new BigDecimal("10.0000").compareTo(balances.get(stockItemId + ":" + whDefaultId).getQuantityOnHand()));

        // Post sale of 5 pcs, then Sales Credit Note of 3 pcs
        GstDocumentResponse sale = postSale(LocalDate.of(2026, 4, 3), new BigDecimal("5"), new BigDecimal("150"));
        GstDocumentResponse scn = postSalesCreditNote(LocalDate.of(2026, 4, 4), sale.getId(),
                sale.getLines().get(0).getId(), new BigDecimal("3"), new BigDecimal("150"));

        // Reverse untouched Sales Credit Note -> succeeds & reverses COGS-REV journal
        gstDocumentService.reverseDocument(orgId, scn.getId(), "Error", actorId, "ca@test.com");
        assertEquals(InventoryMovementStatus.REVERSED, movements.get(scn.getStockMovementId()).getStatus());
        assertTrue(reversedJournalIds.contains(scn.getCogsJournalEntryId()));

        // Post new Sales Credit Note of 3 pcs, then sell all remaining stock (8 pcs) so its restored FIFO layer is consumed!
        GstDocumentResponse scn2 = postSalesCreditNote(LocalDate.of(2026, 4, 5), sale.getId(),
                sale.getLines().get(0).getId(), new BigDecimal("3"), new BigDecimal("150"));
        postSale(LocalDate.of(2026, 4, 6), new BigDecimal("8"), new BigDecimal("150"));

        // Attempting to reverse scn2 fails & rolls back (scn2 remains POSTED, movement remains POSTED)
        assertThrows(IllegalStateException.class,
                () -> gstDocumentService.reverseDocument(orgId, scn2.getId(), "Cannot reverse", actorId, "ca@test.com"));
        assertEquals(GstDocumentStatus.POSTED, docs.get(scn2.getId()).getStatus());
        assertEquals(InventoryMovementStatus.POSTED, movements.get(scn2.getStockMovementId()).getStatus());
    }

    @Test
    void repeatedPosting_isIdempotentAndDoesNotDuplicateMovements() {
        GstDocumentResponse bill = postPurchase(LocalDate.of(2026, 4, 1), new BigDecimal("5"), new BigDecimal("100"), true);
        GstDocumentResponse pcn = postPurchaseCreditNote(LocalDate.of(2026, 4, 2), bill.getId(),
                bill.getLines().get(0).getId(), new BigDecimal("2"), new BigDecimal("100"), pcsId, true);
        int movCount = movements.size();
        int jeCount = postedJournals.size();

        GstDocumentResponse secondCall = gstDocumentService.postDocument(orgId, pcn.getId(), actorId, "ca@test.com");
        assertEquals(pcn.getStockMovementId(), secondCall.getStockMovementId());
        assertEquals(movCount, movements.size());
        assertEquals(jeCount, postedJournals.size());
    }

    @Test
    void returnableLines_tracksPartialFullCancelledDraftExclusionAndCrossOrg() {
        GstDocumentResponse bill = postPurchase(LocalDate.of(2026, 4, 1), new BigDecimal("10"), new BigDecimal("100"), true);
        UUID origBillLineId = bill.getLines().get(0).getId();

        // Post partial return of 4 pcs, plus create a DRAFT of 2 pcs
        postPurchaseCreditNote(LocalDate.of(2026, 4, 2), bill.getId(), origBillLineId,
                new BigDecimal("4"), new BigDecimal("100"), pcsId, true);
        GstDocumentResponse draftPcn = gstDocumentService.createDocument(orgId,
                buildPurchaseCreditNoteRequest(LocalDate.of(2026, 4, 3), bill.getId(), origBillLineId,
                        new BigDecimal("2"), new BigDecimal("100"), pcsId, true),
                actorId, "ca@test.com");

        // Without excludeDocumentId: 4 + 2 = 6 returned, 4 remaining
        List<GstReturnableLineResponse> withoutExcl = gstDocumentService.getReturnableLines(orgId, bill.getId(), null);
        assertEquals(1, withoutExcl.size());
        assertEquals(0, new BigDecimal("10").compareTo(withoutExcl.get(0).getOriginalQuantity()));
        assertEquals(0, new BigDecimal("6").compareTo(withoutExcl.get(0).getReturnedQuantity()));
        assertEquals(0, new BigDecimal("4").compareTo(withoutExcl.get(0).getRemainingReturnableQuantity()));
        assertNull(withoutExcl.get(0).getOriginalIssueUnitCost());

        // With excludeDocumentId = draftPcn: only 4 returned, 6 remaining
        List<GstReturnableLineResponse> withExcl = gstDocumentService.getReturnableLines(orgId, bill.getId(), draftPcn.getId());
        assertEquals(0, new BigDecimal("4").compareTo(withExcl.get(0).getReturnedQuantity()));
        assertEquals(0, new BigDecimal("6").compareTo(withExcl.get(0).getRemainingReturnableQuantity()));

        // Cross-org rejected & wrong document type (PCN as original) rejected
        assertThrows(ResourceNotFoundException.class,
                () -> gstDocumentService.getReturnableLines(UUID.randomUUID(), bill.getId(), null));
        assertThrows(IllegalStateException.class,
                () -> gstDocumentService.getReturnableLines(orgId, draftPcn.getId(), null));

        // Sales invoice exposes originalIssueUnitCost
        GstDocumentResponse sale = postSale(LocalDate.of(2026, 4, 4), new BigDecimal("3"), new BigDecimal("200"));
        List<GstReturnableLineResponse> saleLines = gstDocumentService.getReturnableLines(orgId, sale.getId(), null);
        assertEquals(0, new BigDecimal("100.0000").compareTo(saleLines.get(0).getOriginalIssueUnitCost()));
    }

    private GstDocumentResponse postPurchase(LocalDate date, BigDecimal qty, BigDecimal price, boolean itcEligible) {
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
        line.setItcEligible(itcEligible);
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

    private GstDocumentResponse postPurchaseCreditNote(LocalDate date, UUID origDocId, UUID origLineId,
                                                       BigDecimal qty, BigDecimal price, UUID unitId, boolean itcEligible) {
        GstDocumentRequest req = buildPurchaseCreditNoteRequest(date, origDocId, origLineId, qty, price, unitId, itcEligible);
        return gstDocumentService.postDocument(
                orgId, gstDocumentService.createDocument(orgId, req, actorId, "ca@test.com").getId(), actorId, "ca@test.com");
    }

    private GstDocumentRequest buildPurchaseCreditNoteRequest(LocalDate date, UUID origDocId, UUID origLineId,
                                                              BigDecimal qty, BigDecimal price, UUID unitId, boolean itcEligible) {
        GstDocumentRequest req = new GstDocumentRequest();
        req.setDocumentType(GstDocumentType.PURCHASE_CREDIT_NOTE);
        req.setDocumentDate(date);
        req.setPartyId(supplierId);
        req.setOriginalDocumentId(origDocId);
        GstDocumentLineRequest line = new GstDocumentLineRequest();
        line.setItemId(stockItemId);
        line.setOriginalDocumentLineId(origLineId);
        line.setUnitId(unitId);
        line.setDescription("Return Steel Plate");
        line.setHsnSacCode("7208");
        line.setQuantity(qty);
        line.setUnitPrice(price);
        line.setTaxRatePercent(new BigDecimal("18.00"));
        line.setAccountId(invAccId);
        line.setItcEligible(itcEligible);
        req.setLines(List.of(line));
        return req;
    }

    private GstDocumentResponse postSalesCreditNote(LocalDate date, UUID origDocId, UUID origLineId,
                                                    BigDecimal qty, BigDecimal price) {
        GstDocumentRequest req = buildSalesCreditNoteRequest(date, origDocId, origLineId, qty, price);
        return gstDocumentService.postDocument(
                orgId, gstDocumentService.createDocument(orgId, req, actorId, "ca@test.com").getId(), actorId, "ca@test.com");
    }

    private GstDocumentRequest buildSalesCreditNoteRequest(LocalDate date, UUID origDocId, UUID origLineId,
                                                           BigDecimal qty, BigDecimal price) {
        GstDocumentRequest req = new GstDocumentRequest();
        req.setDocumentType(GstDocumentType.SALES_CREDIT_NOTE);
        req.setDocumentDate(date);
        req.setPartyId(customerId);
        req.setOriginalDocumentId(origDocId);
        GstDocumentLineRequest line = new GstDocumentLineRequest();
        line.setItemId(stockItemId);
        line.setOriginalDocumentLineId(origLineId);
        line.setDescription("Sales Return Steel Plate");
        line.setHsnSacCode("7208");
        line.setQuantity(qty);
        line.setUnitPrice(price);
        line.setTaxRatePercent(new BigDecimal("18.00"));
        line.setAccountId(salesAccId);
        req.setLines(List.of(line));
        return req;
    }
}
