package com.virtualca.service.accounting;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.accounting.arap.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.accounting.*;
import com.virtualca.model.gst.*;
import com.virtualca.repository.accounting.AccountingVoucherRepository;
import com.virtualca.repository.accounting.ArApAllocationRepository;
import com.virtualca.repository.accounting.CustomerRepository;
import com.virtualca.repository.accounting.SupplierRepository;
import com.virtualca.repository.gst.GstDocumentRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;

@Service
public class ArApSettlementService {

    private static final int SCALE = 4;

    private final ArApAllocationRepository allocationRepository;
    private final GstDocumentRepository documentRepository;
    private final AccountingVoucherRepository voucherRepository;
    private final CustomerRepository customerRepository;
    private final SupplierRepository supplierRepository;
    private final ArApAllocationSourceValidator sourceValidator;
    private final AccountingPeriodService periodService;
    private final AuditLogService auditLogService;

    public ArApSettlementService(ArApAllocationRepository allocationRepository,
                                 GstDocumentRepository documentRepository,
                                 AccountingVoucherRepository voucherRepository,
                                 CustomerRepository customerRepository,
                                 SupplierRepository supplierRepository,
                                 ArApAllocationSourceValidator sourceValidator,
                                 AccountingPeriodService periodService,
                                 AuditLogService auditLogService) {
        this.allocationRepository = allocationRepository;
        this.documentRepository = documentRepository;
        this.voucherRepository = voucherRepository;
        this.customerRepository = customerRepository;
        this.supplierRepository = supplierRepository;
        this.sourceValidator = sourceValidator;
        this.periodService = periodService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public ArApAllocationResponse createManualAllocation(UUID organizationId,
                                                         ArApAllocationCreateRequest request,
                                                         UUID actorUserId,
                                                         String actorEmail) {
        if (request == null) {
            throw new IllegalArgumentException("Allocation request is required");
        }
        LocalDate allocDate = request.getAllocationDate() != null ? request.getAllocationDate() : LocalDate.now();
        periodService.validatePeriodIsOpenForDate(organizationId, allocDate);

        BigDecimal reqAmount = scale(request.getAllocatedAmount());
        if (reqAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Allocated amount must be positive");
        }

        ArApAllocation saved = executeCoreAllocation(
                organizationId,
                request.getPartyType(),
                request.getPartyId(),
                request.getSourceType(),
                request.getSourceId(),
                request.getTargetDocumentId(),
                reqAmount,
                allocDate,
                actorUserId,
                actorEmail,
                "AR_AP_ALLOCATION_CREATED"
        );
        return toResponse(saved);
    }

    /**
     * Automatically applies Credit Notes on document posting:
     * - If a Credit Note is posted: allocates to originalDocumentId first (if open), then remaining open targets of the same party.
     * - If an eligible Target (Invoice/Bill/Debit Note) is posted: applies existing posted Credit Notes with available credit.
     */
    @Transactional
    public void autoAllocateOnDocumentPosted(UUID organizationId,
                                             GstDocument postedDoc,
                                             UUID actorUserId,
                                             String actorEmail) {
        if (postedDoc == null
                || postedDoc.getStatus() != GstDocumentStatus.POSTED
                || postedDoc.getReversalOfDocumentId() != null) {
            return;
        }

        ArApPartyType partyType = toArApPartyType(postedDoc.getPartyType());
        UUID partyId = postedDoc.getPartyId();
        LocalDate allocDate = postedDoc.getDocumentDate() != null ? postedDoc.getDocumentDate() : LocalDate.now();

        if (isCreditNote(postedDoc.getDocumentType())) {
            BigDecimal cnTotal = resolveAuthoritativePartyAmount(postedDoc);
            BigDecimal cnAlreadyUsed = scale(allocationRepository.sumActiveAllocationsForCreditNote(organizationId, postedDoc.getId()));
            BigDecimal remainingCredit = cnTotal.subtract(cnAlreadyUsed);
            if (remainingCredit.compareTo(BigDecimal.ZERO) <= 0) {
                return;
            }

            List<GstDocument> candidateTargets = new ArrayList<>();
            if (postedDoc.getOriginalDocumentId() != null) {
                documentRepository.findByIdAndOrganizationId(postedDoc.getOriginalDocumentId(), organizationId)
                        .ifPresent(candidateTargets::add);
            }
            for (GstDocument openTarget : documentRepository.findOpenTargetsForParty(
                    organizationId, postedDoc.getPartyType(), partyId)) {
                if (candidateTargets.stream().noneMatch(t -> t.getId().equals(openTarget.getId()))) {
                    candidateTargets.add(openTarget);
                }
            }

            for (GstDocument target : candidateTargets) {
                if (remainingCredit.compareTo(BigDecimal.ZERO) <= 0) break;
                if (!isEligibleTargetDocument(target, partyType, partyId)) continue;
                BigDecimal targetOut = computeTargetOutstandingFromLedger(organizationId, target);
                if (targetOut.compareTo(BigDecimal.ZERO) <= 0) continue;

                BigDecimal toAllocate = remainingCredit.min(targetOut);
                executeCoreAllocation(
                        organizationId, partyType, partyId,
                        ArApAllocationSourceType.CREDIT_NOTE, postedDoc.getId(), target.getId(),
                        toAllocate, allocDate, actorUserId, actorEmail, "AR_AP_AUTO_ALLOCATED");
                remainingCredit = remainingCredit.subtract(toAllocate);
            }
        } else if (isSettleableTargetType(postedDoc.getDocumentType())) {
            BigDecimal targetRemaining = computeTargetOutstandingFromLedger(organizationId, postedDoc);
            if (targetRemaining.compareTo(BigDecimal.ZERO) <= 0) {
                return;
            }
            List<GstDocument> creditNotes = documentRepository.findPostedCreditNotesForParty(
                    organizationId, postedDoc.getPartyType(), partyId);
            for (GstDocument cn : creditNotes) {
                if (targetRemaining.compareTo(BigDecimal.ZERO) <= 0) break;
                if (!isEligibleCreditNoteSource(cn, partyType, partyId)) continue;

                BigDecimal cnAvail = computeCreditNoteAvailableFromLedger(organizationId, cn);
                if (cnAvail.compareTo(BigDecimal.ZERO) <= 0) continue;

                BigDecimal toAllocate = targetRemaining.min(cnAvail);
                executeCoreAllocation(
                        organizationId, partyType, partyId,
                        ArApAllocationSourceType.CREDIT_NOTE, cn.getId(), postedDoc.getId(),
                        toAllocate, allocDate, actorUserId, actorEmail, "AR_AP_AUTO_ALLOCATED");
                targetRemaining = targetRemaining.subtract(toAllocate);
            }
        }
    }

    @Transactional
    public ArApAllocationResponse reverseAllocation(UUID organizationId,
                                                    UUID allocationId,
                                                    String reason,
                                                    LocalDate reversalDate,
                                                    UUID actorUserId,
                                                    String actorEmail) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Reversal reason is required");
        }
        LocalDate effectiveDate = reversalDate != null ? reversalDate : LocalDate.now();
        periodService.validatePeriodIsOpenForDate(organizationId, effectiveDate);

        ArApAllocation alloc = allocationRepository.findByIdAndOrganizationIdForUpdate(allocationId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("Allocation not found"));

        if (alloc.getStatus() == ArApAllocationStatus.REVERSED) {
            throw new IllegalStateException("Allocation has already been reversed");
        }

        // Deterministic locking order: VOUCHER first (if any), then GST documents sorted by UUID
        AccountingVoucher lockedVoucher = null;
        if (alloc.getSourceType() == ArApAllocationSourceType.VOUCHER && alloc.getSourceVoucherId() != null) {
            lockedVoucher = voucherRepository.findByIdAndOrganizationIdForUpdate(alloc.getSourceVoucherId(), organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Source voucher not found"));
        }

        Map<UUID, GstDocument> lockedDocs = lockGstDocumentsDeterministically(
                organizationId,
                alloc.getSourceGstDocumentId(),
                alloc.getTargetGstDocumentId());
        GstDocument lockedTarget = lockedDocs.get(alloc.getTargetGstDocumentId());

        alloc.setStatus(ArApAllocationStatus.REVERSED);
        alloc.setReversalReason(reason.trim());
        alloc.setReversedAt(OffsetDateTime.now());
        alloc.setReversedBy(actorUserId);
        ArApAllocation savedAlloc = allocationRepository.saveAndFlush(alloc);

        // Recompute summaries from authoritative ledger after flush
        reconcileTargetSummary(organizationId, lockedTarget);
        if (lockedVoucher != null) {
            reconcileVoucherAllocatedAmount(organizationId, lockedVoucher);
        }

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "AR_AP_ALLOCATION_REVERSED",
                "Reversed allocation " + savedAlloc.getId() + " amount=" + savedAlloc.getAllocatedAmount() + " reason=" + reason.trim());

        return toResponse(savedAlloc);
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<ArApAllocationResponse> listAllocations(UUID organizationId,
                                                                     ArApPartyType partyType,
                                                                     UUID partyId,
                                                                     int page,
                                                                     int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));

        UUID customerId = partyType == ArApPartyType.CUSTOMER ? partyId : null;
        UUID supplierId = partyType == ArApPartyType.SUPPLIER ? partyId : null;
        if (partyId != null && partyType == null) {
            throw new IllegalArgumentException("partyType is required when filtering by partyId");
        }

        Page<ArApAllocation> result = allocationRepository.findFiltered(
                organizationId, partyType, customerId, supplierId, PageRequest.of(safePage, safeSize));
        List<ArApAllocationResponse> content = result.getContent().stream().map(this::toResponse).toList();
        return new PaginatedResponse<>(
                content, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(), result.isLast());
    }

    @Transactional(readOnly = true)
    public List<ArApOpenTargetDto> getOpenTargets(UUID organizationId, ArApPartyType partyType, UUID partyId) {
        validatePartyExists(organizationId, partyType, partyId);
        GstPartyType gstPartyType = toGstPartyType(partyType);
        return documentRepository.findOpenTargetsForParty(organizationId, gstPartyType, partyId)
                .stream()
                .map(d -> new ArApOpenTargetDto(
                        d.getId(),
                        d.getDocumentType(),
                        d.getDocumentNumber(),
                        d.getDocumentDate(),
                        d.getDueDate(),
                        d.getPartyType(),
                        d.getPartyId(),
                        d.getPartyName(),
                        d.isReverseCharge(),
                        resolveAuthoritativePartyAmount(d),
                        d.getPaidAmount(),
                        d.getOutstandingAmount(),
                        d.getSettlementStatus()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ArApAvailableSourceDto> getAvailableSources(UUID organizationId, ArApPartyType partyType, UUID partyId) {
        validatePartyExists(organizationId, partyType, partyId);
        List<ArApAvailableSourceDto> out = new ArrayList<>();

        List<AccountingVoucher> vouchers = partyType == ArApPartyType.CUSTOMER
                ? voucherRepository.findUnallocatedCustomerReceipts(organizationId, partyId)
                : voucherRepository.findUnallocatedSupplierPayments(organizationId, partyId);
        for (AccountingVoucher v : vouchers) {
            BigDecimal total = scale(v.getAmount());
            BigDecimal alloc = scale(v.getAllocatedAmount());
            BigDecimal avail = total.subtract(alloc);
            if (avail.compareTo(BigDecimal.ZERO) > 0) {
                out.add(new ArApAvailableSourceDto(
                        v.getId(),
                        ArApAllocationSourceType.VOUCHER,
                        v.getVoucherNumber(),
                        v.getVoucherDate(),
                        partyType,
                        partyId,
                        total,
                        alloc,
                        avail));
            }
        }

        List<GstDocument> creditNotes = documentRepository.findPostedCreditNotesForParty(
                organizationId, toGstPartyType(partyType), partyId);
        for (GstDocument cn : creditNotes) {
            BigDecimal total = resolveAuthoritativePartyAmount(cn);
            BigDecimal alloc = scale(allocationRepository.sumActiveAllocationsForCreditNote(organizationId, cn.getId()));
            BigDecimal avail = total.subtract(alloc);
            if (avail.compareTo(BigDecimal.ZERO) > 0) {
                out.add(new ArApAvailableSourceDto(
                        cn.getId(),
                        ArApAllocationSourceType.CREDIT_NOTE,
                        cn.getDocumentNumber(),
                        cn.getDocumentDate(),
                        partyType,
                        partyId,
                        total,
                        alloc,
                        avail));
            }
        }
        return out;
    }

    @Transactional(readOnly = true)
    public ArApPartySettlementSummaryDto getPartySettlementSummary(UUID organizationId,
                                                                   ArApPartyType partyType,
                                                                   UUID partyId) {
        String partyName;
        BigDecimal openingBalance;
        if (partyType == ArApPartyType.CUSTOMER) {
            Customer c = customerRepository.findByIdAndOrganizationId(partyId, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Customer not found in organization"));
            partyName = c.getName();
            openingBalance = scale(c.getOpeningBalance());
        } else {
            Supplier s = supplierRepository.findByIdAndOrganizationId(partyId, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Supplier not found in organization"));
            partyName = s.getName();
            openingBalance = scale(s.getOpeningBalance());
        }

        List<ArApOpenTargetDto> openTargets = getOpenTargets(organizationId, partyType, partyId);
        BigDecimal totalOpenTarget = openTargets.stream()
                .map(ArApOpenTargetDto::outstandingAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<ArApAvailableSourceDto> sources = getAvailableSources(organizationId, partyType, partyId);
        BigDecimal totalAdvances = sources.stream()
                .filter(s -> s.sourceType() == ArApAllocationSourceType.VOUCHER)
                .map(ArApAvailableSourceDto::availableAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalCn = sources.stream()
                .filter(s -> s.sourceType() == ArApAllocationSourceType.CREDIT_NOTE)
                .map(ArApAvailableSourceDto::availableAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal netOpen = openingBalance.add(totalOpenTarget).subtract(totalAdvances).subtract(totalCn).setScale(SCALE, RoundingMode.HALF_UP);

        return new ArApPartySettlementSummaryDto(
                organizationId,
                partyType,
                partyId,
                partyName,
                openingBalance,
                totalOpenTarget.setScale(SCALE, RoundingMode.HALF_UP),
                totalAdvances.setScale(SCALE, RoundingMode.HALF_UP),
                totalCn.setScale(SCALE, RoundingMode.HALF_UP),
                netOpen,
                openTargets.size()
        );
    }

    private ArApAllocation executeCoreAllocation(UUID organizationId,
                                                 ArApPartyType partyType,
                                                 UUID partyId,
                                                 ArApAllocationSourceType sourceType,
                                                 UUID sourceId,
                                                 UUID targetDocumentId,
                                                 BigDecimal requestedAmount,
                                                 LocalDate allocationDate,
                                                 UUID actorUserId,
                                                 String actorEmail,
                                                 String auditAction) {
        if (sourceType == ArApAllocationSourceType.CREDIT_NOTE && sourceId.equals(targetDocumentId)) {
            throw new IllegalArgumentException("Source Credit Note and target document cannot be the same");
        }
        validatePartyExists(organizationId, partyType, partyId);

        // Deterministic pessimistic locking: VOUCHER first (if any), then GST documents sorted by UUID
        AccountingVoucher lockedVoucher = null;
        if (sourceType == ArApAllocationSourceType.VOUCHER) {
            lockedVoucher = voucherRepository.findByIdAndOrganizationIdForUpdate(sourceId, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Source voucher not found in organization"));
        }

        UUID sourceDocIdToLock = sourceType == ArApAllocationSourceType.CREDIT_NOTE ? sourceId : null;
        Map<UUID, GstDocument> lockedDocs = lockGstDocumentsDeterministically(organizationId, sourceDocIdToLock, targetDocumentId);
        GstDocument lockedTarget = lockedDocs.get(targetDocumentId);
        GstDocument lockedSourceCn = sourceDocIdToLock != null ? lockedDocs.get(sourceDocIdToLock) : null;

        // Validate target eligibility after lock
        if (!isEligibleTargetDocument(lockedTarget, partyType, partyId)) {
            throw new IllegalArgumentException("Target document is not eligible for " + partyType + " settlement");
        }

        // Validate source eligibility after lock & compute available source balance from ledger
        if (sourceType == ArApAllocationSourceType.VOUCHER) {
            BigDecimal voucherUsed = scale(allocationRepository.sumActiveAllocationsForVoucher(organizationId, lockedVoucher.getId()));
            lockedVoucher.setAllocatedAmount(voucherUsed);
            sourceValidator.validateVoucherAsAllocationSource(organizationId, lockedVoucher, partyType, partyId, requestedAmount);
        } else {
            if (!isEligibleCreditNoteSource(lockedSourceCn, partyType, partyId)) {
                throw new IllegalArgumentException("Source document is not an eligible Credit Note for " + partyType + " settlement");
            }
            BigDecimal cnAvailable = computeCreditNoteAvailableFromLedger(organizationId, lockedSourceCn);
            if (cnAvailable.compareTo(requestedAmount) < 0) {
                throw new IllegalStateException("Requested allocation exceeds available Credit Note credit (" + cnAvailable + ")");
            }
        }

        // Compute target outstanding from authoritative ledger after lock
        BigDecimal targetOutstanding = computeTargetOutstandingFromLedger(organizationId, lockedTarget);
        if (targetOutstanding.compareTo(requestedAmount) < 0) {
            throw new IllegalStateException("Requested allocation exceeds target document outstanding amount (" + targetOutstanding + ")");
        }

        ArApAllocation allocation = new ArApAllocation();
        allocation.setOrganizationId(organizationId);
        allocation.setPartyType(partyType);
        allocation.setCustomerId(partyType == ArApPartyType.CUSTOMER ? partyId : null);
        allocation.setSupplierId(partyType == ArApPartyType.SUPPLIER ? partyId : null);
        allocation.setSourceType(sourceType);
        allocation.setSourceVoucherId(sourceType == ArApAllocationSourceType.VOUCHER ? lockedVoucher.getId() : null);
        allocation.setSourceGstDocumentId(sourceType == ArApAllocationSourceType.CREDIT_NOTE ? lockedSourceCn.getId() : null);
        allocation.setTargetGstDocumentId(lockedTarget.getId());
        allocation.setAllocatedAmount(requestedAmount);
        allocation.setAllocationDate(allocationDate);
        allocation.setStatus(ArApAllocationStatus.ACTIVE);
        allocation.setCreatedBy(actorUserId);

        ArApAllocation savedAlloc = allocationRepository.saveAndFlush(allocation);

        // Reconcile cached summary columns atomically from active allocation rows
        reconcileTargetSummary(organizationId, lockedTarget);
        if (lockedVoucher != null) {
            reconcileVoucherAllocatedAmount(organizationId, lockedVoucher);
        }

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, auditAction,
                "Allocated " + requestedAmount + " (" + sourceType + " " + sourceId + " -> " + lockedTarget.getDocumentNumber() + ")");

        return savedAlloc;
    }

    private Map<UUID, GstDocument> lockGstDocumentsDeterministically(UUID organizationId, UUID docA, UUID docB) {
        List<UUID> ids = new ArrayList<>();
        if (docA != null) ids.add(docA);
        if (docB != null && !ids.contains(docB)) ids.add(docB);
        ids.sort(UUID::compareTo);

        Map<UUID, GstDocument> locked = new LinkedHashMap<>();
        for (UUID id : ids) {
            GstDocument doc = documentRepository.findByIdAndOrganizationIdForUpdate(id, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("GST document not found in organization: " + id));
            locked.put(id, doc);
        }
        return locked;
    }

    private void reconcileTargetSummary(UUID organizationId, GstDocument target) {
        if (!isSettleableTargetType(target.getDocumentType()) || target.getReversalOfDocumentId() != null) {
            target.setPaidAmount(BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP));
            target.setOutstandingAmount(BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP));
            target.setSettlementStatus(GstSettlementStatus.UNPAID);
            documentRepository.save(target);
            return;
        }
        BigDecimal total = resolveAuthoritativePartyAmount(target);
        BigDecimal paid = scale(allocationRepository.sumActiveAllocationsForTarget(organizationId, target.getId()));
        BigDecimal outstanding = total.subtract(paid).max(BigDecimal.ZERO).setScale(SCALE, RoundingMode.HALF_UP);
        GstSettlementStatus status;
        if (paid.compareTo(BigDecimal.ZERO) <= 0) {
            status = GstSettlementStatus.UNPAID;
        } else if (outstanding.compareTo(BigDecimal.ZERO) == 0) {
            status = GstSettlementStatus.PAID;
        } else {
            status = GstSettlementStatus.PARTIAL;
        }
        target.setPaidAmount(paid);
        target.setOutstandingAmount(outstanding);
        target.setSettlementStatus(status);
        documentRepository.save(target);
    }

    private void reconcileVoucherAllocatedAmount(UUID organizationId, AccountingVoucher voucher) {
        BigDecimal allocated = scale(allocationRepository.sumActiveAllocationsForVoucher(organizationId, voucher.getId()));
        voucher.setAllocatedAmount(allocated);
        voucherRepository.save(voucher);
    }

    private BigDecimal computeTargetOutstandingFromLedger(UUID organizationId, GstDocument target) {
        BigDecimal total = resolveAuthoritativePartyAmount(target);
        BigDecimal paid = scale(allocationRepository.sumActiveAllocationsForTarget(organizationId, target.getId()));
        return total.subtract(paid).setScale(SCALE, RoundingMode.HALF_UP);
    }

    private BigDecimal computeCreditNoteAvailableFromLedger(UUID organizationId, GstDocument creditNote) {
        BigDecimal total = resolveAuthoritativePartyAmount(creditNote);
        BigDecimal used = scale(allocationRepository.sumActiveAllocationsForCreditNote(organizationId, creditNote.getId()));
        return total.subtract(used).setScale(SCALE, RoundingMode.HALF_UP);
    }

    private void validatePartyExists(UUID organizationId, ArApPartyType partyType, UUID partyId) {
        if (partyType == null || partyId == null) {
            throw new IllegalArgumentException("Party type and party ID are required");
        }
        if (partyType == ArApPartyType.CUSTOMER) {
            customerRepository.findByIdAndOrganizationId(partyId, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Customer not found in organization"));
        } else {
            supplierRepository.findByIdAndOrganizationId(partyId, organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("Supplier not found in organization"));
        }
    }

    private static boolean isEligibleTargetDocument(GstDocument doc, ArApPartyType partyType, UUID partyId) {
        if (doc == null
                || doc.getStatus() != GstDocumentStatus.POSTED
                || doc.getReversalOfDocumentId() != null
                || !partyId.equals(doc.getPartyId())) {
            return false;
        }
        if (partyType == ArApPartyType.CUSTOMER) {
            return doc.getPartyType() == GstPartyType.CUSTOMER
                    && (doc.getDocumentType() == GstDocumentType.SALES_INVOICE
                    || doc.getDocumentType() == GstDocumentType.SALES_DEBIT_NOTE);
        }
        return doc.getPartyType() == GstPartyType.SUPPLIER
                && (doc.getDocumentType() == GstDocumentType.PURCHASE_BILL
                || doc.getDocumentType() == GstDocumentType.PURCHASE_DEBIT_NOTE);
    }

    private static boolean isEligibleCreditNoteSource(GstDocument doc, ArApPartyType partyType, UUID partyId) {
        if (doc == null
                || doc.getStatus() != GstDocumentStatus.POSTED
                || doc.getReversalOfDocumentId() != null
                || !partyId.equals(doc.getPartyId())) {
            return false;
        }
        if (partyType == ArApPartyType.CUSTOMER) {
            return doc.getPartyType() == GstPartyType.CUSTOMER
                    && doc.getDocumentType() == GstDocumentType.SALES_CREDIT_NOTE;
        }
        return doc.getPartyType() == GstPartyType.SUPPLIER
                && doc.getDocumentType() == GstDocumentType.PURCHASE_CREDIT_NOTE;
    }

    private static boolean isSettleableTargetType(GstDocumentType type) {
        return type == GstDocumentType.SALES_INVOICE
                || type == GstDocumentType.PURCHASE_BILL
                || type == GstDocumentType.SALES_DEBIT_NOTE
                || type == GstDocumentType.PURCHASE_DEBIT_NOTE;
    }

    private static boolean isCreditNote(GstDocumentType type) {
        return type == GstDocumentType.SALES_CREDIT_NOTE || type == GstDocumentType.PURCHASE_CREDIT_NOTE;
    }

    public static BigDecimal resolveAuthoritativePartyAmount(GstDocument doc) {
        boolean isPurchaseSide = doc.getDocumentType() == GstDocumentType.PURCHASE_BILL
                || doc.getDocumentType() == GstDocumentType.PURCHASE_DEBIT_NOTE
                || doc.getDocumentType() == GstDocumentType.PURCHASE_CREDIT_NOTE;
        if (isPurchaseSide && doc.isReverseCharge()) {
            return scale(doc.getTaxableTotal());
        }
        return scale(doc.getGrandTotal());
    }

    private static ArApPartyType toArApPartyType(GstPartyType gstPartyType) {
        return gstPartyType == GstPartyType.CUSTOMER ? ArApPartyType.CUSTOMER : ArApPartyType.SUPPLIER;
    }

    private static GstPartyType toGstPartyType(ArApPartyType partyType) {
        return partyType == ArApPartyType.CUSTOMER ? GstPartyType.CUSTOMER : GstPartyType.SUPPLIER;
    }

    private static BigDecimal scale(BigDecimal val) {
        return val != null ? val.setScale(SCALE, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP);
    }

    private ArApAllocationResponse toResponse(ArApAllocation a) {
        return new ArApAllocationResponse(
                a.getId(),
                a.getOrganizationId(),
                a.getPartyType(),
                a.getCustomerId(),
                a.getSupplierId(),
                a.getSourceType(),
                a.getSourceVoucherId(),
                a.getSourceGstDocumentId(),
                a.getTargetGstDocumentId(),
                a.getAllocatedAmount(),
                a.getAllocationDate(),
                a.getStatus(),
                a.getReversalReason(),
                a.getReversedAt(),
                a.getReversedBy(),
                a.getCreatedBy(),
                a.getCreatedAt()
        );
    }
}
