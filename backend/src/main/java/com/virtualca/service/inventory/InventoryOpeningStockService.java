package com.virtualca.service.inventory;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.JournalEntryLineRequest;
import com.virtualca.dto.accounting.JournalEntryRequest;
import com.virtualca.dto.accounting.JournalEntryResponse;
import com.virtualca.dto.inventory.InventoryOpeningStockRequest;
import com.virtualca.dto.inventory.InventoryOpeningStockResponse;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.inventory.*;
import com.virtualca.repository.inventory.*;
import com.virtualca.service.AuditLogService;
import com.virtualca.service.accounting.AccountingPeriodService;
import com.virtualca.service.accounting.DoubleEntryAccountingEngine;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class InventoryOpeningStockService {

    private static final EnumSet<InventoryOpeningStockStatus> ACTIVE_STATUSES =
            EnumSet.of(InventoryOpeningStockStatus.DRAFT, InventoryOpeningStockStatus.POSTED);

    private final InventoryOpeningStockRepository openingStockRepository;
    private final InventoryItemRepository itemRepository;
    private final InventoryWarehouseRepository warehouseRepository;
    private final InventoryUnitRepository unitRepository;
    private final InventoryUnitConversionRepository conversionRepository;
    private final InventorySettingsRepository settingsRepository;
    private final InventoryStockBalanceRepository balanceRepository;
    private final InventoryStockMovementRepository movementRepository;
    private final InventoryStockMovementLineRepository movementLineRepository;
    private final InventoryMovementSequenceRepository sequenceRepository;
    private final InventoryCostLayerRepository costLayerRepository;
    private final InventoryAccountValidator accountValidator;
    private final AccountingPeriodService periodService;
    private final DoubleEntryAccountingEngine accountingEngine;
    private final AuditLogService auditLogService;

    public InventoryOpeningStockService(InventoryOpeningStockRepository openingStockRepository,
                                        InventoryItemRepository itemRepository,
                                        InventoryWarehouseRepository warehouseRepository,
                                        InventoryUnitRepository unitRepository,
                                        InventoryUnitConversionRepository conversionRepository,
                                        InventorySettingsRepository settingsRepository,
                                        InventoryStockBalanceRepository balanceRepository,
                                        InventoryStockMovementRepository movementRepository,
                                        InventoryStockMovementLineRepository movementLineRepository,
                                        InventoryMovementSequenceRepository sequenceRepository,
                                        InventoryCostLayerRepository costLayerRepository,
                                        InventoryAccountValidator accountValidator,
                                        AccountingPeriodService periodService,
                                        DoubleEntryAccountingEngine accountingEngine,
                                        AuditLogService auditLogService) {
        this.openingStockRepository = openingStockRepository;
        this.itemRepository = itemRepository;
        this.warehouseRepository = warehouseRepository;
        this.unitRepository = unitRepository;
        this.conversionRepository = conversionRepository;
        this.settingsRepository = settingsRepository;
        this.balanceRepository = balanceRepository;
        this.movementRepository = movementRepository;
        this.movementLineRepository = movementLineRepository;
        this.sequenceRepository = sequenceRepository;
        this.costLayerRepository = costLayerRepository;
        this.accountValidator = accountValidator;
        this.periodService = periodService;
        this.accountingEngine = accountingEngine;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<InventoryOpeningStockResponse> searchOpeningStock(
            UUID organizationId, UUID warehouseId, InventoryOpeningStockStatus status, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        Page<InventoryOpeningStock> resultPage = openingStockRepository.searchOpeningStock(
                organizationId, warehouseId, status, PageRequest.of(safePage, safeSize));

        Map<UUID, InventoryItem> itemMap = new HashMap<>();
        Map<UUID, InventoryWarehouse> whMap = warehouseRepository.findByOrganizationIdOrderByNameAsc(organizationId)
                .stream().collect(Collectors.toMap(InventoryWarehouse::getId, w -> w, (a, b) -> a));
        Map<UUID, InventoryUnit> unitMap = unitRepository.findByOrganizationIdOrderByCodeAsc(organizationId)
                .stream().collect(Collectors.toMap(InventoryUnit::getId, u -> u, (a, b) -> a));

        List<InventoryOpeningStockResponse> content = resultPage.getContent().stream().map(os -> {
            InventoryItem item = itemMap.computeIfAbsent(os.getItemId(),
                    id -> itemRepository.findByIdAndOrganizationId(id, organizationId).orElse(null));
            return toResponse(os, item, whMap.get(os.getWarehouseId()), unitMap);
        }).toList();

        return new PaginatedResponse<>(content, resultPage.getNumber(), resultPage.getSize(),
                resultPage.getTotalElements(), resultPage.getTotalPages(), resultPage.isLast());
    }

    @Transactional(readOnly = true)
    public InventoryOpeningStockResponse getOpeningStock(UUID organizationId, UUID id) {
        InventoryOpeningStock os = openingStockRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Opening stock record not found"));
        return loadRefsAndMap(organizationId, os);
    }

    @Transactional
    public InventoryOpeningStockResponse createDraft(UUID organizationId, InventoryOpeningStockRequest request,
                                                     UUID actorUserId, String actorEmail) {
        InventoryItem item = validateStockItem(organizationId, request.getItemId());
        validateActiveWarehouse(organizationId, request.getWarehouseId());
        InventoryUnit enteredUnit = validateUnit(organizationId, request.getUnitId());
        BigDecimal baseQuantity = convertToBaseUnit(organizationId, request.getQuantity(), enteredUnit.getId(), item.getBaseUnitId());

        accountValidator.validateAccount(organizationId, request.getEquityAccountId(),
                "Equity", InventoryAccountValidator.equityOnly());
        periodService.validatePeriodIsOpenForDate(organizationId, request.getOpeningDate());

        if (openingStockRepository.existsByOrganizationIdAndItemIdAndWarehouseIdAndStatusIn(
                organizationId, item.getId(), request.getWarehouseId(), ACTIVE_STATUSES)) {
            throw new IllegalStateException("An active or posted opening stock already exists for this item and warehouse");
        }

        String refNumber = resolveReferenceNumber(organizationId, request.getReferenceNumber(), request.getOpeningDate());
        BigDecimal unitCost = request.getUnitCost().setScale(4, RoundingMode.HALF_UP);
        BigDecimal totalValue = baseQuantity.multiply(unitCost).setScale(4, RoundingMode.HALF_UP);

        InventoryOpeningStock os = new InventoryOpeningStock();
        os.setOrganizationId(organizationId);
        os.setReferenceNumber(refNumber);
        os.setItemId(item.getId());
        os.setWarehouseId(request.getWarehouseId());
        os.setUnitId(enteredUnit.getId());
        os.setEnteredQuantity(request.getQuantity().setScale(4, RoundingMode.HALF_UP));
        os.setBaseQuantity(baseQuantity);
        os.setUnitCost(unitCost);
        os.setTotalValue(totalValue);
        os.setOpeningDate(request.getOpeningDate());
        os.setFinancialYearId(periodService.findFinancialYearIdForDate(organizationId, request.getOpeningDate()).orElse(null));
        os.setAccountingPeriodId(periodService.findPeriodIdForDate(organizationId, request.getOpeningDate()).orElse(null));
        os.setEquityAccountId(request.getEquityAccountId());
        os.setStatus(InventoryOpeningStockStatus.DRAFT);
        os.setNotes(trimToNull(request.getNotes()));
        os.setCreatedBy(actorUserId);

        InventoryOpeningStock saved = openingStockRepository.save(os);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_OPENING_STOCK_DRAFT_CREATED",
                "Created opening stock draft " + saved.getReferenceNumber() + " for item " + item.getName());
        return loadRefsAndMap(organizationId, saved);
    }

    @Transactional
    public InventoryOpeningStockResponse updateDraft(UUID organizationId, UUID id, InventoryOpeningStockRequest request,
                                                     UUID actorUserId, String actorEmail) {
        InventoryOpeningStock os = openingStockRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Opening stock record not found"));

        if (os.getStatus() != InventoryOpeningStockStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT opening stock records can be edited");
        }

        InventoryItem item = validateStockItem(organizationId, request.getItemId());
        validateActiveWarehouse(organizationId, request.getWarehouseId());
        InventoryUnit enteredUnit = validateUnit(organizationId, request.getUnitId());
        BigDecimal baseQuantity = convertToBaseUnit(organizationId, request.getQuantity(), enteredUnit.getId(), item.getBaseUnitId());

        accountValidator.validateAccount(organizationId, request.getEquityAccountId(),
                "Equity", InventoryAccountValidator.equityOnly());
        periodService.validatePeriodIsOpenForDate(organizationId, request.getOpeningDate());

        if (openingStockRepository.existsByOrganizationIdAndItemIdAndWarehouseIdAndStatusInAndIdNot(
                organizationId, item.getId(), request.getWarehouseId(), ACTIVE_STATUSES, id)) {
            throw new IllegalStateException("An active or posted opening stock already exists for this item and warehouse");
        }

        BigDecimal unitCost = request.getUnitCost().setScale(4, RoundingMode.HALF_UP);
        BigDecimal totalValue = baseQuantity.multiply(unitCost).setScale(4, RoundingMode.HALF_UP);

        os.setItemId(item.getId());
        os.setWarehouseId(request.getWarehouseId());
        os.setUnitId(enteredUnit.getId());
        os.setEnteredQuantity(request.getQuantity().setScale(4, RoundingMode.HALF_UP));
        os.setBaseQuantity(baseQuantity);
        os.setUnitCost(unitCost);
        os.setTotalValue(totalValue);
        os.setOpeningDate(request.getOpeningDate());
        os.setFinancialYearId(periodService.findFinancialYearIdForDate(organizationId, request.getOpeningDate()).orElse(null));
        os.setAccountingPeriodId(periodService.findPeriodIdForDate(organizationId, request.getOpeningDate()).orElse(null));
        os.setEquityAccountId(request.getEquityAccountId());
        os.setNotes(trimToNull(request.getNotes()));

        InventoryOpeningStock saved = openingStockRepository.save(os);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_OPENING_STOCK_DRAFT_UPDATED",
                "Updated opening stock draft " + saved.getReferenceNumber());
        return loadRefsAndMap(organizationId, saved);
    }

    @Transactional
    public InventoryOpeningStockResponse postOpeningStock(UUID organizationId, UUID id,
                                                          UUID actorUserId, String actorEmail) {
        InventoryOpeningStock os = openingStockRepository.findByIdAndOrganizationIdForUpdate(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Opening stock record not found"));

        if (os.getStatus() != InventoryOpeningStockStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT opening stock records can be posted (current status: " + os.getStatus() + ")");
        }

        InventoryItem item = validateStockItem(organizationId, os.getItemId());
        validateActiveWarehouse(organizationId, os.getWarehouseId());
        periodService.validatePeriodIsOpenForDate(organizationId, os.getOpeningDate());
        accountValidator.validateAccount(organizationId, os.getEquityAccountId(),
                "Equity", InventoryAccountValidator.equityOnly());

        InventorySettings settings = settingsRepository.findByOrganizationId(organizationId)
                .orElseGet(() -> {
                    InventorySettings d = new InventorySettings();
                    d.setOrganizationId(organizationId);
                    d.setCostingMethod(InventoryCostingMethod.WEIGHTED_AVERAGE);
                    return d;
                });

        BigDecimal baseQuantity = convertToBaseUnit(organizationId, os.getEnteredQuantity(), os.getUnitId(), item.getBaseUnitId());
        BigDecimal unitCost = os.getUnitCost().setScale(4, RoundingMode.HALF_UP);
        BigDecimal totalValue = baseQuantity.multiply(unitCost).setScale(4, RoundingMode.HALF_UP);
        os.setBaseQuantity(baseQuantity);
        os.setTotalValue(totalValue);

        // Lock or initialize stock balance race-free
        balanceRepository.insertBalanceIfAbsent(UUID.randomUUID(), organizationId, item.getId(), os.getWarehouseId());
        InventoryStockBalance balance = balanceRepository.findForUpdate(organizationId, item.getId(), os.getWarehouseId())
                .orElseGet(() -> {
                    InventoryStockBalance created = new InventoryStockBalance();
                    created.setOrganizationId(organizationId);
                    created.setItemId(item.getId());
                    created.setWarehouseId(os.getWarehouseId());
                    return created;
                });

        // Create immutable movement + line
        String movNumber = generateNextMovementNumber(organizationId, os.getOpeningDate());
        OffsetDateTime now = OffsetDateTime.now();

        InventoryStockMovement movement = new InventoryStockMovement();
        movement.setOrganizationId(organizationId);
        movement.setMovementNumber(movNumber);
        movement.setMovementType(InventoryMovementType.OPENING_STOCK);
        movement.setSourceType("OPENING_STOCK");
        movement.setSourceId(os.getId());
        movement.setMovementDate(os.getOpeningDate());
        movement.setStatus(InventoryMovementStatus.POSTED);
        movement.setNotes("Opening Stock " + os.getReferenceNumber());
        movement.setCreatedBy(actorUserId);
        movement.setPostedBy(actorUserId);
        movement.setPostedAt(now);
        movement = movementRepository.save(movement);

        InventoryStockMovementLine line = new InventoryStockMovementLine();
        line.setOrganizationId(organizationId);
        line.setMovementId(movement.getId());
        line.setLineNumber(1);
        line.setItemId(item.getId());
        line.setWarehouseId(os.getWarehouseId());
        line.setDirection(InventoryMovementDirection.IN);
        line.setQuantity(baseQuantity);
        line.setUnitCost(unitCost);
        line.setTotalValue(totalValue);
        line.setSourceLineId(os.getId());
        line = movementLineRepository.save(line);

        // Update stock balance
        BigDecimal newQty = balance.getQuantityOnHand().add(baseQuantity).setScale(4, RoundingMode.HALF_UP);
        BigDecimal newVal = balance.getTotalValue().add(totalValue).setScale(4, RoundingMode.HALF_UP);
        BigDecimal newAvg = newQty.compareTo(BigDecimal.ZERO) > 0
                ? newVal.divide(newQty, 4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        balance.setQuantityOnHand(newQty);
        balance.setTotalValue(newVal);
        balance.setAverageUnitCost(newAvg);
        balanceRepository.save(balance);

        // Create FIFO cost layer when FIFO is active
        if (settings.getCostingMethod() == InventoryCostingMethod.FIFO) {
            InventoryCostLayer layer = new InventoryCostLayer();
            layer.setOrganizationId(organizationId);
            layer.setItemId(item.getId());
            layer.setWarehouseId(os.getWarehouseId());
            layer.setSourceMovementId(movement.getId());
            layer.setSourceMovementLineId(line.getId());
            layer.setReceivedDate(os.getOpeningDate());
            layer.setOriginalQuantity(baseQuantity);
            layer.setRemainingQuantity(baseQuantity);
            layer.setUnitCost(unitCost);
            layer.setTotalValue(totalValue);
            costLayerRepository.save(layer);
        }

        // Create balanced journal entry when totalValue > 0
        UUID journalEntryId = null;
        if (totalValue.compareTo(BigDecimal.ZERO) > 0) {
            UUID inventoryAccountId = item.getInventoryAccountId() != null
                    ? item.getInventoryAccountId()
                    : settings.getDefaultInventoryAccountId();
            if (inventoryAccountId == null) {
                throw new IllegalStateException(
                        "An Inventory Asset account must be configured on the item or in Inventory Settings to post non-zero opening stock");
            }
            accountValidator.validateAccount(organizationId, inventoryAccountId,
                    "Inventory", InventoryAccountValidator.assetOnly());

            JournalEntryRequest jeReq = new JournalEntryRequest(
                    os.getOpeningDate(),
                    os.getReferenceNumber(),
                    "Opening Stock " + os.getReferenceNumber() + " - " + item.getName(),
                    true,
                    List.of(
                            new JournalEntryLineRequest(inventoryAccountId, totalValue, BigDecimal.ZERO,
                                    "Opening stock inventory asset: " + item.getName()),
                            new JournalEntryLineRequest(os.getEquityAccountId(), BigDecimal.ZERO, totalValue,
                                    "Opening stock equity offset: " + item.getName())
                    )
            );
            JournalEntryResponse jeRes = accountingEngine.createJournalEntry(organizationId, jeReq, actorUserId, actorEmail);
            journalEntryId = jeRes.getId();
            movement.setJournalEntryId(journalEntryId);
            movementRepository.save(movement);
        }

        os.setStatus(InventoryOpeningStockStatus.POSTED);
        os.setStockMovementId(movement.getId());
        os.setJournalEntryId(journalEntryId);
        os.setPostedBy(actorUserId);
        os.setPostedAt(now);
        InventoryOpeningStock saved = openingStockRepository.save(os);

        String auditNote = totalValue.compareTo(BigDecimal.ZERO) == 0
                ? "Posted zero-value opening stock " + saved.getReferenceNumber() + " (journal skipped)"
                : "Posted opening stock " + saved.getReferenceNumber() + " -> Movement " + movNumber;
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_OPENING_STOCK_POSTED", auditNote);

        return loadRefsAndMap(organizationId, saved);
    }

    @Transactional
    public InventoryOpeningStockResponse reverseOpeningStock(UUID organizationId, UUID id, String reason,
                                                             UUID actorUserId, String actorEmail) {
        InventoryOpeningStock original = openingStockRepository.findByIdAndOrganizationIdForUpdate(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Opening stock record not found"));

        if (original.getStatus() != InventoryOpeningStockStatus.POSTED) {
            throw new IllegalStateException("Only POSTED opening stock records can be reversed");
        }
        if (original.getReversalMovementId() != null) {
            throw new IllegalStateException("Opening stock record has already been reversed");
        }

        LocalDate reversalDate = LocalDate.now();
        periodService.validatePeriodIsOpenForDate(organizationId, reversalDate);

        InventoryStockMovement origMovement = movementRepository.findByIdAndOrganizationId(original.getStockMovementId(), organizationId)
                .orElseThrow(() -> new IllegalStateException("Linked stock movement not found"));

        InventoryStockBalance balance = balanceRepository.findForUpdate(
                        organizationId, original.getItemId(), original.getWarehouseId())
                .orElseThrow(() -> new IllegalStateException("Stock balance record not found"));

        if (balance.getQuantityOnHand().compareTo(original.getBaseQuantity()) < 0) {
            throw new IllegalStateException("Cannot reverse opening stock: insufficient remaining stock on hand");
        }

        // If a FIFO cost layer was created for this opening stock, ensure it has not been partially consumed
        costLayerRepository.findByOrganizationIdAndSourceMovementId(organizationId, origMovement.getId())
                .ifPresent(layer -> {
                    if (layer.getRemainingQuantity().compareTo(layer.getOriginalQuantity()) < 0) {
                        throw new IllegalStateException(
                                "Cannot reverse opening stock: FIFO cost layer has already been partially or fully consumed");
                    }
                    layer.setRemainingQuantity(BigDecimal.ZERO);
                    layer.setTotalValue(BigDecimal.ZERO);
                    costLayerRepository.save(layer);
                });

        String revMovNumber = generateNextMovementNumber(organizationId, reversalDate);
        OffsetDateTime now = OffsetDateTime.now();

        InventoryStockMovement revMovement = new InventoryStockMovement();
        revMovement.setOrganizationId(organizationId);
        revMovement.setMovementNumber(revMovNumber);
        revMovement.setMovementType(InventoryMovementType.REVERSAL);
        revMovement.setSourceType("OPENING_STOCK_REVERSAL");
        revMovement.setSourceId(original.getId());
        revMovement.setMovementDate(reversalDate);
        revMovement.setStatus(InventoryMovementStatus.POSTED);
        revMovement.setReversalOfMovementId(origMovement.getId());
        revMovement.setNotes("Reversal of " + original.getReferenceNumber() + (reason != null ? ": " + reason : ""));
        revMovement.setCreatedBy(actorUserId);
        revMovement.setPostedBy(actorUserId);
        revMovement.setPostedAt(now);
        revMovement = movementRepository.save(revMovement);

        InventoryStockMovementLine revLine = new InventoryStockMovementLine();
        revLine.setOrganizationId(organizationId);
        revLine.setMovementId(revMovement.getId());
        revLine.setLineNumber(1);
        revLine.setItemId(original.getItemId());
        revLine.setWarehouseId(original.getWarehouseId());
        revLine.setDirection(InventoryMovementDirection.OUT);
        revLine.setQuantity(original.getBaseQuantity());
        revLine.setUnitCost(original.getUnitCost());
        revLine.setTotalValue(original.getTotalValue());
        revLine.setSourceLineId(original.getId());
        movementLineRepository.save(revLine);

        origMovement.setStatus(InventoryMovementStatus.REVERSED);
        origMovement.setReversedByMovementId(revMovement.getId());
        origMovement.setReversedBy(actorUserId);
        origMovement.setReversedAt(now);
        movementRepository.save(origMovement);

        BigDecimal newQty = balance.getQuantityOnHand().subtract(original.getBaseQuantity()).setScale(4, RoundingMode.HALF_UP);
        BigDecimal newVal = balance.getTotalValue().subtract(original.getTotalValue()).max(BigDecimal.ZERO).setScale(4, RoundingMode.HALF_UP);
        BigDecimal newAvg = newQty.compareTo(BigDecimal.ZERO) > 0
                ? newVal.divide(newQty, 4, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        balance.setQuantityOnHand(newQty);
        balance.setTotalValue(newVal);
        balance.setAverageUnitCost(newAvg);
        balanceRepository.save(balance);

        UUID revJournalId = null;
        if (original.getJournalEntryId() != null) {
            JournalEntryResponse revJe = accountingEngine.reverseJournalEntry(
                    organizationId, original.getJournalEntryId(),
                    reason != null ? reason : "Reversal of Opening Stock " + original.getReferenceNumber(),
                    actorUserId, actorEmail);
            revJournalId = revJe.getId();
            revMovement.setJournalEntryId(revJournalId);
            movementRepository.save(revMovement);
        }

        original.setStatus(InventoryOpeningStockStatus.REVERSED);
        original.setReversalMovementId(revMovement.getId());
        original.setReversalJournalEntryId(revJournalId);
        original.setReversedBy(actorUserId);
        original.setReversedAt(now);
        original.setReversalReason(trimToNull(reason));
        InventoryOpeningStock saved = openingStockRepository.save(original);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_OPENING_STOCK_REVERSED",
                "Reversed opening stock " + saved.getReferenceNumber() + " -> Movement " + revMovNumber);

        return loadRefsAndMap(organizationId, saved);
    }

    private InventoryItem validateStockItem(UUID organizationId, UUID itemId) {
        InventoryItem item = itemRepository.findByIdAndOrganizationId(itemId, organizationId)
                .orElseThrow(() -> new IllegalArgumentException("Item does not exist in this organization"));
        if (!item.isActive()) {
            throw new IllegalStateException("Inactive items cannot receive opening stock");
        }
        if (item.getItemType() != InventoryItemType.STOCK) {
            throw new IllegalArgumentException("Only STOCK items can receive opening stock (found " + item.getItemType() + ")");
        }
        return item;
    }

    private InventoryWarehouse validateActiveWarehouse(UUID organizationId, UUID warehouseId) {
        InventoryWarehouse wh = warehouseRepository.findByIdAndOrganizationId(warehouseId, organizationId)
                .orElseThrow(() -> new IllegalArgumentException("Warehouse does not exist in this organization"));
        if (!wh.isActive()) {
            throw new IllegalStateException("Inactive warehouse cannot receive opening stock");
        }
        return wh;
    }

    private InventoryUnit validateUnit(UUID organizationId, UUID unitId) {
        return unitRepository.findByIdAndOrganizationId(unitId, organizationId)
                .orElseThrow(() -> new IllegalArgumentException("Unit does not exist in this organization"));
    }

    private BigDecimal convertToBaseUnit(UUID organizationId, BigDecimal qty, UUID fromUnitId, UUID baseUnitId) {
        if (fromUnitId.equals(baseUnitId)) {
            return qty.setScale(4, RoundingMode.HALF_UP);
        }
        List<InventoryUnitConversion> conversions = conversionRepository.findByOrganizationIdOrderByCreatedAtAsc(organizationId);
        for (InventoryUnitConversion c : conversions) {
            if (c.getFromUnitId().equals(fromUnitId) && c.getToUnitId().equals(baseUnitId)) {
                return qty.multiply(c.getConversionFactor()).setScale(4, RoundingMode.HALF_UP);
            }
            if (c.getFromUnitId().equals(baseUnitId) && c.getToUnitId().equals(fromUnitId)) {
                return qty.divide(c.getConversionFactor(), 4, RoundingMode.HALF_UP);
            }
        }
        throw new IllegalArgumentException("No unit conversion defined between selected unit and item base unit");
    }

    private String generateNextMovementNumber(UUID organizationId, LocalDate date) {
        int fy = date.getYear();
        InventoryMovementSequence seq = sequenceRepository.findForUpdate(organizationId, fy)
                .orElseGet(() -> sequenceRepository.save(new InventoryMovementSequence(organizationId, fy, 0L)));
        long next = seq.getLastSequenceNumber() + 1;
        seq.setLastSequenceNumber(next);
        sequenceRepository.save(seq);
        return String.format("MOV-%d-%05d", fy, next);
    }

    private String resolveReferenceNumber(UUID organizationId, String requestedRef, LocalDate date) {
        String trimmed = trimToNull(requestedRef);
        if (trimmed != null) {
            if (openingStockRepository.existsByOrganizationIdAndReferenceNumberIgnoreCase(organizationId, trimmed)) {
                throw new IllegalArgumentException("Opening stock reference number already exists: " + trimmed);
            }
            return trimmed;
        }
        return "OS-" + date.getYear() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
    }

    private InventoryOpeningStockResponse loadRefsAndMap(UUID organizationId, InventoryOpeningStock os) {
        InventoryItem item = itemRepository.findByIdAndOrganizationId(os.getItemId(), organizationId).orElse(null);
        InventoryWarehouse wh = warehouseRepository.findByIdAndOrganizationId(os.getWarehouseId(), organizationId).orElse(null);
        Map<UUID, InventoryUnit> unitMap = unitRepository.findByOrganizationIdOrderByCodeAsc(organizationId)
                .stream().collect(Collectors.toMap(InventoryUnit::getId, u -> u, (a, b) -> a));
        return toResponse(os, item, wh, unitMap);
    }

    private InventoryOpeningStockResponse toResponse(InventoryOpeningStock os, InventoryItem item,
                                                     InventoryWarehouse wh, Map<UUID, InventoryUnit> unitMap) {
        InventoryOpeningStockResponse res = new InventoryOpeningStockResponse();
        res.setId(os.getId());
        res.setOrganizationId(os.getOrganizationId());
        res.setReferenceNumber(os.getReferenceNumber());
        res.setItemId(os.getItemId());
        if (item != null) {
            res.setItemSku(item.getSku());
            res.setItemName(item.getName());
            InventoryUnit baseUnit = unitMap.get(item.getBaseUnitId());
            if (baseUnit != null) res.setBaseUnitCode(baseUnit.getCode());
        }
        res.setWarehouseId(os.getWarehouseId());
        if (wh != null) {
            res.setWarehouseCode(wh.getCode());
            res.setWarehouseName(wh.getName());
        }
        res.setUnitId(os.getUnitId());
        InventoryUnit enteredUnit = unitMap.get(os.getUnitId());
        if (enteredUnit != null) res.setUnitCode(enteredUnit.getCode());
        res.setEnteredQuantity(os.getEnteredQuantity());
        res.setBaseQuantity(os.getBaseQuantity());
        res.setUnitCost(os.getUnitCost());
        res.setTotalValue(os.getTotalValue());
        res.setOpeningDate(os.getOpeningDate());
        res.setFinancialYearId(os.getFinancialYearId());
        res.setAccountingPeriodId(os.getAccountingPeriodId());
        res.setEquityAccountId(os.getEquityAccountId());
        res.setStatus(os.getStatus());
        res.setStockMovementId(os.getStockMovementId());
        res.setReversalMovementId(os.getReversalMovementId());
        res.setJournalEntryId(os.getJournalEntryId());
        res.setReversalJournalEntryId(os.getReversalJournalEntryId());
        res.setNotes(os.getNotes());
        res.setPostedAt(os.getPostedAt());
        res.setReversedAt(os.getReversedAt());
        res.setReversalReason(os.getReversalReason());
        res.setCreatedAt(os.getCreatedAt());
        res.setUpdatedAt(os.getUpdatedAt());
        res.setVersion(os.getVersion());
        return res;
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
