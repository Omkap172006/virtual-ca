package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstReturnSubmissionStatus;
import com.virtualca.model.gst.GstReturnType;

import java.time.OffsetDateTime;
import java.util.UUID;

public record GstReturnSubmissionResponse(
        UUID id,
        UUID organizationId,
        UUID returnPeriodId,
        GstReturnType returnType,
        int revisionNumber,
        GstReturnSubmissionStatus status,
        String payloadJson,
        String filingReference,
        UUID generatedBy,
        OffsetDateTime generatedAt,
        UUID finalizedBy,
        OffsetDateTime finalizedAt
) {}
