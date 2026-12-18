package com.virtualca.service.hr;

import com.virtualca.model.hr.LeaveSession;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;

/**
 * Deterministic leave-day calculator supporting full days, 0.50 half-day increments,
 * explicit excluded days of week, and configured holiday exclusions.
 * Sandwich rules remain disabled by default; no default weekends are invented.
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
        return calculateDays(startDate, endDate, startSession, endSession, allowHalfDay, Set.of(), Set.of());
    }

    public BigDecimal calculateDays(LocalDate startDate,
                                    LocalDate endDate,
                                    LeaveSession startSession,
                                    LeaveSession endSession,
                                    boolean allowHalfDay,
                                    Set<DayOfWeek> excludedDaysOfWeek) {
        return calculateDays(startDate, endDate, startSession, endSession, allowHalfDay, excludedDaysOfWeek, Set.of());
    }

    public BigDecimal calculateDays(LocalDate startDate,
                                    LocalDate endDate,
                                    LeaveSession startSession,
                                    LeaveSession endSession,
                                    boolean allowHalfDay,
                                    Set<DayOfWeek> excludedDaysOfWeek,
                                    Set<LocalDate> excludedHolidays) {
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
        Set<LocalDate> holidays = excludedHolidays != null ? excludedHolidays : Set.of();

        if (startDate.equals(endDate)) {
            if (excluded.contains(startDate.getDayOfWeek()) || holidays.contains(startDate)) {
                throw new IllegalArgumentException("Selected date falls on a holiday or non-working day");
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

        if (s == LeaveSession.FIRST_HALF) {
            throw new IllegalArgumentException("Multi-day leave cannot start with FIRST_HALF; use FULL or SECOND_HALF");
        }
        if (e == LeaveSession.SECOND_HALF) {
            throw new IllegalArgumentException("Multi-day leave cannot end with SECOND_HALF; use FULL or FIRST_HALF");
        }

        BigDecimal total = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        LocalDate cursor = startDate;
        while (!cursor.isAfter(endDate)) {
            if (!excluded.contains(cursor.getDayOfWeek()) && !holidays.contains(cursor)) {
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
