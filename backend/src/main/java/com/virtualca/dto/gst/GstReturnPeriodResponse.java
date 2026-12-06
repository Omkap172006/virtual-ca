package com.virtualca.dto.gst;

import com.virtualca.model.gst.GstFilingFrequency;
import com.virtualca.model.gst.GstReturnPeriodStatus;
import com.virtualca.model.gst.GstReturnSubmissionStatus;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public record GstReturnPeriodResponse(
        UUID id,
        UUID organizationId,
        UUID financialYearId,
        String periodCode,
        GstFilingFrequency filingFrequency,
        LocalDate startDate,
        LocalDate endDate,
        LocalDate dueDate,
        GstReturnPeriodStatus status,
        OffsetDateTime lockedAt,
        GstReturnSubmissionStatus gstr1Status,
        GstReturnSubmissionStatus gstr3bStatus
) {}
