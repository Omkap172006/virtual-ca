package com.virtualca.service.inventory;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.JournalEntryLineRequest;
import com.virtualca.dto.accounting.JournalEntryRequest;
import com.virtualca.dto.accounting.JournalEntryResponse;
import com.virtualca.dto.inventory.*;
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
public class InventoryMovementService {

    private static final String SOURCE_MANUAL_RECEIPT = "MANUAL_RECEIPT";
    private static final String SOURCE_MANUAL_ISSUE = "MANUAL_ISSUE";
    private static final String SOURCE_MANUAL_ISSUE_ACCT = "MANUAL_ISSUE_ACCT";
    private static final String SOURCE_MANUAL_TRANSFER = "MANUAL_TRANSFER";
    private static final String SOURCE_ADJ_PREFIX = "ADJ_";
    public static final String SOURCE_GST_DOCUMENT = "GST_DOCUMENT";

    private final InventoryStockMovementRepository movementRepository;
    private final InventoryStockMovementLineRepository lineRepository;
    private final InventoryStockBalanceRepository balanceRepository;
    private final InventoryCostLayerRepository costLayerRepository;
    private final InventoryMovementSequenceRepository sequenceRepository;
    private final InventorySettingsRepository settingsRepository;
    private final InventoryItemRepository itemRepository;
    private final InventoryWarehouseRepository warehouseRepository;
    private final InventoryUnitRepository unitRepository;
    private final InventoryUnitConversionRepository conversionRepository;
    private final InventoryAccountValidator accountValidator;
    private final AccountingPeriodService periodService;
    private final DoubleEntryAccountingEngine accountingEngine;
    private final AuditLogService auditLogService;

    public InventoryMovementService(InventoryStockMovementRepository movementRepository,
                                    InventoryStockMovementLineRepository lineRepository,
                                    InventoryStockBalanceRepository balanceRepository,
                                    InventoryCostLayerRepository costLayerRepository,
                                    InventoryMovementSequenceRepository sequenceRepository,
                                    InventorySettingsRepository settingsRepository,
                                    InventoryItemRepository itemRepository,
                                    InventoryWarehouseRepository warehouseRepository,
                                    InventoryUnitRepository unitRepository,
                                    InventoryUnitConversionRepository conversionRepository,
                                    InventoryAccountValidator accountValidator,
                                    AccountingPeriodService periodService,
                                    DoubleEntryAccountingEngine accountingEngine,
                                    AuditLogService auditLogService) {
        this.movementRepository = movementRepository;
        this.lineRepository = lineRepository;
        this.balanceRepository = balanceRepository;
        this.costLayerRepository = costLayerRepository;
        this.sequenceRepository = sequenceRepository;
        this.settingsRepository = settingsRepository;
        this.itemRepository = itemRepository;
        this.warehouseRepository = warehouseRepository;
        this.unitRepository = unitRepository;
        this.conversionRepository = conversionRepository;
        this.accountValidator = accountValidator;
        this.periodService = periodService;
        this.accountingEngine = accountingEngine;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<StockBalanceResponse> getBalances(UUID organizationId, UUID warehouseId, UUID itemId, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        Page<InventoryStockBalance> resultPage = balanceRepository.searchBalances(
                organizationId, warehouseId, itemId, PageRequest.of(safePage, safeSize));

        Map<UUID, InventoryItem> itemMap = new HashMap<>();
        Map<UUID, InventoryWarehouse> whMap = warehouseRepository.findByOrganizationIdOrderByNameAsc(organizationId)
                .stream().collect(Collectors.toMap(InventoryWarehouse::getId, w -> w, (a, b) -> a));
        Map<UUID, InventoryUnit> unitMap = unitRepository.findByOrganizationIdOrderByCodeAsc(organizationId)
                .stream().collect(Collectors.toMap(InventoryUnit::getId, u -> u, (a, b) -> a));

        List<StockBalanceResponse> content = resultPage.getContent().stream().map(b -> {
            InventoryItem item = itemMap.computeIfAbsent(b.getItemId(),
                    id -> itemRepository.findByIdAndOrganizationId(id, organizationId).orElse(null));
            InventoryWarehouse wh = whMap.get(b.getWarehouseId());
            StockBalanceResponse res = new StockBalanceResponse();
            res.setId(b.getId());
            res.setOrganizationId(b.getOrganizationId());
            res.setItemId(b.getItemId());
            if (item != null) {
                res.setItemSku(item.getSku());
                res.setItemName(item.getName());
                InventoryUnit u = unitMap.get(item.getBaseUnitId());
                if (u != null) res.setBaseUnitCode(u.getCode());
            }
            res.setWarehouseId(b.getWarehouseId());
            if (wh != null) {
                res.setWarehouseCode(wh.getCode());
                res.setWarehouseName(wh.getName());
            }
            res.setQuantityOnHand(b.getQuantityOnHand());
            res.setTotalValue(b.getTotalValue());
            res.setAverageUnitCost(b.getAverageUnitCost());
            res.setUpdatedAt(b.getUpdatedAt());
            res.setVersion(b.getVersion());
            return res;
        }).toList();

        return new PaginatedResponse<>(content, resultPage.getNumber(), resultPage.getSize(),
                resultPage.getTotalElements(), resultPage.getTotalPages(), resultPage.isLast());
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<StockMovementResponse> searchMovements(
            UUID organizationId, InventoryMovementType movementType, InventoryMovementStatus status,
            UUID warehouseId, UUID itemId, LocalDate fromDate, LocalDate toDate, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        Page<InventoryStockMovement> resultPage = movementRepository.searchMovements(
                organizationId, movementType, status, warehouseId, itemId, fromDate, toDate,
                PageRequest.of(safePage, safeSize));

        List<StockMovementResponse> content = resultPage.getContent().stream()
                .map(m -> toResponse(organizationId, m, false))
                .toList();

        return new PaginatedResponse<>(content, resultPage.getNumber(), resultPage.getSize(),
                resultPage.getTotalElements(), resultPage.getTotalPages(), resultPage.isLast());
    }

    @Transactional(readOnly = true)
    public StockMovementResponse getMovement(UUID organizationId, UUID id) {
        InventoryStockMovement m = movementRepository.findByIdAndOrganizationId(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Stock movement not found"));
        return toResponse(organizationId, m, true);
    }

    @Transactional
    public StockMovementResponse createReceipt(UUID organizationId, StockReceiptRequest request,
                                             UUID actorUserId, String actorEmail) {
        periodService.validatePeriodIsOpenForDate(organizationId, request.getMovementDate());
        String sourceType = trimToNull(request.getSourceType()) != null ? request.getSourceType().trim() : SOURCE_MANUAL_RECEIPT;
        checkSourceIdempotency(organizationId, sourceType, request.getSourceId());

        InventoryStockMovement mov = buildDraftHeader(
                organizationId, InventoryMovementType.PURCHASE_RECEIPT, sourceType, request.getSourceId(),
                request.getMovementDate(), request.getNotes(), actorUserId);

        List<InventoryStockMovementLine> lines = new ArrayList<>();
        int lineNum = 1;
        for (StockReceiptRequest.Line reqLine : request.getLines()) {
            InventoryItem item = validateActiveStockItem(organizationId, reqLine.getItemId());
            validateActiveWarehouse(organizationId, reqLine.getWarehouseId());
            BigDecimal baseQty = convertToBaseUnit(organizationId, reqLine.getQuantity(), reqLine.getUnitId(), item.getBaseUnitId());
            BigDecimal unitCost = reqLine.getUnitCost().setScale(4, RoundingMode.HALF_UP);
            BigDecimal totalValue = baseQty.multiply(unitCost).setScale(4, RoundingMode.HALF_UP);

            InventoryStockMovementLine line = new InventoryStockMovementLine();
            line.setOrganizationId(organizationId);
            line.setMovementId(mov.getId());
            line.setLineNumber(lineNum++);
            line.setItemId(item.getId());
            line.setWarehouseId(reqLine.getWarehouseId());
            line.setDirection(InventoryMovementDirection.IN);
            line.setQuantity(baseQty);
            line.setUnitCost(unitCost);
            line.setTotalValue(totalValue);
            lines.add(lineRepository.save(line));
        }

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_RECEIPT_CREATED",
                "Created receipt " + mov.getMovementNumber());
        return request.isAutoPost()
                ? postMovementInternal(organizationId, mov, lines, actorUserId, actorEmail)
                : toResponse(organizationId, mov, true);
    }

    @Transactional
    public StockMovementResponse createIssue(UUID organizationId, StockIssueRequest request,
                                           UUID actorUserId, String actorEmail) {
        periodService.validatePeriodIsOpenForDate(organizationId, request.getMovementDate());
        String sourceType = trimToNull(request.getSourceType()) != null
                ? request.getSourceType().trim()
                : (request.isPostAccounting() ? SOURCE_MANUAL_ISSUE_ACCT : SOURCE_MANUAL_ISSUE);
        checkSourceIdempotency(organizationId, sourceType, request.getSourceId());

        InventoryStockMovement mov = buildDraftHeader(
                organizationId, InventoryMovementType.SALES_ISSUE, sourceType, request.getSourceId(),
                request.getMovementDate(), request.getNotes(), actorUserId);

        List<InventoryStockMovementLine> lines = new ArrayList<>();
        int lineNum = 1;
        for (StockIssueRequest.Line reqLine : request.getLines()) {
            InventoryItem item = validateActiveStockItem(organizationId, reqLine.getItemId());
            validateActiveWarehouse(organizationId, reqLine.getWarehouseId());
            BigDecimal baseQty = convertToBaseUnit(organizationId, reqLine.getQuantity(), reqLine.getUnitId(), item.getBaseUnitId());

            InventoryStockMovementLine line = new InventoryStockMovementLine();
            line.setOrganizationId(organizationId);
            line.setMovementId(mov.getId());
            line.setLineNumber(lineNum++);
            line.setItemId(item.getId());
            line.setWarehouseId(reqLine.getWarehouseId());
            line.setDirection(InventoryMovementDirection.OUT);
            line.setQuantity(baseQty);
            line.setUnitCost(BigDecimal.ZERO);
            line.setTotalValue(BigDecimal.ZERO);
            lines.add(lineRepository.save(line));
        }

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_ISSUE_CREATED",
                "Created issue " + mov.getMovementNumber());
        return request.isAutoPost()
                ? postMovementInternal(organizationId, mov, lines, actorUserId, actorEmail)
                : toResponse(organizationId, mov, true);
    }

    @Transactional
    public StockMovementResponse createTransfer(UUID organizationId, WarehouseTransferRequest request,
                                              UUID actorUserId, String actorEmail) {
        if (request.getSourceWarehouseId().equals(request.getTargetWarehouseId())) {
            throw new IllegalArgumentException("Source and destination warehouses must be different");
        }
        periodService.validatePeriodIsOpenForDate(organizationId, request.getMovementDate());
        validateActiveWarehouse(organizationId, request.getSourceWarehouseId());
        validateActiveWarehouse(organizationId, request.getTargetWarehouseId());

        InventoryStockMovement mov = buildDraftHeader(
                organizationId, InventoryMovementType.WAREHOUSE_TRANSFER, SOURCE_MANUAL_TRANSFER, null,
                request.getMovementDate(), request.getNotes(), actorUserId);

        List<InventoryStockMovementLine> lines = new ArrayList<>();
        int lineNum = 1;
        for (WarehouseTransferRequest.Line reqLine : request.getLines()) {
            InventoryItem item = validateActiveStockItem(organizationId, reqLine.getItemId());
            BigDecimal baseQty = convertToBaseUnit(organizationId, reqLine.getQuantity(), reqLine.getUnitId(), item.getBaseUnitId());

            InventoryStockMovementLine outLine = new InventoryStockMovementLine();
            outLine.setOrganizationId(organizationId);
            outLine.setMovementId(mov.getId());
            outLine.setLineNumber(lineNum++);
            outLine.setItemId(item.getId());
            outLine.setWarehouseId(request.getSourceWarehouseId());
            outLine.setDirection(InventoryMovementDirection.OUT);
            outLine.setQuantity(baseQty);
            outLine.setUnitCost(BigDecimal.ZERO);
            outLine.setTotalValue(BigDecimal.ZERO);
            outLine = lineRepository.save(outLine);
            lines.add(outLine);

            InventoryStockMovementLine inLine = new InventoryStockMovementLine();
            inLine.setOrganizationId(organizationId);
            inLine.setMovementId(mov.getId());
            inLine.setLineNumber(lineNum++);
            inLine.setItemId(item.getId());
            inLine.setWarehouseId(request.getTargetWarehouseId());
            inLine.setDirection(InventoryMovementDirection.IN);
            inLine.setQuantity(baseQty);
            inLine.setUnitCost(BigDecimal.ZERO);
            inLine.setTotalValue(BigDecimal.ZERO);
            inLine.setSourceLineId(outLine.getId());
            lines.add(lineRepository.save(inLine));
        }

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_TRANSFER_CREATED",
                "Created warehouse transfer " + mov.getMovementNumber());
        return request.isAutoPost()
                ? postMovementInternal(organizationId, mov, lines, actorUserId, actorEmail)
                : toResponse(organizationId, mov, true);
    }

    @Transactional
    public StockMovementResponse createAdjustment(UUID organizationId, StockAdjustmentRequest request,
                                                UUID actorUserId, String actorEmail) {
        periodService.validatePeriodIsOpenForDate(organizationId, request.getMovementDate());
        accountValidator.validateAccount(organizationId, request.getAdjustmentAccountId(),
                "Adjustment", InventoryAccountValidator.adjustmentAllowed());

        InventoryItem item = validateActiveStockItem(organizationId, request.getItemId());
        validateActiveWarehouse(organizationId, request.getWarehouseId());
        BigDecimal baseQty = convertToBaseUnit(organizationId, request.getQuantity(), request.getUnitId(), item.getBaseUnitId());

        boolean isGain = request.getAdjustmentType() == StockAdjustmentRequest.AdjustmentDirection.GAIN;
        BigDecimal unitCost = BigDecimal.ZERO;
        BigDecimal totalValue = BigDecimal.ZERO;
        if (isGain) {
            if (request.getUnitCost() == null || request.getUnitCost().compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Non-negative unit cost is required for stock adjustment gain");
            }
            unitCost = request.getUnitCost().setScale(4, RoundingMode.HALF_UP);
            totalValue = baseQty.multiply(unitCost).setScale(4, RoundingMode.HALF_UP);
        }

        String encodedAdjAccount = SOURCE_ADJ_PREFIX + request.getAdjustmentAccountId().toString().replace("-", "");
        InventoryStockMovement mov = buildDraftHeader(
                organizationId, InventoryMovementType.STOCK_ADJUSTMENT, encodedAdjAccount, null,
                request.getMovementDate(), request.getNotes(), actorUserId);

        InventoryStockMovementLine line = new InventoryStockMovementLine();
        line.setOrganizationId(organizationId);
        line.setMovementId(mov.getId());
        line.setLineNumber(1);
        line.setItemId(item.getId());
        line.setWarehouseId(request.getWarehouseId());
        line.setDirection(isGain ? InventoryMovementDirection.IN : InventoryMovementDirection.OUT);
        line.setQuantity(baseQty);
        line.setUnitCost(unitCost);
        line.setTotalValue(totalValue);
        List<InventoryStockMovementLine> lines = List.of(lineRepository.save(line));

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_ADJUSTMENT_CREATED",
                "Created stock adjustment " + mov.getMovementNumber());
        return request.isAutoPost()
                ? postMovementInternal(organizationId, mov, lines, actorUserId, actorEmail)
                : toResponse(organizationId, mov, true);
    }

    @Transactional
    public StockMovementResponse postMovement(UUID organizationId, UUID id, UUID actorUserId, String actorEmail) {
        InventoryStockMovement mov = movementRepository.findByIdAndOrganizationIdForUpdate(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Stock movement not found"));
        if (mov.getStatus() != InventoryMovementStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT stock movements can be posted (current status: " + mov.getStatus() + ")");
        }
        List<InventoryStockMovementLine> lines = lineRepository.findByOrganizationIdAndMovementIdOrderByLineNumberAsc(organizationId, id);
        return postMovementInternal(organizationId, mov, lines, actorUserId, actorEmail);
    }

    @Transactional
    public InventoryStockMovement postGstPurchaseReceipt(UUID organizationId, UUID docId, String docNumber,
                                                         LocalDate docDate, List<GstReceiptLineInput> inputs,
                                                         UUID actorUserId, String actorEmail) {
        if (inputs == null || inputs.isEmpty()) {
            throw new IllegalArgumentException("At least one stock line is required for GST purchase receipt");
        }
        InventoryStockMovement mov = buildDraftHeader(
                organizationId, InventoryMovementType.PURCHASE_RECEIPT, SOURCE_GST_DOCUMENT, docId,
                docDate, "GST Purchase Bill " + docNumber, actorUserId);
        mov = movementRepository.save(mov);

        List<InventoryStockMovementLine> lines = new ArrayList<>();
        int lineNum = 1;
        for (GstReceiptLineInput in : inputs) {
            InventoryItem item = validateActiveStockItem(organizationId, in.itemId());
            validateActiveWarehouse(organizationId, in.warehouseId());
            UUID effectiveUnitId = in.unitId() != null ? in.unitId() : item.getBaseUnitId();
            BigDecimal baseQty = convertToBaseUnit(organizationId, in.quantity(), effectiveUnitId, item.getBaseUnitId());
            BigDecimal totalVal = in.totalAssetValue().setScale(4, RoundingMode.HALF_UP);
            BigDecimal unitCost = totalVal.divide(baseQty, 4, RoundingMode.HALF_UP);

            InventoryStockMovementLine line = new InventoryStockMovementLine();
            line.setOrganizationId(organizationId);
            line.setMovementId(mov.getId());
            line.setLineNumber(lineNum++);
            line.setItemId(item.getId());
            line.setWarehouseId(in.warehouseId());
            line.setDirection(InventoryMovementDirection.IN);
            line.setQuantity(baseQty);
            line.setUnitCost(unitCost);
            line.setTotalValue(totalVal);
            line.setSourceLineId(in.sourceLineId());
            lines.add(lineRepository.save(line));
        }

        return postMovementEntity(organizationId, mov, lines, actorUserId, actorEmail);
    }

    @Transactional
    public GstSalesIssueResult postGstSalesIssue(UUID organizationId, UUID docId, String docNumber,
                                                   LocalDate docDate, List<GstIssueLineInput> inputs,
                                                   UUID actorUserId, String actorEmail) {
        if (inputs == null || inputs.isEmpty()) {
            throw new IllegalArgumentException("At least one stock line is required for GST sales issue");
        }
        InventoryStockMovement mov = buildDraftHeader(
                organizationId, InventoryMovementType.SALES_ISSUE, SOURCE_GST_DOCUMENT, docId,
                docDate, "GST Sales Invoice " + docNumber, actorUserId);
        mov = movementRepository.save(mov);

        List<InventoryStockMovementLine> lines = new ArrayList<>();
        Map<UUID, InventoryItem> itemsById = new HashMap<>();
        int lineNum = 1;
        for (GstIssueLineInput in : inputs) {
            InventoryItem item = itemsById.computeIfAbsent(in.itemId(), id -> validateActiveStockItem(organizationId, id));
            validateActiveWarehouse(organizationId, in.warehouseId());
            UUID effectiveUnitId = in.unitId() != null ? in.unitId() : item.getBaseUnitId();
            BigDecimal baseQty = convertToBaseUnit(organizationId, in.quantity(), effectiveUnitId, item.getBaseUnitId());

            InventoryStockMovementLine line = new InventoryStockMovementLine();
            line.setOrganizationId(organizationId);
            line.setMovementId(mov.getId());
            line.setLineNumber(lineNum++);
            line.setItemId(item.getId());
            line.setWarehouseId(in.warehouseId());
            line.setDirection(InventoryMovementDirection.OUT);
            line.setQuantity(baseQty);
            line.setUnitCost(BigDecimal.ZERO);
            line.setTotalValue(BigDecimal.ZERO);
            line.setSourceLineId(in.sourceLineId());
            lines.add(lineRepository.save(line));
        }

        InventoryStockMovement posted = postMovementEntity(organizationId, mov, lines, actorUserId, actorEmail);
        InventorySettings settings = loadSettings(organizationId);
        List<GstCostedIssueLine> costedLines = new ArrayList<>();
        for (InventoryStockMovementLine line : lines) {
            if (line.getTotalValue() != null && line.getTotalValue().compareTo(BigDecimal.ZERO) > 0) {
                InventoryItem item = itemsById.get(line.getItemId());
                UUID invAcc = resolveInventoryAccount(organizationId, item, settings);
                UUID cogsAcc = resolveCogsAccount(organizationId, item, settings);
                costedLines.add(new GstCostedIssueLine(item.getId(), item.getName(), invAcc, cogsAcc, line.getTotalValue()));
            }
        }
        return new GstSalesIssueResult(posted, costedLines);
    }

    @Transactional
    public InventoryStockMovement postGstPurchaseReturn(UUID organizationId, UUID docId, String docNumber,
                                                        LocalDate docDate, List<GstPurchaseReturnLineInput> inputs,
                                                        UUID actorUserId, String actorEmail) {
        if (inputs == null || inputs.isEmpty()) {
            throw new IllegalArgumentException("At least one stock line is required for GST purchase return");
        }
        InventoryStockMovement mov = buildDraftHeader(
                organizationId, InventoryMovementType.PURCHASE_RETURN, SOURCE_GST_DOCUMENT, docId,
                docDate, "GST Purchase Credit Note " + docNumber, actorUserId);
        mov = movementRepository.save(mov);

        List<InventoryStockMovementLine> lines = new ArrayList<>();
        Map<UUID, UUID> origPurchaseLineByReturnLineId = new HashMap<>();
        int lineNum = 1;
        for (GstPurchaseReturnLineInput in : inputs) {
            InventoryItem item = validateActiveStockItem(organizationId, in.itemId());
            validateActiveWarehouse(organizationId, in.warehouseId());
            InventoryStockMovementLine origMovLine = lineRepository.findById(in.origPurchaseMovementLineId())
                    .filter(l -> organizationId.equals(l.getOrganizationId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Original purchase movement line not found"));

            UUID effectiveUnitId = in.unitId() != null ? in.unitId() : item.getBaseUnitId();
            BigDecimal baseQty = convertToBaseUnit(organizationId, in.quantity(), effectiveUnitId, item.getBaseUnitId());

            BigDecimal returnValue;
            if (in.remainingReturnableBaseQty() != null && in.remainingReturnableBaseQty().compareTo(baseQty) == 0) {
                returnValue = in.remainingReturnableValue().setScale(4, RoundingMode.HALF_UP);
            } else {
                returnValue = baseQty.multiply(origMovLine.getUnitCost()).setScale(4, RoundingMode.HALF_UP);
            }
            if (in.creditNoteAssetValue() != null
                    && returnValue.setScale(2, RoundingMode.HALF_UP)
                            .compareTo(in.creditNoteAssetValue().setScale(2, RoundingMode.HALF_UP)) != 0) {
                throw new IllegalStateException(
                        "Purchase credit note inventory asset value (" + in.creditNoteAssetValue()
                                + ") does not reconcile with original purchase cost (" + returnValue + ")");
            }
            BigDecimal unitCost = returnValue.divide(baseQty, 4, RoundingMode.HALF_UP);

            InventoryStockMovementLine line = new InventoryStockMovementLine();
            line.setOrganizationId(organizationId);
            line.setMovementId(mov.getId());
            line.setLineNumber(lineNum++);
            line.setItemId(item.getId());
            line.setWarehouseId(in.warehouseId());
            line.setDirection(InventoryMovementDirection.OUT);
            line.setQuantity(baseQty);
            line.setUnitCost(unitCost);
            line.setTotalValue(returnValue);
            line.setSourceLineId(in.sourceLineId());
            InventoryStockMovementLine savedLine = lineRepository.save(line);
            lines.add(savedLine);
            origPurchaseLineByReturnLineId.put(savedLine.getId(), origMovLine.getId());
        }

        return postMovementEntity(organizationId, mov, lines, actorUserId, actorEmail, origPurchaseLineByReturnLineId);
    }

    @Transactional
    public GstSalesIssueResult postGstSalesReturn(UUID organizationId, UUID docId, String docNumber,
                                                    LocalDate docDate, List<GstSalesReturnLineInput> inputs,
                                                    UUID actorUserId, String actorEmail) {
        if (inputs == null || inputs.isEmpty()) {
            throw new IllegalArgumentException("At least one stock line is required for GST sales return");
        }
        InventoryStockMovement mov = buildDraftHeader(
                organizationId, InventoryMovementType.SALES_RETURN, SOURCE_GST_DOCUMENT, docId,
                docDate, "GST Sales Credit Note " + docNumber, actorUserId);
        mov = movementRepository.save(mov);

        List<InventoryStockMovementLine> lines = new ArrayList<>();
        Map<UUID, InventoryItem> itemsById = new HashMap<>();
        int lineNum = 1;
        for (GstSalesReturnLineInput in : inputs) {
            InventoryItem item = itemsById.computeIfAbsent(in.itemId(), id -> validateActiveStockItem(organizationId, id));
            validateActiveWarehouse(organizationId, in.warehouseId());
            InventoryStockMovementLine origMovLine = lineRepository.findById(in.origSalesMovementLineId())
                    .filter(l -> organizationId.equals(l.getOrganizationId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Original sales issue movement line not found"));

            UUID effectiveUnitId = in.unitId() != null ? in.unitId() : item.getBaseUnitId();
            BigDecimal baseQty = convertToBaseUnit(organizationId, in.quantity(), effectiveUnitId, item.getBaseUnitId());

            BigDecimal returnValue;
            if (in.remainingReturnableBaseQty() != null && in.remainingReturnableBaseQty().compareTo(baseQty) == 0) {
                returnValue = in.remainingReturnableValue().setScale(4, RoundingMode.HALF_UP);
            } else {
                returnValue = baseQty.multiply(origMovLine.getUnitCost()).setScale(4, RoundingMode.HALF_UP);
            }
            BigDecimal unitCost = returnValue.divide(baseQty, 4, RoundingMode.HALF_UP);

            InventoryStockMovementLine line = new InventoryStockMovementLine();
            line.setOrganizationId(organizationId);
            line.setMovementId(mov.getId());
            line.setLineNumber(lineNum++);
            line.setItemId(item.getId());
            line.setWarehouseId(in.warehouseId());
            line.setDirection(InventoryMovementDirection.IN);
            line.setQuantity(baseQty);
            line.setUnitCost(unitCost);
            line.setTotalValue(returnValue);
            line.setSourceLineId(in.sourceLineId());
            lines.add(lineRepository.save(line));
        }

        InventoryStockMovement posted = postMovementEntity(organizationId, mov, lines, actorUserId, actorEmail);
        InventorySettings settings = loadSettings(organizationId);
        List<GstCostedIssueLine> costedLines = new ArrayList<>();
        for (InventoryStockMovementLine line : lines) {
            if (line.getTotalValue() != null && line.getTotalValue().compareTo(BigDecimal.ZERO) > 0) {
                InventoryItem item = itemsById.get(line.getItemId());
                UUID invAcc = resolveInventoryAccount(organizationId, item, settings);
                UUID cogsAcc = resolveCogsAccount(organizationId, item, settings);
                costedLines.add(new GstCostedIssueLine(item.getId(), item.getName(), invAcc, cogsAcc, line.getTotalValue()));
            }
        }
        return new GstSalesIssueResult(posted, costedLines);
    }

    @Transactional
    public void attachGstCogsJournal(UUID organizationId, UUID movementId, UUID journalEntryId) {
        InventoryStockMovement mov = movementRepository.findByIdAndOrganizationIdForUpdate(movementId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Stock movement not found"));
        mov.setJournalEntryId(journalEntryId);
        movementRepository.save(mov);
    }

    @Transactional
    public StockMovementResponse reverseMovement(UUID organizationId, UUID id, String reason,
                                                 UUID actorUserId, String actorEmail) {
        InventoryStockMovement orig = movementRepository.findByIdAndOrganizationIdForUpdate(id, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Stock movement not found"));

        if (orig.getStatus() != InventoryMovementStatus.POSTED) {
            throw new IllegalStateException("Only POSTED stock movements can be reversed");
        }
        if (orig.getMovementType() == InventoryMovementType.OPENING_STOCK) {
            throw new IllegalStateException("Opening stock movements must be reversed via the Opening Stock endpoint");
        }
        if (orig.getMovementType() == InventoryMovementType.REVERSAL || orig.getReversedByMovementId() != null) {
            throw new IllegalStateException("Stock movement has already been reversed");
        }

        LocalDate reversalDate = LocalDate.now();
        periodService.validatePeriodIsOpenForDate(organizationId, reversalDate);

        List<InventoryStockMovementLine> origLines = lineRepository.findByOrganizationIdAndMovementIdOrderByLineNumberAsc(organizationId, id);
        Map<BalanceKey, InventoryStockBalance> lockedBalances = lockBalancesDeterministically(organizationId, origLines);
        InventorySettings settings = loadSettings(organizationId);

        String revNumber = generateNextMovementNumber(organizationId, reversalDate);
        OffsetDateTime now = OffsetDateTime.now();

        InventoryStockMovement rev = new InventoryStockMovement();
        rev.setOrganizationId(organizationId);
        rev.setMovementNumber(revNumber);
        rev.setMovementType(InventoryMovementType.REVERSAL);
        rev.setSourceType(orig.getMovementType().name() + "_REVERSAL");
        rev.setSourceId(orig.getId());
        rev.setMovementDate(reversalDate);
        rev.setStatus(InventoryMovementStatus.POSTED);
        rev.setReversalOfMovementId(orig.getId());
        rev.setNotes("Reversal of " + orig.getMovementNumber() + (trimToNull(reason) != null ? ": " + reason.trim() : ""));
        rev.setCreatedBy(actorUserId);
        rev.setPostedBy(actorUserId);
        rev.setPostedAt(now);
        rev = movementRepository.save(rev);

        int lineNum = 1;
        for (InventoryStockMovementLine origLine : origLines) {
            InventoryStockBalance bal = lockedBalances.get(new BalanceKey(origLine.getItemId(), origLine.getWarehouseId()));
            if (origLine.getDirection() == InventoryMovementDirection.IN) {
                if (bal.getQuantityOnHand().compareTo(origLine.getQuantity()) < 0) {
                    throw new IllegalStateException("Cannot reverse movement: attributable stock has already been consumed");
                }
                List<InventoryCostLayer> createdLayers = costLayerRepository.findAllByOrganizationIdAndSourceMovementId(organizationId, orig.getId());
                for (InventoryCostLayer layer : createdLayers) {
                    if (layer.getSourceMovementLineId().equals(origLine.getId())) {
                        if (layer.getRemainingQuantity().compareTo(layer.getOriginalQuantity()) < 0) {
                            throw new IllegalStateException("Cannot reverse movement: FIFO cost layer has already been partially or fully consumed");
                        }
                        layer.setRemainingQuantity(BigDecimal.ZERO);
                        layer.setTotalValue(BigDecimal.ZERO);
                        costLayerRepository.save(layer);
                    }
                }
                applyOutboundToBalance(bal, origLine.getQuantity(), origLine.getTotalValue(), settings.getCostingMethod());
            } else {
                // Reversing an OUT line restores stock + value (and restores a FIFO layer if FIFO is active)
                applyInboundToBalance(bal, origLine.getQuantity(), origLine.getTotalValue(), origLine.getUnitCost());
                if (settings.getCostingMethod() == InventoryCostingMethod.FIFO) {
                    InventoryCostLayer restoredLayer = new InventoryCostLayer();
                    restoredLayer.setOrganizationId(organizationId);
                    restoredLayer.setItemId(origLine.getItemId());
                    restoredLayer.setWarehouseId(origLine.getWarehouseId());
                    restoredLayer.setSourceMovementId(rev.getId());
                    restoredLayer.setSourceMovementLineId(origLine.getId());
                    restoredLayer.setReceivedDate(orig.getMovementDate());
                    restoredLayer.setOriginalQuantity(origLine.getQuantity());
                    restoredLayer.setRemainingQuantity(origLine.getQuantity());
                    restoredLayer.setUnitCost(origLine.getUnitCost());
                    restoredLayer.setTotalValue(origLine.getTotalValue());
                    costLayerRepository.save(restoredLayer);
                }
            }
            balanceRepository.save(bal);

            InventoryStockMovementLine revLine = new InventoryStockMovementLine();
            revLine.setOrganizationId(organizationId);
            revLine.setMovementId(rev.getId());
            revLine.setLineNumber(lineNum++);
            revLine.setItemId(origLine.getItemId());
            revLine.setWarehouseId(origLine.getWarehouseId());
            revLine.setDirection(origLine.getDirection() == InventoryMovementDirection.IN ? InventoryMovementDirection.OUT : InventoryMovementDirection.IN);
            revLine.setQuantity(origLine.getQuantity());
            revLine.setUnitCost(origLine.getUnitCost());
            revLine.setTotalValue(origLine.getTotalValue());
            revLine.setSourceLineId(origLine.getId());
            lineRepository.save(revLine);
        }

        if (orig.getJournalEntryId() != null) {
            JournalEntryResponse revJe = accountingEngine.reverseJournalEntry(
                    organizationId, orig.getJournalEntryId(),
                    trimToNull(reason) != null ? reason.trim() : "Reversal of " + orig.getMovementNumber(),
                    actorUserId, actorEmail);
            rev.setJournalEntryId(revJe.getId());
            rev = movementRepository.save(rev);
        }

        orig.setStatus(InventoryMovementStatus.REVERSED);
        orig.setReversedByMovementId(rev.getId());
        orig.setReversedBy(actorUserId);
        orig.setReversedAt(now);
        movementRepository.save(orig);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_MOVEMENT_REVERSED",
                "Reversed movement " + orig.getMovementNumber() + " -> " + rev.getMovementNumber());
        return toResponse(organizationId, rev, true);
    }

    private StockMovementResponse postMovementInternal(UUID organizationId, InventoryStockMovement mov,
                                                       List<InventoryStockMovementLine> lines,
                                                       UUID actorUserId, String actorEmail) {
        InventoryStockMovement posted = postMovementEntity(organizationId, mov, lines, actorUserId, actorEmail);
        return toResponse(organizationId, posted, true);
    }

    private InventoryStockMovement postMovementEntity(UUID organizationId, InventoryStockMovement mov,
                                                        List<InventoryStockMovementLine> lines,
                                                        UUID actorUserId, String actorEmail) {
        return postMovementEntity(organizationId, mov, lines, actorUserId, actorEmail, Collections.emptyMap());
    }

    private InventoryStockMovement postMovementEntity(UUID organizationId, InventoryStockMovement mov,
                                                        List<InventoryStockMovementLine> lines,
                                                        UUID actorUserId, String actorEmail,
                                                        Map<UUID, UUID> origPurchaseLineByReturnLineId) {
        if (lines == null || lines.isEmpty()) {
            throw new IllegalStateException("Stock movement has no lines to post");
        }
        periodService.validatePeriodIsOpenForDate(organizationId, mov.getMovementDate());
        checkSourceIdempotency(organizationId, mov.getSourceType(), mov.getSourceId());

        InventorySettings settings = loadSettings(organizationId);
        Map<BalanceKey, InventoryStockBalance> lockedBalances = lockBalancesDeterministically(organizationId, lines);

        // Validate items, warehouses, and backdating across all affected (item, warehouse) pairs
        Map<UUID, InventoryItem> itemMap = new HashMap<>();
        for (InventoryStockMovementLine l : lines) {
            itemMap.computeIfAbsent(l.getItemId(), id -> validateActiveStockItem(organizationId, id));
            validateActiveWarehouse(organizationId, l.getWarehouseId());
            if (movementRepository.existsLaterPostedMovement(organizationId, l.getItemId(), l.getWarehouseId(), mov.getMovementDate())) {
                throw new IllegalStateException(
                        "Backdated stock movement rejected: a later posted movement already exists for this item and warehouse");
            }
        }

        Map<UUID, List<InventoryCostLayer>> transferredLayersByOutLineId = new HashMap<>();
        List<JournalEntryLineRequest> jeLines = new ArrayList<>();

        for (InventoryStockMovementLine line : lines) {
            InventoryItem item = itemMap.get(line.getItemId());
            InventoryStockBalance bal = lockedBalances.get(new BalanceKey(line.getItemId(), line.getWarehouseId()));

            if (line.getDirection() == InventoryMovementDirection.OUT) {
                BigDecimal issueValue;
                if (mov.getMovementType() == InventoryMovementType.PURCHASE_RETURN) {
                    issueValue = processPurchaseReturnOutboundLine(
                            organizationId, settings, bal, line, origPurchaseLineByReturnLineId.get(line.getId()));
                } else {
                    boolean requirePositiveStock = SOURCE_GST_DOCUMENT.equals(mov.getSourceType());
                    issueValue = processOutboundLine(organizationId, settings, bal, line, transferredLayersByOutLineId, requirePositiveStock);
                }
                balanceRepository.save(bal);
                lineRepository.save(line);

                if (mov.getMovementType() == InventoryMovementType.SALES_ISSUE
                        && SOURCE_MANUAL_ISSUE_ACCT.equals(mov.getSourceType())
                        && issueValue.compareTo(BigDecimal.ZERO) > 0) {
                    UUID invAcc = resolveInventoryAccount(organizationId, item, settings);
                    UUID cogsAcc = resolveCogsAccount(organizationId, item, settings);
                    jeLines.add(new JournalEntryLineRequest(cogsAcc, issueValue, BigDecimal.ZERO, "COGS: " + item.getName()));
                    jeLines.add(new JournalEntryLineRequest(invAcc, BigDecimal.ZERO, issueValue, "Inventory issue: " + item.getName()));
                } else if (mov.getMovementType() == InventoryMovementType.STOCK_ADJUSTMENT
                        && issueValue.compareTo(BigDecimal.ZERO) > 0) {
                    UUID invAcc = resolveInventoryAccount(organizationId, item, settings);
                    UUID adjAcc = decodeAdjustmentAccount(organizationId, mov.getSourceType());
                    jeLines.add(new JournalEntryLineRequest(adjAcc, issueValue, BigDecimal.ZERO, "Stock adjustment loss: " + item.getName()));
                    jeLines.add(new JournalEntryLineRequest(invAcc, BigDecimal.ZERO, issueValue, "Inventory loss: " + item.getName()));
                }
            } else {
                // IN line
                if (mov.getMovementType() == InventoryMovementType.WAREHOUSE_TRANSFER && line.getSourceLineId() != null) {
                    InventoryStockMovementLine pairedOut = lines.stream()
                            .filter(l -> l.getId().equals(line.getSourceLineId()))
                            .findFirst()
                            .orElseThrow(() -> new IllegalStateException("Paired transfer OUT line not found"));
                    line.setUnitCost(pairedOut.getUnitCost());
                    line.setTotalValue(pairedOut.getTotalValue());
                    lineRepository.save(line);

                    applyInboundToBalance(bal, line.getQuantity(), line.getTotalValue(), line.getUnitCost());
                    balanceRepository.save(bal);

                    if (settings.getCostingMethod() == InventoryCostingMethod.FIFO) {
                        for (InventoryCostLayer srcSlice : transferredLayersByOutLineId.getOrDefault(pairedOut.getId(), Collections.emptyList())) {
                            InventoryCostLayer destLayer = new InventoryCostLayer();
                            destLayer.setOrganizationId(organizationId);
                            destLayer.setItemId(line.getItemId());
                            destLayer.setWarehouseId(line.getWarehouseId());
                            destLayer.setSourceMovementId(mov.getId());
                            destLayer.setSourceMovementLineId(line.getId());
                            destLayer.setReceivedDate(srcSlice.getReceivedDate());
                            destLayer.setOriginalQuantity(srcSlice.getOriginalQuantity());
                            destLayer.setRemainingQuantity(srcSlice.getOriginalQuantity());
                            destLayer.setUnitCost(srcSlice.getUnitCost());
                            destLayer.setTotalValue(srcSlice.getTotalValue());
                            costLayerRepository.save(destLayer);
                        }
                    }
                } else {
                    applyInboundToBalance(bal, line.getQuantity(), line.getTotalValue(), line.getUnitCost());
                    balanceRepository.save(bal);
                    if (settings.getCostingMethod() == InventoryCostingMethod.FIFO) {
                        InventoryCostLayer layer = new InventoryCostLayer();
                        layer.setOrganizationId(organizationId);
                        layer.setItemId(line.getItemId());
                        layer.setWarehouseId(line.getWarehouseId());
                        layer.setSourceMovementId(mov.getId());
                        layer.setSourceMovementLineId(line.getId());
                        layer.setReceivedDate(mov.getMovementDate());
                        layer.setOriginalQuantity(line.getQuantity());
                        layer.setRemainingQuantity(line.getQuantity());
                        layer.setUnitCost(line.getUnitCost());
                        layer.setTotalValue(line.getTotalValue());
                        costLayerRepository.save(layer);
                    }
                    if (mov.getMovementType() == InventoryMovementType.STOCK_ADJUSTMENT
                            && line.getTotalValue().compareTo(BigDecimal.ZERO) > 0) {
                        UUID invAcc = resolveInventoryAccount(organizationId, item, settings);
                        UUID adjAcc = decodeAdjustmentAccount(organizationId, mov.getSourceType());
                        jeLines.add(new JournalEntryLineRequest(invAcc, line.getTotalValue(), BigDecimal.ZERO, "Stock adjustment gain: " + item.getName()));
                        jeLines.add(new JournalEntryLineRequest(adjAcc, BigDecimal.ZERO, line.getTotalValue(), "Inventory gain: " + item.getName()));
                    }
                }
            }
        }

        if (!jeLines.isEmpty()) {
            JournalEntryResponse jeRes = accountingEngine.createJournalEntry(
                    organizationId,
                    new JournalEntryRequest(
                            mov.getMovementDate(),
                            mov.getMovementNumber(),
                            mov.getMovementType() + " " + mov.getMovementNumber(),
                            true,
                            jeLines
                    ),
                    actorUserId,
                    actorEmail
            );
            mov.setJournalEntryId(jeRes.getId());
        }

        mov.setStatus(InventoryMovementStatus.POSTED);
        mov.setPostedBy(actorUserId);
        mov.setPostedAt(OffsetDateTime.now());
        mov = movementRepository.save(mov);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "INVENTORY_MOVEMENT_POSTED",
                "Posted " + mov.getMovementType() + " " + mov.getMovementNumber());
        return mov;
    }

    private BigDecimal processPurchaseReturnOutboundLine(UUID organizationId, InventorySettings settings,
                                                         InventoryStockBalance bal, InventoryStockMovementLine line,
                                                         UUID origPurchaseMovLineId) {
        BigDecimal qty = line.getQuantity();
        if (bal.getQuantityOnHand().compareTo(qty) < 0) {
            throw new IllegalStateException("Insufficient stock on hand in warehouse for purchase return (available: "
                    + bal.getQuantityOnHand() + ", requested: " + qty + ")");
        }
        if (settings.getCostingMethod() == InventoryCostingMethod.FIFO) {
            if (origPurchaseMovLineId == null) {
                throw new IllegalStateException("Original purchase movement line is required for FIFO purchase return");
            }
            InventoryCostLayer origLayer = costLayerRepository.findByOrganizationIdAndSourceMovementLineId(
                            organizationId, origPurchaseMovLineId)
                    .orElseThrow(() -> new IllegalStateException(
                            "Original FIFO cost layer not found for purchase return"));
            if (origLayer.getRemainingQuantity().compareTo(qty) < 0) {
                throw new IllegalStateException(
                        "Insufficient remaining quantity in original FIFO cost layer (available: "
                                + origLayer.getRemainingQuantity() + ", requested: " + qty + ")");
            }
            origLayer.setRemainingQuantity(origLayer.getRemainingQuantity().subtract(qty).setScale(4, RoundingMode.HALF_UP));
            origLayer.setTotalValue(origLayer.getRemainingQuantity().compareTo(BigDecimal.ZERO) == 0
                    ? BigDecimal.ZERO
                    : origLayer.getRemainingQuantity().multiply(origLayer.getUnitCost()).setScale(4, RoundingMode.HALF_UP));
            costLayerRepository.save(origLayer);
            applyOutboundToBalance(bal, qty, line.getTotalValue(), InventoryCostingMethod.FIFO);
        } else {
            applyOutboundToBalance(bal, qty, line.getTotalValue(), InventoryCostingMethod.WEIGHTED_AVERAGE);
        }
        return line.getTotalValue();
    }

    private BigDecimal processOutboundLine(UUID organizationId, InventorySettings settings,
                                           InventoryStockBalance bal, InventoryStockMovementLine line,
                                           Map<UUID, List<InventoryCostLayer>> transferSlices,
                                           boolean requirePositiveStock) {
        BigDecimal qty = line.getQuantity();
        if ((requirePositiveStock || !settings.isAllowNegativeStock()) && bal.getQuantityOnHand().compareTo(qty) < 0) {
            throw new IllegalStateException("Insufficient stock on hand in warehouse (available: "
                    + bal.getQuantityOnHand() + ", requested: " + qty + ")");
        }

        if (settings.getCostingMethod() == InventoryCostingMethod.FIFO) {
            List<InventoryCostLayer> layers = costLayerRepository.findAvailableLayersForFifoUpdate(
                    organizationId, line.getItemId(), line.getWarehouseId());
            BigDecimal totalAvail = layers.stream()
                    .map(InventoryCostLayer::getRemainingQuantity)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (totalAvail.compareTo(qty) < 0) {
                throw new IllegalStateException(
                        "Insufficient FIFO cost layers for outbound movement (available: "
                                + totalAvail + ", requested: " + qty + "); cannot fabricate FIFO layers");
            }

            BigDecimal remainingToConsume = qty;
            BigDecimal totalCost = BigDecimal.ZERO;
            List<InventoryCostLayer> slices = new ArrayList<>();

            for (InventoryCostLayer layer : layers) {
                if (remainingToConsume.compareTo(BigDecimal.ZERO) <= 0) break;
                BigDecimal take = remainingToConsume.min(layer.getRemainingQuantity()).setScale(4, RoundingMode.HALF_UP);
                BigDecimal sliceCost = take.multiply(layer.getUnitCost()).setScale(4, RoundingMode.HALF_UP);

                layer.setRemainingQuantity(layer.getRemainingQuantity().subtract(take).setScale(4, RoundingMode.HALF_UP));
                layer.setTotalValue(layer.getRemainingQuantity().multiply(layer.getUnitCost()).setScale(4, RoundingMode.HALF_UP));
                costLayerRepository.save(layer);

                InventoryCostLayer slice = new InventoryCostLayer();
                slice.setReceivedDate(layer.getReceivedDate());
                slice.setOriginalQuantity(take);
                slice.setUnitCost(layer.getUnitCost());
                slice.setTotalValue(sliceCost);
                slices.add(slice);

                totalCost = totalCost.add(sliceCost);
                remainingToConsume = remainingToConsume.subtract(take);
            }
            transferSlices.put(line.getId(), slices);

            BigDecimal avgOutCost = totalCost.divide(qty, 4, RoundingMode.HALF_UP);
            line.setUnitCost(avgOutCost);
            line.setTotalValue(totalCost.setScale(4, RoundingMode.HALF_UP));
            applyOutboundToBalance(bal, qty, line.getTotalValue(), InventoryCostingMethod.FIFO);
            return line.getTotalValue();
        } else {
            BigDecimal avgCost = bal.getAverageUnitCost() != null ? bal.getAverageUnitCost() : BigDecimal.ZERO;
            BigDecimal issueVal = qty.multiply(avgCost).setScale(4, RoundingMode.HALF_UP);
            line.setUnitCost(avgCost);
            line.setTotalValue(issueVal);
            applyOutboundToBalance(bal, qty, issueVal, InventoryCostingMethod.WEIGHTED_AVERAGE);
            return issueVal;
        }
    }

    private void applyInboundToBalance(InventoryStockBalance bal, BigDecimal qty, BigDecimal val, BigDecimal unitCost) {
        BigDecimal newQty = bal.getQuantityOnHand().add(qty).setScale(4, RoundingMode.HALF_UP);
        BigDecimal newVal = bal.getTotalValue().add(val).setScale(4, RoundingMode.HALF_UP);
        BigDecimal newAvg;
        if (newQty.compareTo(BigDecimal.ZERO) > 0 && newVal.compareTo(BigDecimal.ZERO) >= 0) {
            newAvg = newVal.divide(newQty, 4, RoundingMode.HALF_UP);
        } else {
            newAvg = unitCost.compareTo(BigDecimal.ZERO) > 0 ? unitCost : bal.getAverageUnitCost();
        }
        bal.setQuantityOnHand(newQty);
        bal.setTotalValue(newVal);
        bal.setAverageUnitCost(newAvg);
    }

    private void applyOutboundToBalance(InventoryStockBalance bal, BigDecimal qty, BigDecimal val, InventoryCostingMethod method) {
        BigDecimal newQty = bal.getQuantityOnHand().subtract(qty).setScale(4, RoundingMode.HALF_UP);
        BigDecimal newVal = bal.getTotalValue().subtract(val).setScale(4, RoundingMode.HALF_UP);
        BigDecimal newAvg;
        if (newQty.compareTo(BigDecimal.ZERO) > 0 && newVal.compareTo(BigDecimal.ZERO) >= 0) {
            newAvg = method == InventoryCostingMethod.FIFO
                    ? newVal.divide(newQty, 4, RoundingMode.HALF_UP)
                    : bal.getAverageUnitCost();
        } else {
            newAvg = bal.getAverageUnitCost();
        }
        bal.setQuantityOnHand(newQty);
        bal.setTotalValue(newVal);
        bal.setAverageUnitCost(newAvg);
    }

    private Map<BalanceKey, InventoryStockBalance> lockBalancesDeterministically(
            UUID organizationId, List<InventoryStockMovementLine> lines) {
        List<BalanceKey> sortedKeys = lines.stream()
                .map(l -> new BalanceKey(l.getItemId(), l.getWarehouseId()))
                .distinct()
                .sorted(Comparator.comparing(BalanceKey::itemId).thenComparing(BalanceKey::warehouseId))
                .toList();

        Map<BalanceKey, InventoryStockBalance> locked = new LinkedHashMap<>();
        for (BalanceKey key : sortedKeys) {
            balanceRepository.insertBalanceIfAbsent(UUID.randomUUID(), organizationId, key.itemId(), key.warehouseId());
            InventoryStockBalance bal = balanceRepository.findForUpdate(organizationId, key.itemId(), key.warehouseId())
                    .orElseGet(() -> {
                        InventoryStockBalance created = new InventoryStockBalance();
                        created.setOrganizationId(organizationId);
                        created.setItemId(key.itemId());
                        created.setWarehouseId(key.warehouseId());
                        return created;
                    });
            locked.put(key, bal);
        }
        return locked;
    }

    private InventoryStockMovement buildDraftHeader(UUID organizationId, InventoryMovementType type, String sourceType,
                                                    UUID sourceId, LocalDate movementDate, String notes, UUID actorUserId) {
        InventoryStockMovement mov = new InventoryStockMovement();
        mov.setOrganizationId(organizationId);
        mov.setMovementNumber(generateNextMovementNumber(organizationId, movementDate));
        mov.setMovementType(type);
        mov.setSourceType(sourceType);
        mov.setSourceId(sourceId);
        mov.setMovementDate(movementDate);
        mov.setStatus(InventoryMovementStatus.DRAFT);
        mov.setNotes(trimToNull(notes));
        mov.setCreatedBy(actorUserId);
        return movementRepository.save(mov);
    }

    private void checkSourceIdempotency(UUID organizationId, String sourceType, UUID sourceId) {
        if (sourceId != null && movementRepository.existsByOrganizationIdAndSourceTypeAndSourceIdAndStatusAndMovementTypeNot(
                organizationId, sourceType, sourceId, InventoryMovementStatus.POSTED, InventoryMovementType.REVERSAL)) {
            throw new IllegalStateException("A posted stock movement already exists for this source reference");
        }
    }

    private InventorySettings loadSettings(UUID organizationId) {
        return settingsRepository.findByOrganizationId(organizationId).orElseGet(() -> {
            InventorySettings d = new InventorySettings();
            d.setOrganizationId(organizationId);
            d.setCostingMethod(InventoryCostingMethod.WEIGHTED_AVERAGE);
            d.setAllowNegativeStock(false);
            return d;
        });
    }

    private UUID resolveInventoryAccount(UUID organizationId, InventoryItem item, InventorySettings settings) {
        UUID accId = item.getInventoryAccountId() != null ? item.getInventoryAccountId() : settings.getDefaultInventoryAccountId();
        if (accId == null) {
            throw new IllegalStateException("Inventory Asset account must be configured on the item or in Inventory Settings");
        }
        accountValidator.validateAccount(organizationId, accId, "Inventory", InventoryAccountValidator.assetOnly());
        return accId;
    }

    private UUID resolveCogsAccount(UUID organizationId, InventoryItem item, InventorySettings settings) {
        UUID accId = item.getCogsAccountId() != null ? item.getCogsAccountId() : settings.getDefaultCogsAccountId();
        if (accId == null) {
            throw new IllegalStateException("COGS account must be configured on the item or in Inventory Settings");
        }
        accountValidator.validateAccount(organizationId, accId, "COGS", InventoryAccountValidator.expenseOnly());
        return accId;
    }

    private UUID decodeAdjustmentAccount(UUID organizationId, String sourceType) {
        if (sourceType == null || !sourceType.startsWith(SOURCE_ADJ_PREFIX)) {
            throw new IllegalStateException("Adjustment account reference is missing");
        }
        String raw = sourceType.substring(SOURCE_ADJ_PREFIX.length());
        String formatted = raw.replaceFirst(
                "(\\p{XDigit}{8})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}{4})(\\p{XDigit}+)",
                "$1-$2-$3-$4-$5");
        UUID adjAccId = UUID.fromString(formatted);
        accountValidator.validateAccount(organizationId, adjAccId, "Adjustment", InventoryAccountValidator.adjustmentAllowed());
        return adjAccId;
    }

    private InventoryItem validateActiveStockItem(UUID organizationId, UUID itemId) {
        InventoryItem item = itemRepository.findByIdAndOrganizationId(itemId, organizationId)
                .orElseThrow(() -> new IllegalArgumentException("Item does not exist in this organization"));
        if (!item.isActive()) {
            throw new IllegalStateException("Inactive item cannot be used in stock movements: " + item.getName());
        }
        if (item.getItemType() != InventoryItemType.STOCK) {
            throw new IllegalArgumentException("Only STOCK items can participate in stock movements (found " + item.getItemType() + ")");
        }
        return item;
    }

    private InventoryWarehouse validateActiveWarehouse(UUID organizationId, UUID warehouseId) {
        InventoryWarehouse wh = warehouseRepository.findByIdAndOrganizationId(warehouseId, organizationId)
                .orElseThrow(() -> new IllegalArgumentException("Warehouse does not exist in this organization"));
        if (!wh.isActive()) {
            throw new IllegalStateException("Inactive warehouse cannot be used in stock movements: " + wh.getCode());
        }
        return wh;
    }

    BigDecimal convertToBaseUnit(UUID organizationId, BigDecimal qty, UUID fromUnitId, UUID baseUnitId) {
        unitRepository.findByIdAndOrganizationId(fromUnitId, organizationId)
                .orElseThrow(() -> new IllegalArgumentException("Unit does not exist in this organization"));
        if (fromUnitId.equals(baseUnitId)) {
            return qty.setScale(4, RoundingMode.HALF_UP);
        }
        for (InventoryUnitConversion c : conversionRepository.findByOrganizationIdOrderByCreatedAtAsc(organizationId)) {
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

    private StockMovementResponse toResponse(UUID organizationId, InventoryStockMovement m, boolean includeLines) {
        StockMovementResponse res = new StockMovementResponse();
        res.setId(m.getId());
        res.setOrganizationId(m.getOrganizationId());
        res.setMovementNumber(m.getMovementNumber());
        res.setMovementType(m.getMovementType());
        res.setSourceType(m.getSourceType());
        res.setSourceId(m.getSourceId());
        res.setMovementDate(m.getMovementDate());
        res.setStatus(m.getStatus());
        res.setReversalOfMovementId(m.getReversalOfMovementId());
        res.setReversedByMovementId(m.getReversedByMovementId());
        res.setJournalEntryId(m.getJournalEntryId());
        res.setNotes(m.getNotes());
        res.setPostedAt(m.getPostedAt());
        res.setReversedAt(m.getReversedAt());
        res.setCreatedAt(m.getCreatedAt());
        res.setVersion(m.getVersion());

        if (includeLines) {
            List<InventoryStockMovementLine> lines = lineRepository.findByOrganizationIdAndMovementIdOrderByLineNumberAsc(organizationId, m.getId());
            Map<UUID, InventoryItem> itemMap = new HashMap<>();
            Map<UUID, InventoryWarehouse> whMap = warehouseRepository.findByOrganizationIdOrderByNameAsc(organizationId)
                    .stream().collect(Collectors.toMap(InventoryWarehouse::getId, w -> w, (a, b) -> a));
            Map<UUID, InventoryUnit> unitMap = unitRepository.findByOrganizationIdOrderByCodeAsc(organizationId)
                    .stream().collect(Collectors.toMap(InventoryUnit::getId, u -> u, (a, b) -> a));

            res.setLines(lines.stream().map(l -> {
                InventoryItem item = itemMap.computeIfAbsent(l.getItemId(),
                        id -> itemRepository.findByIdAndOrganizationId(id, organizationId).orElse(null));
                InventoryWarehouse wh = whMap.get(l.getWarehouseId());
                StockMovementLineResponse lr = new StockMovementLineResponse();
                lr.setId(l.getId());
                lr.setLineNumber(l.getLineNumber());
                lr.setItemId(l.getItemId());
                if (item != null) {
                    lr.setItemSku(item.getSku());
                    lr.setItemName(item.getName());
                    InventoryUnit u = unitMap.get(item.getBaseUnitId());
                    if (u != null) lr.setBaseUnitCode(u.getCode());
                }
                lr.setWarehouseId(l.getWarehouseId());
                if (wh != null) {
                    lr.setWarehouseCode(wh.getCode());
                    lr.setWarehouseName(wh.getName());
                }
                lr.setDirection(l.getDirection());
                lr.setQuantity(l.getQuantity());
                lr.setUnitCost(l.getUnitCost());
                lr.setTotalValue(l.getTotalValue());
                lr.setSourceLineId(l.getSourceLineId());
                return lr;
            }).toList());
        }
        return res;
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private record BalanceKey(UUID itemId, UUID warehouseId) {}

    public record GstReceiptLineInput(UUID sourceLineId, UUID itemId, UUID warehouseId, UUID unitId,
                                      BigDecimal quantity, BigDecimal totalAssetValue) {}

    public record GstIssueLineInput(UUID sourceLineId, UUID itemId, UUID warehouseId, UUID unitId,
                                    BigDecimal quantity) {}

    public record GstCostedIssueLine(UUID itemId, String itemName, UUID inventoryAccountId,
                                     UUID cogsAccountId, BigDecimal totalCost) {}

    public record GstSalesIssueResult(InventoryStockMovement movement, List<GstCostedIssueLine> costedLines) {}

    public record GstPurchaseReturnLineInput(UUID sourceLineId, UUID origPurchaseMovementLineId,
                                               UUID itemId, UUID warehouseId, UUID unitId,
                                               BigDecimal quantity, BigDecimal creditNoteAssetValue,
                                               BigDecimal remainingReturnableBaseQty, BigDecimal remainingReturnableValue) {}

    public record GstSalesReturnLineInput(UUID sourceLineId, UUID origSalesMovementLineId,
                                            UUID itemId, UUID warehouseId, UUID unitId,
                                            BigDecimal quantity,
                                            BigDecimal remainingReturnableBaseQty, BigDecimal remainingReturnableValue) {}
}
