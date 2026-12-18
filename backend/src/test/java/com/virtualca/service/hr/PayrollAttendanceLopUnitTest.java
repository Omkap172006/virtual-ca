package com.virtualca.service.hr;

import com.virtualca.model.hr.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

public class PayrollAttendanceLopUnitTest {

    private final PayrollAttendanceLopCalculator calc = new PayrollAttendanceLopCalculator();

    private PayrollAttendancePolicy enabledPolicy() {
        PayrollAttendancePolicy p = new PayrollAttendancePolicy();
        p.setEnabled(true);
        p.setDeductUnpaidLeave(true);
        p.setDeductAbsent(true);
        p.setHalfDayLopFactor(new BigDecimal("0.50"));
        p.setMissingAttendanceTreatment("IGNORE");
        return p;
    }

    private AttendanceRecord rec(LocalDate date, AttendanceStatus status) {
        AttendanceRecord r = new AttendanceRecord();
        r.setAttendanceDate(date);
        r.setStatus(status);
        return r;
    }

    @Test
    void disabledPolicyPreservesExistingPayrollWithZeroLop() {
        PayrollAttendancePolicy p = enabledPolicy();
        p.setEnabled(false);

        PayrollAttendanceLopCalculator.LopCalculation res = calc.calculate(
                LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 3), 31, new BigDecimal("31000.00"),
                p, List.of(rec(LocalDate.of(2026, 7, 1), AttendanceStatus.ABSENT)), List.of(), Map.of());

        assertEquals(new BigDecimal("0.00"), res.lopDays());
        assertEquals(new BigDecimal("0.00"), res.lopAmount());
        assertEquals(new BigDecimal("31000.00"), res.grossAfterLop());
    }

    @Test
    void preventsDoubleCountingUnpaidLeaveAndAbsentAndExcludesPaidHolidayWeeklyOff() {
        UUID unpaidTypeId = UUID.randomUUID();
        UUID paidTypeId = UUID.randomUUID();
        LeaveType unpaid = new LeaveType(); unpaid.setId(unpaidTypeId); unpaid.setPaid(false);
        LeaveType paid = new LeaveType(); paid.setId(paidTypeId); paid.setPaid(true);

        LeaveApplication uApp = new LeaveApplication();
        uApp.setLeaveTypeId(unpaidTypeId);
        uApp.setStartDate(LocalDate.of(2026, 7, 1));
        uApp.setEndDate(LocalDate.of(2026, 7, 1));
        uApp.setStartSession(LeaveSession.FULL);
        uApp.setEndSession(LeaveSession.FULL);
        uApp.setStatus(LeaveApplicationStatus.APPROVED);

        LeaveApplication pApp = new LeaveApplication();
        pApp.setLeaveTypeId(paidTypeId);
        pApp.setStartDate(LocalDate.of(2026, 7, 2));
        pApp.setEndDate(LocalDate.of(2026, 7, 2));
        pApp.setStartSession(LeaveSession.FIRST_HALF);
        pApp.setEndSession(LeaveSession.FIRST_HALF);
        pApp.setStatus(LeaveApplicationStatus.APPROVED);

        // Date 7/1 has BOTH unpaid leave and ABSENT -> must count as 1.00, NOT 2.00
        List<AttendanceRecord> recs = List.of(
                rec(LocalDate.of(2026, 7, 1), AttendanceStatus.ABSENT),
                rec(LocalDate.of(2026, 7, 3), AttendanceStatus.HALF_DAY),
                rec(LocalDate.of(2026, 7, 4), AttendanceStatus.HOLIDAY),
                rec(LocalDate.of(2026, 7, 5), AttendanceStatus.WEEKLY_OFF)
        );

        PayrollAttendanceLopCalculator.LopCalculation res = calc.calculate(
                LocalDate.of(2026, 7, 1), LocalDate.of(2026, 7, 6), 31, new BigDecimal("30000.00"),
                enabledPolicy(), recs, List.of(uApp, pApp),
                Map.of(unpaidTypeId, unpaid, paidTypeId, paid));

        assertEquals(new BigDecimal("1.00"), res.unpaidLeaveDays());
        assertEquals(new BigDecimal("0.00"), res.absentDays());
        assertEquals(new BigDecimal("0.50"), res.paidLeaveDays());
        assertEquals(new BigDecimal("1.00"), res.halfDays());
        assertEquals(new BigDecimal("1.00"), res.holidayDays());
        assertEquals(new BigDecimal("1.00"), res.weeklyOffDays());
        assertEquals(new BigDecimal("1.00"), res.missingDays());
        assertEquals(new BigDecimal("1.50"), res.lopDays());
        // 30000 * 1.50 / 31 = 1451.6129... -> 1451.61 HALF_UP
        assertEquals(new BigDecimal("1451.61"), res.lopAmount());
        assertEquals(new BigDecimal("28548.39"), res.grossAfterLop());
    }

    @Test
    void treatMissingAsAbsentCountsMissingDaysAndWarns() {
        PayrollAttendancePolicy p = enabledPolicy();
        p.setMissingAttendanceTreatment("TREAT_AS_ABSENT");

        PayrollAttendanceLopCalculator.LopCalculation res = calc.calculate(
                LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 3), 30, new BigDecimal("30000.00"),
                p, List.of(rec(LocalDate.of(2026, 4, 1), AttendanceStatus.PRESENT)), List.of(), Map.of());

        assertEquals(new BigDecimal("2.00"), res.missingDays());
        assertEquals(new BigDecimal("2.00"), res.lopDays());
        assertEquals(new BigDecimal("2000.00"), res.lopAmount());
        assertFalse(res.warnings().isEmpty());
    }
}
