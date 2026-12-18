package com.virtualca.service.hr;

import com.virtualca.dto.hr.WorkShiftRequest;
import com.virtualca.model.hr.AttendanceStatus;
import com.virtualca.model.hr.WorkShift;
import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class AttendanceStage15DUnitTest {

    private final AttendanceCalculator calculator = new AttendanceCalculator();

    private WorkShift dayShift() {
        WorkShift s = new WorkShift();
        s.setCode("DAY");
        s.setName("General Day Shift");
        s.setStartTime(LocalTime.of(9, 30));
        s.setEndTime(LocalTime.of(18, 30));
        s.setOvernight(false);
        s.setTimezone("Asia/Kolkata");
        s.setGracePeriodMinutes(15);
        s.setEarlyDepartureThresholdMinutes(10);
        s.setFullDayMinMinutes(480);
        s.setHalfDayMinMinutes(240);
        return s;
    }

    private WorkShift nightShift() {
        WorkShift s = new WorkShift();
        s.setCode("NIGHT");
        s.setName("Night Shift");
        s.setStartTime(LocalTime.of(22, 0));
        s.setEndTime(LocalTime.of(6, 0));
        s.setOvernight(true);
        s.setTimezone("Asia/Kolkata");
        s.setGracePeriodMinutes(10);
        s.setEarlyDepartureThresholdMinutes(10);
        s.setFullDayMinMinutes(450);
        s.setHalfDayMinMinutes(240);
        return s;
    }

    @Test
    void regularShiftWithinGracePeriodHasZeroLateAndPresent() {
        LocalDate d = LocalDate.of(2026, 6, 10);
        OffsetDateTime in = OffsetDateTime.of(2026, 6, 10, 9, 42, 0, 0, ZoneOffset.of("+05:30"));
        OffsetDateTime out = OffsetDateTime.of(2026, 6, 10, 18, 30, 0, 0, ZoneOffset.of("+05:30"));

        AttendanceCalculator.CalculationResult r = calculator.calculate(d, in, out, dayShift(), null);
        assertEquals(528, r.workedMinutes());
        assertEquals(0, r.lateMinutes());
        assertEquals(0, r.earlyDepartureMinutes());
        assertEquals(AttendanceStatus.PRESENT, r.suggestedStatus());
    }

    @Test
    void regularShiftLateAndEarlyDepartureCalculated() {
        LocalDate d = LocalDate.of(2026, 6, 10);
        OffsetDateTime in = OffsetDateTime.of(2026, 6, 10, 10, 0, 0, 0, ZoneOffset.of("+05:30"));
        OffsetDateTime out = OffsetDateTime.of(2026, 6, 10, 16, 0, 0, 0, ZoneOffset.of("+05:30"));

        AttendanceCalculator.CalculationResult r = calculator.calculate(d, in, out, dayShift(), null);
        assertEquals(360, r.workedMinutes());
        assertEquals(30, r.lateMinutes());
        assertEquals(150, r.earlyDepartureMinutes());
        assertEquals(AttendanceStatus.HALF_DAY, r.suggestedStatus());
    }

    @Test
    void overnightShiftCrossingMidnightCalculatesCorrectly() {
        LocalDate d = LocalDate.of(2026, 6, 10);
        OffsetDateTime in = OffsetDateTime.of(2026, 6, 10, 22, 5, 0, 0, ZoneOffset.of("+05:30"));
        OffsetDateTime out = OffsetDateTime.of(2026, 6, 11, 6, 10, 0, 0, ZoneOffset.of("+05:30"));

        AttendanceCalculator.CalculationResult r = calculator.calculate(d, in, out, nightShift(), null);
        assertEquals(485, r.workedMinutes());
        assertEquals(0, r.lateMinutes());
        assertEquals(0, r.earlyDepartureMinutes());
        assertEquals(AttendanceStatus.PRESENT, r.suggestedStatus());
    }

    @Test
    void missingCheckInOrCheckOutHandledSafely() {
        LocalDate d = LocalDate.of(2026, 6, 10);
        AttendanceCalculator.CalculationResult bothMissing = calculator.calculate(d, null, null, dayShift(), null);
        assertEquals(0, bothMissing.workedMinutes());
        assertEquals(AttendanceStatus.ABSENT, bothMissing.suggestedStatus());

        OffsetDateTime in = OffsetDateTime.of(2026, 6, 10, 10, 0, 0, 0, ZoneOffset.of("+05:30"));
        AttendanceCalculator.CalculationResult outMissing = calculator.calculate(d, in, null, dayShift(), null);
        assertEquals(0, outMissing.workedMinutes());
        assertEquals(30, outMissing.lateMinutes());
        assertEquals(AttendanceStatus.ABSENT, outMissing.suggestedStatus());
    }

    @Test
    void checkoutBeforeCheckInRejected() {
        LocalDate d = LocalDate.of(2026, 6, 10);
        OffsetDateTime in = OffsetDateTime.of(2026, 6, 10, 10, 0, 0, 0, ZoneOffset.of("+05:30"));
        OffsetDateTime out = OffsetDateTime.of(2026, 6, 10, 9, 0, 0, 0, ZoneOffset.of("+05:30"));
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(d, in, out, dayShift(), null));
    }

    @Test
    void missingTimezoneWithoutShiftRejected() {
        LocalDate d = LocalDate.of(2026, 6, 10);
        OffsetDateTime in = OffsetDateTime.of(2026, 6, 10, 10, 0, 0, 0, ZoneOffset.UTC);
        OffsetDateTime out = OffsetDateTime.of(2026, 6, 10, 18, 0, 0, 0, ZoneOffset.UTC);
        assertThrows(IllegalArgumentException.class, () -> calculator.calculate(d, in, out, null, null));
    }

    @Test
    void shiftValidationRejectsInvalidDefinitions() {
        WorkShiftRequest req = new WorkShiftRequest();
        req.setCode("BAD");
        req.setName("Bad Shift");
        req.setStartTime(LocalTime.of(18, 0));
        req.setEndTime(LocalTime.of(9, 0));
        req.setOvernight(false);
        req.setTimezone("Asia/Kolkata");
        req.setFullDayMinMinutes(480);
        req.setHalfDayMinMinutes(240);
        assertThrows(IllegalArgumentException.class, () -> WorkShiftService.validateShiftDefinition(req));

        req.setOvernight(true);
        req.setTimezone("Invalid/Zone");
        assertThrows(IllegalArgumentException.class, () -> WorkShiftService.validateShiftDefinition(req));

        req.setTimezone("Asia/Kolkata");
        req.setHalfDayMinMinutes(500);
        assertThrows(IllegalArgumentException.class, () -> WorkShiftService.validateShiftDefinition(req));

        req.setHalfDayMinMinutes(240);
        req.setWeeklyOffDays(List.of(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY));
        assertDoesNotThrow(() -> WorkShiftService.validateShiftDefinition(req));
        assertEquals("FRIDAY,SATURDAY", WorkShiftService.formatWeeklyOffDays(req.getWeeklyOffDays()));
    }
}
