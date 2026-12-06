package com.virtualca.service.gst;

import com.virtualca.dto.PaginatedResponse;
import com.virtualca.dto.gst.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.gst.*;
import com.virtualca.repository.gst.*;
import com.virtualca.service.AuditLogService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class GstItcService {

    private static final List<GstDocumentType> PURCHASE_ITC_DOC_TYPES = List.of(
            GstDocumentType.PURCHASE_BILL,
            GstDocumentType.PURCHASE_DEBIT_NOTE,
            GstDocumentType.PURCHASE_CREDIT_NOTE
    );

    private static final List<GstDocumentStatus> POSTED_OR_REVERSED = List.of(
            GstDocumentStatus.POSTED,
            GstDocumentStatus.REVERSED
    );

    private final GstItcEntryRepository itcEntryRepository;
    private final GstItcAdjustmentRepository adjustmentRepository;
    private final GstReturnPeriodRepository periodRepository;
    private final GstDocumentRepository documentRepository;
    private final GstDocumentLineRepository lineRepository;
    private final GstReturnPeriodService returnPeriodService;
    private final AuditLogService auditLogService;

    public GstItcService(GstItcEntryRepository itcEntryRepository,
                         GstItcAdjustmentRepository adjustmentRepository,
                         GstReturnPeriodRepository periodRepository,
                         GstDocumentRepository documentRepository,
                         GstDocumentLineRepository lineRepository,
                         GstReturnPeriodService returnPeriodService,
                         AuditLogService auditLogService) {
        this.itcEntryRepository = itcEntryRepository;
        this.adjustmentRepository = adjustmentRepository;
        this.periodRepository = periodRepository;
        this.documentRepository = documentRepository;
        this.lineRepository = lineRepository;
        this.returnPeriodService = returnPeriodService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public GstItcRegisterResponse syncAndGetItcRegister(UUID organizationId,
                                                        UUID returnPeriodId,
                                                        int page,
                                                        int size,
                                                        UUID actorUserId,
                                                        String actorEmail) {
        GstReturnPeriod period = periodRepository.findByIdAndOrganizationIdForUpdate(returnPeriodId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST return period not found"));

        if (!returnPeriodService.isPeriodLocked(organizationId, period)) {
            syncPostedPurchaseDocuments(organizationId, period, actorUserId);
        }

        return buildRegisterResponse(organizationId, period, page, size);
    }

    @Transactional(readOnly = true)
    public GstItcRegisterResponse getItcRegister(UUID organizationId, UUID returnPeriodId, int page, int size) {
        GstReturnPeriod period = periodRepository.findByIdAndOrganizationId(returnPeriodId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST return period not found"));
        return buildRegisterResponse(organizationId, period, page, size);
    }

    private void syncPostedPurchaseDocuments(UUID organizationId, GstReturnPeriod period, UUID actorUserId) {
        List<GstDocument> docs = documentRepository.findForPeriodAndTypes(
                organizationId, PURCHASE_ITC_DOC_TYPES, POSTED_OR_REVERSED, period.getStartDate(), period.getEndDate());

        for (GstDocument doc : docs) {
            List<GstDocumentLine> lines = doc.getLines();
            if (lines == null || lines.isEmpty()) {
                lines = lineRepository.findByDocumentIdOrderByLineNumberAsc(doc.getId());
            }
            if (lines == null) continue;

            boolean isCreditNote = doc.getDocumentType() == GstDocumentType.PURCHASE_CREDIT_NOTE;

            for (GstDocumentLine line : lines) {
                BigDecimal cgst = safe(line.getCgstAmount());
                BigDecimal sgst = safe(line.getSgstAmount());
                BigDecimal igst = safe(line.getIgstAmount());
                BigDecimal cess = safe(line.getCessAmount());
                if (cgst.compareTo(BigDecimal.ZERO) == 0
                        && sgst.compareTo(BigDecimal.ZERO) == 0
                        && igst.compareTo(BigDecimal.ZERO) == 0
                        && cess.compareTo(BigDecimal.ZERO) == 0) {
                    continue;
                }

                if (itcEntryRepository.findByOrganizationIdAndSourceDocumentIdAndSourceDocumentLineId(
                        organizationId, doc.getId(), line.getId()).isPresent()) {
                    continue;
                }

                if (isCreditNote) {
                    cgst = cgst.negate();
                    sgst = sgst.negate();
                    igst = igst.negate();
                    cess = cess.negate();
                }

                GstItcEntry entry = new GstItcEntry();
                entry.setOrganizationId(organizationId);
                entry.setReturnPeriodId(period.getId());
                entry.setSourceDocumentId(doc.getId());
                entry.setSourceDocumentLineId(line.getId());
                entry.setEntryType(resolveEntryType(doc));
                entry.setAccountingItcEligible(line.isItcEligible());
                entry.setStatutoryStatus(line.isItcEligible()
                        ? GstItcStatutoryStatus.PENDING_REVIEW
                        : GstItcStatutoryStatus.INELIGIBLE);
                entry.setGstr2bMatchStatus(Gstr2bMatchStatus.UNMATCHED);
                entry.setReverseCharge(doc.isReverseCharge());
                entry.setCgstAmount(cgst);
                entry.setSgstAmount(sgst);
                entry.setIgstAmount(igst);
                entry.setCessAmount(cess);
                entry.setIneligibleReason(line.getItcIneligibleReason());
                entry.setCreatedBy(actorUserId);
                entry.setUpdatedBy(actorUserId);
                itcEntryRepository.save(entry);
            }
        }
    }

    private GstItcEntryType resolveEntryType(GstDocument doc) {
        if (doc.getDocumentType() == GstDocumentType.PURCHASE_CREDIT_NOTE) {
            return GstItcEntryType.PURCHASE_CREDIT_NOTE;
        }
        return doc.isReverseCharge() ? GstItcEntryType.RCM_ITC : GstItcEntryType.ELIGIBLE_PURCHASE;
    }

    @Transactional(readOnly = true)
    public PaginatedResponse<GstItcAdjustmentResponse> listAdjustments(UUID organizationId,
                                                                       UUID returnPeriodId,
                                                                       int page,
                                                                       int size) {
        periodRepository.findByIdAndOrganizationId(returnPeriodId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST return period not found"));
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Page<GstItcAdjustment> res = adjustmentRepository
                .findByOrganizationIdAndReturnPeriodIdOrderByCreatedAtDesc(organizationId, returnPeriodId, PageRequest.of(safePage, safeSize));
        List<GstItcAdjustmentResponse> items = res.getContent().stream().map(this::toAdjustmentResponse).toList();
        return new PaginatedResponse<>(items, res.getNumber(), res.getSize(), res.getTotalElements(), res.getTotalPages(), res.isLast());
    }

    @Transactional
    public GstItcAdjustmentResponse recordAdjustment(UUID organizationId,
                                                     GstItcAdjustmentRequest req,
                                                     UUID actorUserId,
                                                     String actorEmail) {
        GstReturnPeriod period = periodRepository.findByIdAndOrganizationIdForUpdate(req.getReturnPeriodId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST return period not found"));

        if (returnPeriodService.isPeriodLocked(organizationId, period)) {
            throw new IllegalStateException("Cannot record ITC adjustment in finalized return period " + period.getPeriodCode());
        }

        BigDecimal cgst = safe(req.getCgstAmount());
        BigDecimal sgst = safe(req.getSgstAmount());
        BigDecimal igst = safe(req.getIgstAmount());
        BigDecimal cess = safe(req.getCessAmount());
        if (cgst.compareTo(BigDecimal.ZERO) < 0 || sgst.compareTo(BigDecimal.ZERO) < 0
                || igst.compareTo(BigDecimal.ZERO) < 0 || cess.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("ITC adjustment tax amounts cannot be negative");
        }

        GstItcEntry linkedEntry = null;
        if (req.getItcEntryId() != null) {
            linkedEntry = itcEntryRepository.findByIdAndOrganizationIdForUpdate(req.getItcEntryId(), organizationId)
                    .orElseThrow(() -> new ResourceNotFoundException("ITC entry not found in organization"));
            if (!period.getId().equals(linkedEntry.getReturnPeriodId())) {
                throw new IllegalArgumentException("ITC entry does not belong to the specified return period");
            }
            applyAdjustmentToEntry(linkedEntry, req, cgst, sgst, igst, cess, actorUserId);
            itcEntryRepository.save(linkedEntry);
        }

        GstItcAdjustment adj = new GstItcAdjustment();
        adj.setOrganizationId(organizationId);
        adj.setReturnPeriodId(period.getId());
        adj.setItcEntryId(linkedEntry != null ? linkedEntry.getId() : null);
        adj.setSourceDocumentId(req.getSourceDocumentId() != null ? req.getSourceDocumentId()
                : (linkedEntry != null ? linkedEntry.getSourceDocumentId() : null));
        adj.setSourceDocumentLineId(req.getSourceDocumentLineId() != null ? req.getSourceDocumentLineId()
                : (linkedEntry != null ? linkedEntry.getSourceDocumentLineId() : null));
        adj.setEntryType(req.getEntryType());
        adj.setCgstAmount(cgst);
        adj.setSgstAmount(sgst);
        adj.setIgstAmount(igst);
        adj.setCessAmount(cess);
        adj.setGstr2bMatchStatus(req.getGstr2bMatchStatus());
        adj.setReason(req.getReason().trim());
        adj.setNotes(req.getNotes());
        adj.setCreatedBy(actorUserId);

        GstItcAdjustment saved = adjustmentRepository.save(adj);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "GST_ITC_ADJUSTMENT_RECORDED",
                "Recorded " + saved.getEntryType() + " in period " + period.getPeriodCode() + ": " + saved.getReason());

        return toAdjustmentResponse(saved);
    }

    @Transactional
    public GstItcEntryResponse updateMatchAndReviewStatus(UUID organizationId,
                                                            UUID itcEntryId,
                                                            GstItcMatchUpdateRequest req,
                                                            UUID actorUserId,
                                                            String actorEmail) {
        GstItcEntry entry = itcEntryRepository.findByIdAndOrganizationIdForUpdate(itcEntryId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("ITC entry not found in organization"));
        GstReturnPeriod period = periodRepository.findByIdAndOrganizationIdForUpdate(entry.getReturnPeriodId(), organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST return period not found"));

        if (returnPeriodService.isPeriodLocked(organizationId, period)) {
            throw new IllegalStateException("Cannot update ITC status in finalized return period " + period.getPeriodCode());
        }

        if (req.getGstr2bMatchStatus() != null) {
            entry.setGstr2bMatchStatus(req.getGstr2bMatchStatus());
        }
        if (req.getStatutoryStatus() != null) {
            entry.setStatutoryStatus(req.getStatutoryStatus());
        }
        if (req.getIneligibleReason() != null) {
            entry.setIneligibleReason(req.getIneligibleReason().trim());
        }
        if (req.getNotes() != null) {
            entry.setNotes(req.getNotes());
        }
        entry.setUpdatedBy(actorUserId);
        GstItcEntry saved = itcEntryRepository.save(entry);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "GST_ITC_ENTRY_UPDATED",
                "Updated ITC entry " + saved.getId() + " (2B=" + saved.getGstr2bMatchStatus() + ", status=" + saved.getStatutoryStatus() + ")");
        return toEntryResponse(saved);
    }

    private void applyAdjustmentToEntry(GstItcEntry entry,
                                        GstItcAdjustmentRequest req,
                                        BigDecimal cgst, BigDecimal sgst, BigDecimal igst, BigDecimal cess,
                                        UUID actorUserId) {
        switch (req.getEntryType()) {
            case REVERSAL_RULE_37, REVERSAL_RULE_42_43, REVERSAL_SEC_17_5 -> {
                entry.setReversedCgstAmount(entry.getReversedCgstAmount().add(cgst));
                entry.setReversedSgstAmount(entry.getReversedSgstAmount().add(sgst));
                entry.setReversedIgstAmount(entry.getReversedIgstAmount().add(igst));
                entry.setReversedCessAmount(entry.getReversedCessAmount().add(cess));
                entry.setStatutoryStatus(req.getEntryType() == GstItcEntryType.REVERSAL_SEC_17_5
                        ? GstItcStatutoryStatus.INELIGIBLE
                        : GstItcStatutoryStatus.REVERSED);
            }
            case RECLAIM -> {
                entry.setReclaimedCgstAmount(entry.getReclaimedCgstAmount().add(cgst));
                entry.setReclaimedSgstAmount(entry.getReclaimedSgstAmount().add(sgst));
                entry.setReclaimedIgstAmount(entry.getReclaimedIgstAmount().add(igst));
                entry.setReclaimedCessAmount(entry.getReclaimedCessAmount().add(cess));
                entry.setStatutoryStatus(GstItcStatutoryStatus.RECLAIMED);
            }
            default -> {
                // Other manual/review adjustments keep entry amounts intact unless explicitly matched
            }
        }
        if (req.getGstr2bMatchStatus() != null) {
            entry.setGstr2bMatchStatus(req.getGstr2bMatchStatus());
        }
        entry.setUpdatedBy(actorUserId);
    }

    private GstItcRegisterResponse buildRegisterResponse(UUID organizationId, GstReturnPeriod period, int page, int size) {
        List<GstItcEntry> allEntries = itcEntryRepository
                .findByOrganizationIdAndReturnPeriodIdOrderByCreatedAtDesc(organizationId, period.getId());

        BigDecimal grossCgst = BigDecimal.ZERO, grossSgst = BigDecimal.ZERO, grossIgst = BigDecimal.ZERO, grossCess = BigDecimal.ZERO;
        BigDecimal revCgst = BigDecimal.ZERO, revSgst = BigDecimal.ZERO, revIgst = BigDecimal.ZERO, revCess = BigDecimal.ZERO;
        BigDecimal recCgst = BigDecimal.ZERO, recSgst = BigDecimal.ZERO, recIgst = BigDecimal.ZERO, recCess = BigDecimal.ZERO;
        BigDecimal eligCgst = BigDecimal.ZERO, eligSgst = BigDecimal.ZERO, eligIgst = BigDecimal.ZERO, eligCess = BigDecimal.ZERO;
        BigDecimal penCgst = BigDecimal.ZERO, penSgst = BigDecimal.ZERO, penIgst = BigDecimal.ZERO, penCess = BigDecimal.ZERO;
        BigDecimal inelCgst = BigDecimal.ZERO, inelSgst = BigDecimal.ZERO, inelIgst = BigDecimal.ZERO, inelCess = BigDecimal.ZERO;

        for (GstItcEntry e : allEntries) {
            BigDecimal c = safe(e.getCgstAmount());
            BigDecimal s = safe(e.getSgstAmount());
            BigDecimal i = safe(e.getIgstAmount());
            BigDecimal cs = safe(e.getCessAmount());

            grossCgst = grossCgst.add(c);
            grossSgst = grossSgst.add(s);
            grossIgst = grossIgst.add(i);
            grossCess = grossCess.add(cs);

            revCgst = revCgst.add(safe(e.getReversedCgstAmount()));
            revSgst = revSgst.add(safe(e.getReversedSgstAmount()));
            revIgst = revIgst.add(safe(e.getReversedIgstAmount()));
            revCess = revCess.add(safe(e.getReversedCessAmount()));

            recCgst = recCgst.add(safe(e.getReclaimedCgstAmount()));
            recSgst = recSgst.add(safe(e.getReclaimedSgstAmount()));
            recIgst = recIgst.add(safe(e.getReclaimedIgstAmount()));
            recCess = recCess.add(safe(e.getReclaimedCessAmount()));

            if (e.getStatutoryStatus() == GstItcStatutoryStatus.ELIGIBLE || e.getStatutoryStatus() == GstItcStatutoryStatus.RECLAIMED) {
                eligCgst = eligCgst.add(c);
                eligSgst = eligSgst.add(s);
                eligIgst = eligIgst.add(i);
                eligCess = eligCess.add(cs);
            } else if (e.getStatutoryStatus() == GstItcStatutoryStatus.PENDING_REVIEW) {
                penCgst = penCgst.add(c);
                penSgst = penSgst.add(s);
                penIgst = penIgst.add(i);
                penCess = penCess.add(cs);
            } else if (e.getStatutoryStatus() == GstItcStatutoryStatus.INELIGIBLE) {
                inelCgst = inelCgst.add(c);
                inelSgst = inelSgst.add(s);
                inelIgst = inelIgst.add(i);
                inelCess = inelCess.add(cs);
            }
        }

        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Page<GstItcEntry> pageRes = itcEntryRepository.findByOrganizationIdAndReturnPeriodIdOrderByCreatedAtDesc(
                organizationId, period.getId(), PageRequest.of(safePage, safeSize));

        Set<UUID> docIds = pageRes.getContent().stream().map(GstItcEntry::getSourceDocumentId).collect(Collectors.toSet());
        Set<UUID> lineIds = pageRes.getContent().stream().map(GstItcEntry::getSourceDocumentLineId).collect(Collectors.toSet());
        Map<UUID, GstDocument> docMap = docIds.isEmpty() ? Map.of()
                : documentRepository.findAllById(docIds).stream().collect(Collectors.toMap(GstDocument::getId, Function.identity()));
        Map<UUID, GstDocumentLine> lineMap = lineIds.isEmpty() ? Map.of()
                : lineRepository.findAllById(lineIds).stream().collect(Collectors.toMap(GstDocumentLine::getId, Function.identity()));

        List<GstItcEntryResponse> items = pageRes.getContent().stream()
                .map(e -> toEntryResponse(e, docMap.get(e.getSourceDocumentId()), lineMap.get(e.getSourceDocumentLineId())))
                .toList();

        return new GstItcRegisterResponse(
                period.getId(),
                period.getPeriodCode(),
                grossCgst, grossSgst, grossIgst, grossCess,
                revCgst, revSgst, revIgst, revCess,
                recCgst, recSgst, recIgst, recCess,
                grossCgst.subtract(revCgst).add(recCgst),
                grossSgst.subtract(revSgst).add(recSgst),
                grossIgst.subtract(revIgst).add(recIgst),
                grossCess.subtract(revCess).add(recCess),
                eligCgst, eligSgst, eligIgst, eligCess,
                penCgst, penSgst, penIgst, penCess,
                inelCgst, inelSgst, inelIgst, inelCess,
                new PaginatedResponse<>(items, pageRes.getNumber(), pageRes.getSize(), pageRes.getTotalElements(), pageRes.getTotalPages(), pageRes.isLast())
        );
    }

    private GstItcEntryResponse toEntryResponse(GstItcEntry e) {
        GstDocument doc = documentRepository.findByIdAndOrganizationId(e.getSourceDocumentId(), e.getOrganizationId()).orElse(null);
        GstDocumentLine line = lineRepository.findById(e.getSourceDocumentLineId()).orElse(null);
        return toEntryResponse(e, doc, line);
    }

    private GstItcEntryResponse toEntryResponse(GstItcEntry e, GstDocument doc, GstDocumentLine line) {
        BigDecimal netCgst = safe(e.getCgstAmount()).subtract(safe(e.getReversedCgstAmount())).add(safe(e.getReclaimedCgstAmount()));
        BigDecimal netSgst = safe(e.getSgstAmount()).subtract(safe(e.getReversedSgstAmount())).add(safe(e.getReclaimedSgstAmount()));
        BigDecimal netIgst = safe(e.getIgstAmount()).subtract(safe(e.getReversedIgstAmount())).add(safe(e.getReclaimedIgstAmount()));
        BigDecimal netCess = safe(e.getCessAmount()).subtract(safe(e.getReversedCessAmount())).add(safe(e.getReclaimedCessAmount()));

        return new GstItcEntryResponse(
                e.getId(),
                e.getReturnPeriodId(),
                e.getSourceDocumentId(),
                e.getSourceDocumentLineId(),
                doc != null ? doc.getDocumentNumber() : null,
                doc != null ? doc.getDocumentDate() : null,
                doc != null ? doc.getPartyName() : null,
                doc != null ? doc.getPartyGstin() : null,
                line != null ? line.getTaxableValue() : BigDecimal.ZERO,
                e.getEntryType(),
                e.isAccountingItcEligible(),
                e.getStatutoryStatus(),
                e.getGstr2bMatchStatus(),
                e.isReverseCharge(),
                e.getCgstAmount(),
                e.getSgstAmount(),
                e.getIgstAmount(),
                e.getCessAmount(),
                e.getReversedCgstAmount(),
                e.getReversedSgstAmount(),
                e.getReversedIgstAmount(),
                e.getReversedCessAmount(),
                e.getReclaimedCgstAmount(),
                e.getReclaimedSgstAmount(),
                e.getReclaimedIgstAmount(),
                e.getReclaimedCessAmount(),
                netCgst, netSgst, netIgst, netCess,
                e.getIneligibleReason(),
                e.getNotes(),
                e.getUpdatedAt()
        );
    }

    private GstItcAdjustmentResponse toAdjustmentResponse(GstItcAdjustment a) {
        return new GstItcAdjustmentResponse(
                a.getId(),
                a.getReturnPeriodId(),
                a.getItcEntryId(),
                a.getSourceDocumentId(),
                a.getSourceDocumentLineId(),
                a.getEntryType(),
                a.getCgstAmount(),
                a.getSgstAmount(),
                a.getIgstAmount(),
                a.getCessAmount(),
                a.getGstr2bMatchStatus(),
                a.getReason(),
                a.getNotes(),
                a.getCreatedBy(),
                a.getCreatedAt()
        );
    }

    private static BigDecimal safe(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }
}
