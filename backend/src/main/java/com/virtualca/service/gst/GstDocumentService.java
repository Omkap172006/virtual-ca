package com.virtualca.service.gst;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.JournalEntryLineRequest;
import com.virtualca.dto.accounting.JournalEntryRequest;
import com.virtualca.dto.accounting.JournalEntryResponse;
import com.virtualca.dto.gst.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.AccountType;
import com.virtualca.model.accounting.ChartOfAccount;
import com.virtualca.model.accounting.Customer;
import com.virtualca.model.accounting.Supplier;
import com.virtualca.model.gst.*;
import com.virtualca.repository.accounting.ChartOfAccountRepository;
import com.virtualca.repository.accounting.CustomerRepository;
import com.virtualca.repository.accounting.SupplierRepository;
import com.virtualca.repository.gst.GstDocumentLineRepository;
import com.virtualca.repository.gst.GstDocumentRepository;
import com.virtualca.repository.gst.GstDocumentSequenceRepository;
import com.virtualca.repository.gst.GstHsnSacCodeRepository;
import com.virtualca.repository.gst.GstSettingsRepository;
import com.virtualca.service.AuditLogService;
import com.virtualca.service.accounting.AccountingPeriodService;
import com.virtualca.service.accounting.DoubleEntryAccountingEngine;
import com.virtualca.service.inventory.GstInventoryIntegrationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class GstDocumentService {

    private static final Pattern HSN_SAC_PATTERN = Pattern.compile("^[0-9A-Z]{2,16}$");

    private final GstDocumentRepository documentRepository;
    private final GstDocumentLineRepository lineRepository;
    private final GstDocumentSequenceRepository sequenceRepository;
    private final GstHsnSacCodeRepository hsnSacRepository;
    private final GstSettingsRepository settingsRepository;
    private final CustomerRepository customerRepository;
    private final SupplierRepository supplierRepository;
    private final ChartOfAccountRepository accountRepository;
    private final GstCalculationService calculationService;
    private final DoubleEntryAccountingEngine accountingEngine;
    private final AccountingPeriodService periodService;
    private final GstReturnPeriodService returnPeriodService;
    private final AuditLogService auditLogService;
    private final GstInventoryIntegrationService inventoryIntegrationService;

    @Autowired(required = false)
    private com.virtualca.service.accounting.ArApSettlementService arApSettlementService;

    @Autowired(required = false)
    private com.virtualca.repository.accounting.ArApAllocationRepository arApAllocationRepository;

    @Autowired(required = false)
    private com.virtualca.repository.gst.GstEInvoiceRepository gstEInvoiceRepository;

    @Autowired(required = false)
    private com.virtualca.repository.gst.GstEwayBillRepository gstEwayBillRepository;

    public GstDocumentService(GstDocumentRepository documentRepository,
                              GstDocumentLineRepository lineRepository,
                              GstDocumentSequenceRepository sequenceRepository,
                              GstHsnSacCodeRepository hsnSacRepository,
                              GstSettingsRepository settingsRepository,
                              CustomerRepository customerRepository,
                              SupplierRepository supplierRepository,
                              ChartOfAccountRepository accountRepository,
                              GstCalculationService calculationService,
                              DoubleEntryAccountingEngine accountingEngine,
                              AccountingPeriodService periodService,
                              GstReturnPeriodService returnPeriodService,
                              AuditLogService auditLogService) {
        this(documentRepository, lineRepository, sequenceRepository, hsnSacRepository, settingsRepository,
                customerRepository, supplierRepository, accountRepository, calculationService, accountingEngine,
                periodService, returnPeriodService, auditLogService, null);
    }

    @Autowired
    public GstDocumentService(GstDocumentRepository documentRepository,
                              GstDocumentLineRepository lineRepository,
                              GstDocumentSequenceRepository sequenceRepository,
                              GstHsnSacCodeRepository hsnSacRepository,
                              GstSettingsRepository settingsRepository,
                              CustomerRepository customerRepository,
                              SupplierRepository supplierRepository,
                              ChartOfAccountRepository accountRepository,
                              GstCalculationService calculationService,
                              DoubleEntryAccountingEngine accountingEngine,
                              AccountingPeriodService periodService,
                              GstReturnPeriodService returnPeriodService,
                              AuditLogService auditLogService,
                              @Autowired(required = false) GstInventoryIntegrationService inventoryIntegrationService) {
        this.documentRepository = documentRepository;
        this.lineRepository = lineRepository;
        this.sequenceRepository = sequenceRepository;
        this.hsnSacRepository = hsnSacRepository;
        this.settingsRepository = settingsRepository;
        this.customerRepository = customerRepository;
        this.supplierRepository = supplierRepository;
        this.accountRepository = accountRepository;
        this.calculationService = calculationService;
        this.accountingEngine = accountingEngine;
        this.periodService = periodService;
        this.returnPeriodService = returnPeriodService;
        this.auditLogService = auditLogService;
        this.inventoryIntegrationService = inventoryIntegrationService;
    }

    @Transactional(readOnly = true)
    public GstCalculationResponse calculatePreview(UUID organizationId, GstDocumentRequest request) {
        PartyInfo party = resolveParty(organizationId, request.getDocumentType(), request.getPartyId());
        StatePair states = resolveStates(organizationId, request, party);
        return calculationService.calculate(
                organizationId,
                request.getDocumentDate(),
                states.supplierStateCode,
                states.placeOfSupplyStateCode,
                request.getLines());
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<GstDocumentResponse> getDocuments(UUID organizationId,
                                                               GstDocumentType documentType,
                                                               GstDocumentStatus status,
                                                               UUID partyId,
                                                               LocalDate startDate,
                                                               LocalDate endDate,
                                                               int page,
                                                               int size) {
        return getDocuments(organizationId, documentType, status, partyId, startDate, endDate, null, page, size);
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<GstDocumentResponse> getDocuments(UUID organizationId,
                                                               GstDocumentType documentType,
                                                               GstDocumentStatus status,
                                                               UUID partyId,
                                                               LocalDate startDate,
                                                               LocalDate endDate,
                                                               String search,
                                                               int page,
                                                               int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        String normalizedSearch = (search == null || search.isBlank()) ? "" : search.trim().toLowerCase(Locale.ROOT);
        Page<GstDocument> result = documentRepository.findFiltered(
                organizationId, documentType, status, partyId, startDate, endDate, normalizedSearch, PageRequest.of(safePage, safeSize));
        List<GstDocumentResponse> items = result.getContent().stream().map(this::toBaseResponse).toList();
        if (inventoryIntegrationService != null) {
            inventoryIntegrationService.enrichResponses(organizationId, items);
        }
        return new PaginatedResponse<>(
                items,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isLast()
        );
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<GstOriginalDocumentOption> getEligibleOriginalDocuments(UUID organizationId,
                                                                                      GstDocumentType noteDocumentType,
                                                                                      UUID partyId,
                                                                                      String search,
                                                                                      int page,
                                                                                      int size) {
        GstDocumentType targetOrigType = switch (noteDocumentType) {
            case SALES_CREDIT_NOTE, SALES_DEBIT_NOTE -> GstDocumentType.SALES_INVOICE;
            case PURCHASE_CREDIT_NOTE, PURCHASE_DEBIT_NOTE -> GstDocumentType.PURCHASE_BILL;
            default -> throw new IllegalArgumentException("Only credit and debit notes can reference an original document");
        };
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        String normalizedSearch = (search == null || search.isBlank()) ? "" : search.trim().toLowerCase(Locale.ROOT);
        Page<GstOriginalDocumentOption> result = documentRepository.findEligibleOriginalDocuments(
                organizationId, targetOrigType, partyId, normalizedSearch, PageRequest.of(safePage, safeSize));
        return new PaginatedResponse<>(
                result.getContent(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isLast()
        );
    }

    @Transactional(readOnly = true)
    public GstDocumentResponse getDocumentById(UUID organizationId, UUID documentId) {
        GstDocument doc = documentRepository.findByIdAndOrganizationId(documentId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST document not found"));
        return toResponse(doc);
    }

    @Transactional(readOnly = true)
    public List<GstReturnableLineResponse> getReturnableLines(UUID organizationId,
                                                            UUID originalDocumentId,
                                                            UUID excludeDocumentId) {
        GstDocument orig = documentRepository.findByIdAndOrganizationId(originalDocumentId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Original GST document not found"));
        if (orig.getStatus() != GstDocumentStatus.POSTED) {
            throw new IllegalStateException("Original GST document must be POSTED");
        }
        if (orig.getDocumentType() != GstDocumentType.PURCHASE_BILL
                && orig.getDocumentType() != GstDocumentType.SALES_INVOICE) {
            throw new IllegalArgumentException(
                    "Only POSTED PURCHASE_BILL or SALES_INVOICE documents have returnable lines");
        }
        if (excludeDocumentId != null) {
            GstDocument draft = documentRepository.findByIdAndOrganizationId(excludeDocumentId, organizationId)
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Excluded draft document does not belong to this organization"));
            if (draft.getStatus() != GstDocumentStatus.DRAFT) {
                throw new IllegalStateException("excludeDocumentId must reference an editable DRAFT credit note");
            }
            if (draft.getDocumentType() != GstDocumentType.PURCHASE_CREDIT_NOTE
                    && draft.getDocumentType() != GstDocumentType.SALES_CREDIT_NOTE) {
                throw new IllegalArgumentException("excludeDocumentId must reference a credit note");
            }
            if (!originalDocumentId.equals(draft.getOriginalDocumentId())) {
                throw new IllegalArgumentException(
                        "excludeDocumentId does not reference the specified original document");
            }
        }
        List<GstDocumentLine> origLines = orig.getLines();
        if (origLines == null || origLines.isEmpty()) {
            origLines = lineRepository.findByDocumentIdOrderByLineNumberAsc(orig.getId());
        }
        if (inventoryIntegrationService == null) {
            return List.of();
        }
        return inventoryIntegrationService.getReturnableLines(organizationId, orig, origLines, excludeDocumentId);
    }

    @Transactional
    public GstDocumentResponse createDocument(UUID organizationId, GstDocumentRequest request,
                                              UUID actorUserId, String actorEmail) {
        periodService.validatePeriodIsOpenForDate(organizationId, request.getDocumentDate());
        validateLineAccountsAndHsn(organizationId, request.getLines());

        PartyInfo party = resolveParty(organizationId, request.getDocumentType(), request.getPartyId());
        StatePair states = resolveStates(organizationId, request, party);
        GstCalculationResponse calc = calculationService.calculate(
                organizationId, request.getDocumentDate(),
                states.supplierStateCode, states.placeOfSupplyStateCode, request.getLines());
        validateRegistrationRules(organizationId, request.getDocumentType(), calc);
        validateOriginalDocument(organizationId, request.getDocumentType(), party.partyId, request.getOriginalDocumentId(), calc.getGrandTotal(), null);

        String docNumber = generateNextNumber(organizationId, request.getDocumentType(), request.getDocumentDate());
        UUID fyId = periodService.findFinancialYearIdForDate(organizationId, request.getDocumentDate()).orElse(null);
        UUID periodId = periodService.findPeriodIdForDate(organizationId, request.getDocumentDate()).orElse(null);

        GstDocument doc = new GstDocument();
        doc.setOrganizationId(organizationId);
        doc.setDocumentType(request.getDocumentType());
        doc.setDocumentNumber(docNumber);
        doc.setDocumentDate(request.getDocumentDate());
        doc.setDueDate(request.getDueDate());
        doc.setPartyType(party.partyType);
        doc.setPartyId(party.partyId);
        doc.setPartyName(party.partyName);
        doc.setPartyGstin(party.partyGstin);
        doc.setSupplierStateCode(calc.getSupplierStateCode());
        doc.setPlaceOfSupplyStateCode(calc.getPlaceOfSupplyStateCode());
        doc.setSupplyType(calc.getSupplyType());
        doc.setReverseCharge(request.isReverseCharge());
        doc.setStatus(GstDocumentStatus.DRAFT);
        doc.setOriginalDocumentId(request.getOriginalDocumentId());
        doc.setFinancialYearId(fyId);
        doc.setAccountingPeriodId(periodId);
        doc.setNotes(request.getNotes());
        applyAddressOverrides(doc, request);
        doc.setCreatedBy(actorUserId);

        applyCalculatedTotalsAndLines(doc, calc);
        if (inventoryIntegrationService != null) {
            inventoryIntegrationService.validateAndPrepareLines(
                    organizationId, request.getDocumentType(), request.getOriginalDocumentId(), null,
                    request.getLines(), doc.getLines());
        }
        GstDocument saved = documentRepository.save(doc);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "GST_DOCUMENT_CREATED",
                "Created draft " + saved.getDocumentType() + " " + saved.getDocumentNumber());

        GstDocumentResponse resp = toResponse(saved);
        resp.setCreditLimitWarning(evaluateCreditLimitWarning(organizationId, saved));
        return resp;
    }

    @Transactional
    public GstDocumentResponse updateDraftDocument(UUID organizationId, UUID documentId,
                                                   GstDocumentRequest request, UUID actorUserId, String actorEmail) {
        GstDocument doc = documentRepository.findByIdAndOrganizationId(documentId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST document not found"));
        if (doc.getStatus() != GstDocumentStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT GST documents can be edited");
        }

        periodService.validatePeriodIsOpenForDate(organizationId, request.getDocumentDate());
        validateLineAccountsAndHsn(organizationId, request.getLines());

        PartyInfo party = resolveParty(organizationId, request.getDocumentType(), request.getPartyId());
        StatePair states = resolveStates(organizationId, request, party);
        GstCalculationResponse calc = calculationService.calculate(
                organizationId, request.getDocumentDate(),
                states.supplierStateCode, states.placeOfSupplyStateCode, request.getLines());
        validateRegistrationRules(organizationId, request.getDocumentType(), calc);
        validateOriginalDocument(organizationId, request.getDocumentType(), party.partyId, request.getOriginalDocumentId(), calc.getGrandTotal(), doc.getId());

        doc.setDocumentType(request.getDocumentType());
        doc.setDocumentDate(request.getDocumentDate());
        doc.setDueDate(request.getDueDate());
        doc.setPartyType(party.partyType);
        doc.setPartyId(party.partyId);
        doc.setPartyName(party.partyName);
        doc.setPartyGstin(party.partyGstin);
        doc.setSupplierStateCode(calc.getSupplierStateCode());
        doc.setPlaceOfSupplyStateCode(calc.getPlaceOfSupplyStateCode());
        doc.setSupplyType(calc.getSupplyType());
        doc.setReverseCharge(request.isReverseCharge());
        doc.setOriginalDocumentId(request.getOriginalDocumentId());
        doc.setFinancialYearId(periodService.findFinancialYearIdForDate(organizationId, request.getDocumentDate()).orElse(null));
        doc.setAccountingPeriodId(periodService.findPeriodIdForDate(organizationId, request.getDocumentDate()).orElse(null));
        doc.setNotes(request.getNotes());
        applyAddressOverrides(doc, request);

        doc.clearLines();
        applyCalculatedTotalsAndLines(doc, calc);
        if (inventoryIntegrationService != null) {
            inventoryIntegrationService.validateAndPrepareLines(
                    organizationId, request.getDocumentType(), request.getOriginalDocumentId(), doc.getId(),
                    request.getLines(), doc.getLines());
        }
        GstDocument saved = documentRepository.save(doc);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "GST_DOCUMENT_UPDATED",
                "Updated draft " + saved.getDocumentType() + " " + saved.getDocumentNumber());

        GstDocumentResponse resp = toResponse(saved);
        resp.setCreditLimitWarning(evaluateCreditLimitWarning(organizationId, saved));
        return resp;
    }

    @Transactional
    public GstDocumentResponse approveDocument(UUID organizationId, UUID documentId, UUID actorUserId, String actorEmail) {
        GstDocument doc = documentRepository.findByIdAndOrganizationId(documentId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST document not found"));
        if (doc.getStatus() != GstDocumentStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT GST documents can be approved");
        }
        doc.setStatus(GstDocumentStatus.APPROVED);
        GstDocument saved = documentRepository.save(doc);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "GST_DOCUMENT_APPROVED",
                "Approved " + saved.getDocumentType() + " " + saved.getDocumentNumber());
        return toResponse(saved);
    }

    @Transactional
    public GstDocumentResponse cancelDocument(UUID organizationId, UUID documentId, UUID actorUserId, String actorEmail) {
        GstDocument doc = documentRepository.findByIdAndOrganizationId(documentId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST document not found"));
        if (doc.getStatus() != GstDocumentStatus.DRAFT && doc.getStatus() != GstDocumentStatus.APPROVED) {
            throw new IllegalStateException("Only DRAFT or APPROVED GST documents can be cancelled; posted documents must be reversed");
        }
        doc.setStatus(GstDocumentStatus.CANCELLED);
        GstDocument saved = documentRepository.save(doc);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "GST_DOCUMENT_CANCELLED",
                "Cancelled " + saved.getDocumentType() + " " + saved.getDocumentNumber());
        return toResponse(saved);
    }

    @Transactional
    public GstDocumentResponse postDocument(UUID organizationId, UUID documentId, UUID actorUserId, String actorEmail) {
        GstDocument doc = documentRepository.findByIdAndOrganizationId(documentId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST document not found"));

        if (doc.getStatus() == GstDocumentStatus.POSTED) {
            return toResponse(doc);
        }
        if (doc.getStatus() != GstDocumentStatus.DRAFT && doc.getStatus() != GstDocumentStatus.APPROVED) {
            throw new IllegalStateException("Cannot post GST document in status " + doc.getStatus());
        }

        periodService.validatePeriodIsOpenForDate(organizationId, doc.getDocumentDate());
        returnPeriodService.validatePeriodOpenForPosting(organizationId, doc.getDocumentDate());
        validateRegistrationRules(organizationId, doc.getDocumentType(),
                doc.getCgstTotal(), doc.getSgstTotal(), doc.getIgstTotal(), doc.getCessTotal());
        validateOriginalDocument(organizationId, doc.getDocumentType(), doc.getPartyId(),
                doc.getOriginalDocumentId(), doc.getGrandTotal(), doc.getId());

        List<GstDocumentLine> lines = doc.getLines();
        if (lines == null || lines.isEmpty()) {
            lines = lineRepository.findByDocumentIdOrderByLineNumberAsc(doc.getId());
        }
        if (lines == null || lines.isEmpty()) {
            throw new IllegalStateException("GST document has no line items to post");
        }
        if (inventoryIntegrationService != null) {
            inventoryIntegrationService.validateCreditNoteLinesForPosting(organizationId, doc, lines);
            inventoryIntegrationService.validateDebitNoteLinesForPosting(organizationId, doc, lines);
        }

        JournalEntryRequest jeReq = buildJournalEntryForPosting(organizationId, doc, lines);
        JournalEntryResponse jeResp = accountingEngine.createJournalEntry(organizationId, jeReq, actorUserId, actorEmail);

        String creditWarning = evaluateCreditLimitWarning(organizationId, doc);

        doc.setStatus(GstDocumentStatus.POSTED);
        doc.setPostedBy(actorUserId);
        doc.setPostedAt(OffsetDateTime.now());
        doc.setJournalEntryId(jeResp.getId());
        initializeSettlementOnPost(doc);
        GstDocument saved = documentRepository.save(doc);

        if (inventoryIntegrationService != null) {
            inventoryIntegrationService.handleDocumentPosted(organizationId, saved, lines, actorUserId, actorEmail);
        }
        if (arApSettlementService != null) {
            arApSettlementService.autoAllocateOnDocumentPosted(organizationId, saved, actorUserId, actorEmail);
        }

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "GST_DOCUMENT_POSTED",
                "Posted " + saved.getDocumentType() + " " + saved.getDocumentNumber() + " -> JE " + jeResp.getEntryNumber());

        GstDocumentResponse resp = toResponse(saved);
        resp.setCreditLimitWarning(creditWarning);
        return resp;
    }

    @Transactional
    public GstDocumentResponse reverseDocument(UUID organizationId, UUID documentId, String reason,
                                               UUID actorUserId, String actorEmail) {
        GstDocument original = documentRepository.findByIdAndOrganizationIdForUpdate(documentId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST document not found"));

        if (original.getStatus() != GstDocumentStatus.POSTED) {
            throw new IllegalStateException("Only POSTED GST documents can be reversed");
        }
        if (original.getReversedByDocumentId() != null) {
            throw new IllegalStateException("GST document has already been reversed");
        }
        if (original.getJournalEntryId() == null) {
            throw new IllegalStateException("Original GST document has no linked journal entry");
        }
        if (arApAllocationRepository != null
                && (arApAllocationRepository.existsByOrganizationIdAndTargetGstDocumentIdAndStatus(
                        organizationId, original.getId(), com.virtualca.model.accounting.ArApAllocationStatus.ACTIVE)
                || arApAllocationRepository.existsByOrganizationIdAndSourceGstDocumentIdAndStatus(
                        organizationId, original.getId(), com.virtualca.model.accounting.ArApAllocationStatus.ACTIVE))) {
            throw new IllegalStateException(
                    "Cannot reverse GST document while active AR/AP allocations depend on it; reverse active allocations first");
        }
        if (gstEInvoiceRepository != null
                && gstEInvoiceRepository.existsByOrganizationIdAndDocumentIdAndStatusIn(
                        organizationId,
                        original.getId(),
                        List.of(GstEInvoiceStatus.PENDING, GstEInvoiceStatus.GENERATED,
                                GstEInvoiceStatus.UNKNOWN, GstEInvoiceStatus.CANCEL_PENDING))) {
            throw new IllegalStateException(
                    "Cannot reverse GST document while an active or pending E-Invoice exists; cancel the IRN first");
        }
        if (gstEwayBillRepository != null
                && gstEwayBillRepository.existsByOrganizationIdAndDocumentIdAndStatusIn(
                        organizationId,
                        original.getId(),
                        List.of(GstEwayBillStatus.PENDING, GstEwayBillStatus.GENERATED,
                                GstEwayBillStatus.ACTIVE, GstEwayBillStatus.UPDATE_PENDING,
                                GstEwayBillStatus.EXTENSION_PENDING, GstEwayBillStatus.CANCEL_PENDING,
                                GstEwayBillStatus.UNKNOWN))) {
            throw new IllegalStateException(
                    "Cannot reverse GST document while an active or pending E-Way Bill exists; cancel the E-Way Bill first");
        }

        LocalDate reversalDate = LocalDate.now();
        periodService.validatePeriodIsOpenForDate(organizationId, reversalDate);
        returnPeriodService.validatePeriodOpenForPosting(organizationId, reversalDate);

        JournalEntryResponse revJe = accountingEngine.reverseJournalEntry(
                organizationId, original.getJournalEntryId(), reason, actorUserId, actorEmail);

        String revNumber = generateNextNumber(organizationId, original.getDocumentType(), reversalDate);
        GstDocument reversal = new GstDocument();
        reversal.setOrganizationId(organizationId);
        reversal.setDocumentType(original.getDocumentType());
        reversal.setDocumentNumber(revNumber);
        reversal.setDocumentDate(reversalDate);
        reversal.setPartyType(original.getPartyType());
        reversal.setPartyId(original.getPartyId());
        reversal.setPartyName(original.getPartyName());
        reversal.setPartyGstin(original.getPartyGstin());
        reversal.setSupplierStateCode(original.getSupplierStateCode());
        reversal.setPlaceOfSupplyStateCode(original.getPlaceOfSupplyStateCode());
        reversal.setSupplyType(original.getSupplyType());
        reversal.setReverseCharge(original.isReverseCharge());
        reversal.setStatus(GstDocumentStatus.POSTED);
        reversal.setReversalOfDocumentId(original.getId());
        reversal.setFinancialYearId(periodService.findFinancialYearIdForDate(organizationId, reversalDate).orElse(null));
        reversal.setAccountingPeriodId(periodService.findPeriodIdForDate(organizationId, reversalDate).orElse(null));
        reversal.setJournalEntryId(revJe.getId());
        reversal.setSubtotalAmount(original.getSubtotalAmount().negate());
        reversal.setDiscountTotal(original.getDiscountTotal().negate());
        reversal.setTaxableTotal(original.getTaxableTotal().negate());
        reversal.setCgstTotal(original.getCgstTotal().negate());
        reversal.setSgstTotal(original.getSgstTotal().negate());
        reversal.setIgstTotal(original.getIgstTotal().negate());
        reversal.setCessTotal(original.getCessTotal().negate());
        reversal.setRoundOffAmount(original.getRoundOffAmount().negate());
        reversal.setGrandTotal(original.getGrandTotal().negate());
        reversal.setNotes("Reversal of " + original.getDocumentNumber()
                + (reason != null && !reason.isBlank() ? " (" + reason.trim() + ")" : ""));
        reversal.setCreatedBy(actorUserId);
        reversal.setPostedBy(actorUserId);
        reversal.setPostedAt(OffsetDateTime.now());

        // Clone line-level HSN/SAC and tax snapshots with negated monetary amounts;
        // quantity/unitPrice/discountAmount stay non-negative to satisfy V10 check constraints.
        // Phase 3 aggregation should filter (status = POSTED AND reversalOfDocumentId IS NULL).
        List<GstDocumentLine> originalLines = original.getLines();
        if (originalLines == null || originalLines.isEmpty()) {
            originalLines = lineRepository.findByDocumentIdOrderByLineNumberAsc(original.getId());
        }
        if (originalLines != null) {
            for (GstDocumentLine origLine : originalLines) {
                GstDocumentLine revLine = new GstDocumentLine();
                revLine.setLineNumber(origLine.getLineNumber());
                revLine.setDescription(origLine.getDescription());
                revLine.setHsnSacCode(origLine.getHsnSacCode());
                revLine.setQuantity(origLine.getQuantity());
                revLine.setUnitPrice(origLine.getUnitPrice());
                revLine.setDiscountAmount(origLine.getDiscountAmount());
                revLine.setTaxRateId(origLine.getTaxRateId());
                revLine.setTaxRateName(origLine.getTaxRateName());
                revLine.setTaxRatePercent(origLine.getTaxRatePercent());
                revLine.setCessPercent(origLine.getCessPercent());
                revLine.setTaxableValue(origLine.getTaxableValue().negate());
                revLine.setCgstAmount(origLine.getCgstAmount().negate());
                revLine.setSgstAmount(origLine.getSgstAmount().negate());
                revLine.setIgstAmount(origLine.getIgstAmount().negate());
                revLine.setCessAmount(origLine.getCessAmount().negate());
                revLine.setLineTotal(origLine.getLineTotal().negate());
                revLine.setAccountId(origLine.getAccountId());
                revLine.setItcEligible(origLine.isItcEligible());
                revLine.setSupplyCategory(origLine.getSupplyCategory() != null
                        ? origLine.getSupplyCategory()
                        : GstSupplyCategory.TAXABLE);
                revLine.setItemId(origLine.getItemId());
                revLine.setWarehouseId(origLine.getWarehouseId());
                revLine.setUnitId(origLine.getUnitId());
                revLine.setOriginalDocumentLineId(origLine.getOriginalDocumentLineId());
                revLine.setDebitAdjustmentMode(origLine.getDebitAdjustmentMode());
                reversal.addLine(revLine);
            }
        }

        if (inventoryIntegrationService != null) {
            inventoryIntegrationService.handleDocumentReversed(organizationId, original, reason, actorUserId, actorEmail);
        }

        GstDocument savedReversal = documentRepository.save(reversal);
        original.setStatus(GstDocumentStatus.REVERSED);
        original.setReversedByDocumentId(savedReversal.getId());
        documentRepository.save(original);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "GST_DOCUMENT_REVERSED",
                "Reversed " + original.getDocumentType() + " " + original.getDocumentNumber() + " -> " + revNumber);

        return toResponse(savedReversal);
    }

    // ==================== Accounting Integration ====================

    private JournalEntryRequest buildJournalEntryForPosting(UUID organizationId, GstDocument doc, List<GstDocumentLine> lines) {
        boolean hasTax = doc.getCgstTotal().compareTo(BigDecimal.ZERO) > 0
                || doc.getSgstTotal().compareTo(BigDecimal.ZERO) > 0
                || doc.getIgstTotal().compareTo(BigDecimal.ZERO) > 0
                || doc.getCessTotal().compareTo(BigDecimal.ZERO) > 0;

        GstSettings settings = settingsRepository.findByOrganizationId(organizationId)
                .orElseThrow(() -> new IllegalStateException("GST settings must be configured before posting GST documents"));

        UUID partyLedgerAccountId = resolvePartyControlAccount(organizationId, doc.getPartyType(), doc.getPartyId());
        for (GstDocumentLine l : lines) {
            validatePostingAccount(organizationId, l.getAccountId(), "Line item", null);
        }
        List<JournalEntryLineRequest> jeLines = new ArrayList<>();

        boolean isSalesSide = doc.getDocumentType() == GstDocumentType.SALES_INVOICE
                || doc.getDocumentType() == GstDocumentType.SALES_DEBIT_NOTE;
        boolean isSalesReturn = doc.getDocumentType() == GstDocumentType.SALES_CREDIT_NOTE;
        boolean isPurchaseSide = doc.getDocumentType() == GstDocumentType.PURCHASE_BILL
                || doc.getDocumentType() == GstDocumentType.PURCHASE_DEBIT_NOTE;
        boolean isPurchaseReturn = doc.getDocumentType() == GstDocumentType.PURCHASE_CREDIT_NOTE;

        if (isSalesSide || isSalesReturn) {
            // Normal sales: Dr AR (grandTotal), Cr Revenue (taxable), Cr Output Taxes
            // Sales credit note: Dr Revenue, Dr Output Taxes, Cr AR
            boolean debitParty = isSalesSide;
            addJeLine(jeLines, partyLedgerAccountId, debitParty, doc.getGrandTotal(),
                    doc.getDocumentNumber() + " - " + doc.getPartyName());

            for (GstDocumentLine l : lines) {
                addJeLine(jeLines, l.getAccountId(), !debitParty, l.getTaxableValue(), l.getDescription());
            }
            if (hasTax) {
                addTaxLineIfPositive(jeLines, organizationId, settings.getOutputCgstAccountId(), "Output CGST", !debitParty, doc.getCgstTotal(), doc.getDocumentNumber());
                addTaxLineIfPositive(jeLines, organizationId, settings.getOutputSgstAccountId(), "Output SGST", !debitParty, doc.getSgstTotal(), doc.getDocumentNumber());
                addTaxLineIfPositive(jeLines, organizationId, settings.getOutputIgstAccountId(), "Output IGST", !debitParty, doc.getIgstTotal(), doc.getDocumentNumber());
                addTaxLineIfPositive(jeLines, organizationId, settings.getOutputCessAccountId(), "Output Cess", !debitParty, doc.getCessTotal(), doc.getDocumentNumber());
            }
        } else if (isPurchaseSide || isPurchaseReturn) {
            boolean creditParty = isPurchaseSide;
            // Under Reverse Charge, vendor is paid taxable value only; GST is self-assessed as Output RCM liability
            BigDecimal partyAmount = doc.isReverseCharge() ? doc.getTaxableTotal() : doc.getGrandTotal();
            addJeLine(jeLines, partyLedgerAccountId, !creditParty, partyAmount,
                    doc.getDocumentNumber() + " - " + doc.getPartyName());

            for (GstDocumentLine l : lines) {
                BigDecimal lineExpenseAmt = l.getTaxableValue();
                if (!l.isItcEligible()) {
                    // Ineligible ITC is capitalized into the expense/asset account
                    lineExpenseAmt = lineExpenseAmt.add(l.getCgstAmount()).add(l.getSgstAmount())
                            .add(l.getIgstAmount()).add(l.getCessAmount());
                }
                addJeLine(jeLines, l.getAccountId(), creditParty, lineExpenseAmt, l.getDescription());
            }

            if (hasTax) {
                BigDecimal eligibleCgst = sumEligible(lines, GstDocumentLine::getCgstAmount);
                BigDecimal eligibleSgst = sumEligible(lines, GstDocumentLine::getSgstAmount);
                BigDecimal eligibleIgst = sumEligible(lines, GstDocumentLine::getIgstAmount);
                BigDecimal eligibleCess = sumEligible(lines, GstDocumentLine::getCessAmount);

                addTaxLineIfPositive(jeLines, organizationId, settings.getInputCgstAccountId(), "Input CGST", creditParty, eligibleCgst, doc.getDocumentNumber());
                addTaxLineIfPositive(jeLines, organizationId, settings.getInputSgstAccountId(), "Input SGST", creditParty, eligibleSgst, doc.getDocumentNumber());
                addTaxLineIfPositive(jeLines, organizationId, settings.getInputIgstAccountId(), "Input IGST", creditParty, eligibleIgst, doc.getDocumentNumber());
                addTaxLineIfPositive(jeLines, organizationId, settings.getInputCessAccountId(), "Input Cess", creditParty, eligibleCess, doc.getDocumentNumber());

                if (doc.isReverseCharge()) {
                    addTaxLineIfPositive(jeLines, organizationId, settings.getOutputCgstAccountId(), "Output CGST (RCM)", !creditParty, doc.getCgstTotal(), doc.getDocumentNumber());
                    addTaxLineIfPositive(jeLines, organizationId, settings.getOutputSgstAccountId(), "Output SGST (RCM)", !creditParty, doc.getSgstTotal(), doc.getDocumentNumber());
                    addTaxLineIfPositive(jeLines, organizationId, settings.getOutputIgstAccountId(), "Output IGST (RCM)", !creditParty, doc.getIgstTotal(), doc.getDocumentNumber());
                    addTaxLineIfPositive(jeLines, organizationId, settings.getOutputCessAccountId(), "Output Cess (RCM)", !creditParty, doc.getCessTotal(), doc.getDocumentNumber());
                }
            }
        }

        return new JournalEntryRequest(
                doc.getDocumentDate(),
                doc.getDocumentNumber(),
                doc.getDocumentType() + " " + doc.getDocumentNumber() + " (" + doc.getPartyName() + ")",
                true,
                jeLines
        );
    }

    private BigDecimal sumEligible(List<GstDocumentLine> lines, java.util.function.Function<GstDocumentLine, BigDecimal> getter) {
        return lines.stream()
                .filter(GstDocumentLine::isItcEligible)
                .map(getter)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void addTaxLineIfPositive(List<JournalEntryLineRequest> jeLines, UUID organizationId,
                                      UUID accountId, String label,
                                      boolean isDebit, BigDecimal amount, String docNum) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) return;
        if (accountId == null) {
            throw new IllegalStateException(label + " ledger account must be mapped in GST Settings before posting");
        }
        validatePostingAccount(organizationId, accountId, label, null);
        addJeLine(jeLines, accountId, isDebit, amount, docNum + " - " + label);
    }

    private void addJeLine(List<JournalEntryLineRequest> jeLines, UUID accountId, boolean isDebit, BigDecimal amount, String desc) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) return;
        jeLines.add(new JournalEntryLineRequest(
                accountId,
                isDebit ? amount : BigDecimal.ZERO,
                isDebit ? BigDecimal.ZERO : amount,
                desc
        ));
    }

    // ==================== Resolution & Helpers ====================

    private PartyInfo resolveParty(UUID organizationId, GstDocumentType docType, UUID partyId) {
        if (docType == GstDocumentType.SALES_INVOICE
                || docType == GstDocumentType.SALES_CREDIT_NOTE
                || docType == GstDocumentType.SALES_DEBIT_NOTE) {
            Customer c = customerRepository.findById(partyId)
                    .filter(cust -> organizationId.equals(cust.getOrganizationId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Customer not found in organization"));
            return new PartyInfo(GstPartyType.CUSTOMER, c.getId(), c.getName(), c.getGstin());
        }
        Supplier s = supplierRepository.findById(partyId)
                .filter(sup -> organizationId.equals(sup.getOrganizationId()))
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found in organization"));
        return new PartyInfo(GstPartyType.SUPPLIER, s.getId(), s.getName(), s.getGstin());
    }

    private StatePair resolveStates(UUID organizationId, GstDocumentRequest request, PartyInfo party) {
        GstSettings settings = settingsRepository.findByOrganizationId(organizationId)
                .orElseThrow(() -> new IllegalStateException("GST settings must be configured for this organization"));
        String orgState = settings.getStateCode();
        String partyState = (party.partyGstin != null && party.partyGstin.length() >= 2)
                ? party.partyGstin.substring(0, 2)
                : null;

        if (party.partyType == GstPartyType.CUSTOMER) {
            String supplierState = firstNonBlank(request.getSupplierStateCode(), orgState);
            String posState = firstNonBlank(request.getPlaceOfSupplyStateCode(), partyState, orgState);
            return new StatePair(supplierState, posState);
        } else {
            String supplierState = firstNonBlank(request.getSupplierStateCode(), partyState, orgState);
            String posState = firstNonBlank(request.getPlaceOfSupplyStateCode(), orgState);
            return new StatePair(supplierState, posState);
        }
    }

    private UUID resolvePartyControlAccount(UUID organizationId, GstPartyType partyType, UUID partyId) {
        if (partyType == GstPartyType.CUSTOMER) {
            Customer c = customerRepository.findById(partyId)
                    .filter(cust -> organizationId.equals(cust.getOrganizationId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
            UUID arId = c.getReceivableAccountId();
            if (arId == null) {
                arId = accountRepository.findByOrganizationIdAndAccountCode(organizationId, "1050")
                        .filter(ChartOfAccount::isActive)
                        .or(() -> accountRepository.findByOrganizationIdAndAccountTypeOrderByAccountCodeAsc(organizationId, AccountType.ASSET)
                                .stream()
                                .filter(ChartOfAccount::isActive)
                                .filter(a -> "ACCOUNTS_RECEIVABLE".equalsIgnoreCase(a.getAccountSubtype()))
                                .findFirst())
                        .map(ChartOfAccount::getId)
                        .orElseThrow(() -> new IllegalStateException("Active Accounts Receivable ledger account not found"));
            }
            return validatePostingAccount(organizationId, arId, "Accounts Receivable", AccountType.ASSET);
        } else {
            Supplier s = supplierRepository.findById(partyId)
                    .filter(sup -> organizationId.equals(sup.getOrganizationId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Supplier not found"));
            UUID apId = s.getPayableAccountId();
            if (apId == null) {
                apId = accountRepository.findByOrganizationIdAndAccountCode(organizationId, "2010")
                        .filter(ChartOfAccount::isActive)
                        .or(() -> accountRepository.findByOrganizationIdAndAccountTypeOrderByAccountCodeAsc(organizationId, AccountType.LIABILITY)
                                .stream()
                                .filter(ChartOfAccount::isActive)
                                .filter(a -> "ACCOUNTS_PAYABLE".equalsIgnoreCase(a.getAccountSubtype()))
                                .findFirst())
                        .map(ChartOfAccount::getId)
                        .orElseThrow(() -> new IllegalStateException("Active Accounts Payable ledger account not found"));
            }
            return validatePostingAccount(organizationId, apId, "Accounts Payable", AccountType.LIABILITY);
        }
    }

    private UUID validatePostingAccount(UUID organizationId, UUID accountId, String label, AccountType expectedType) {
        ChartOfAccount acc = accountRepository.findById(accountId)
                .filter(a -> organizationId.equals(a.getOrganizationId()))
                .orElseThrow(() -> new IllegalStateException(label + " ledger account does not belong to this organization"));
        if (!acc.isActive()) {
            throw new IllegalStateException(label + " ledger account '" + acc.getAccountName() + "' is inactive");
        }
        if (expectedType != null && acc.getAccountType() != expectedType) {
            throw new IllegalStateException(label + " ledger account '" + acc.getAccountName() + "' must be of type " + expectedType);
        }
        return acc.getId();
    }

    private void validateLineAccountsAndHsn(UUID organizationId, List<GstDocumentLineRequest> lines) {
        boolean orgHasHsnMaster = hsnSacRepository.existsByOrganizationId(organizationId);
        for (GstDocumentLineRequest line : lines) {
            ChartOfAccount acc = accountRepository.findById(line.getAccountId())
                    .filter(a -> organizationId.equals(a.getOrganizationId()))
                    .orElseThrow(() -> new IllegalArgumentException("Line account does not belong to this organization"));
            if (!acc.isActive()) {
                throw new IllegalArgumentException("Line account '" + acc.getAccountName() + "' is inactive");
            }
            if (line.getHsnSacCode() != null && !line.getHsnSacCode().isBlank()) {
                String code = line.getHsnSacCode().trim().toUpperCase(Locale.ROOT);
                if (!HSN_SAC_PATTERN.matcher(code).matches()) {
                    throw new IllegalArgumentException("Invalid HSN/SAC code format: " + line.getHsnSacCode());
                }
                Optional<GstHsnSacCode> masterOpt = hsnSacRepository.findByOrganizationIdAndCodeIgnoreCase(organizationId, code);
                if (masterOpt.isPresent()) {
                    if (!masterOpt.get().isActive()) {
                        throw new IllegalArgumentException("HSN/SAC code '" + code + "' is inactive in organization master");
                    }
                } else if (orgHasHsnMaster) {
                    throw new IllegalArgumentException("HSN/SAC code '" + code + "' is not found in this organization's HSN/SAC master");
                }
            }
        }
    }

    private void validateRegistrationRules(UUID organizationId, GstDocumentType docType, GstCalculationResponse calc) {
        validateRegistrationRules(organizationId, docType,
                calc.getCgstTotal(), calc.getSgstTotal(), calc.getIgstTotal(), calc.getCessTotal());
    }

    private void validateRegistrationRules(UUID organizationId, GstDocumentType docType,
                                           BigDecimal cgst, BigDecimal sgst, BigDecimal igst, BigDecimal cess) {
        GstSettings settings = settingsRepository.findByOrganizationId(organizationId)
                .orElseThrow(() -> new IllegalStateException("GST settings must be configured for this organization"));
        boolean isSales = docType == GstDocumentType.SALES_INVOICE
                || docType == GstDocumentType.SALES_CREDIT_NOTE
                || docType == GstDocumentType.SALES_DEBIT_NOTE;
        boolean hasTax = (cgst != null && cgst.compareTo(BigDecimal.ZERO) > 0)
                || (sgst != null && sgst.compareTo(BigDecimal.ZERO) > 0)
                || (igst != null && igst.compareTo(BigDecimal.ZERO) > 0)
                || (cess != null && cess.compareTo(BigDecimal.ZERO) > 0);
        if (isSales && settings.getRegistrationType() == GstRegistrationType.COMPOSITION && hasTax) {
            throw new IllegalArgumentException("Composition-registered businesses cannot charge output GST on sales documents");
        }
    }

    private void validateOriginalDocument(UUID organizationId, GstDocumentType docType, UUID partyId,
                                          UUID originalDocumentId, BigDecimal noteGrandTotal, UUID excludeDocumentId) {
        if (originalDocumentId == null) return;
        GstDocument orig = documentRepository.findByIdAndOrganizationIdForUpdate(originalDocumentId, organizationId)
                .orElseThrow(() -> new IllegalArgumentException("Original GST document does not belong to this organization"));
        if (orig.getStatus() != GstDocumentStatus.POSTED) {
            throw new IllegalStateException("Original GST document must be POSTED before linking a credit/debit note");
        }
        if (!partyId.equals(orig.getPartyId())) {
            throw new IllegalArgumentException("Credit/Debit note party must match the original document party");
        }
        GstDocumentType expectedOrigType = switch (docType) {
            case SALES_CREDIT_NOTE, SALES_DEBIT_NOTE -> GstDocumentType.SALES_INVOICE;
            case PURCHASE_CREDIT_NOTE, PURCHASE_DEBIT_NOTE -> GstDocumentType.PURCHASE_BILL;
            default -> null;
        };
        if (expectedOrigType != null && orig.getDocumentType() != null && orig.getDocumentType() != expectedOrigType) {
            throw new IllegalArgumentException(docType + " must reference a " + expectedOrigType);
        }
        boolean isCreditNote = docType == GstDocumentType.SALES_CREDIT_NOTE || docType == GstDocumentType.PURCHASE_CREDIT_NOTE;
        if (isCreditNote) {
            BigDecimal existingCreditTotal = documentRepository.sumActiveCreditNotesForOriginalDocument(
                    organizationId,
                    originalDocumentId,
                    List.of(GstDocumentType.SALES_CREDIT_NOTE, GstDocumentType.PURCHASE_CREDIT_NOTE),
                    List.of(GstDocumentStatus.CANCELLED, GstDocumentStatus.REVERSED),
                    excludeDocumentId);
            if (existingCreditTotal == null) {
                existingCreditTotal = BigDecimal.ZERO;
            }
            BigDecimal cumulative = existingCreditTotal.add(noteGrandTotal);
            if (cumulative.compareTo(orig.getGrandTotal()) > 0) {
                throw new IllegalArgumentException(
                        "Cumulative credit notes (" + cumulative + ") cannot exceed original document grand total (" + orig.getGrandTotal() + ")");
            }
        }
    }

    private void applyCalculatedTotalsAndLines(GstDocument doc, GstCalculationResponse calc) {
        doc.setSubtotalAmount(calc.getSubtotalAmount());
        doc.setDiscountTotal(calc.getDiscountTotal());
        doc.setTaxableTotal(calc.getTaxableTotal());
        doc.setCgstTotal(calc.getCgstTotal());
        doc.setSgstTotal(calc.getSgstTotal());
        doc.setIgstTotal(calc.getIgstTotal());
        doc.setCessTotal(calc.getCessTotal());
        doc.setRoundOffAmount(calc.getRoundOffAmount());
        doc.setGrandTotal(calc.getGrandTotal());

        for (GstDocumentLineResponse lr : calc.getLines()) {
            GstDocumentLine line = new GstDocumentLine();
            line.setLineNumber(lr.getLineNumber());
            line.setDescription(lr.getDescription());
            line.setHsnSacCode(lr.getHsnSacCode());
            line.setQuantity(lr.getQuantity());
            line.setUnitPrice(lr.getUnitPrice());
            line.setDiscountAmount(lr.getDiscountAmount());
            line.setTaxRateId(lr.getTaxRateId());
            line.setTaxRateName(lr.getTaxRateName());
            line.setTaxRatePercent(lr.getTaxRatePercent());
            line.setCessPercent(lr.getCessPercent());
            line.setTaxableValue(lr.getTaxableValue());
            line.setCgstAmount(lr.getCgstAmount());
            line.setSgstAmount(lr.getSgstAmount());
            line.setIgstAmount(lr.getIgstAmount());
            line.setCessAmount(lr.getCessAmount());
            line.setLineTotal(lr.getLineTotal());
            line.setAccountId(lr.getAccountId());
            line.setItcEligible(lr.isItcEligible());
            line.setSupplyCategory(lr.getSupplyCategory() != null ? lr.getSupplyCategory() : GstSupplyCategory.TAXABLE);
            doc.addLine(line);
        }
    }

    private String generateNextNumber(UUID organizationId, GstDocumentType docType, LocalDate date) {
        int fiscalYear = date.getMonthValue() >= 4 ? date.getYear() : date.getYear() - 1;
        Long seq = sequenceRepository.getNextSequenceNumber(organizationId, docType.name(), fiscalYear);
        String prefix = switch (docType) {
            case SALES_INVOICE -> "INV";
            case PURCHASE_BILL -> "BILL";
            case SALES_CREDIT_NOTE -> "SCN";
            case PURCHASE_CREDIT_NOTE -> "PCN";
            case SALES_DEBIT_NOTE -> "SDN";
            case PURCHASE_DEBIT_NOTE -> "PDN";
        };
        return String.format("%s-%d-%04d", prefix, fiscalYear, seq != null ? seq : 1L);
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return v.trim();
        }
        return null;
    }

    private GstDocumentResponse toResponse(GstDocument doc) {
        GstDocumentResponse r = toBaseResponse(doc);
        if (inventoryIntegrationService != null) {
            inventoryIntegrationService.enrichResponses(doc.getOrganizationId(), List.of(r));
        }
        return r;
    }

    private GstDocumentResponse toBaseResponse(GstDocument doc) {
        GstDocumentResponse r = new GstDocumentResponse();
        r.setId(doc.getId());
        r.setOrganizationId(doc.getOrganizationId());
        r.setDocumentType(doc.getDocumentType());
        r.setDocumentNumber(doc.getDocumentNumber());
        r.setDocumentDate(doc.getDocumentDate());
        r.setDueDate(doc.getDueDate());
        r.setPartyType(doc.getPartyType());
        r.setPartyId(doc.getPartyId());
        r.setPartyName(doc.getPartyName());
        r.setPartyGstin(doc.getPartyGstin());
        r.setSupplierStateCode(doc.getSupplierStateCode());
        r.setPlaceOfSupplyStateCode(doc.getPlaceOfSupplyStateCode());
        r.setSupplyType(doc.getSupplyType());
        r.setReverseCharge(doc.isReverseCharge());
        r.setStatus(doc.getStatus());
        r.setOriginalDocumentId(doc.getOriginalDocumentId());
        r.setReversalOfDocumentId(doc.getReversalOfDocumentId());
        r.setReversedByDocumentId(doc.getReversedByDocumentId());
        r.setFinancialYearId(doc.getFinancialYearId());
        r.setAccountingPeriodId(doc.getAccountingPeriodId());
        r.setJournalEntryId(doc.getJournalEntryId());
        r.setSubtotalAmount(doc.getSubtotalAmount());
        r.setDiscountTotal(doc.getDiscountTotal());
        r.setTaxableTotal(doc.getTaxableTotal());
        r.setCgstTotal(doc.getCgstTotal());
        r.setSgstTotal(doc.getSgstTotal());
        r.setIgstTotal(doc.getIgstTotal());
        r.setCessTotal(doc.getCessTotal());
        r.setRoundOffAmount(doc.getRoundOffAmount());
        r.setGrandTotal(doc.getGrandTotal());
        r.setPaidAmount(doc.getPaidAmount());
        r.setOutstandingAmount(doc.getOutstandingAmount());
        r.setSettlementStatus(doc.getSettlementStatus());
        r.setNotes(doc.getNotes());
        r.setDispatchFromAddressLine1(doc.getDispatchFromAddressLine1());
        r.setDispatchFromAddressLine2(doc.getDispatchFromAddressLine2());
        r.setDispatchFromCity(doc.getDispatchFromCity());
        r.setDispatchFromPincode(doc.getDispatchFromPincode());
        r.setDispatchFromStateCode(doc.getDispatchFromStateCode());
        r.setShipToAddressLine1(doc.getShipToAddressLine1());
        r.setShipToAddressLine2(doc.getShipToAddressLine2());
        r.setShipToCity(doc.getShipToCity());
        r.setShipToPincode(doc.getShipToPincode());
        r.setShipToStateCode(doc.getShipToStateCode());
        r.setPostedAt(doc.getPostedAt());
        r.setCreatedAt(doc.getCreatedAt());
        r.setUpdatedAt(doc.getUpdatedAt());

        List<GstDocumentLine> lines = doc.getLines();
        if (lines != null) {
            r.setLines(lines.stream().map(this::toLineResponse).toList());
        }
        return r;
    }

    private void applyAddressOverrides(GstDocument doc, GstDocumentRequest request) {
        doc.setDispatchFromAddressLine1(IndianAddressValidator.trimToNull(request.getDispatchFromAddressLine1()));
        doc.setDispatchFromAddressLine2(IndianAddressValidator.trimToNull(request.getDispatchFromAddressLine2()));
        doc.setDispatchFromCity(IndianAddressValidator.trimToNull(request.getDispatchFromCity()));
        doc.setDispatchFromPincode(IndianAddressValidator.normalizeAndValidatePincode(
                request.getDispatchFromPincode(), "Dispatch-from PIN code"));
        doc.setDispatchFromStateCode(IndianAddressValidator.normalizeAndValidateStateCode(
                request.getDispatchFromStateCode(), "Dispatch-from"));
        doc.setShipToAddressLine1(IndianAddressValidator.trimToNull(request.getShipToAddressLine1()));
        doc.setShipToAddressLine2(IndianAddressValidator.trimToNull(request.getShipToAddressLine2()));
        doc.setShipToCity(IndianAddressValidator.trimToNull(request.getShipToCity()));
        doc.setShipToPincode(IndianAddressValidator.normalizeAndValidatePincode(
                request.getShipToPincode(), "Ship-to PIN code"));
        doc.setShipToStateCode(IndianAddressValidator.normalizeAndValidateStateCode(
                request.getShipToStateCode(), "Ship-to"));
    }

    private void initializeSettlementOnPost(GstDocument doc) {
        if (doc.getReversalOfDocumentId() == null && isSettleableTargetType(doc.getDocumentType())) {
            doc.setPaidAmount(BigDecimal.ZERO);
            doc.setOutstandingAmount(resolveAuthoritativePartyAmount(doc));
            doc.setSettlementStatus(GstSettlementStatus.UNPAID);
        } else {
            doc.setPaidAmount(BigDecimal.ZERO);
            doc.setOutstandingAmount(BigDecimal.ZERO);
            doc.setSettlementStatus(GstSettlementStatus.UNPAID);
        }
    }

    private static boolean isSettleableTargetType(GstDocumentType type) {
        return type == GstDocumentType.SALES_INVOICE
                || type == GstDocumentType.PURCHASE_BILL
                || type == GstDocumentType.SALES_DEBIT_NOTE
                || type == GstDocumentType.PURCHASE_DEBIT_NOTE;
    }

    private static BigDecimal resolveAuthoritativePartyAmount(GstDocument doc) {
        boolean isPurchaseSide = doc.getDocumentType() == GstDocumentType.PURCHASE_BILL
                || doc.getDocumentType() == GstDocumentType.PURCHASE_DEBIT_NOTE
                || doc.getDocumentType() == GstDocumentType.PURCHASE_CREDIT_NOTE;
        if (isPurchaseSide && doc.isReverseCharge()) {
            return doc.getTaxableTotal() != null ? doc.getTaxableTotal() : BigDecimal.ZERO;
        }
        return doc.getGrandTotal() != null ? doc.getGrandTotal() : BigDecimal.ZERO;
    }

    private String evaluateCreditLimitWarning(UUID organizationId, GstDocument doc) {
        if (doc.getDocumentType() != GstDocumentType.SALES_INVOICE
                || doc.getReversalOfDocumentId() != null
                || doc.getPartyId() == null) {
            return null;
        }
        return customerRepository.findByIdAndOrganizationId(doc.getPartyId(), organizationId)
                .map(c -> {
                    BigDecimal limit = c.getCreditLimit();
                    if (limit == null || limit.compareTo(BigDecimal.ZERO) <= 0) {
                        return null;
                    }
                    BigDecimal open = documentRepository.sumCustomerOpenReceivables(organizationId, doc.getPartyId());
                    if (open == null) open = BigDecimal.ZERO;
                    BigDecimal invoiceTotal = doc.getGrandTotal() != null ? doc.getGrandTotal() : BigDecimal.ZERO;
                    BigDecimal projected = open.add(invoiceTotal);
                    if (projected.compareTo(limit) > 0) {
                        return String.format(
                                "Customer credit limit (₹%.2f) exceeded: open receivables (₹%.2f) + invoice (₹%.2f) = ₹%.2f",
                                limit, open, invoiceTotal, projected);
                    }
                    return null;
                })
                .orElse(null);
    }

    private GstDocumentLineResponse toLineResponse(GstDocumentLine l) {
        GstDocumentLineResponse r = new GstDocumentLineResponse();
        r.setId(l.getId());
        r.setLineNumber(l.getLineNumber());
        r.setDescription(l.getDescription());
        r.setHsnSacCode(l.getHsnSacCode());
        r.setQuantity(l.getQuantity());
        r.setUnitPrice(l.getUnitPrice());
        r.setDiscountAmount(l.getDiscountAmount());
        r.setTaxRateId(l.getTaxRateId());
        r.setTaxRateName(l.getTaxRateName());
        r.setTaxRatePercent(l.getTaxRatePercent());
        r.setCessPercent(l.getCessPercent());
        r.setTaxableValue(l.getTaxableValue());
        r.setCgstAmount(l.getCgstAmount());
        r.setSgstAmount(l.getSgstAmount());
        r.setIgstAmount(l.getIgstAmount());
        r.setCessAmount(l.getCessAmount());
        r.setLineTotal(l.getLineTotal());
        r.setAccountId(l.getAccountId());
        r.setItcEligible(l.isItcEligible());
        r.setSupplyCategory(l.getSupplyCategory() != null ? l.getSupplyCategory() : GstSupplyCategory.TAXABLE);
        r.setItemId(l.getItemId());
        r.setWarehouseId(l.getWarehouseId());
        r.setUnitId(l.getUnitId());
        r.setOriginalDocumentLineId(l.getOriginalDocumentLineId());
        r.setDebitAdjustmentMode(l.getDebitAdjustmentMode());
        return r;
    }

    private record PartyInfo(GstPartyType partyType, UUID partyId, String partyName, String partyGstin) {}
    private record StatePair(String supplierStateCode, String placeOfSupplyStateCode) {}
}
