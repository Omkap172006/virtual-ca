package com.virtualca.service.accounting;

import com.virtualca.dto.accounting.VarianceMetric;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Reusable exact-decimal variance calculator for comparative financial statements.
 * Never returns Infinity or NaN. Distinguishes numerical direction from financial favorability.
 */
public final class VarianceCalculator {

    private static final int AMOUNT_SCALE = 4;
    private static final int PCT_SCALE = 2;
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    public enum Preference {
        HIGHER_IS_BETTER, // Income, revenue, gross/net profit, assets, cash inflows
        LOWER_IS_BETTER,  // Expenses, COGS
        NEUTRAL           // Liabilities, equity, trial balance debits/credits
    }

    private VarianceCalculator() {}

    public static VarianceMetric compute(BigDecimal currentRaw, BigDecimal comparisonRaw, Preference preference) {
        BigDecimal current = (currentRaw != null ? currentRaw : BigDecimal.ZERO).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        BigDecimal comparison = (comparisonRaw != null ? comparisonRaw : BigDecimal.ZERO).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);
        BigDecimal variance = current.subtract(comparison).setScale(AMOUNT_SCALE, RoundingMode.HALF_UP);

        VarianceMetric.Direction direction;
        int cmp = variance.compareTo(BigDecimal.ZERO);
        if (cmp > 0) direction = VarianceMetric.Direction.POSITIVE;
        else if (cmp < 0) direction = VarianceMetric.Direction.NEGATIVE;
        else direction = VarianceMetric.Direction.ZERO;

        VarianceMetric.Favorability favorability;
        if (cmp == 0 || preference == Preference.NEUTRAL) {
            favorability = VarianceMetric.Favorability.NEUTRAL;
        } else if (preference == Preference.HIGHER_IS_BETTER) {
            favorability = cmp > 0 ? VarianceMetric.Favorability.FAVORABLE : VarianceMetric.Favorability.UNFAVORABLE;
        } else {
            favorability = cmp < 0 ? VarianceMetric.Favorability.FAVORABLE : VarianceMetric.Favorability.UNFAVORABLE;
        }

        BigDecimal pct = null;
        boolean pctNotApplicable = false;
        if (comparison.compareTo(BigDecimal.ZERO) == 0) {
            if (current.compareTo(BigDecimal.ZERO) == 0) {
                pct = BigDecimal.ZERO.setScale(PCT_SCALE, RoundingMode.HALF_UP);
            } else {
                pctNotApplicable = true;
            }
        } else {
            pct = variance
                    .divide(comparison.abs(), 6, RoundingMode.HALF_UP)
                    .multiply(HUNDRED)
                    .setScale(PCT_SCALE, RoundingMode.HALF_UP);
        }

        return new VarianceMetric(current, comparison, variance, pct, pctNotApplicable, direction, favorability);
    }
}
