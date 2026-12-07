package com.virtualca.service.inventory;

import com.virtualca.dto.accounting.JournalEntryLineRequest;
import com.virtualca.dto.accounting.JournalEntryRequest;
import com.virtualca.dto.accounting.JournalEntryResponse;
import com.virtualca.dto.gst.GstDocumentLineRequest;
import com.virtualca.dto.gst.GstDocumentLineResponse;
import com.virtualca.dto.gst.GstDocumentResponse;
import com.virtualca.dto.gst.GstReturnableLineResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.gst.GstDebitAdjustmentMode;
import com.virtualca.model.gst.GstDocument;
import com.virtualca.model.gst.GstDocumentLine;
import com.virtualca.model.gst.GstDocumentStatus;
import com.virtualca.model.gst.GstDocumentType;
import com.virtualca.model.inventory.InventoryItem;
import com.virtualca.model.inventory.InventoryItemType;
import com.virtualca.model.inventory.InventoryMovementStatus;
import com.virtualca.model.inventory.InventoryMovementType;
import com.virtualca.model.inventory.InventoryStockMovement;
import com.virtualca.model.inventory.InventoryStockMovementLine;
import com.virtualca.model.inventory.InventoryUnit;
import com.virtualca.model.inventory.InventoryUnitConversion;
import com.virtualca.model.inventory.InventoryWarehouse;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.gst.GstDocumentLineRepository;
import com.virtualca.repository.gst.GstDocumentRepository;
import com.virtualca.repository.inventory.InventoryItemRepository;
import com.virtualca.repository.inventory.InventoryStockMovementLineRepository;
import com.virtualca.repository.inventory.InventoryStockMovementRepository;
import com.virtualca.repository.inventory.InventoryUnitConversionRepository;
import com.virtualca.repository.inventory.InventoryUnitRepository;
import com.virtualca.repository.inventory.InventoryWarehouseRepository;
import com.virtualca.service.accounting.DoubleEntryAccountingEngine;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
    private final InventoryStockMovementLineRepository movementLineRepository;
    private final GstDocumentRepository documentRepository;
    private final GstDocumentLineRepository documentLineRepository;
    private final ChartOfAccountRepository accountRepository;
    private final InventoryMovementService movementService;
    private final DoubleEntryAccountingEngine accountingEngine;

    @Autowired
    public GstInventoryIntegrationService(InventoryItemRepository itemRepository,
                                          InventoryWarehouseRepository warehouseRepository,
                                          InventoryUnitRepository unitRepository,
                                          InventoryUnitConversionRepository conversionRepository,
                                          InventoryStockMovementRepository movementRepository,
                                          InventoryStockMovementLineRepository movementLineRepository,
                                          GstDocumentRepository documentRepository,
                                          GstDocumentLineRepository documentLineRepository,
                                          ChartOfAccountRepository accountRepository,
                                          InventoryMovementService movementService,
                                          DoubleEntryAccountingEngine accountingEngine) {
        this.itemRepository = itemRepository;
        this.warehouseRepository = warehouseRepository;
        this.unitRepository = unitRepository;
        this.conversionRepository = conversionRepository;
        this.movementRepository = movementRepository;
        this.movementLineRepository = movementLineRepository;
        this.documentRepository = documentRepository;
        this.documentLineRepository = documentLineRepository;
        this.accountRepository = accountRepository;
        this.movementService = movementService;
        this.accountingEngine = accountingEngine;
    }

    @Transactional(readOnly = true)
    public void validateAndPrepareLines(UUID organizationId,
                                        GstDocumentType docType,
                                        UUID originalDocumentId,
                                        UUID currentDocumentId,
                                        List<GstDocumentLineRequest> lineReqs,
                                        List<GstDocumentLine> docLines) {
        if (lineReqs == null || docLines == null || lineReqs.size() != docLines.size()) {
            return;
        }
        boolean isCreditNote = docType == GstDocumentType.PURCHASE_CREDIT_NOTE
                || docType == GstDocumentType.SALES_CREDIT_NOTE;
        boolean isDebitNote = docType == GstDocumentType.PURCHASE_DEBIT_NOTE
                || docType == GstDocumentType.SALES_DEBIT_NOTE;
        Map<UUID, BigDecimal> pendingReturnQtyByOrigLine = new HashMap<>();

        for (int i = 0; i < lineReqs.size(); i++) {
            GstDocumentLineRequest req = lineReqs.get(i);
            GstDocumentLine line = docLines.get(i);
            GstDebitAdjustmentMode debitMode = isDebitNote
                    ? (req.getDebitAdjustmentMode() != null ? req.getDebitAdjustmentMode() : GstDebitAdjustmentMode.VALUE_ONLY)
                    : null;
            line.setDebitAdjustmentMode(debitMode);

            if (req.getItemId() == null) {
                if (isDebitNote && debitMode == GstDebitAdjustmentMode.QUANTITY_ADDITION) {
                    throw new IllegalArgumentException("Manual lines cannot use QUANTITY_ADDITION");
                }
                if (req.getWarehouseId() != null || req.getUnitId() != null) {
                    throw new IllegalArgumentException("warehouseId and unitId can only be specified when itemId is provided");
                }
                if (req.getOriginalDocumentLineId() != null) {
                    line.setOriginalDocumentLineId(req.getOriginalDocumentLineId());
                }
                continue;
            }

            InventoryItem item = itemRepository.findByIdAndOrganizationId(req.getItemId(), organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Inventory item not found in organization"));
            if (!item.isActive()) {
                throw new IllegalStateException("Inventory item " + item.getSku() + " is inactive");
            }
            line.setItemId(item.getId());

            if (item.getItemType() == InventoryItemType.SERVICE
                    || item.getItemType() == InventoryItemType.NON_STOCK) {
                if (isDebitNote && debitMode == GstDebitAdjustmentMode.QUANTITY_ADDITION) {
                    throw new IllegalArgumentException(
                            item.getItemType() + " items cannot use QUANTITY_ADDITION");
                }
                if (req.getWarehouseId() != null) {
                    throw new IllegalArgumentException(
                            "Warehouse cannot be specified for " + item.getItemType() + " item " + item.getSku());
                }
                if (req.getUnitId() != null) {
                    validateActiveUnit(organizationId, req.getUnitId());
                    line.setUnitId(req.getUnitId());
                } else {
                    line.setUnitId(item.getBaseUnitId());
                }
                line.setOriginalDocumentLineId(req.getOriginalDocumentLineId());
                continue;
            }

            // STOCK item
            if (isDebitNote && debitMode == GstDebitAdjustmentMode.VALUE_ONLY) {
                if (req.getWarehouseId() != null) {
                    throw new IllegalArgumentException(
                            "Warehouse cannot be specified for VALUE_ONLY debit note line");
                }
                validateValueOnlyDebitNoteAccount(organizationId, docType, line.getAccountId(), item.getSku());
                if (req.getUnitId() != null) {
                    validateActiveUnit(organizationId, req.getUnitId());
                    line.setUnitId(req.getUnitId());
                } else {
                    line.setUnitId(item.getBaseUnitId());
                }
                line.setOriginalDocumentLineId(req.getOriginalDocumentLineId());
                continue;
            }

            // STOCK item inventory-linked validation & resolution
            validateStockLineAccount(organizationId, docType, line.getAccountId(), item.getSku());

            UUID resolvedWarehouseId = resolveWarehouseId(organizationId, req.getWarehouseId());
            line.setWarehouseId(resolvedWarehouseId);

            UUID effectiveUnitId = req.getUnitId() != null ? req.getUnitId() : item.getBaseUnitId();
            validateActiveUnit(organizationId, effectiveUnitId);
            BigDecimal currentBaseQty = movementService.convertToBaseUnit(
                    organizationId, line.getQuantity(), effectiveUnitId, item.getBaseUnitId());
            line.setUnitId(effectiveUnitId);

            if (isCreditNote) {
                line.setOriginalDocumentLineId(req.getOriginalDocumentLineId());
                validateStockCreditNoteLine(
                        organizationId, docType, originalDocumentId, currentDocumentId,
                        item, line, currentBaseQty, pendingReturnQtyByOrigLine);
            } else if (isDebitNote) {
                line.setOriginalDocumentLineId(req.getOriginalDocumentLineId());
                validateStockDebitNoteQuantityLine(organizationId, docType, originalDocumentId, item, line);
            }
        }
    }

    @Transactional(readOnly = true)
    public void validateDebitNoteLinesForPosting(UUID organizationId,
                                                 GstDocument doc,
                                                 List<GstDocumentLine> lines) {
        if (doc.getDocumentType() != GstDocumentType.PURCHASE_DEBIT_NOTE
                && doc.getDocumentType() != GstDocumentType.SALES_DEBIT_NOTE) {
            return;
        }
        for (GstDocumentLine line : lines) {
            GstDebitAdjustmentMode mode = line.getDebitAdjustmentMode() != null
                    ? line.getDebitAdjustmentMode()
                    : GstDebitAdjustmentMode.VALUE_ONLY;
            if (mode == GstDebitAdjustmentMode.VALUE_ONLY) {
                continue;
            }
            if (line.getItemId() == null) {
                throw new IllegalArgumentException("Manual lines cannot use QUANTITY_ADDITION");
            }
            InventoryItem item = itemRepository.findByIdAndOrganizationId(line.getItemId(), organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Inventory item not found in organization"));
            if (item.getItemType() != InventoryItemType.STOCK) {
                throw new IllegalArgumentException(item.getItemType() + " items cannot use QUANTITY_ADDITION");
            }
            validateStockDebitNoteQuantityLine(organizationId, doc.getDocumentType(), doc.getOriginalDocumentId(), item, line);
        }
    }

    @Transactional(readOnly = true)
    public void validateCreditNoteLinesForPosting(UUID organizationId,
                                                  GstDocument doc,
                                                  List<GstDocumentLine> lines) {
        if (doc.getDocumentType() != GstDocumentType.PURCHASE_CREDIT_NOTE
                && doc.getDocumentType() != GstDocumentType.SALES_CREDIT_NOTE) {
            return;
        }
        Map<UUID, BigDecimal> pendingReturnQtyByOrigLine = new HashMap<>();
        for (GstDocumentLine line : lines) {
            if (line.getItemId() == null) continue;
            InventoryItem item = itemRepository.findByIdAndOrganizationId(line.getItemId(), organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Inventory item not found in organization"));
            if (item.getItemType() != InventoryItemType.STOCK) continue;
            UUID effectiveUnitId = line.getUnitId() != null ? line.getUnitId() : item.getBaseUnitId();
            BigDecimal currentBaseQty = movementService.convertToBaseUnit(
                    organizationId, line.getQuantity(), effectiveUnitId, item.getBaseUnitId());
            validateStockCreditNoteLine(
                    organizationId, doc.getDocumentType(), doc.getOriginalDocumentId(), doc.getId(),
                    item, line, currentBaseQty, pendingReturnQtyByOrigLine);
        }
    }

    @Transactional
    public PostingResult handleDocumentPosted(UUID organizationId,
                                              GstDocument doc,
                                              List<GstDocumentLine> lines,
                                              UUID actorUserId,
                                              String actorEmail) {
        GstDocumentType docType = doc.getDocumentType();
        if (docType != GstDocumentType.PURCHASE_BILL
                && docType != GstDocumentType.SALES_INVOICE
                && docType != GstDocumentType.PURCHASE_CREDIT_NOTE
                && docType != GstDocumentType.SALES_CREDIT_NOTE
                && docType != GstDocumentType.PURCHASE_DEBIT_NOTE
                && docType != GstDocumentType.SALES_DEBIT_NOTE) {
            return new PostingResult(null, null);
        }

        boolean isDebitNote = docType == GstDocumentType.PURCHASE_DEBIT_NOTE
                || docType == GstDocumentType.SALES_DEBIT_NOTE;
        List<GstDocumentLine> stockLines = new ArrayList<>();
        Map<UUID, InventoryItem> stockItems = new HashMap<>();
        for (GstDocumentLine line : lines) {
            if (line.getItemId() == null) continue;
            if (isDebitNote && line.getDebitAdjustmentMode() != GstDebitAdjustmentMode.QUANTITY_ADDITION) {
                continue;
            }
            InventoryItem item = itemRepository.findByIdAndOrganizationId(line.getItemId(), organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Inventory item not found in organization"));
            if (item.getItemType() == InventoryItemType.STOCK) {
                if (line.getWarehouseId() == null) {
                    line.setWarehouseId(resolveWarehouseId(organizationId, null));
                }
                stockLines.add(line);
                stockItems.put(item.getId(), item);
            }
        }

        if (stockLines.isEmpty()) {
            return new PostingResult(null, null);
        }

        if (docType == GstDocumentType.PURCHASE_BILL || docType == GstDocumentType.PURCHASE_DEBIT_NOTE) {
            List<InventoryMovementService.GstReceiptLineInput> inputs = new ArrayList<>();
            for (GstDocumentLine l : stockLines) {
                inputs.add(new InventoryMovementService.GstReceiptLineInput(
                        l.getId(), l.getItemId(), l.getWarehouseId(), l.getUnitId(),
                        l.getQuantity(), computeAssetValue(l)));
            }
            InventoryStockMovement mov = movementService.postGstPurchaseReceipt(
                    organizationId, doc.getId(), doc.getDocumentNumber(), doc.getDocumentDate(),
                    inputs, actorUserId, actorEmail);
            return new PostingResult(mov.getId(), null);
        }

        if (docType == GstDocumentType.SALES_INVOICE || docType == GstDocumentType.SALES_DEBIT_NOTE) {
            List<InventoryMovementService.GstIssueLineInput> inputs = new ArrayList<>();
            for (GstDocumentLine l : stockLines) {
                inputs.add(new InventoryMovementService.GstIssueLineInput(
                        l.getId(), l.getItemId(), l.getWarehouseId(), l.getUnitId(), l.getQuantity()));
            }
            InventoryMovementService.GstSalesIssueResult result = movementService.postGstSalesIssue(
                    organizationId, doc.getId(), doc.getDocumentNumber(), doc.getDocumentDate(),
                    inputs, actorUserId, actorEmail);
            UUID cogsJeId = postCogsJournal(
                    organizationId, doc, result.movement(), result.costedLines(), false, actorUserId, actorEmail);
            return new PostingResult(result.movement().getId(), cogsJeId);
        }

        // Credit Notes (PURCHASE_CREDIT_NOTE / SALES_CREDIT_NOTE)
        InventoryStockMovement origMov = movementRepository
                .findByOrganizationIdAndSourceTypeAndSourceIdAndMovementTypeNot(
                        organizationId, InventoryMovementService.SOURCE_GST_DOCUMENT,
                        doc.getOriginalDocumentId(), InventoryMovementType.REVERSAL)
                .filter(m -> m.getStatus() == InventoryMovementStatus.POSTED)
                .orElseThrow(() -> new IllegalStateException("Original posted inventory movement not found"));

        if (docType == GstDocumentType.PURCHASE_CREDIT_NOTE) {
            List<InventoryMovementService.GstPurchaseReturnLineInput> inputs = new ArrayList<>();
            for (GstDocumentLine l : stockLines) {
                InventoryStockMovementLine origMovLine = movementLineRepository
                        .findByOrganizationIdAndMovementIdAndSourceLineId(
                                organizationId, origMov.getId(), l.getOriginalDocumentLineId())
                        .orElseThrow(() -> new IllegalStateException("Original purchase movement line not found"));
                ReturnRemainder rem = computeReturnRemainder(organizationId, l.getOriginalDocumentLineId(), origMovLine);
                inputs.add(new InventoryMovementService.GstPurchaseReturnLineInput(
                        l.getId(), origMovLine.getId(), l.getItemId(), l.getWarehouseId(), l.getUnitId(),
                        l.getQuantity(), computeAssetValue(l), rem.remainingQty(), rem.remainingValue()));
            }
            InventoryStockMovement mov = movementService.postGstPurchaseReturn(
                    organizationId, doc.getId(), doc.getDocumentNumber(), doc.getDocumentDate(),
                    inputs, actorUserId, actorEmail);
            return new PostingResult(mov.getId(), null);
        } else {
            List<InventoryMovementService.GstSalesReturnLineInput> inputs = new ArrayList<>();
            for (GstDocumentLine l : stockLines) {
                InventoryStockMovementLine origMovLine = movementLineRepository
                        .findByOrganizationIdAndMovementIdAndSourceLineId(
                                organizationId, origMov.getId(), l.getOriginalDocumentLineId())
                        .orElseThrow(() -> new IllegalStateException("Original sales issue movement line not found"));
                ReturnRemainder rem = computeReturnRemainder(organizationId, l.getOriginalDocumentLineId(), origMovLine);
                inputs.add(new InventoryMovementService.GstSalesReturnLineInput(
                        l.getId(), origMovLine.getId(), l.getItemId(), l.getWarehouseId(), l.getUnitId(),
                        l.getQuantity(), rem.remainingQty(), rem.remainingValue()));
            }
            InventoryMovementService.GstSalesIssueResult result = movementService.postGstSalesReturn(
                    organizationId, doc.getId(), doc.getDocumentNumber(), doc.getDocumentDate(),
                    inputs, actorUserId, actorEmail);
            UUID cogsJeId = postCogsJournal(
                    organizationId, doc, result.movement(), result.costedLines(), true, actorUserId, actorEmail);
            return new PostingResult(result.movement().getId(), cogsJeId);
        }
    }

    @Transactional
    public void handleDocumentReversed(UUID organizationId,
                                       GstDocument original,
                                       String reason,
                                       UUID actorUserId,
                                       String actorEmail) {
        GstDocumentType t = original.getDocumentType();
        if (t != GstDocumentType.PURCHASE_BILL
                && t != GstDocumentType.SALES_INVOICE
                && t != GstDocumentType.PURCHASE_CREDIT_NOTE
                && t != GstDocumentType.SALES_CREDIT_NOTE
                && t != GstDocumentType.PURCHASE_DEBIT_NOTE
                && t != GstDocumentType.SALES_DEBIT_NOTE) {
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
    public List<GstReturnableLineResponse> getReturnableLines(UUID organizationId,
                                                            GstDocument origDoc,
                                                            List<GstDocumentLine> origLines,
                                                            UUID excludeDocumentId) {
        if (origLines == null || origLines.isEmpty()) {
            return List.of();
        }

        List<UUID> origLineIds = origLines.stream().map(GstDocumentLine::getId).toList();
        List<GstDocumentLine> activeCreditLines = documentLineRepository.findActiveCreditNoteLinesByOriginalLineIds(
                organizationId,
                origLineIds,
                List.of(GstDocumentType.PURCHASE_CREDIT_NOTE, GstDocumentType.SALES_CREDIT_NOTE),
                List.of(GstDocumentStatus.CANCELLED, GstDocumentStatus.REVERSED),
                excludeDocumentId);

        Map<UUID, List<GstDocumentLine>> creditLinesByOrigId = new HashMap<>();
        for (GstDocumentLine acl : activeCreditLines) {
            creditLinesByOrigId.computeIfAbsent(acl.getOriginalDocumentLineId(), k -> new ArrayList<>()).add(acl);
        }

        // Batch-load original movement & lines (at most 2 queries)
        Map<UUID, InventoryStockMovementLine> origMovLinesByDocLineId = new HashMap<>();
        movementRepository.findByOrganizationIdAndSourceTypeAndSourceIdAndMovementTypeNot(
                        organizationId,
                        InventoryMovementService.SOURCE_GST_DOCUMENT,
                        origDoc.getId(),
                        InventoryMovementType.REVERSAL)
                .filter(m -> m.getStatus() == InventoryMovementStatus.POSTED)
                .ifPresent(origMov -> {
                    for (InventoryStockMovementLine ml : movementLineRepository
                            .findByOrganizationIdAndMovementIdOrderByLineNumberAsc(organizationId, origMov.getId())) {
                        if (ml.getSourceLineId() != null) {
                            origMovLinesByDocLineId.put(ml.getSourceLineId(), ml);
                        }
                    }
                });

        // Batch-load items, warehouses, units, and conversions
        List<UUID> itemIds = origLines.stream().map(GstDocumentLine::getItemId).filter(java.util.Objects::nonNull).distinct().toList();
        Map<UUID, InventoryItem> itemsById = new HashMap<>();
        if (!itemIds.isEmpty()) {
            for (InventoryItem item : itemRepository.findAllById(itemIds)) {
                if (organizationId.equals(item.getOrganizationId())) {
                    itemsById.put(item.getId(), item);
                }
            }
        }
        List<UUID> whIds = origLines.stream().map(GstDocumentLine::getWarehouseId).filter(java.util.Objects::nonNull).distinct().toList();
        Map<UUID, InventoryWarehouse> whById = new HashMap<>();
        if (!whIds.isEmpty()) {
            for (InventoryWarehouse wh : warehouseRepository.findAllById(whIds)) {
                if (organizationId.equals(wh.getOrganizationId())) {
                    whById.put(wh.getId(), wh);
                }
            }
        }
        Map<UUID, InventoryUnit> unitsById = new HashMap<>();
        for (InventoryUnit u : unitRepository.findByOrganizationIdOrderByCodeAsc(organizationId)) {
            unitsById.put(u.getId(), u);
        }
        List<InventoryUnitConversion> conversions = conversionRepository.findByOrganizationIdOrderByCreatedAtAsc(organizationId);

        List<GstReturnableLineResponse> out = new ArrayList<>();
        for (GstDocumentLine origLine : origLines) {
            GstReturnableLineResponse r = new GstReturnableLineResponse();
            r.setOriginalDocumentLineId(origLine.getId());
            r.setLineNumber(origLine.getLineNumber());
            r.setDescription(origLine.getDescription());
            r.setHsnSacCode(origLine.getHsnSacCode());
            r.setItemId(origLine.getItemId());
            r.setWarehouseId(origLine.getWarehouseId());
            r.setUnitId(origLine.getUnitId());

            InventoryItem item = origLine.getItemId() != null ? itemsById.get(origLine.getItemId()) : null;
            if (item != null) {
                r.setItemSku(item.getSku());
                r.setItemName(item.getName());
                r.setItemType(item.getItemType().name());
            }
            InventoryWarehouse wh = origLine.getWarehouseId() != null ? whById.get(origLine.getWarehouseId()) : null;
            if (wh != null) {
                r.setWarehouseCode(wh.getCode());
            }
            InventoryUnit unit = origLine.getUnitId() != null ? unitsById.get(origLine.getUnitId()) : null;
            if (unit != null) {
                r.setUnitCode(unit.getCode());
            }

            BigDecimal origQty = nz(origLine.getQuantity());
            BigDecimal returnedQty = BigDecimal.ZERO;
            List<GstDocumentLine> returnsForLine = creditLinesByOrigId.getOrDefault(origLine.getId(), List.of());
            for (GstDocumentLine rl : returnsForLine) {
                BigDecimal q = nz(rl.getQuantity());
                if (item != null && origLine.getUnitId() != null && rl.getUnitId() != null
                        && !origLine.getUnitId().equals(rl.getUnitId())) {
                    BigDecimal inBase = convertToBaseUsingList(q, rl.getUnitId(), item.getBaseUnitId(), conversions);
                    returnedQty = returnedQty.add(convertFromBaseUsingList(inBase, origLine.getUnitId(), item.getBaseUnitId(), conversions));
                } else {
                    returnedQty = returnedQty.add(q);
                }
            }
            BigDecimal remaining = origQty.subtract(returnedQty).max(BigDecimal.ZERO);

            r.setOriginalQuantity(origQty);
            r.setReturnedQuantity(returnedQty);
            r.setRemainingReturnableQuantity(remaining);
            r.setUnitPrice(origLine.getUnitPrice());
            r.setDiscount(origLine.getDiscountAmount());
            r.setTaxRateId(origLine.getTaxRateId());
            r.setTaxRatePercent(origLine.getTaxRatePercent());
            r.setCessPercent(origLine.getCessPercent());
            r.setAccountId(origLine.getAccountId());
            r.setItcEligible(origLine.isItcEligible());
            r.setSupplyCategory(origLine.getSupplyCategory() != null ? origLine.getSupplyCategory() : com.virtualca.model.gst.GstSupplyCategory.TAXABLE);

            if (origDoc.getDocumentType() == GstDocumentType.SALES_INVOICE
                    && item != null && item.getItemType() == InventoryItemType.STOCK) {
                InventoryStockMovementLine origMovLine = origMovLinesByDocLineId.get(origLine.getId());
                if (origMovLine != null) {
                    r.setOriginalIssueUnitCost(origMovLine.getUnitCost());
                }
            }
            out.add(r);
        }
        return out;
    }

    private static BigDecimal convertToBaseUsingList(BigDecimal qty, UUID fromUnitId, UUID baseUnitId,
                                                     List<InventoryUnitConversion> conversions) {
        if (fromUnitId.equals(baseUnitId)) return qty.setScale(4, RoundingMode.HALF_UP);
        for (InventoryUnitConversion c : conversions) {
            if (c.getFromUnitId().equals(fromUnitId) && c.getToUnitId().equals(baseUnitId)) {
                return qty.multiply(c.getConversionFactor()).setScale(4, RoundingMode.HALF_UP);
            }
            if (c.getFromUnitId().equals(baseUnitId) && c.getToUnitId().equals(fromUnitId)) {
                return qty.divide(c.getConversionFactor(), 4, RoundingMode.HALF_UP);
            }
        }
        return qty.setScale(4, RoundingMode.HALF_UP);
    }

    private static BigDecimal convertFromBaseUsingList(BigDecimal baseQty, UUID targetUnitId, UUID baseUnitId,
                                                       List<InventoryUnitConversion> conversions) {
        if (targetUnitId.equals(baseUnitId)) return baseQty.setScale(4, RoundingMode.HALF_UP);
        for (InventoryUnitConversion c : conversions) {
            if (c.getFromUnitId().equals(targetUnitId) && c.getToUnitId().equals(baseUnitId)) {
                return baseQty.divide(c.getConversionFactor(), 4, RoundingMode.HALF_UP);
            }
            if (c.getFromUnitId().equals(baseUnitId) && c.getToUnitId().equals(targetUnitId)) {
                return baseQty.multiply(c.getConversionFactor()).setScale(4, RoundingMode.HALF_UP);
            }
        }
        return baseQty.setScale(4, RoundingMode.HALF_UP);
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
                            if (m.getMovementType() == InventoryMovementType.SALES_ISSUE
                                    || m.getMovementType() == InventoryMovementType.SALES_RETURN) {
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

    private void validateStockCreditNoteLine(UUID organizationId,
                                             GstDocumentType docType,
                                             UUID originalDocumentId,
                                             UUID currentDocumentId,
                                             InventoryItem item,
                                             GstDocumentLine line,
                                             BigDecimal currentBaseQty,
                                             Map<UUID, BigDecimal> pendingReturnQtyByOrigLine) {
        if (originalDocumentId == null || line.getOriginalDocumentLineId() == null) {
            throw new IllegalArgumentException(
                    "Original document and original document line are required for STOCK credit note lines");
        }
        GstDocument origDoc = documentRepository.findByIdAndOrganizationId(originalDocumentId, organizationId)
                .orElseThrow(() -> new IllegalArgumentException("Original GST document does not belong to this organization"));
        GstDocumentType expectedOrigType = docType == GstDocumentType.PURCHASE_CREDIT_NOTE
                ? GstDocumentType.PURCHASE_BILL
                : GstDocumentType.SALES_INVOICE;
        if (origDoc.getDocumentType() != expectedOrigType) {
            throw new IllegalArgumentException(docType + " must reference a " + expectedOrigType);
        }
        if (origDoc.getStatus() != GstDocumentStatus.POSTED) {
            throw new IllegalStateException("Original GST document must be POSTED");
        }

        GstDocumentLine origLine = documentLineRepository
                .findByIdAndDocumentId(line.getOriginalDocumentLineId(), originalDocumentId)
                .orElseThrow(() -> new ResourceNotFoundException("Original GST document line not found"));
        if (!item.getId().equals(origLine.getItemId())) {
            throw new IllegalArgumentException("Credit note line item does not match original document line item");
        }
        if (origLine.getWarehouseId() != null && line.getWarehouseId() != null
                && !origLine.getWarehouseId().equals(line.getWarehouseId())) {
            throw new IllegalArgumentException("Credit note warehouse must match original document line warehouse");
        }

        InventoryStockMovement origMov = movementRepository
                .findByOrganizationIdAndSourceTypeAndSourceIdAndMovementTypeNot(
                        organizationId, InventoryMovementService.SOURCE_GST_DOCUMENT,
                        originalDocumentId, InventoryMovementType.REVERSAL)
                .filter(m -> m.getStatus() == InventoryMovementStatus.POSTED)
                .orElseThrow(() -> new IllegalStateException("Original posted inventory movement not found"));
        movementLineRepository.findByOrganizationIdAndMovementIdAndSourceLineId(
                        organizationId, origMov.getId(), origLine.getId())
                .orElseThrow(() -> new IllegalStateException("Original stock movement line not found"));

        UUID origUnitId = origLine.getUnitId() != null ? origLine.getUnitId() : item.getBaseUnitId();
        BigDecimal origBaseQty = movementService.convertToBaseUnit(
                organizationId, origLine.getQuantity(), origUnitId, item.getBaseUnitId());

        BigDecimal alreadyReturned = pendingReturnQtyByOrigLine.get(origLine.getId());
        if (alreadyReturned == null) {
            alreadyReturned = BigDecimal.ZERO;
            List<GstDocumentLine> activeCreditLines = documentLineRepository
                    .findActiveCreditNoteLinesByOriginalLineId(
                            organizationId,
                            origLine.getId(),
                            List.of(GstDocumentType.PURCHASE_CREDIT_NOTE, GstDocumentType.SALES_CREDIT_NOTE),
                            List.of(GstDocumentStatus.CANCELLED, GstDocumentStatus.REVERSED),
                            currentDocumentId);
            for (GstDocumentLine acl : activeCreditLines) {
                UUID uId = acl.getUnitId() != null ? acl.getUnitId() : item.getBaseUnitId();
                alreadyReturned = alreadyReturned.add(movementService.convertToBaseUnit(
                        organizationId, acl.getQuantity(), uId, item.getBaseUnitId()));
            }
        }
        BigDecimal cumulative = alreadyReturned.add(currentBaseQty);
        if (cumulative.compareTo(origBaseQty) > 0) {
            throw new IllegalStateException(
                    "Cumulative returned quantity (" + cumulative + ") exceeds original line quantity (" + origBaseQty + ")");
        }
        pendingReturnQtyByOrigLine.put(origLine.getId(), cumulative);
    }

    private ReturnRemainder computeReturnRemainder(UUID organizationId,
                                                   UUID origDocLineId,
                                                   InventoryStockMovementLine origMovLine) {
        List<GstDocumentLine> activeCreditLines = documentLineRepository
                .findActiveCreditNoteLinesByOriginalLineId(
                        organizationId,
                        origDocLineId,
                        List.of(GstDocumentType.PURCHASE_CREDIT_NOTE, GstDocumentType.SALES_CREDIT_NOTE),
                        List.of(GstDocumentStatus.CANCELLED, GstDocumentStatus.REVERSED),
                        null);
        List<UUID> creditLineIds = activeCreditLines.stream().map(GstDocumentLine::getId).toList();
        BigDecimal returnedQty = BigDecimal.ZERO;
        BigDecimal returnedVal = BigDecimal.ZERO;
        if (!creditLineIds.isEmpty()) {
            List<InventoryStockMovementLine> priorMovLines = movementLineRepository
                    .findAllByOrganizationIdAndSourceLineIdIn(organizationId, creditLineIds);
            for (InventoryStockMovementLine ml : priorMovLines) {
                InventoryStockMovement m = movementRepository.findByIdAndOrganizationId(ml.getMovementId(), organizationId).orElse(null);
                if (m != null && m.getStatus() == InventoryMovementStatus.POSTED
                        && (m.getMovementType() == InventoryMovementType.PURCHASE_RETURN
                            || m.getMovementType() == InventoryMovementType.SALES_RETURN)) {
                    returnedQty = returnedQty.add(ml.getQuantity());
                    returnedVal = returnedVal.add(ml.getTotalValue());
                }
            }
        }
        return new ReturnRemainder(
                origMovLine.getQuantity().subtract(returnedQty),
                origMovLine.getTotalValue().subtract(returnedVal));
    }

    private UUID postCogsJournal(UUID organizationId,
                                 GstDocument doc,
                                 InventoryStockMovement mov,
                                 List<InventoryMovementService.GstCostedIssueLine> costedLines,
                                 boolean isReversal,
                                 UUID actorUserId,
                                 String actorEmail) {
        List<JournalEntryLineRequest> jeLines = new ArrayList<>();
        for (InventoryMovementService.GstCostedIssueLine cl : costedLines) {
            if (cl.totalCost() != null && cl.totalCost().compareTo(BigDecimal.ZERO) > 0) {
                if (isReversal) {
                    jeLines.add(new JournalEntryLineRequest(
                            cl.inventoryAccountId(), cl.totalCost(), BigDecimal.ZERO,
                            "Inventory return: " + cl.itemName() + " (" + doc.getDocumentNumber() + ")"));
                    jeLines.add(new JournalEntryLineRequest(
                            cl.cogsAccountId(), BigDecimal.ZERO, cl.totalCost(),
                            "COGS reversal: " + cl.itemName() + " (" + doc.getDocumentNumber() + ")"));
                } else {
                    jeLines.add(new JournalEntryLineRequest(
                            cl.cogsAccountId(), cl.totalCost(), BigDecimal.ZERO,
                            "COGS: " + cl.itemName() + " (" + doc.getDocumentNumber() + ")"));
                    jeLines.add(new JournalEntryLineRequest(
                            cl.inventoryAccountId(), BigDecimal.ZERO, cl.totalCost(),
                            "Inventory issue: " + cl.itemName() + " (" + doc.getDocumentNumber() + ")"));
                }
            }
        }
        if (jeLines.isEmpty()) {
            return null;
        }
        String suffix = isReversal ? "-COGS-REV" : "-COGS";
        String desc = (isReversal ? "COGS reversal for Sales Credit Note " : "COGS for Sales Invoice ") + doc.getDocumentNumber();
        JournalEntryResponse cogsJe = accountingEngine.createJournalEntry(
                organizationId,
                new JournalEntryRequest(doc.getDocumentDate(), doc.getDocumentNumber() + suffix, desc, true, jeLines),
                actorUserId,
                actorEmail);
        movementService.attachGstCogsJournal(organizationId, mov.getId(), cogsJe.getId());
        return cogsJe.getId();
    }

    private UUID resolveWarehouseId(UUID organizationId, UUID requestedWarehouseId) {
        if (requestedWarehouseId != null) {
            InventoryWarehouse wh = warehouseRepository.findByIdAndOrganizationId(requestedWarehouseId, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found in organization"));
            if (!wh.isActive()) {
                throw new IllegalStateException("Warehouse " + wh.getCode() + " is inactive");
            }
            return wh.getId();
        }
        return warehouseRepository.findByOrganizationIdAndIsDefaultTrue(organizationId)
                .filter(InventoryWarehouse::isActive)
                .map(InventoryWarehouse::getId)
                .orElseThrow(() -> new IllegalStateException(
                        "No active default warehouse configured for organization; specify warehouseId on stock line"));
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
        if (docType == GstDocumentType.PURCHASE_BILL
                || docType == GstDocumentType.PURCHASE_DEBIT_NOTE
                || docType == GstDocumentType.PURCHASE_CREDIT_NOTE) {
            if (account.getAccountType() != AccountType.ASSET) {
                throw new IllegalArgumentException(
                        "Purchase stock line for item " + sku + " must use an ASSET (Inventory) account");
            }
        } else if (docType == GstDocumentType.SALES_INVOICE
                || docType == GstDocumentType.SALES_CREDIT_NOTE
                || docType == GstDocumentType.SALES_DEBIT_NOTE) {
            if (account.getAccountType() != AccountType.REVENUE) {
                throw new IllegalArgumentException(
                        "Sales stock line for item " + sku + " must use a REVENUE account");
            }
        }
    }

    private void validateValueOnlyDebitNoteAccount(UUID organizationId, GstDocumentType docType, UUID accountId, String sku) {
        if (accountId == null) {
            return;
        }
        ChartOfAccount account = accountRepository.findById(accountId)
                .filter(a -> organizationId.equals(a.getOrganizationId()))
                .orElseThrow(() -> new ResourceNotFoundException("Ledger account not found"));
        if (docType == GstDocumentType.PURCHASE_DEBIT_NOTE) {
            if (account.getAccountType() != AccountType.EXPENSE) {
                throw new IllegalArgumentException(
                        "VALUE_ONLY Purchase Debit Note for item " + sku + " must use an EXPENSE / variance account");
            }
        } else if (docType == GstDocumentType.SALES_DEBIT_NOTE) {
            if (account.getAccountType() != AccountType.REVENUE) {
                throw new IllegalArgumentException(
                        "VALUE_ONLY Sales Debit Note for item " + sku + " must use a REVENUE account");
            }
        }
    }

    private void validateStockDebitNoteQuantityLine(UUID organizationId,
                                                    GstDocumentType docType,
                                                    UUID originalDocumentId,
                                                    InventoryItem item,
                                                    GstDocumentLine line) {
        if (originalDocumentId == null || line.getOriginalDocumentLineId() == null) {
            throw new IllegalArgumentException(
                    "Original document and original document line are required for QUANTITY_ADDITION debit note lines");
        }
        GstDocument origDoc = documentRepository.findByIdAndOrganizationId(originalDocumentId, organizationId)
                .orElseThrow(() -> new IllegalArgumentException("Original GST document does not belong to this organization"));
        GstDocumentType expectedOrigType = docType == GstDocumentType.PURCHASE_DEBIT_NOTE
                ? GstDocumentType.PURCHASE_BILL
                : GstDocumentType.SALES_INVOICE;
        if (origDoc.getDocumentType() != expectedOrigType) {
            throw new IllegalArgumentException(docType + " must reference a " + expectedOrigType);
        }
        if (origDoc.getStatus() != GstDocumentStatus.POSTED) {
            throw new IllegalStateException("Original GST document must be POSTED");
        }
        GstDocumentLine origLine = documentLineRepository
                .findByIdAndDocumentId(line.getOriginalDocumentLineId(), originalDocumentId)
                .orElseThrow(() -> new ResourceNotFoundException("Original GST document line not found"));
        if (!item.getId().equals(origLine.getItemId())) {
            throw new IllegalArgumentException("Debit note line item does not match original document line item");
        }
    }

    private static BigDecimal computeAssetValue(GstDocumentLine l) {
        BigDecimal assetValue = nz(l.getTaxableValue());
        if (!l.isItcEligible()) {
            assetValue = assetValue
                    .add(nz(l.getCgstAmount()))
                    .add(nz(l.getSgstAmount()))
                    .add(nz(l.getIgstAmount()))
                    .add(nz(l.getCessAmount()));
        }
        return assetValue;
    }

    private static BigDecimal nz(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    private record ReturnRemainder(BigDecimal remainingQty, BigDecimal remainingValue) {}

    public record PostingResult(UUID stockMovementId, UUID cogsJournalEntryId) {}
}
