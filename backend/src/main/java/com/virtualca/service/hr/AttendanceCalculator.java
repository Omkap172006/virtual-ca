package com.virtualca.service.hr;

import com.virtualca.model.hr.AttendanceStatus;
import com.virtualca.model.hr.WorkShift;
import org.springframework.stereotype.Component;

import java.time.*;

@Component
public class AttendanceCalculator {

    public record CalculationResult(
            int workedMinutes,
            int lateMinutes,
            int earlyDepartureMinutes,
            AttendanceStatus suggestedStatus
    ) {}

    public CalculationResult calculate(LocalDate attendanceDate,
                                       OffsetDateTime checkInAt,
                                       OffsetDateTime checkOutAt,
                                       WorkShift shift,
                                       String explicitTimezone) {
        if (checkInAt == null && checkOutAt == null) {
            return new CalculationResult(0, 0, 0, AttendanceStatus.ABSENT);
        }
        if (checkInAt != null && checkOutAt != null && checkOutAt.isBefore(checkInAt)) {
            throw new IllegalArgumentException("Check-out time cannot be earlier than check-in time");
        }

        ZoneId zoneId = resolveZoneId(shift, explicitTimezone);

        int workedMinutes = 0;
        if (checkInAt != null && checkOutAt != null) {
            long mins = Duration.between(checkInAt.toInstant(), checkOutAt.toInstant()).toMinutes();
            if (mins > 1440) {
                throw new IllegalArgumentException("Worked duration cannot exceed 24 hours (1440 minutes)");
            }
            workedMinutes = (int) Math.max(0, mins);
        }

        int lateMinutes = 0;
        int earlyDepartureMinutes = 0;
        AttendanceStatus suggestedStatus = AttendanceStatus.ABSENT;

        if (shift != null) {
            ZonedDateTime scheduledStart = attendanceDate.atTime(shift.getStartTime()).atZone(zoneId);
            ZonedDateTime scheduledEnd = (shift.isOvernight() ? attendanceDate.plusDays(1) : attendanceDate)
                    .atTime(shift.getEndTime()).atZone(zoneId);

            if (checkInAt != null) {
                long lateRaw = Duration.between(scheduledStart.toInstant(), checkInAt.toInstant()).toMinutes();
                if (lateRaw > shift.getGracePeriodMinutes()) {
                    lateMinutes = (int) Math.min(1440, lateRaw);
                }
            }
            if (checkOutAt != null) {
                long earlyRaw = Duration.between(checkOutAt.toInstant(), scheduledEnd.toInstant()).toMinutes();
                if (earlyRaw > shift.getEarlyDepartureThresholdMinutes()) {
                    earlyDepartureMinutes = (int) Math.min(1440, earlyRaw);
                }
            }
            if (checkInAt != null && checkOutAt != null) {
                if (workedMinutes >= shift.getFullDayMinMinutes()) {
                    suggestedStatus = AttendanceStatus.PRESENT;
                } else if (workedMinutes >= shift.getHalfDayMinMinutes()) {
                    suggestedStatus = AttendanceStatus.HALF_DAY;
                } else {
                    suggestedStatus = AttendanceStatus.ABSENT;
                }
            }
        } else if (checkInAt != null && checkOutAt != null) {
            suggestedStatus = workedMinutes > 0 ? AttendanceStatus.PRESENT : AttendanceStatus.ABSENT;
        }

        return new CalculationResult(workedMinutes, lateMinutes, earlyDepartureMinutes, suggestedStatus);
    }

    private ZoneId resolveZoneId(WorkShift shift, String explicitTimezone) {
        String tz = (explicitTimezone != null && !explicitTimezone.isBlank())
                ? explicitTimezone.trim()
                : (shift != null && shift.getTimezone() != null && !shift.getTimezone().isBlank()
                ? shift.getTimezone().trim()
                : null);
        if (tz == null) {
            throw new IllegalArgumentException("Timezone is required when no work shift is assigned");
        }
        try {
            return ZoneId.of(tz);
        } catch (DateTimeException ex) {
            throw new IllegalArgumentException("Invalid timezone: " + tz);
        }
    }
}
