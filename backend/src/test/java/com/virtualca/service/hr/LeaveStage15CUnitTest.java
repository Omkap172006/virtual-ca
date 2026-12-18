package com.virtualca.service.hr;

import com.virtualca.model.hr.LeaveSession;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class LeaveStage15CUnitTest {

    private final LeaveDayCalculator calculator = new LeaveDayCalculator();

    @Test
    void holidayExclusion_worksAcrossMonthsAndRejectsZeroDayApplications() {
        // Range: May 29 (Fri) to June 2 (Tue) = 5 calendar days
        // With June 1 holiday and Sat/Sun excluded -> 2 working days (May 29, June 2)
        LocalDate start = LocalDate.of(2026, 5, 29);
        LocalDate end = LocalDate.of(2026, 6, 2);
        Set<DayOfWeek> weekends = Set.of(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY);
        Set<LocalDate> holidays = Set.of(LocalDate.of(2026, 6, 1));

        assertEquals(new BigDecimal("2.00"),
                calculator.calculateDays(start, end, LeaveSession.FULL, LeaveSession.FULL, true, weekends, holidays));

        // Without weekends excluded, only the configured holiday is excluded -> 4 days
        assertEquals(new BigDecimal("4.00"),
                calculator.calculateDays(start, end, LeaveSession.FULL, LeaveSession.FULL, true, Set.of(), holidays));

        // Single day on a holiday is rejected
        assertThrows(IllegalArgumentException.class, () ->
                calculator.calculateDays(LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 1),
                        LeaveSession.FULL, LeaveSession.FULL, true, Set.of(), holidays));

        // Date range entirely covered by holidays/weekends is rejected (0 working days)
        assertThrows(IllegalArgumentException.class, () ->
                calculator.calculateDays(LocalDate.of(2026, 5, 30), LocalDate.of(2026, 6, 1),
                        LeaveSession.FULL, LeaveSession.FULL, true, weekends, holidays));
    }

    @Test
    void leaveExportService_sanitizesFormulas() {
        LeaveExportService svc = new LeaveExportService(null, null);
        assertEquals("'=cmd()", svc.sanitizeFormula("=cmd()"));
        assertEquals("'+1", svc.sanitizeFormula("+1"));
        assertEquals("'-1", svc.sanitizeFormula("-1"));
        assertEquals("'@test", svc.sanitizeFormula("@test"));
    }
}
