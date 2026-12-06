package com.virtualca.service.gst;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualca.dto.gst.*;
import com.virtualca.exception.ResourceNotFoundException;
import com.virtualca.model.gst.*;
import com.virtualca.repository.gst.GstReturnPeriodRepository;
import com.virtualca.repository.gst.GstReturnSubmissionRepository;
import com.virtualca.service.AuditLogService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class GstReturnSubmissionService {

    private final GstReturnPeriodRepository periodRepository;
    private final GstReturnSubmissionRepository submissionRepository;
    private final Gstr1Service gstr1Service;
    private final Gstr3bService gstr3bService;
    private final ObjectMapper objectMapper;
    private final AuditLogService auditLogService;

    public GstReturnSubmissionService(GstReturnPeriodRepository periodRepository,
                                      GstReturnSubmissionRepository submissionRepository,
                                      Gstr1Service gstr1Service,
                                      Gstr3bService gstr3bService,
                                      ObjectMapper objectMapper,
                                      AuditLogService auditLogService) {
        this.periodRepository = periodRepository;
        this.submissionRepository = submissionRepository;
        this.gstr1Service = gstr1Service;
        this.gstr3bService = gstr3bService;
        this.objectMapper = objectMapper;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public Gstr1ReportResponse getGstr1View(UUID organizationId, UUID returnPeriodId) {
        periodRepository.findByIdAndOrganizationId(returnPeriodId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST return period not found"));

        Optional<GstReturnSubmission> existing = submissionRepository
                .findTopByOrganizationIdAndReturnPeriodIdAndReturnTypeOrderByRevisionNumberDesc(
                        organizationId, returnPeriodId, GstReturnType.GSTR1);
        if (existing.isPresent()
                && (existing.get().getStatus() == GstReturnSubmissionStatus.FINALIZED
                || existing.get().getStatus() == GstReturnSubmissionStatus.FILED)
                && existing.get().getPayloadJson() != null) {
            return deserialize(existing.get().getPayloadJson(), Gstr1ReportResponse.class);
        }
        return gstr1Service.calculateGstr1(organizationId, returnPeriodId);
    }

    @Transactional(readOnly = true)
    public Gstr3bReportResponse getGstr3bView(UUID organizationId, UUID returnPeriodId) {
        periodRepository.findByIdAndOrganizationId(returnPeriodId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST return period not found"));

        Optional<GstReturnSubmission> existing = submissionRepository
                .findTopByOrganizationIdAndReturnPeriodIdAndReturnTypeOrderByRevisionNumberDesc(
                        organizationId, returnPeriodId, GstReturnType.GSTR3B);
        if (existing.isPresent()
                && (existing.get().getStatus() == GstReturnSubmissionStatus.FINALIZED
                || existing.get().getStatus() == GstReturnSubmissionStatus.FILED)
                && existing.get().getPayloadJson() != null) {
            return deserialize(existing.get().getPayloadJson(), Gstr3bReportResponse.class);
        }
        return gstr3bService.calculateGstr3b(organizationId, returnPeriodId);
    }

    @Transactional
    public GstReturnSubmissionResponse generateDraft(UUID organizationId,
                                                     UUID returnPeriodId,
                                                     GstReturnType returnType,
                                                     UUID actorUserId,
                                                     String actorEmail) {
        GstReturnPeriod period = periodRepository.findByIdAndOrganizationIdForUpdate(returnPeriodId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST return period not found"));

        Optional<GstReturnSubmission> latestOpt = submissionRepository
                .findTopByOrganizationIdAndReturnPeriodIdAndReturnTypeOrderByRevisionNumberDesc(
                        organizationId, returnPeriodId, returnType);

        if (latestOpt.isPresent()) {
            GstReturnSubmission latest = latestOpt.get();
            if (latest.getStatus() == GstReturnSubmissionStatus.FINALIZED
                    || latest.getStatus() == GstReturnSubmissionStatus.FILED) {
                throw new IllegalStateException(
                        returnType + " for period " + period.getPeriodCode() + " is already finalized; finalized snapshots cannot be overwritten");
            }
            if (latest.getStatus() == GstReturnSubmissionStatus.DRAFT) {
                // Mark previous draft superseded and create next revision cleanly
                latest.setStatus(GstReturnSubmissionStatus.SUPERSEDED);
                submissionRepository.save(latest);
            }
        }

        int nextRevision = latestOpt.map(s -> s.getRevisionNumber() + 1).orElse(1);
        String payloadJson = computeAndSerialize(organizationId, returnPeriodId, returnType);

        GstReturnSubmission draft = new GstReturnSubmission();
        draft.setOrganizationId(organizationId);
        draft.setReturnPeriodId(returnPeriodId);
        draft.setReturnType(returnType);
        draft.setRevisionNumber(nextRevision);
        draft.setStatus(GstReturnSubmissionStatus.DRAFT);
        draft.setPayloadJson(payloadJson);
        draft.setGeneratedBy(actorUserId);
        draft.setGeneratedAt(OffsetDateTime.now());

        GstReturnSubmission saved = submissionRepository.save(draft);
        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "GST_RETURN_DRAFT_GENERATED",
                "Generated " + returnType + " draft rev " + nextRevision + " for period " + period.getPeriodCode());

        return toResponse(saved);
    }

    @Transactional
    public GstReturnSubmissionResponse recalculateDraft(UUID organizationId,
                                                        UUID returnPeriodId,
                                                        GstReturnType returnType,
                                                        UUID actorUserId,
                                                        String actorEmail) {
        GstReturnPeriod period = periodRepository.findByIdAndOrganizationIdForUpdate(returnPeriodId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST return period not found"));

        GstReturnSubmission latest = submissionRepository
                .findTopByOrganizationIdAndReturnPeriodIdAndReturnTypeOrderByRevisionNumberDesc(
                        organizationId, returnPeriodId, returnType)
                .orElseThrow(() -> new IllegalStateException("No " + returnType + " submission exists to recalculate; generate a draft first"));

        if (latest.getStatus() == GstReturnSubmissionStatus.FINALIZED
                || latest.getStatus() == GstReturnSubmissionStatus.FILED) {
            throw new IllegalStateException(
                    returnType + " for period " + period.getPeriodCode() + " is finalized and immutable");
        }

        latest.setPayloadJson(computeAndSerialize(organizationId, returnPeriodId, returnType));
        latest.setGeneratedBy(actorUserId);
        latest.setGeneratedAt(OffsetDateTime.now());
        GstReturnSubmission saved = submissionRepository.save(latest);

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "GST_RETURN_DRAFT_RECALCULATED",
                "Recalculated " + returnType + " rev " + saved.getRevisionNumber() + " for period " + period.getPeriodCode());

        return toResponse(saved);
    }

    @Transactional
    public GstReturnSubmissionResponse finalizeReturn(UUID organizationId,
                                                      UUID returnPeriodId,
                                                      GstReturnType returnType,
                                                      String filingReference,
                                                      UUID actorUserId,
                                                      String actorEmail) {
        GstReturnPeriod period = periodRepository.findByIdAndOrganizationIdForUpdate(returnPeriodId, organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("GST return period not found"));

        GstReturnSubmission latest = submissionRepository
                .findTopByOrganizationIdAndReturnPeriodIdAndReturnTypeOrderByRevisionNumberDesc(
                        organizationId, returnPeriodId, returnType)
                .orElseThrow(() -> new IllegalStateException("Generate a " + returnType + " draft before finalizing"));

        if (latest.getStatus() == GstReturnSubmissionStatus.FINALIZED
                || latest.getStatus() == GstReturnSubmissionStatus.FILED) {
            throw new IllegalStateException(returnType + " for period " + period.getPeriodCode() + " is already finalized");
        }
        if (latest.getStatus() != GstReturnSubmissionStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT submissions can be finalized");
        }

        latest.setStatus(GstReturnSubmissionStatus.FINALIZED);
        latest.setFinalizedBy(actorUserId);
        latest.setFinalizedAt(OffsetDateTime.now());
        if (filingReference != null && !filingReference.isBlank()) {
            latest.setFilingReference(filingReference.trim());
        }
        GstReturnSubmission saved = submissionRepository.save(latest);

        // Lock period only if both GSTR1 and GSTR3B are finalized, keeping each submission independent
        boolean gstr1Final = submissionRepository.existsByOrganizationIdAndReturnPeriodIdAndReturnTypeAndStatusIn(
                organizationId, returnPeriodId, GstReturnType.GSTR1,
                List.of(GstReturnSubmissionStatus.FINALIZED, GstReturnSubmissionStatus.FILED));
        boolean gstr3bFinal = submissionRepository.existsByOrganizationIdAndReturnPeriodIdAndReturnTypeAndStatusIn(
                organizationId, returnPeriodId, GstReturnType.GSTR3B,
                List.of(GstReturnSubmissionStatus.FINALIZED, GstReturnSubmissionStatus.FILED));

        if (gstr1Final && gstr3bFinal && period.getStatus() == GstReturnPeriodStatus.OPEN) {
            period.setStatus(GstReturnPeriodStatus.FINALIZED);
            period.setLockedBy(actorUserId);
            period.setLockedAt(OffsetDateTime.now());
            periodRepository.save(period);
        }

        auditLogService.logEvent(organizationId, actorUserId, actorEmail, "GST_RETURN_FINALIZED",
                "Finalized " + returnType + " rev " + saved.getRevisionNumber() + " for period " + period.getPeriodCode());

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<GstReturnSubmissionResponse> getHistory(UUID organizationId, UUID returnPeriodId) {
        List<GstReturnSubmission> list = returnPeriodId != null
                ? submissionRepository.findByOrganizationIdAndReturnPeriodIdOrderByReturnTypeAscRevisionNumberDesc(
                        organizationId, returnPeriodId)
                : submissionRepository.findByOrganizationIdOrderByCreatedAtDesc(organizationId);
        return list.stream().map(this::toResponse).toList();
    }

    private String computeAndSerialize(UUID organizationId, UUID returnPeriodId, GstReturnType returnType) {
        Object report = returnType == GstReturnType.GSTR1
                ? gstr1Service.calculateGstr1(organizationId, returnPeriodId)
                : gstr3bService.calculateGstr3b(organizationId, returnPeriodId);
        try {
            return objectMapper.writeValueAsString(report);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize " + returnType + " snapshot", e);
        }
    }

    private <T> T deserialize(String json, Class<T> clazz) {
        try {
            return objectMapper.readValue(json, clazz);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to deserialize finalized return snapshot", e);
        }
    }

    private GstReturnSubmissionResponse toResponse(GstReturnSubmission s) {
        return new GstReturnSubmissionResponse(
                s.getId(),
                s.getOrganizationId(),
                s.getReturnPeriodId(),
                s.getReturnType(),
                s.getRevisionNumber(),
                s.getStatus(),
                s.getPayloadJson(),
                s.getFilingReference(),
                s.getGeneratedBy(),
                s.getGeneratedAt(),
                s.getFinalizedBy(),
                s.getFinalizedAt()
        );
    }
}
