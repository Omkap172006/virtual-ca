package com.virtualca.service.hr;

import com.virtualca.model.hr.*;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

/**
 * Deterministic BigDecimal Loss-of-Pay (LOP) calculator over an employee's eligible
 * payroll window. Uses the same calendar-day proration convention as PayrollCalculationEngine
 * (scale 2, RoundingMode.HALF_UP).
 */
@Component
public class PayrollAttendanceLopCalculator {

    private static final BigDecimal ONE = new BigDecimal("1.00");
    private static final BigDecimal HALF = new BigDecimal("0.50");
    private static final BigDecimal ZERO = new BigDecimal("0.00");

    public record LopCalculation(
            LocalDate rangeStart,
            LocalDate rangeEnd,
            int totalPeriodDays,
            int eligibleDays,
            BigDecimal presentDays,
            BigDecimal absentDays,
            BigDecimal paidLeaveDays,
            BigDecimal unpaidLeaveDays,
            BigDecimal halfDays,
            BigDecimal holidayDays,
            BigDecimal weeklyOffDays,
            BigDecimal missingDays,
            BigDecimal lopDays,
            BigDecimal grossBeforeLop,
            BigDecimal lopAmount,
            BigDecimal grossAfterLop,
            List<String> warnings
    ) {}

    public LopCalculation calculate(LocalDate rangeStart,
                                    LocalDate rangeEnd,
                                    int totalPeriodDays,
                                    BigDecimal grossBeforeLop,
                                    PayrollAttendancePolicy policy,
                                    List<AttendanceRecord> attendanceRecords,
                                    List<LeaveApplication> approvedLeaves,
                                    Map<UUID, LeaveType> leaveTypeMap) {
        BigDecimal gross = (grossBeforeLop != null ? grossBeforeLop : ZERO).setScale(2, RoundingMode.HALF_UP);
        Map<LocalDate, AttendanceRecord> attByDate = new HashMap<>();
        if (attendanceRecords != null) {
            for (AttendanceRecord r : attendanceRecords) {
                attByDate.put(r.getAttendanceDate(), r);
            }
        }

        // Map approved leave duration per date (handles partial-day leaves as 0.50)
        Map<LocalDate, BigDecimal> unpaidLeaveByDate = new HashMap<>();
        Map<LocalDate, BigDecimal> paidLeaveByDate = new HashMap<>();
        if (approvedLeaves != null) {
            for (LeaveApplication app : approvedLeaves) {
                if (app.getStatus() != LeaveApplicationStatus.APPROVED) continue;
                LeaveType lt = leaveTypeMap != null ? leaveTypeMap.get(app.getLeaveTypeId()) : null;
                boolean isPaid = lt != null && lt.isPaid();
                LocalDate d = app.getStartDate().isBefore(rangeStart) ? rangeStart : app.getStartDate();
                LocalDate last = app.getEndDate().isAfter(rangeEnd) ? rangeEnd : app.getEndDate();
                while (!d.isAfter(last)) {
                    boolean partial = (d.equals(app.getStartDate()) && app.getStartSession() != LeaveSession.FULL)
                            || (d.equals(app.getEndDate()) && app.getEndSession() != LeaveSession.FULL);
                    BigDecimal dur = partial ? HALF : ONE;
                    if (isPaid) {
                        paidLeaveByDate.merge(d, dur, (a, b) -> a.add(b).min(ONE));
                    } else {
                        unpaidLeaveByDate.merge(d, dur, (a, b) -> a.add(b).min(ONE));
                    }
                    d = d.plusDays(1);
                }
            }
        }

        BigDecimal present = ZERO;
        BigDecimal absent = ZERO;
        BigDecimal paidLeave = ZERO;
        BigDecimal unpaidLeave = ZERO;
        BigDecimal halfDay = ZERO;
        BigDecimal holiday = ZERO;
        BigDecimal weeklyOff = ZERO;
        BigDecimal missing = ZERO;
        BigDecimal lopDays = ZERO;
        int eligibleDays = 0;
        List<String> warnings = new ArrayList<>();

        LocalDate cursor = rangeStart;
        while (!cursor.isAfter(rangeEnd)) {
            eligibleDays++;
            AttendanceRecord att = attByDate.get(cursor);
            BigDecimal uLeave = unpaidLeaveByDate.getOrDefault(cursor, ZERO);
            BigDecimal pLeave = paidLeaveByDate.getOrDefault(cursor, ZERO);

            // Approved unpaid leave takes precedence to prevent double-counting with ABSENT
            if (uLeave.compareTo(ZERO) > 0) {
                unpaidLeave = unpaidLeave.add(uLeave);
                if (policy.isEnabled() && policy.isDeductUnpaidLeave()) {
                    lopDays = lopDays.add(uLeave);
                }
                if (uLeave.compareTo(ONE) < 0) {
                    warnings.add("Partial-day unpaid leave on " + cursor + " (" + uLeave + " day)");
                }
            } else if (pLeave.compareTo(ZERO) > 0) {
                paidLeave = paidLeave.add(pLeave);
                if (pLeave.compareTo(ONE) < 0) {
                    warnings.add("Partial-day paid leave on " + cursor + " (" + pLeave + " day)");
                }
            } else if (att != null) {
                switch (att.getStatus()) {
                    case PRESENT -> present = present.add(ONE);
                    case ABSENT -> {
                        absent = absent.add(ONE);
                        if (policy.isEnabled() && policy.isDeductAbsent()) {
                            lopDays = lopDays.add(ONE);
                        }
                    }
                    case HALF_DAY -> {
                        halfDay = halfDay.add(ONE);
                        if (policy.isEnabled()) {
                            lopDays = lopDays.add(policy.getHalfDayLopFactor());
                        }
                    }
                    case PAID_LEAVE -> paidLeave = paidLeave.add(ONE);
                    case UNPAID_LEAVE -> {
                        unpaidLeave = unpaidLeave.add(ONE);
                        if (policy.isEnabled() && policy.isDeductUnpaidLeave()) {
                            lopDays = lopDays.add(ONE);
                        }
                    }
                    case HOLIDAY -> holiday = holiday.add(ONE);
                    case WEEKLY_OFF -> weeklyOff = weeklyOff.add(ONE);
                }
            } else {
                missing = missing.add(ONE);
                if (policy.isEnabled() && "TREAT_AS_ABSENT".equals(policy.getMissingAttendanceTreatment())) {
                    lopDays = lopDays.add(ONE);
                }
            }
            cursor = cursor.plusDays(1);
        }

        if (missing.compareTo(ZERO) > 0 && ("WARN_ONLY".equals(policy.getMissingAttendanceTreatment())
                || "TREAT_AS_ABSENT".equals(policy.getMissingAttendanceTreatment()))) {
            warnings.add("Missing attendance records for " + missing + " day(s)");
        }

        // Cap LOP days at eligible days
        BigDecimal maxDays = BigDecimal.valueOf(eligibleDays).setScale(2, RoundingMode.HALF_UP);
        if (lopDays.compareTo(maxDays) > 0) {
            lopDays = maxDays;
        }
        lopDays = lopDays.setScale(2, RoundingMode.HALF_UP);

        BigDecimal lopAmount = ZERO;
        if (policy.isEnabled() && lopDays.compareTo(ZERO) > 0 && totalPeriodDays > 0) {
            lopAmount = gross.multiply(lopDays, MathContext.DECIMAL128)
                    .divide(BigDecimal.valueOf(totalPeriodDays), 2, RoundingMode.HALF_UP);
            if (lopAmount.compareTo(gross) > 0) {
                lopAmount = gross;
            }
        }
        BigDecimal grossAfterLop = gross.subtract(lopAmount).max(ZERO).setScale(2, RoundingMode.HALF_UP);

        return new LopCalculation(
                rangeStart, rangeEnd, totalPeriodDays, eligibleDays,
                present.setScale(2, RoundingMode.HALF_UP),
                absent.setScale(2, RoundingMode.HALF_UP),
                paidLeave.setScale(2, RoundingMode.HALF_UP),
                unpaidLeave.setScale(2, RoundingMode.HALF_UP),
                halfDay.setScale(2, RoundingMode.HALF_UP),
                holiday.setScale(2, RoundingMode.HALF_UP),
                weeklyOff.setScale(2, RoundingMode.HALF_UP),
                missing.setScale(2, RoundingMode.HALF_UP),
                lopDays, gross, lopAmount, grossAfterLop, warnings
        );
    }
}
