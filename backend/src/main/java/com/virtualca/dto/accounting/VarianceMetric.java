package com.virtualca.dto.accounting;

import java.math.BigDecimal;

public class VarianceMetric {

    public enum Direction { POSITIVE, NEGATIVE, ZERO }
    public enum Favorability { FAVORABLE, UNFAVORABLE, NEUTRAL }

    private BigDecimal currentValue;
    private BigDecimal comparisonValue;
    private BigDecimal absoluteVariance;
    private BigDecimal percentageVariance; // null when comparison is zero and current is non-zero
    private boolean percentageNotApplicable;
    private Direction direction;
    private Favorability favorability;

    public VarianceMetric() {}

    public VarianceMetric(BigDecimal currentValue,
                          BigDecimal comparisonValue,
                          BigDecimal absoluteVariance,
                          BigDecimal percentageVariance,
                          boolean percentageNotApplicable,
                          Direction direction,
                          Favorability favorability) {
        this.currentValue = currentValue;
        this.comparisonValue = comparisonValue;
        this.absoluteVariance = absoluteVariance;
        this.percentageVariance = percentageVariance;
        this.percentageNotApplicable = percentageNotApplicable;
        this.direction = direction;
        this.favorability = favorability;
    }

    public BigDecimal getCurrentValue() { return currentValue; }
    public BigDecimal getComparisonValue() { return comparisonValue; }
    public BigDecimal getAbsoluteVariance() { return absoluteVariance; }
    public BigDecimal getPercentageVariance() { return percentageVariance; }
    public boolean isPercentageNotApplicable() { return percentageNotApplicable; }
    public Direction getDirection() { return direction; }
    public Favorability getFavorability() { return favorability; }
}
