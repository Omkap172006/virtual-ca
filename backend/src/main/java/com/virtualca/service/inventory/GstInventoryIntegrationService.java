package com.virtualca.service.inventory;

import com.virtualca.dto.accounting.JournalEntryLineRequest;
import com.virtualca.dto.accounting.JournalEntryRequest;
import com.virtualca.dto.accounting.JournalEntryResponse;
import com.virtualca.dto.gst.GstDocumentLineRequest;
import com.virtualca.dto.gst.GstDocumentLineResponse;
import com.virtualca.dto.gst.GstDocumentResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.gst.GstDocument;
import com.virtualca.model.gst.GstDocumentLine;
import com.virtualca.model.gst.GstDocumentStatus;
import com.virtualca.model.gst.GstDocumentType;
import com.virtualca.model.inventory.InventoryItem;
import com.virtualca.model.inventory.InventoryItemType;
import com.virtualca.model.inventory.InventoryMovementStatus;
import com.virtualca.model.inventory.InventoryMovementType;
import com.virtualca.model.inventory.InventoryStockMovement;
import com.virtualca.model.inventory.InventoryUnit;
import com.virtualca.model.inventory.InventoryWarehouse;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.inventory.InventoryItemRepository;
import com.virtualca.repository.inventory.InventoryStockMovementRepository;
import com.virtualca.repository.inventory.InventoryUnitConversionRepository;
import com.virtualca.repository.inventory.InventoryUnitRepository;
import com.virtualca.repository.inventory.InventoryWarehouseRepository;
import com.virtualca.service.accounting.DoubleEntryAccountingEngine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class GstInventoryIntegrationService {

    private final InventoryItemRepository itemRepository;
    private final InventoryWarehouseRepository warehouseRepository;
    private final InventoryUnitRepository unitRepository;
    private final InventoryUnitConversionRepository conversionRepository;
    private final InventoryStockMovementRepository movementRepository;
    private final ChartOfAccountRepository accountRepository;
    private final InventoryMovementService movementService;
    private final DoubleEntryAccountingEngine accountingEngine;

    public GstInventoryIntegrationService(InventoryItemRepository itemRepository,
                                          InventoryWarehouseRepository warehouseRepository,
                                          InventoryUnitRepository unitRepository,
                                          InventoryUnitConversionRepository conversionRepository,
                                          InventoryStockMovementRepository movementRepository,
                                          ChartOfAccountRepository accountRepository,
                                          InventoryMovementService movementService,
                                          DoubleEntryAccountingEngine accountingEngine) {
        this.itemRepository = itemRepository;
        this.warehouseRepository = warehouseRepository;
        this.unitRepository = unitRepository;
        this.conversionRepository = conversionRepository;
        this.movementRepository = movementRepository;
        this.accountRepository = accountRepository;
        this.movementService = movementService;
        this.accountingEngine = accountingEngine;
    }

    @Transactional(readOnly = true)
    public void validateAndPrepareLines(UUID organizationId,
                                        GstDocumentType docType,
                                        List<GstDocumentLineRequest> lineReqs,
                                        List<GstDocumentLine> docLines) {
        if (lineReqs == null || docLines == null || lineReqs.size() != docLines.size()) {
            return;
        }
        for (int i = 0; i < lineReqs.size(); i++) {
            GstDocumentLineRequest req = lineReqs.get(i);
            GstDocumentLine line = docLines.get(i);

            if (req.getItemId() == null) {
                if (req.getWarehouseId() != null || req.getUnitId() != null) {
                    throw new IllegalArgumentException("warehouseId and unitId can only be specified when itemId is provided");
                }
                continue;
            }

            InventoryItem item = itemRepository.findByIdAndOrganizationId(req.getItemId(), organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Inventory item not found in organization"));
            if (!item.isActive()) {
                throw new IllegalStateException("Inventory item " + item.getSku() + " is inactive");
            }
            line.setItemId(item.getId());

            if (item.getItemType() == InventoryItemType.SERVICE) {
                if (req.getWarehouseId() != null) {
                    throw new IllegalArgumentException("Warehouse cannot be specified for SERVICE item " + item.getSku());
                }
                if (req.getUnitId() != null) {
                    validateActiveUnit(organizationId, req.getUnitId());
                    line.setUnitId(req.getUnitId());
                } else {
                    line.setUnitId(item.getBaseUnitId());
                }
                continue;
            }

            // STOCK item validation & resolution
            validateStockLineAccount(organizationId, docType, line.getAccountId(), item.getSku());

            UUID resolvedWarehouseId;
            if (req.getWarehouseId() != null) {
                InventoryWarehouse wh = warehouseRepository.findByIdAndOrganizationId(req.getWarehouseId(), organizationId)
                        .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found in organization"));
                if (!wh.isActive()) {
                    throw new IllegalStateException("Warehouse " + wh.getCode() + " is inactive");
                }
                resolvedWarehouseId = wh.getId();
            } else {
                InventoryWarehouse defaultWh = warehouseRepository.findByOrganizationIdAndIsDefaultTrue(organizationId)
                        .filter(InventoryWarehouse::isActive)
                        .orElseThrow(() -> new IllegalStateException(
                                "No active default warehouse configured for organization; specify warehouseId on stock line"));
                resolvedWarehouseId = defaultWh.getId();
            }
            line.setWarehouseId(resolvedWarehouseId);

            UUID effectiveUnitId = req.getUnitId() != null ? req.getUnitId() : item.getBaseUnitId();
            validateActiveUnit(organizationId, effectiveUnitId);
            if (!effectiveUnitId.equals(item.getBaseUnitId())
                    && !conversionRepository.existsByOrganizationIdAndFromUnitIdAndToUnitId(
                            organizationId, effectiveUnitId, item.getBaseUnitId())) {
                throw new IllegalArgumentException(
                        "No unit conversion defined for item " + item.getSku() + " to base unit");
            }
            line.setUnitId(effectiveUnitId);
        }
    }

    @Transactional
    public PostingResult handleDocumentPosted(UUID organizationId,
                                              GstDocument doc,
                                              List<GstDocumentLine> lines,
                                              UUID actorUserId,
                                              String actorEmail) {
        if (doc.getDocumentType() != GstDocumentType.PURCHASE_BILL
                && doc.getDocumentType() != GstDocumentType.SALES_INVOICE) {
            return new PostingResult(null, null);
        }

        List<GstDocumentLine> stockLines = new ArrayList<>();
        for (GstDocumentLine line : lines) {
            if (line.getItemId() == null) {
                continue;
            }
            InventoryItem item = itemRepository.findByIdAndOrganizationId(line.getItemId(), organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Inventory item not found in organization"));
            if (item.getItemType() == InventoryItemType.STOCK) {
                if (line.getWarehouseId() == null) {
                    InventoryWarehouse defaultWh = warehouseRepository.findByOrganizationIdAndIsDefaultTrue(organizationId)
                            .filter(InventoryWarehouse::isActive)
                            .orElseThrow(() -> new IllegalStateException(
                                    "No active default warehouse configured for stock line"));
                    line.setWarehouseId(defaultWh.getId());
                }
                stockLines.add(line);
            }
        }

        if (stockLines.isEmpty()) {
            return new PostingResult(null, null);
        }

        if (doc.getDocumentType() == GstDocumentType.PURCHASE_BILL) {
            List<InventoryMovementService.GstReceiptLineInput> inputs = new ArrayList<>();
            for (GstDocumentLine l : stockLines) {
                BigDecimal assetValue = nz(l.getTaxableValue());
                if (!l.isItcEligible()) {
                    assetValue = assetValue
                            .add(nz(l.getCgstAmount()))
                            .add(nz(l.getSgstAmount()))
                            .add(nz(l.getIgstAmount()))
                            .add(nz(l.getCessAmount()));
                }
                inputs.add(new InventoryMovementService.GstReceiptLineInput(
                        l.getId(), l.getItemId(), l.getWarehouseId(), l.getUnitId(),
                        l.getQuantity(), assetValue));
            }
            InventoryStockMovement mov = movementService.postGstPurchaseReceipt(
                    organizationId, doc.getId(), doc.getDocumentNumber(), doc.getDocumentDate(),
                    inputs, actorUserId, actorEmail);
            return new PostingResult(mov.getId(), null);
        } else {
            List<InventoryMovementService.GstIssueLineInput> inputs = new ArrayList<>();
            for (GstDocumentLine l : stockLines) {
                inputs.add(new InventoryMovementService.GstIssueLineInput(
                        l.getId(), l.getItemId(), l.getWarehouseId(), l.getUnitId(), l.getQuantity()));
            }
            InventoryMovementService.GstSalesIssueResult result = movementService.postGstSalesIssue(
                    organizationId, doc.getId(), doc.getDocumentNumber(), doc.getDocumentDate(),
                    inputs, actorUserId, actorEmail);

            List<JournalEntryLineRequest> jeLines = new ArrayList<>();
            for (InventoryMovementService.GstCostedIssueLine cl : result.costedLines()) {
                if (cl.totalCost() != null && cl.totalCost().compareTo(BigDecimal.ZERO) > 0) {
                    jeLines.add(new JournalEntryLineRequest(
                            cl.cogsAccountId(), cl.totalCost(), BigDecimal.ZERO,
                            "COGS: " + cl.itemName() + " (" + doc.getDocumentNumber() + ")"));
                    jeLines.add(new JournalEntryLineRequest(
                            cl.inventoryAccountId(), BigDecimal.ZERO, cl.totalCost(),
                            "Inventory issue: " + cl.itemName() + " (" + doc.getDocumentNumber() + ")"));
                }
            }

            UUID cogsJeId = null;
            if (!jeLines.isEmpty()) {
                JournalEntryResponse cogsJe = accountingEngine.createJournalEntry(
                        organizationId,
                        new JournalEntryRequest(
                                doc.getDocumentDate(),
                                doc.getDocumentNumber() + "-COGS",
                                "COGS for Sales Invoice " + doc.getDocumentNumber(),
                                true,
                                jeLines
                        ),
                        actorUserId,
                        actorEmail);
                cogsJeId = cogsJe.getId();
                movementService.attachGstCogsJournal(organizationId, result.movement().getId(), cogsJeId);
            }
            return new PostingResult(result.movement().getId(), cogsJeId);
        }
    }

    @Transactional
    public void handleDocumentReversed(UUID organizationId,
                                       GstDocument original,
                                       String reason,
                                       UUID actorUserId,
                                       String actorEmail) {
        if (original.getDocumentType() != GstDocumentType.PURCHASE_BILL
                && original.getDocumentType() != GstDocumentType.SALES_INVOICE) {
            return;
        }
        Optional<InventoryStockMovement> linked = movementRepository
                .findByOrganizationIdAndSourceTypeAndSourceIdAndMovementTypeNot(
                        organizationId,
                        InventoryMovementService.SOURCE_GST_DOCUMENT,
                        original.getId(),
                        InventoryMovementType.REVERSAL);
        if (linked.isPresent() && linked.get().getStatus() == InventoryMovementStatus.POSTED) {
            movementService.reverseMovement(organizationId, linked.get().getId(), reason, actorUserId, actorEmail);
        }
    }

    @Transactional(readOnly = true)
    public void enrichResponses(UUID organizationId, List<GstDocumentResponse> responses) {
        if (responses == null || responses.isEmpty()) {
            return;
        }
        Map<UUID, InventoryItem> items = new HashMap<>();
        Map<UUID, InventoryWarehouse> warehouses = new HashMap<>();
        Map<UUID, InventoryUnit> units = new HashMap<>();

        for (GstDocumentResponse r : responses) {
            if (r.getStatus() == GstDocumentStatus.POSTED || r.getStatus() == GstDocumentStatus.REVERSED) {
                movementRepository.findByOrganizationIdAndSourceTypeAndSourceIdAndMovementTypeNot(
                                organizationId,
                                InventoryMovementService.SOURCE_GST_DOCUMENT,
                                r.getId(),
                                InventoryMovementType.REVERSAL)
                        .ifPresent(m -> {
                            r.setStockMovementId(m.getId());
                            if (m.getMovementType() == InventoryMovementType.SALES_ISSUE) {
                                r.setCogsJournalEntryId(m.getJournalEntryId());
                            }
                        });
            }
            if (r.getLines() == null) continue;
            for (GstDocumentLineResponse lr : r.getLines()) {
                if (lr.getItemId() != null) {
                    InventoryItem item = items.computeIfAbsent(lr.getItemId(),
                            id -> itemRepository.findByIdAndOrganizationId(id, organizationId).orElse(null));
                    if (item != null) {
                        lr.setItemSku(item.getSku());
                        lr.setItemName(item.getName());
                    }
                }
                if (lr.getWarehouseId() != null) {
                    InventoryWarehouse wh = warehouses.computeIfAbsent(lr.getWarehouseId(),
                            id -> warehouseRepository.findByIdAndOrganizationId(id, organizationId).orElse(null));
                    if (wh != null) {
                        lr.setWarehouseCode(wh.getCode());
                    }
                }
                if (lr.getUnitId() != null) {
                    InventoryUnit unit = units.computeIfAbsent(lr.getUnitId(),
                            id -> unitRepository.findByIdAndOrganizationId(id, organizationId).orElse(null));
                    if (unit != null) {
                        lr.setUnitCode(unit.getCode());
                    }
                }
            }
        }
    }

    private void validateActiveUnit(UUID organizationId, UUID unitId) {
        InventoryUnit unit = unitRepository.findByIdAndOrganizationId(unitId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Inventory unit not found in organization"));
        if (!unit.isActive()) {
            throw new IllegalStateException("Inventory unit " + unit.getCode() + " is inactive");
        }
    }

    private void validateStockLineAccount(UUID organizationId, GstDocumentType docType, UUID accountId, String sku) {
        if (accountId == null) {
            return;
        }
        ChartOfAccount account = accountRepository.findById(accountId)
                .filter(a -> organizationId.equals(a.getOrganizationId()))
                .orElseThrow(() -> new ResourceNotFoundException("Ledger account not found"));
        if (docType == GstDocumentType.PURCHASE_BILL || docType == GstDocumentType.PURCHASE_DEBIT_NOTE) {
            if (account.getAccountType() != AccountType.ASSET) {
                throw new IllegalArgumentException(
                        "Purchase stock line for item " + sku + " must use an ASSET (Inventory) account");
            }
        } else if (docType == GstDocumentType.SALES_INVOICE) {
            if (account.getAccountType() != AccountType.REVENUE) {
                throw new IllegalArgumentException(
                        "Sales stock line for item " + sku + " must use a REVENUE account");
            }
        }
    }

    private static BigDecimal nz(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    public record PostingResult(UUID stockMovementId, UUID cogsJournalEntryId) {}
}
