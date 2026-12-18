package com.virtualca.service.hr;

import com.virtualca.model.hr.LeaveSession;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;

/**
 * Deterministic leave-day calculator supporting full days and 0.50 half-day increments.
 * Does not invent default weekends; optional excludedDaysOfWeek is applied only when explicitly supplied.
 */
@Component
public class LeaveDayCalculator {

    private static final BigDecimal HALF = new BigDecimal("0.50");
    private static final BigDecimal ONE = new BigDecimal("1.00");

    public BigDecimal calculateDays(LocalDate startDate,
                                    LocalDate endDate,
                                    LeaveSession startSession,
                                    LeaveSession endSession,
                                    boolean allowHalfDay) {
        return calculateDays(startDate, endDate, startSession, endSession, allowHalfDay, Set.of());
    }

    public BigDecimal calculateDays(LocalDate startDate,
                                    LocalDate endDate,
                                    LeaveSession startSession,
                                    LeaveSession endSession,
                                    boolean allowHalfDay,
                                    Set<DayOfWeek> excludedDaysOfWeek) {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Start date and end date are required");
        }
        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("End date cannot be before start date");
        }
        LeaveSession s = startSession != null ? startSession : LeaveSession.FULL;
        LeaveSession e = endSession != null ? endSession : LeaveSession.FULL;

        if (!allowHalfDay && (s != LeaveSession.FULL || e != LeaveSession.FULL)) {
            throw new IllegalArgumentException("Half-day leave is not allowed for this leave type");
        }

        Set<DayOfWeek> excluded = excludedDaysOfWeek != null ? excludedDaysOfWeek : Set.of();

        if (startDate.equals(endDate)) {
            if (excluded.contains(startDate.getDayOfWeek())) {
                throw new IllegalArgumentException("Selected date falls on a non-working day");
            }
            if (s == LeaveSession.FULL && e == LeaveSession.FULL) {
                return ONE;
            }
            if (s == LeaveSession.FIRST_HALF && e == LeaveSession.FIRST_HALF) {
                return HALF;
            }
            if (s == LeaveSession.SECOND_HALF && e == LeaveSession.SECOND_HALF) {
                return HALF;
            }
            if (s == LeaveSession.FIRST_HALF && e == LeaveSession.SECOND_HALF) {
                return ONE;
            }
            throw new IllegalArgumentException("Invalid session combination for single-day leave: " + s + " to " + e);
        }

        // Multi-day validation
        if (s == LeaveSession.FIRST_HALF) {
            throw new IllegalArgumentException("Multi-day leave cannot start with FIRST_HALF; use FULL or SECOND_HALF");
        }
        if (e == LeaveSession.SECOND_HALF) {
            throw new IllegalArgumentException("Multi-day leave cannot end with SECOND_HALF; use FULL or FIRST_HALF");
        }

        BigDecimal total = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        LocalDate cursor = startDate;
        while (!cursor.isAfter(endDate)) {
            if (!excluded.contains(cursor.getDayOfWeek())) {
                if (cursor.equals(startDate) && s == LeaveSession.SECOND_HALF) {
                    total = total.add(HALF);
                } else if (cursor.equals(endDate) && e == LeaveSession.FIRST_HALF) {
                    total = total.add(HALF);
                } else {
                    total = total.add(ONE);
                }
            }
            cursor = cursor.plusDays(1);
        }

        if (total.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Leave application must cover at least 0.50 working days");
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }
}
