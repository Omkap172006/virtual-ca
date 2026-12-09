package com.virtualca.service.accounting;

import com.virtualca.model.accounting.DepreciationMethod;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure accounting depreciation calculation engine supporting SLM and WDV.
 * <p>
 * Rules:
 * - Capitalization date is inclusive (day 1 of depreciation eligibility).
 * - Periods are canonical calendar-month slices bounded by capitalization date, useful-life end date, and requested end date.
 * - Intermediate calculations use scale 10 (HALF_UP); stored amounts use scale 4 (NUMERIC(19,4)).
 * - Supported WDV annual rate range: (0, 100].
 * - Depreciation is general accounting depreciation (not statutory Companies Act Schedule II or IT Act Section 32).
 */
@Service
public class DepreciationCalculationService {

    public static final int INTERMEDIATE_SCALE = 10;
    public static final int STORAGE_SCALE = 4;
    public static final BigDecimal MAX_WDV_RATE = new BigDecimal("100.0000");

    public record CalculationInput(
            BigDecimal cost,
            BigDecimal residualValue,
            int usefulLifeMonths,
            DepreciationMethod method,
            BigDecimal wdvAnnualRate,
            LocalDate capitalizationDate,
            LocalDate scheduleStartDate,
            LocalDate scheduleEndDate,
            BigDecimal openingNbv,
            BigDecimal priorAccumulatedDepreciation,
            int startingPeriodNumber
    ) {}

    public record CalculatedPeriod(
            int periodNumber,
            int periodYear,
            int periodMonth,
            LocalDate periodStartDate,
            LocalDate periodEndDate,
            BigDecimal openingNbv,
            BigDecimal depreciationAmount,
            BigDecimal closingAccumulatedDepreciation,
            BigDecimal closingNbv,
            DepreciationMethod calculationMethod
    ) {}

    public List<CalculatedPeriod> calculateSchedule(CalculationInput input) {
        validateInput(input);

        BigDecimal cost = input.cost().setScale(STORAGE_SCALE, RoundingMode.HALF_UP);
        BigDecimal residual = input.residualValue().setScale(STORAGE_SCALE, RoundingMode.HALF_UP);
        LocalDate usefulLifeEndDate = input.capitalizationDate().plusMonths(input.usefulLifeMonths()).minusDays(1);

        LocalDate effectiveEnd = input.scheduleEndDate().isBefore(usefulLifeEndDate)
                ? input.scheduleEndDate()
                : usefulLifeEndDate;

        if (effectiveEnd.isBefore(input.scheduleStartDate())) {
            return List.of();
        }

        BigDecimal depreciableBasis = cost.subtract(residual);
        BigDecimal monthlySlmFull = input.method() == DepreciationMethod.SLM
                ? depreciableBasis.divide(BigDecimal.valueOf(input.usefulLifeMonths()), INTERMEDIATE_SCALE, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        BigDecimal wdvRateFraction = input.method() == DepreciationMethod.WDV
                ? input.wdvAnnualRate().divide(BigDecimal.valueOf(100), INTERMEDIATE_SCALE, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        List<CalculatedPeriod> periods = new ArrayList<>();
        BigDecimal currentNbv = input.openingNbv().setScale(STORAGE_SCALE, RoundingMode.HALF_UP);
        BigDecimal currentAccum = input.priorAccumulatedDepreciation().setScale(STORAGE_SCALE, RoundingMode.HALF_UP);
        int periodNumber = input.startingPeriodNumber();

        LocalDate cursor = input.scheduleStartDate();
        while (!cursor.isAfter(effectiveEnd)) {
            YearMonth ym = YearMonth.from(cursor);
            LocalDate monthEnd = ym.atEndOfMonth();
            LocalDate periodEnd = effectiveEnd.isBefore(monthEnd) ? effectiveEnd : monthEnd;

            BigDecimal remainingDepreciable = currentNbv.subtract(residual);
            if (remainingDepreciable.compareTo(BigDecimal.ZERO) <= 0) {
                break;
            }

            long eligibleDays = ChronoUnit.DAYS.between(cursor, periodEnd) + 1;
            int daysInMonth = ym.lengthOfMonth();

            BigDecimal rawDepr;
            if (input.method() == DepreciationMethod.SLM) {
                if (eligibleDays == daysInMonth) {
                    rawDepr = monthlySlmFull;
                } else {
                    rawDepr = monthlySlmFull
                            .multiply(BigDecimal.valueOf(eligibleDays))
                            .divide(BigDecimal.valueOf(daysInMonth), INTERMEDIATE_SCALE, RoundingMode.HALF_UP);
                }
            } else {
                int daysInYear = cursor.isLeapYear() ? 366 : 365;
                rawDepr = currentNbv
                        .multiply(wdvRateFraction)
                        .multiply(BigDecimal.valueOf(eligibleDays))
                        .divide(BigDecimal.valueOf(daysInYear), INTERMEDIATE_SCALE, RoundingMode.HALF_UP);
            }

            BigDecimal periodDepr = rawDepr.setScale(STORAGE_SCALE, RoundingMode.HALF_UP);

            // Final-period adjustment for SLM when useful life is exhausted
            if (input.method() == DepreciationMethod.SLM && periodEnd.equals(usefulLifeEndDate)) {
                periodDepr = remainingDepreciable;
            }

            if (periodDepr.compareTo(remainingDepreciable) > 0) {
                periodDepr = remainingDepreciable;
            }
            if (periodDepr.compareTo(BigDecimal.ZERO) < 0) {
                periodDepr = BigDecimal.ZERO.setScale(STORAGE_SCALE, RoundingMode.UNNECESSARY);
            }

            BigDecimal closingNbv = currentNbv.subtract(periodDepr).setScale(STORAGE_SCALE, RoundingMode.HALF_UP);
            BigDecimal closingAccum = currentAccum.add(periodDepr).setScale(STORAGE_SCALE, RoundingMode.HALF_UP);

            periods.add(new CalculatedPeriod(
                    periodNumber++,
                    ym.getYear(),
                    ym.getMonthValue(),
                    cursor,
                    periodEnd,
                    currentNbv,
                    periodDepr,
                    closingAccum,
                    closingNbv,
                    input.method()
            ));

            currentNbv = closingNbv;
            currentAccum = closingAccum;
            cursor = periodEnd.plusDays(1);
        }

        return periods;
    }

    private void validateInput(CalculationInput input) {
        if (input == null) {
            throw new IllegalArgumentException("Calculation input is required");
        }
        if (input.cost() == null || input.cost().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Asset cost must be positive");
        }
        if (input.residualValue() == null
                || input.residualValue().compareTo(BigDecimal.ZERO) < 0
                || input.residualValue().compareTo(input.cost()) > 0) {
            throw new IllegalArgumentException("Residual value must be between 0 and original cost");
        }
        if (input.usefulLifeMonths() <= 0) {
            throw new IllegalArgumentException("Useful life in months must be positive");
        }
        if (input.method() == null) {
            throw new IllegalArgumentException("Depreciation method is required");
        }
        if (input.method() == DepreciationMethod.WDV) {
            if (input.wdvAnnualRate() == null
                    || input.wdvAnnualRate().compareTo(BigDecimal.ZERO) <= 0
                    || input.wdvAnnualRate().compareTo(MAX_WDV_RATE) > 0) {
                throw new IllegalArgumentException("WDV annual rate must be greater than 0 and at most 100%");
            }
        }
        if (input.capitalizationDate() == null) {
            throw new IllegalArgumentException("Capitalization date is required");
        }
        if (input.scheduleStartDate() == null || input.scheduleEndDate() == null) {
            throw new IllegalArgumentException("Schedule start and end dates are required");
        }
        if (input.scheduleStartDate().isBefore(input.capitalizationDate())) {
            throw new IllegalArgumentException("Schedule start date cannot precede capitalization date");
        }
        if (input.scheduleEndDate().isBefore(input.scheduleStartDate())) {
            throw new IllegalArgumentException("Schedule end date cannot precede schedule start date");
        }
        if (input.openingNbv() == null || input.openingNbv().compareTo(input.residualValue()) < 0) {
            throw new IllegalArgumentException("Opening NBV cannot be less than residual value");
        }
        if (input.priorAccumulatedDepreciation() == null || input.priorAccumulatedDepreciation().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Prior accumulated depreciation cannot be negative");
        }
        if (input.startingPeriodNumber() <= 0) {
            throw new IllegalArgumentException("Starting period number must be positive");
        }
    }
}
