package com.virtualca.service.accounting;

import com.virtualca.model.accounting.DepreciationMethod;
import com.virtualca.service.accounting.DepreciationCalculationService.CalculatedPeriod;
import com.virtualca.service.accounting.DepreciationCalculationService.CalculationInput;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DepreciationCalculationServiceTest {

    private final DepreciationCalculationService service = new DepreciationCalculationService();

    @Test
    void slmFullUsefulLife_exhaustsToExactResidualValueWithFinalPeriodAdjustment() {
        // 100,000 - 10,000 = 90,000 / 12 = 7,500 per month (exact)
        // Test non-divisible basis: 100,000 - 0 = 100,000 / 3 = 33,333.3333... -> final period adjusts!
        CalculationInput input = new CalculationInput(
                new BigDecimal("100000.0000"),
                new BigDecimal("0.0000"),
                3,
                DepreciationMethod.SLM,
                null,
                LocalDate.of(2026, 4, 1),
                LocalDate.of(2026, 4, 1),
                LocalDate.of(2026, 12, 31),
                new BigDecimal("100000.0000"),
                BigDecimal.ZERO,
                1
        );

        List<CalculatedPeriod> periods = service.calculateSchedule(input);

        assertEquals(3, periods.size());
        assertEquals(new BigDecimal("33333.3333"), periods.get(0).depreciationAmount());
        assertEquals(new BigDecimal("33333.3333"), periods.get(1).depreciationAmount());
        assertEquals(new BigDecimal("33333.3334"), periods.get(2).depreciationAmount());
        assertEquals(new BigDecimal("0.0000"), periods.get(2).closingNbv());
        assertEquals(new BigDecimal("100000.0000"), periods.get(2).closingAccumulatedDepreciation());
        assertReconciles(periods, new BigDecimal("0.0000"));
    }

    @Test
    void slmPartialFirstAndFinalMonth_proratesByCalendarDaysAndReachesResidualFloor() {
        // Capitalized 2026-04-16 -> 15 days in Apr (30 days) = 0.5 month; 12 months useful life ends 2027-04-15 (15 days)
        CalculationInput input = new CalculationInput(
                new BigDecimal("125000.0000"),
                new BigDecimal("5000.0000"),
                12,
                DepreciationMethod.SLM,
                null,
                LocalDate.of(2026, 4, 16),
                LocalDate.of(2026, 4, 16),
                LocalDate.of(2028, 3, 31),
                new BigDecimal("125000.0000"),
                BigDecimal.ZERO,
                1
        );

        List<CalculatedPeriod> periods = service.calculateSchedule(input);

        assertEquals(13, periods.size());
        assertEquals(LocalDate.of(2026, 4, 16), periods.get(0).periodStartDate());
        assertEquals(LocalDate.of(2026, 4, 30), periods.get(0).periodEndDate());
        assertEquals(new BigDecimal("5000.0000"), periods.get(0).depreciationAmount());
        assertEquals(LocalDate.of(2027, 4, 1), periods.get(12).periodStartDate());
        assertEquals(LocalDate.of(2027, 4, 15), periods.get(12).periodEndDate());
        assertEquals(new BigDecimal("5000.0000"), periods.get(12).depreciationAmount());
        assertEquals(new BigDecimal("5000.0000"), periods.get(12).closingNbv());
        assertReconciles(periods, new BigDecimal("5000.0000"));
    }

    @Test
    void wdvLeapYearAndFebruary_uses366DaysInLeapYearAnd365InNonLeapYear() {
        // 2028 is a leap year (Feb has 29 days, year has 366 days)
        CalculationInput leapInput = new CalculationInput(
                new BigDecimal("100000.0000"),
                new BigDecimal("5000.0000"),
                36,
                DepreciationMethod.WDV,
                new BigDecimal("20.0000"),
                LocalDate.of(2028, 2, 1),
                LocalDate.of(2028, 2, 1),
                LocalDate.of(2028, 2, 29),
                new BigDecimal("100000.0000"),
                BigDecimal.ZERO,
                1
        );
        List<CalculatedPeriod> leapPeriods = service.calculateSchedule(leapInput);
        assertEquals(1, leapPeriods.size());
        // 100,000 * 0.20 * 29 / 366 = 1584.6995
        assertEquals(new BigDecimal("1584.6995"), leapPeriods.get(0).depreciationAmount());

        // 2026 is a non-leap year (Feb has 28 days, year has 365 days)
        CalculationInput nonLeapInput = new CalculationInput(
                new BigDecimal("100000.0000"),
                new BigDecimal("5000.0000"),
                36,
                DepreciationMethod.WDV,
                new BigDecimal("20.0000"),
                LocalDate.of(2026, 2, 1),
                LocalDate.of(2026, 2, 1),
                LocalDate.of(2026, 2, 28),
                new BigDecimal("100000.0000"),
                BigDecimal.ZERO,
                1
        );
        List<CalculatedPeriod> nonLeapPeriods = service.calculateSchedule(nonLeapInput);
        // 100,000 * 0.20 * 28 / 365 = 1534.2466
        assertEquals(new BigDecimal("1534.2466"), nonLeapPeriods.get(0).depreciationAmount());
    }

    @Test
    void wdvRespectsResidualValueFloor() {
        CalculationInput input = new CalculationInput(
                new BigDecimal("10000.0000"),
                new BigDecimal("9900.0000"),
                12,
                DepreciationMethod.WDV,
                new BigDecimal("50.0000"),
                LocalDate.of(2026, 4, 1),
                LocalDate.of(2026, 4, 1),
                LocalDate.of(2026, 12, 31),
                new BigDecimal("10000.0000"),
                BigDecimal.ZERO,
                1
        );
        List<CalculatedPeriod> periods = service.calculateSchedule(input);
        assertEquals(1, periods.size());
        assertEquals(new BigDecimal("100.0000"), periods.get(0).depreciationAmount());
        assertEquals(new BigDecimal("9900.0000"), periods.get(0).closingNbv());
    }

    @Test
    void prospectiveAssumptionChange_continuesFromPriorNbvAndAccumDepr() {
        // Prior 2 periods posted, opening NBV is 80,000, prior accum is 20,000, starting period 3
        CalculationInput prospective = new CalculationInput(
                new BigDecimal("100000.0000"),
                new BigDecimal("10000.0000"),
                12,
                DepreciationMethod.WDV,
                new BigDecimal("30.0000"),
                LocalDate.of(2026, 4, 1),
                LocalDate.of(2026, 6, 1),
                LocalDate.of(2026, 6, 30),
                new BigDecimal("80000.0000"),
                new BigDecimal("20000.0000"),
                3
        );
        List<CalculatedPeriod> periods = service.calculateSchedule(prospective);
        assertEquals(1, periods.size());
        assertEquals(3, periods.get(0).periodNumber());
        assertEquals(new BigDecimal("80000.0000"), periods.get(0).openingNbv());
        assertEquals(
                new BigDecimal("20000.0000").add(periods.get(0).depreciationAmount()),
                periods.get(0).closingAccumulatedDepreciation()
        );
    }

    @Test
    void invalidRatesAndDates_throwIllegalArgumentException() {
        // Zero WDV rate
        assertThrows(IllegalArgumentException.class, () -> service.calculateSchedule(new CalculationInput(
                new BigDecimal("10000"), BigDecimal.ZERO, 12, DepreciationMethod.WDV, BigDecimal.ZERO,
                LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 1), LocalDate.of(2026, 6, 30),
                new BigDecimal("10000"), BigDecimal.ZERO, 1
        )));
        // WDV rate > 100
        assertThrows(IllegalArgumentException.class, () -> service.calculateSchedule(new CalculationInput(
                new BigDecimal("10000"), BigDecimal.ZERO, 12, DepreciationMethod.WDV, new BigDecimal("105"),
                LocalDate.of(2026, 4, 1), LocalDate.of(2026, 4, 1), LocalDate.of(2026, 6, 30),
                new BigDecimal("10000"), BigDecimal.ZERO, 1
        )));
        // Schedule start before capitalization date
        assertThrows(IllegalArgumentException.class, () -> service.calculateSchedule(new CalculationInput(
                new BigDecimal("10000"), BigDecimal.ZERO, 12, DepreciationMethod.SLM, null,
                LocalDate.of(2026, 4, 10), LocalDate.of(2026, 4, 1), LocalDate.of(2026, 6, 30),
                new BigDecimal("10000"), BigDecimal.ZERO, 1
        )));
        // End date before start date
        assertThrows(IllegalArgumentException.class, () -> service.calculateSchedule(new CalculationInput(
                new BigDecimal("10000"), BigDecimal.ZERO, 12, DepreciationMethod.SLM, null,
                LocalDate.of(2026, 4, 1), LocalDate.of(2026, 5, 1), LocalDate.of(2026, 4, 30),
                new BigDecimal("10000"), BigDecimal.ZERO, 1
        )));
    }

    private void assertReconciles(List<CalculatedPeriod> periods, BigDecimal residualFloor) {
        for (int i = 0; i < periods.size(); i++) {
            CalculatedPeriod p = periods.get(i);
            assertTrue(p.depreciationAmount().compareTo(BigDecimal.ZERO) >= 0);
            assertTrue(p.closingNbv().compareTo(residualFloor) >= 0);
            assertEquals(p.openingNbv().subtract(p.depreciationAmount()), p.closingNbv());
            if (i > 0) {
                assertEquals(periods.get(i - 1).closingNbv(), p.openingNbv());
                assertEquals(
                        periods.get(i - 1).closingAccumulatedDepreciation().add(p.depreciationAmount()),
                        p.closingAccumulatedDepreciation()
                );
            }
        }
    }
}
